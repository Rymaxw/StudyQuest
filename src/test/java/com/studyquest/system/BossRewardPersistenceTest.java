package com.studyquest.system;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Character;
import com.studyquest.item.Consumable;
import com.studyquest.item.EffectType;
import com.studyquest.item.Inventory;
import com.studyquest.item.InventoryFullException;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Reward;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Uji persistensi dua transaksi terpisah untuk kemenangan battle dan klaim reward (Fix B),
 * termasuk restart, tas penuh, kegagalan simpan terpisah, single-write trap, dan data lama ambigu.
 */
class BossRewardPersistenceTest {
    @TempDir Path folder;

    @Test
    void fullInventoryRestartStillAllowsExactSingleClaimWithSingleWrite() throws Exception {
        TrapRepository repo = new TrapRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("nabil", "secret123");
        controller.createCharacter("Warrior", "Nabil");

        BossQuest boss = controller.createBossQuest("Boss Tas Penuh", "Slime",
                LocalDate.now().plusDays(5), Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));
        Inventory inv = controller.getState().getUser().getCharacter().getInventory();
        for (int i = 0; i < Inventory.INITIAL_CAPACITY; i++) {
            inv.addItem(new Consumable("fill_" + i, "Filler " + i, 1, EffectType.HEAL_HP, 5));
        }
        controller.saveNow();

        BattleEngine engine = controller.startBossBattle(boss.getId());
        fightToWin(controller, engine);
        Reward wonReward = engine.getResult().getReward();

        // Tas penuh -> ditolak tanpa mengubah apa pun
        assertThrows(InventoryFullException.class, () -> controller.claimBossReward(boss.getId()));
        BossQuest afterReject = (BossQuest) controller.getQuestById(boss.getId());
        assertTrue(afterReject.isBossDefeated());
        assertFalse(afterReject.isBattleRewardClaimed());
        assertEquals(wonReward, afterReject.getPendingBattleReward());

        // Kosongkan 1 slot, keluar aplikasi, lalu login lagi
        Inventory activeInv = controller.getState().getUser().getCharacter().getInventory();
        activeInv.removeItem(activeInv.getItems().getFirst());
        controller.logout();

        GameController reopened = new GameController(repo);
        reopened.login("nabil", "secret123");
        BossQuest reloadedBoss = (BossQuest) reopened.getQuestById(boss.getId());
        assertTrue(reloadedBoss.isBossDefeated());
        assertFalse(reloadedBoss.isBattleRewardClaimed());
        assertTrue(reloadedBoss.hasPendingBattleReward());
        assertEquals(wonReward, reloadedBoss.getPendingBattleReward());

        // Pasang perangkap: klaim harus tepat 1 kali tulis ke disk
        repo.armSingleWriteTrap();
        Reward claimed = reopened.claimBossReward(boss.getId());
        assertEquals(wonReward, claimed);
        assertEquals(1, repo.disarmAndGetWrites());

        // Verifikasi disk memuat seluruh hasil sekaligus dan klik kedua ditolak
        GameState onDisk = repo.load("nabil");
        BossQuest diskBoss = (BossQuest) onDisk.getQuestManager().findById(boss.getId());
        assertTrue(diskBoss.isBossDefeated());
        assertTrue(diskBoss.isBattleRewardClaimed());
        assertNull(diskBoss.getPendingBattleReward());
        assertEquals(wonReward.getXp(), onDisk.getUser().getCharacter().getXp());
        assertEquals(wonReward.getGold(), onDisk.getUser().getCharacter().getInventory().getGold());
        assertEquals(wonReward.getXp(), onDisk.getStats().getTotalXpEarned());
        assertEquals(1, onDisk.getStats().getBossesDefeated());
        assertEquals(0, onDisk.getStats().getCurrentStreak());

