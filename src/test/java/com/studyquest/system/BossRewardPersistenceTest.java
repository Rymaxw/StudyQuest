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
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Inventory;
import com.studyquest.item.InventoryFullException;
import com.studyquest.item.Rarity;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Reward;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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

        assertThrows(InventoryFullException.class, () -> controller.claimBossReward(boss.getId()));
        BossQuest afterReject = (BossQuest) controller.getQuestById(boss.getId());
        assertTrue(afterReject.isBossDefeated());
        assertFalse(afterReject.isBattleRewardClaimed());
        assertEquals(wonReward, afterReject.getPendingBattleReward());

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

        repo.armSingleWriteTrap();
        Reward claimed = reopened.claimBossReward(boss.getId());
        assertEquals(wonReward, claimed);
        assertEquals(1, repo.disarmAndGetWrites());

        GameState onDisk = repo.load("nabil");
        BossQuest diskBoss = (BossQuest) onDisk.getQuestManager().findById(boss.getId());
        assertTrue(diskBoss.isBossDefeated());
        assertTrue(diskBoss.isBattleRewardClaimed());
        assertNull(diskBoss.getPendingBattleReward());
        assertEquals(30, claimed.getXp());
        assertEquals(15, claimed.getGold());
        assertEquals("slime_gel", claimed.getBonusItem().getId());
        assertEquals(30, onDisk.getUser().getCharacter().getXp());
        assertEquals(15, onDisk.getUser().getCharacter().getInventory().getGold());
        assertEquals(30, onDisk.getStats().getTotalXpEarned());
        assertEquals(1, onDisk.getStats().getBossesDefeated());
        assertEquals(0, onDisk.getStats().getCurrentStreak());

        assertThrows(IllegalStateException.class, () -> reopened.claimBossReward(boss.getId()));
    }

    @Test
    void fixedLevelOneGoblinDragonAndPreChangePendingRewardsPreserveValuesFullBagRollbackAndSingleClaim()
            throws Exception {
        TrapRepository repo = new TrapRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("payouts", "secret123");
        controller.createCharacter("Warrior", "PayoutHero");

        Character hero = controller.getState().getUser().getCharacter();
        Equipment testBlade = new Equipment("test_lv1_blade", "Pedang Uji", "Senjata uji deterministik", 10,
                Rarity.COMMON, 1, EquipSlot.WEAPON, 0, 80, 0);
        hero.getInventory().addItem(testBlade);
        hero.getInventory().equip(testBlade, hero);

        BossQuest goblinBoss = controller.createBossQuest("Boss Goblin", "",
                LocalDate.now().plusDays(5), Difficulty.MEDIUM, MonsterType.GOBLIN, List.of("Sub 1"));
        controller.toggleSubTask(goblinBoss.getId(), 0);
        fillBagToCapacity(hero.getInventory(), "gob_fill_");
        controller.saveNow();

        BattleEngine goblinEngine = controller.startBossBattle(goblinBoss.getId());
        fightToWin(controller, goblinEngine);
        assertEquals(BattleState.WON, goblinEngine.getState());

        assertThrows(InventoryFullException.class, () -> controller.claimBossReward(goblinBoss.getId()));
        Character activeAfterGoblin = controller.getState().getUser().getCharacter();
        assertEquals(0, activeAfterGoblin.getXp());
        assertEquals(0, activeAfterGoblin.getInventory().getGold());
        assertFalse(((BossQuest) controller.getQuestById(goblinBoss.getId())).isBattleRewardClaimed());

        Inventory activeInv = activeAfterGoblin.getInventory();
        activeInv.removeItem(activeInv.getItems().getFirst());
        controller.logout();

        GameController afterGoblinRestart = new GameController(repo);
        afterGoblinRestart.login("payouts", "secret123");
        repo.armSingleWriteTrap();
        Reward goblinClaimed = afterGoblinRestart.claimBossReward(goblinBoss.getId());
        assertEquals(1, repo.disarmAndGetWrites());
        assertEquals(60, goblinClaimed.getXp());
        assertEquals(30, goblinClaimed.getGold());
        Consumable goblinDrop = assertInstanceOf(Consumable.class, goblinClaimed.getBonusItem());
        assertEquals("goblin_fang", goblinDrop.getId());
        assertEquals(EffectType.RESTORE_MP, goblinDrop.getEffectType());
        assertEquals(15, goblinDrop.getEffectValue());
        assertEquals(20, goblinDrop.getPrice());
        assertThrows(IllegalStateException.class, () -> afterGoblinRestart.claimBossReward(goblinBoss.getId()));

        GameState afterGoblinDisk = repo.load("payouts");
        assertEquals(1, afterGoblinDisk.getUser().getCharacter().getLevel());
        assertEquals(60, afterGoblinDisk.getUser().getCharacter().getXp());
        assertEquals(30, afterGoblinDisk.getUser().getCharacter().getInventory().getGold());
        assertTrue(afterGoblinDisk.getUser().getCharacter().getInventory().getItems().stream()
                .anyMatch(item -> "goblin_fang".equals(item.getId())));

        BossQuest dragonBoss = afterGoblinRestart.createBossQuest("Boss Dragon", "",
                LocalDate.now().plusDays(5), Difficulty.EXTREME, MonsterType.DRAGON, List.of("Sub 1"));
        afterGoblinRestart.toggleSubTask(dragonBoss.getId(), 0);
        assertEquals(1, afterGoblinRestart.getState().getUser().getCharacter().getLevel());

        BattleEngine dragonEngine = afterGoblinRestart.startBossBattle(dragonBoss.getId());
        fightToWin(afterGoblinRestart, dragonEngine);
        assertEquals(BattleState.WON, dragonEngine.getState());

        assertThrows(InventoryFullException.class, () -> afterGoblinRestart.claimBossReward(dragonBoss.getId()));
        assertEquals(1, afterGoblinRestart.getState().getUser().getCharacter().getLevel());
        assertEquals(60, afterGoblinRestart.getState().getUser().getCharacter().getXp());
        assertEquals(30, afterGoblinRestart.getState().getUser().getCharacter().getInventory().getGold());

        Inventory dragInv = afterGoblinRestart.getState().getUser().getCharacter().getInventory();
        dragInv.removeItem(dragInv.getItems().getFirst());
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> afterGoblinRestart.claimBossReward(dragonBoss.getId()));

        Character rolledBackHero = afterGoblinRestart.getState().getUser().getCharacter();
        BossQuest rolledBackDragon = (BossQuest) afterGoblinRestart.getQuestById(dragonBoss.getId());
        assertEquals(1, rolledBackHero.getLevel());
        assertEquals(60, rolledBackHero.getXp());
        assertEquals(30, rolledBackHero.getInventory().getGold());
        assertFalse(rolledBackHero.getInventory().getItems().stream()
                .anyMatch(item -> "dragon_scale".equals(item.getId())));
        assertEquals(60, afterGoblinRestart.getStats().getTotalXpEarned());
        assertFalse(rolledBackDragon.isBattleRewardClaimed());
        assertTrue(rolledBackDragon.hasPendingBattleReward());
        assertEquals(150, rolledBackDragon.getPendingBattleReward().getXp());
        assertEquals(80, rolledBackDragon.getPendingBattleReward().getGold());

        repo.armSingleWriteTrap();
        Reward dragonClaimed = afterGoblinRestart.claimBossReward(dragonBoss.getId());
        assertEquals(1, repo.disarmAndGetWrites());
        assertEquals(150, dragonClaimed.getXp());
        assertEquals(80, dragonClaimed.getGold());
        Consumable dragonDrop = assertInstanceOf(Consumable.class, dragonClaimed.getBonusItem());
        assertEquals("dragon_scale", dragonDrop.getId());
        assertEquals(EffectType.HEAL_HP, dragonDrop.getEffectType());
        assertEquals(50, dragonDrop.getEffectValue());
        assertEquals(50, dragonDrop.getPrice());

        GameState afterDragonDisk = repo.load("payouts");
        assertEquals(2, afterDragonDisk.getUser().getCharacter().getLevel());
        assertEquals(110, afterDragonDisk.getUser().getCharacter().getXp());
        assertEquals(110, afterDragonDisk.getUser().getCharacter().getInventory().getGold());
        assertEquals(210, afterDragonDisk.getStats().getTotalXpEarned());
        assertEquals(2, afterDragonDisk.getStats().getBossesDefeated());
        assertTrue(afterDragonDisk.getUser().getCharacter().getInventory().getItems().stream()
                .anyMatch(item -> "dragon_scale".equals(item.getId())));
        assertThrows(IllegalStateException.class, () -> afterGoblinRestart.claimBossReward(dragonBoss.getId()));

        BossQuest legacyRewardBoss = afterGoblinRestart.createBossQuest("Boss Pra-Perubahan", "",
                LocalDate.now().plusDays(5), Difficulty.EXTREME, MonsterType.DRAGON, List.of("Sub 1"));
        Reward preChangeDragonReward = new Reward(100, 50,
                new Consumable("dragon_scale", "Sisik Dragon", 50, EffectType.HEAL_HP, 50));
        ((BossQuest) afterGoblinRestart.getQuestById(legacyRewardBoss.getId())).markBossDefeated(preChangeDragonReward);
        Inventory preLegacyInv = afterGoblinRestart.getState().getUser().getCharacter().getInventory();
        preLegacyInv.removeItem(preLegacyInv.getItems().getFirst());
        afterGoblinRestart.logout();

        GameController afterLegacyRestart = new GameController(repo);
        afterLegacyRestart.login("payouts", "secret123");
        BossQuest reloadedLegacy = (BossQuest) afterLegacyRestart.getQuestById(legacyRewardBoss.getId());
        assertEquals(100, reloadedLegacy.getPendingBattleReward().getXp());
        assertEquals(50, reloadedLegacy.getPendingBattleReward().getGold());

        Reward legacyClaimed = afterLegacyRestart.claimBossReward(legacyRewardBoss.getId());
        assertEquals(100, legacyClaimed.getXp());
        assertEquals(50, legacyClaimed.getGold());
        assertEquals(160, afterLegacyRestart.getState().getUser().getCharacter().getInventory().getGold());
        assertEquals(310, afterLegacyRestart.getStats().getTotalXpEarned());
    }

    private static void fillBagToCapacity(Inventory inv, String prefix) {
        int index = 0;
        while (!inv.isFull()) {
            inv.addItem(new Consumable(prefix + index, "Filler " + index, 1, EffectType.HEAL_HP, 5));
            index++;
        }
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

        BossQuest activeBoss = (BossQuest) controller.getQuestById(boss.getId());
        assertFalse(activeBoss.isBossDefeated());
        assertEquals(0, controller.getStats().getBossesDefeated());
        GameState diskBeforeRetry = repo.load("hero1");
        assertFalse(((BossQuest) diskBeforeRetry.getQuestManager().findById(boss.getId())).isBossDefeated());
        assertEquals(0, diskBeforeRetry.getStats().getBossesDefeated());

        assertThrows(IllegalStateException.class, () -> controller.claimBossReward(boss.getId()));

        controller.retrySaveBattleResult();
        assertFalse(controller.isBattleVictorySavePending());
        assertEquals(1, controller.getStats().getBossesDefeated());
        BossQuest savedBoss = (BossQuest) controller.getQuestById(boss.getId());
        assertTrue(savedBoss.hasPendingBattleReward());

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
        controller.getState().getUser().getCharacter().gainXP(90);
        controller.saveNow();

        BossQuest boss = controller.createBossQuest("Boss Level Up", "",
                LocalDate.now().plusDays(5), Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));
        BattleEngine engine = controller.startBossBattle(boss.getId());
        fightToWin(controller, engine);
        Reward expectedReward = engine.getResult().getReward();

        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.claimBossReward(boss.getId()));

        Character activeHero = controller.getState().getUser().getCharacter();
        BossQuest activeBoss = (BossQuest) controller.getQuestById(boss.getId());
        assertEquals(1, activeHero.getLevel());
        assertEquals(90, activeHero.getXp());
        assertEquals(0, activeHero.getInventory().getGold());
        assertEquals(0, activeHero.getInventory().size());
        assertEquals(0, controller.getStats().getTotalXpEarned());
        assertFalse(activeBoss.isBattleRewardClaimed());
        assertEquals(expectedReward, activeBoss.getPendingBattleReward());

        GameState diskState = repo.load("hero2");
        assertEquals(1, diskState.getUser().getCharacter().getLevel());
        assertEquals(90, diskState.getUser().getCharacter().getXp());
        assertFalse(((BossQuest) diskState.getQuestManager().findById(boss.getId())).isBattleRewardClaimed());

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

        boss.markBossDefeated();
        controller.saveNow();
        controller.logout();

        GameController reopened = new GameController(repo);
        reopened.login("legacy", "secret123");
        reopened.getState().rewire();
        BossQuest loadedBoss = (BossQuest) reopened.getQuestById(boss.getId());
        assertTrue(loadedBoss.isBattleRewardAmbiguous());
        assertFalse(loadedBoss.hasPendingBattleReward());
        assertFalse(loadedBoss.isBattleRewardClaimed());

        assertThrows(IllegalStateException.class, () -> reopened.claimBossReward(boss.getId()));
        assertThrows(IllegalStateException.class, () -> reopened.startBossBattle(boss.getId()));
        assertEquals(0, reopened.getState().getUser().getCharacter().getXp());
        assertEquals(0, reopened.getState().getUser().getCharacter().getInventory().getGold());

        reopened.saveNow();
        Path dat = folder.resolve("legacy.dat");
        Path bak = folder.resolve("legacy.dat.bak");
        assertTrue(Files.exists(bak));
        Files.writeString(dat, "corrupted-bytes");
        GameState recovered = repo.load("legacy");
        assertTrue(recovered.isRecoveredFromBackup());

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

        assertThrows(IllegalStateException.class, () -> controller.startBossBattle(boss2.getId()));

        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, controller::retrySaveBattleResult);
        assertTrue(controller.isBattleVictorySavePending());
        assertEquals(0, controller.getStats().getBossesDefeated());

        assertThrows(IllegalStateException.class, controller::logout);
        assertNotNull(controller.getState());
        assertTrue(controller.isBattleVictorySavePending());

        repo.failNextSave = true;
        assertThrows(IOException.class, controller::saveNow);
        assertNotNull(controller.getState());
        assertTrue(controller.isBattleVictorySavePending());

        controller.saveNow();
        assertFalse(controller.isBattleVictorySavePending());
        assertEquals(1, controller.getStats().getBossesDefeated());
        assertThrows(IllegalStateException.class, controller::retrySaveBattleResult);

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

        GameController reopened = new GameController(repo);
        reopened.login("delguard", "secret123");
        assertThrows(IllegalStateException.class, () -> reopened.deleteQuest(pendingBoss.getId()));
        assertThrows(IllegalStateException.class, () -> reopened.deleteQuest(legacyBoss.getId()));
        assertTrue(reopened.deleteQuest(undefeatedBoss.getId()));
        assertNull(reopened.getQuestById(undefeatedBoss.getId()));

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