        assertThrows(IllegalStateException.class, () -> reopened.claimBossReward(boss.getId()));
    }

    @Test
    void victorySaveFailureKeepsResultForRetryBlocksClaimAndAvoidsDoubleStats() throws Exception {
        TrapRepository repo = new TrapRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("hero1", "secret123");
        controller.createCharacter("Warrior", "Hero");
        BossQuest boss = controller.createBossQuest("Boss Gagal Simpan", "",
                LocalDate.now().plusDays(5), Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));

        BattleEngine engine = controller.startBossBattle(boss.getId());
        while (engine.getState() == BattleState.PLAYER_TURN && engine.getMonster().getHp() > 20) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }

        // Suntikkan IOException pada aksi terakhir yang memenangkan battle
        repo.failNextSave = true;
        boolean failedOnWin = false;
        while (engine.getState() == BattleState.PLAYER_TURN) {
            try {
                controller.battleAction(BattleAction.ATTACK, 0);
            } catch (UncheckedIOException expected) {
                failedOnWin = true;
                break;
            }
        }
        assertTrue(failedOnWin, "Simpan kemenangan harus gagal dengan UncheckedIOException");
        assertEquals(BattleState.WON, engine.getState());
        assertTrue(controller.isBattleVictorySavePending());

        // Sesi aktif dan disk sama-sama belum mencatat kemenangan atau statistik
        BossQuest activeBoss = (BossQuest) controller.getQuestById(boss.getId());
        assertFalse(activeBoss.isBossDefeated());
        assertEquals(0, controller.getStats().getBossesDefeated());
        GameState diskBeforeRetry = repo.load("hero1");
        assertFalse(((BossQuest) diskBeforeRetry.getQuestManager().findById(boss.getId())).isBossDefeated());
        assertEquals(0, diskBeforeRetry.getStats().getBossesDefeated());

        // Klaim dicegah sampai simpan kemenangan berhasil
        assertThrows(IllegalStateException.class, () -> controller.claimBossReward(boss.getId()));

        // Coba simpan ulang berhasil -> statistik tercatat tepat sekali
        controller.retrySaveBattleResult();
        assertFalse(controller.isBattleVictorySavePending());
        assertEquals(1, controller.getStats().getBossesDefeated());
        BossQuest savedBoss = (BossQuest) controller.getQuestById(boss.getId());
        assertTrue(savedBoss.hasPendingBattleReward());

        // Klaim sekarang berhasil
        Reward claimed = controller.claimBossReward(boss.getId());
        assertEquals(engine.getResult().getReward(), claimed);
        assertEquals(1, controller.getStats().getBossesDefeated());
    }

    @Test
    void claimSaveFailureRollsBackFlagPayloadAndAllCharacterRewards() throws Exception {
        TrapRepository repo = new TrapRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("hero2", "secret123");
        controller.createCharacter("Warrior", "Hero2");
        controller.getState().getUser().getCharacter().gainXP(90); // dekat batas naik level (100)
        controller.saveNow();

        BossQuest boss = controller.createBossQuest("Boss Level Up", "",
                LocalDate.now().plusDays(5), Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));
        BattleEngine engine = controller.startBossBattle(boss.getId());
        fightToWin(controller, engine);
        Reward expectedReward = engine.getResult().getReward();

        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.claimBossReward(boss.getId()));

        // Seluruh efek ter-rollback termasuk level, XP, gold, item, flag klaim, dan payload
        Character activeHero = controller.getState().getUser().getCharacter();
        BossQuest activeBoss = (BossQuest) controller.getQuestById(boss.getId());
        assertEquals(1, activeHero.getLevel());
        assertEquals(90, activeHero.getXp());
        assertEquals(0, activeHero.getInventory().getGold());
        assertEquals(0, activeHero.getInventory().size());
        assertEquals(0, controller.getStats().getTotalXpEarned());
        assertFalse(activeBoss.isBattleRewardClaimed());
        assertEquals(expectedReward, activeBoss.getPendingBattleReward());

        // Disk juga bersih
        GameState diskState = repo.load("hero2");
        assertEquals(1, diskState.getUser().getCharacter().getLevel());
        assertEquals(90, diskState.getUser().getCharacter().getXp());
        assertFalse(((BossQuest) diskState.getQuestManager().findById(boss.getId())).isBattleRewardClaimed());

        // Coba lagi berhasil dengan naik level
        Reward claimed = controller.claimBossReward(boss.getId());
        assertEquals(expectedReward, claimed);
        assertEquals(2, controller.getState().getUser().getCharacter().getLevel());
        assertTrue(((BossQuest) controller.getQuestById(boss.getId())).isBattleRewardClaimed());
    }

    @Test
    void ambiguousLegacyBossStateIsPreservedWithoutAutoPayoutAndBackupRecoveryWorks() throws Exception {
        FileDataRepository repo = new FileDataRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("legacy", "secret123");
        controller.createCharacter("Warrior", "Legacy");
        BossQuest boss = controller.createBossQuest("Boss Lama Ambigu", "",
                LocalDate.now().plusDays(5), Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));

        // Simulasikan simpanan lama: bossDefeated=true, battleRewardClaimed=false, pendingBattleReward=null
        boss.markBossDefeated();
        controller.saveNow();
        controller.logout();

        GameController reopened = new GameController(repo);
        reopened.login("legacy", "secret123");
        reopened.getState().rewire(); // rewire dua kali tetap aman
        BossQuest loadedBoss = (BossQuest) reopened.getQuestById(boss.getId());
        assertTrue(loadedBoss.isBattleRewardAmbiguous());
        assertFalse(loadedBoss.hasPendingBattleReward());
        assertFalse(loadedBoss.isBattleRewardClaimed());

        // Klaim dan battle ulang ditolak tanpa mengubah data
        assertThrows(IllegalStateException.class, () -> reopened.claimBossReward(boss.getId()));
        assertThrows(IllegalStateException.class, () -> reopened.startBossBattle(boss.getId()));
        assertEquals(0, reopened.getState().getUser().getCharacter().getXp());
        assertEquals(0, reopened.getState().getUser().getCharacter().getInventory().getGold());

        // Uji .dat rusak dengan .bak valid -> pulih dari backup
        reopened.saveNow(); // pastikan .bak dibuat
        Path dat = folder.resolve("legacy.dat");
        Path bak = folder.resolve("legacy.dat.bak");
        assertTrue(Files.exists(bak));
        Files.writeString(dat, "corrupted-bytes");
        GameState recovered = repo.load("legacy");
        assertTrue(recovered.isRecoveredFromBackup());

        // Kedua berkas rusak -> lempar IOException
        Files.writeString(bak, "also-corrupted");
        assertThrows(IOException.class, () -> repo.load("legacy"));
    }

    @Test
    void failedVictorySaveGuardsLogoutCloseAndRetryThenPersistsOnceForFreshLogin() throws Exception {
        TrapRepository repo = new TrapRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("winretry", "secret123");
        controller.createCharacter("Warrior", "Retrier");

        BossQuest boss1 = controller.createBossQuest("Boss Retry 1", "",
                LocalDate.now().plusDays(5), Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));
        BossQuest boss2 = controller.createBossQuest("Boss Retry 2", "",
                LocalDate.now().plusDays(5), Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));

        BattleEngine engine = controller.startBossBattle(boss1.getId());
        while (engine.getState() == BattleState.PLAYER_TURN && engine.getMonster().getHp() > 20) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }

        // Gagal simpan pada pukulan terakhir kemenangan
        repo.failNextSave = true;
        boolean caught = false;
        while (engine.getState() == BattleState.PLAYER_TURN) {
            try {
                controller.battleAction(BattleAction.ATTACK, 0);
            } catch (UncheckedIOException expected) {
                caught = true;
                break;
            }
        }
        assertTrue(caught);
        assertTrue(controller.isBattleVictorySavePending());
        int hpAfterBattle = controller.getState().getUser().getCharacter().getHp();
        Reward expectedReward = engine.getResult().getReward();

        // Mulai boss lain ditolak saat kemenangan tertunda simpan
        assertThrows(IllegalStateException.class, () -> controller.startBossBattle(boss2.getId()));

        // Coba retry lagi yang juga gagal -> tetap pending, tidak menggandakan statistik
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, controller::retrySaveBattleResult);
        assertTrue(controller.isBattleVictorySavePending());
        assertEquals(0, controller.getStats().getBossesDefeated());

        // Logout saat kemenangan tertunda simpan ditolak sebelum menyentuh disk dan mempertahankan sesi
        assertThrows(IllegalStateException.class, controller::logout);
        assertNotNull(controller.getState());
        assertTrue(controller.isBattleVictorySavePending());

        // Close / saveNow gagal mempertahankan sesi dan tidak menulis HP berkurang tanpa kemenangan
        repo.failNextSave = true;
        assertThrows(IOException.class, controller::saveNow);
        assertNotNull(controller.getState());
        assertTrue(controller.isBattleVictorySavePending());

        // Close / saveNow saat disk kembali normal -> menyimpan kemenangan tepat sekali (bukan HP tanpa kemenangan)
        controller.saveNow();
        assertFalse(controller.isBattleVictorySavePending());
        assertEquals(1, controller.getStats().getBossesDefeated());
        assertThrows(IllegalStateException.class, controller::retrySaveBattleResult);

        // Login ulang segar: HP, statistik=1, pending reward tersedia dan dapat diklaim tepat sekali
        GameController fresh = new GameController(repo);
        fresh.login("winretry", "secret123");
        assertEquals(hpAfterBattle, fresh.getState().getUser().getCharacter().getHp());
        assertEquals(1, fresh.getStats().getBossesDefeated());
        BossQuest loadedBoss = (BossQuest) fresh.getQuestById(boss1.getId());
        assertTrue(loadedBoss.isBossDefeated());
        assertTrue(loadedBoss.hasPendingBattleReward());
        assertEquals(expectedReward, loadedBoss.getPendingBattleReward());

        Reward claimed = fresh.claimBossReward(boss1.getId());
        assertEquals(expectedReward, claimed);
        assertThrows(IllegalStateException.class, () -> fresh.claimBossReward(boss1.getId()));
    }

    @Test
    void deleteQuestBlocksPendingAndAmbiguousBossPayoutsAndAllowsClaimedOrOrdinaryQuests() throws Exception {
        FileDataRepository repo = new FileDataRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("delguard", "secret123");
        controller.createCharacter("Warrior", "Guard");

        BossQuest pendingBoss = controller.createBossQuest("Boss Pending", "",
                LocalDate.now().plusDays(5), Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));
        BossQuest legacyBoss = controller.createBossQuest("Boss Ambigu", "",
                LocalDate.now().plusDays(5), Difficulty.EASY, MonsterType.GOBLIN, List.of("Sub 1"));
        BossQuest undefeatedBoss = controller.createBossQuest("Boss Biasa", "",
                LocalDate.now().plusDays(5), Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));

        // Penuhi tas 20 slot lalu menangkan pendingBoss
        Inventory inv = controller.getState().getUser().getCharacter().getInventory();
        for (int i = 0; i < Inventory.INITIAL_CAPACITY; i++) {
            inv.addItem(new Consumable("f_" + i, "Filler " + i, 1, EffectType.HEAL_HP, 5));
        }
        controller.saveNow();

        BattleEngine engine = controller.startBossBattle(pendingBoss.getId());
        fightToWin(controller, engine);
        ((BossQuest) controller.getQuestById(legacyBoss.getId())).markBossDefeated();
        controller.saveNow();
        controller.logout();

        // Reload: hapus pending & ambigu ditolak; hapus boss biasa diizinkan
        GameController reopened = new GameController(repo);
        reopened.login("delguard", "secret123");
        assertThrows(IllegalStateException.class, () -> reopened.deleteQuest(pendingBoss.getId()));
        assertThrows(IllegalStateException.class, () -> reopened.deleteQuest(legacyBoss.getId()));
        assertTrue(reopened.deleteQuest(undefeatedBoss.getId()));
        assertNull(reopened.getQuestById(undefeatedBoss.getId()));

        // Kosongkan 1 slot, klaim reward -> sekarang penghapusan diizinkan
        Inventory reloadedInv = reopened.getState().getUser().getCharacter().getInventory();
        reloadedInv.removeItem(reloadedInv.getItems().getFirst());
        reopened.claimBossReward(pendingBoss.getId());
        assertTrue(reopened.deleteQuest(pendingBoss.getId()));
        assertNull(reopened.getQuestById(pendingBoss.getId()));
    }

    private static void fightToWin(GameController controller, BattleEngine engine) {
        while (engine.getState() == BattleState.PLAYER_TURN) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }
    }

    private static final class TrapRepository implements DataRepository {
        private final FileDataRepository delegate;
        boolean failNextSave;
        private boolean trapArmed;
        private final AtomicInteger trapWrites = new AtomicInteger();

        TrapRepository(Path dir) {
            this.delegate = new FileDataRepository(dir);
        }

        void armSingleWriteTrap() {
            trapWrites.set(0);
            trapArmed = true;
        }

        int disarmAndGetWrites() {
            trapArmed = false;
            return trapWrites.get();
        }

        @Override
        public void save(GameState state) throws IOException {
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Injeksi kegagalan simpan disk.");
            }
            if (trapArmed) {
                int count = trapWrites.incrementAndGet();
                if (count > 1) {
                    throw new AssertionError("Klaim tidak boleh memicu penulisan kedua ke disk!");
                }
            }
            delegate.save(state);
        }

        @Override
        public GameState load(String username) throws IOException {
            return delegate.load(username);
        }

        @Override
        public boolean exists(String username) {
            return delegate.exists(username);
        }
    }
}
