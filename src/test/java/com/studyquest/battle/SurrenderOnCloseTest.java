package com.studyquest.battle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import com.studyquest.character.Character;
import com.studyquest.item.Consumable;
import com.studyquest.item.EffectType;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Reward;
import com.studyquest.system.DataRepository;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** G7: menutup aplikasi di tengah battle sama dengan menyerah dan hanya menyimpan satu kali. */
class SurrenderOnCloseTest {
    @TempDir Path folder;

    @Test
    void closingDuringBattleSavesOnceSurrendersAndKeepsPreCloseBackup() throws IOException {
        CountingRepository repository = new CountingRepository(folder);
        GameController controller = newController(repository);
        Character hero = controller.getState().getUser().getCharacter();
        Consumable potion = new Consumable("potion-hp", "Health Potion", 20, EffectType.HEAL_HP, 25);
        hero.getInventory().addItem(potion);
        controller.saveNow();

        BossQuest boss = createSlimeBoss(controller);
        int hpBeforeClose = hero.getHp();
        int xpBefore = hero.getXp();
        int goldBefore = hero.getInventory().getGold();

        BattleEngine engine = controller.startBossBattle(boss.getId());
        controller.battleAction(BattleAction.ATTACK, 0);
        controller.battleAction(BattleAction.USE_ITEM, 0);
        assertTrue(engine.getState() == BattleState.PLAYER_TURN
                || engine.getState() == BattleState.MONSTER_TURN);
        assertTrue(hero.getInventory().getItems().isEmpty());

        int attemptsBeforeClose = repository.saveAttempts();
        int successesBeforeClose = repository.successfulSaves();

        simulateWindowClose(controller);

        assertEquals(1, repository.saveAttempts() - attemptsBeforeClose);
        assertEquals(1, repository.successfulSaves() - successesBeforeClose);
        assertEquals(BattleState.LOST, engine.getState());
        assertTrue(engine.getResult().isSurrendered());
        assertEquals(0, engine.getResult().getReward().getXp());
        assertEquals(0, engine.getResult().getReward().getGold());
        assertNull(engine.getResult().getReward().getBonusItem());
        assertEquals(1, hero.getHp());

        GameState reloaded = repository.load("Deo");
        Character reloadedHero = reloaded.getUser().getCharacter();
        assertEquals(1, reloadedHero.getHp());
        assertTrue(reloadedHero.getInventory().getItems().isEmpty());
        assertEquals(xpBefore, reloadedHero.getXp());
        assertEquals(goldBefore, reloadedHero.getInventory().getGold());

        Path primarySave = folder.resolve("deo.dat");
        Path backupSave = folder.resolve("deo.dat.bak");
        assertTrue(Files.exists(backupSave));
        Files.delete(primarySave);

        GameState recovered = repository.load("Deo");
        assertTrue(recovered.isRecoveredFromBackup());
        Character recoveredHero = recovered.getUser().getCharacter();
        assertEquals(hpBeforeClose, recoveredHero.getHp());
        assertEquals(1, recoveredHero.getInventory().getItems().size());
    }

    @Test
    void failedSaveOnClosePropagatesAndRetryCompletesWithSingleSurrender() throws IOException {
        CountingRepository repository = new CountingRepository(folder);
        GameController controller = newController(repository);
        BossQuest boss = createSlimeBoss(controller);
        BattleEngine engine = controller.startBossBattle(boss.getId());
        controller.battleAction(BattleAction.ATTACK, 0);
        assertTrue(engine.getState() == BattleState.PLAYER_TURN
                || engine.getState() == BattleState.MONSTER_TURN);

        int attemptsBeforeClose = repository.saveAttempts();
        int successesBeforeClose = repository.successfulSaves();
        repository.failNextSave();

        assertThrows(IOException.class, () -> simulateWindowClose(controller));
        assertEquals(1, repository.saveAttempts() - attemptsBeforeClose);
        assertEquals(0, repository.successfulSaves() - successesBeforeClose);
        assertEquals(BattleState.LOST, engine.getState());
        assertTrue(engine.getResult().isSurrendered());
        assertTrue(controller.isBattleLossSavePending(),
                "surrenderBattleIfActive yang gagal simpan harus mempertahankan battleLossSavePending");
        assertThrows(IllegalStateException.class, () -> controller.startBossBattle(boss.getId()));
        assertThrows(IllegalStateException.class, () -> controller.buyItem("POT_HP"));
        assertThrows(IllegalStateException.class, () -> controller.createQuest(
                "Daily", "Blocked", "", null, Difficulty.EASY, null));
        assertThrows(IllegalStateException.class, () -> controller.createBossQuest(
                "Blocked Boss", "", LocalDate.now().plusDays(5), Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1")));
        BattleResult firstResult = engine.getResult();
        int logCountAfterFirstAttempt = engine.getLog().getEntries().size();

        // Idempotence: memanggil surrenderBattleIfActive lagi tetap mempertahankan pending state tanpa mutasi ganda
        controller.surrenderBattleIfActive();
        assertTrue(controller.isBattleLossSavePending());
        assertSame(firstResult, engine.getResult());
        assertEquals(logCountAfterFirstAttempt, engine.getLog().getEntries().size());

        simulateWindowClose(controller);

        assertFalse(controller.isBattleLossSavePending(),
                "saveNow sukses harus membersihkan battleLossSavePending");
        assertEquals(2, repository.saveAttempts() - attemptsBeforeClose);
        assertEquals(1, repository.successfulSaves() - successesBeforeClose);
        assertSame(firstResult, engine.getResult());
        assertEquals(logCountAfterFirstAttempt, engine.getLog().getEntries().size());

        Character reloadedHero = repository.load("Deo").getUser().getCharacter();
        assertEquals(1, reloadedHero.getHp());

        // Setelah tersimpan, controller kembali mengizinkan battle ulang
        BattleEngine rebattle = controller.startBossBattle(boss.getId());
        assertNotNull(rebattle);
        assertEquals(BattleState.PLAYER_TURN, rebattle.getState());
    }

    @Test
    void surrenderButtonSavesOnceImmediately() throws IOException {
        CountingRepository repository = new CountingRepository(folder);
        GameController controller = newController(repository);
        Character hero = controller.getState().getUser().getCharacter();
        BossQuest boss = createSlimeBoss(controller);
        BattleEngine engine = controller.startBossBattle(boss.getId());
        controller.battleAction(BattleAction.ATTACK, 0);

        int attemptsBeforeSurrender = repository.saveAttempts();
        int successesBeforeSurrender = repository.successfulSaves();

        controller.surrenderBattle();

        assertEquals(1, repository.saveAttempts() - attemptsBeforeSurrender);
        assertEquals(1, repository.successfulSaves() - successesBeforeSurrender);
        assertEquals(BattleState.LOST, engine.getState());
        assertTrue(engine.getResult().isSurrendered());
        assertEquals(1, hero.getHp());
        assertEquals(1, repository.load("Deo").getUser().getCharacter().getHp());
    }

    @Test
    void closingOutsideBattleSavesOnceAndChangesNothing() throws IOException {
        CountingRepository repository = new CountingRepository(folder);
        GameController controller = newController(repository);
        Character hero = controller.getState().getUser().getCharacter();
        int hpBefore = hero.getHp();
        int attemptsBeforeClose = repository.saveAttempts();
        int successesBeforeClose = repository.successfulSaves();

        simulateWindowClose(controller);

        assertEquals(1, repository.saveAttempts() - attemptsBeforeClose);
        assertEquals(1, repository.successfulSaves() - successesBeforeClose);
        assertEquals(hpBefore, hero.getHp());
        assertEquals(hpBefore, repository.load("Deo").getUser().getCharacter().getHp());
    }

    @Test
    void closingAfterWonBattleSavesOnceAndKeepsRewardClaimableInSameSession() throws IOException {
        CountingRepository repository = new CountingRepository(folder);
        GameController controller = newController(repository);
        BossQuest boss = createSlimeBoss(controller);
        BattleEngine engine = controller.startBossBattle(boss.getId());
        while (engine.getState() == BattleState.PLAYER_TURN) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }
        assertEquals(BattleState.WON, engine.getState());
        int hpAfterWin = controller.getState().getUser().getCharacter().getHp();
        int attemptsBeforeClose = repository.saveAttempts();
        int successesBeforeClose = repository.successfulSaves();

        simulateWindowClose(controller);

        assertEquals(1, repository.saveAttempts() - attemptsBeforeClose);
        assertEquals(1, repository.successfulSaves() - successesBeforeClose);
        assertEquals(BattleState.WON, engine.getState());
        assertEquals(hpAfterWin, controller.getState().getUser().getCharacter().getHp());

        Reward claimed = controller.claimBossReward(boss.getId());
        assertNotNull(claimed);
        assertTrue(claimed.getXp() > 0);
    }

    @Test
    void closingWithoutSessionPerformsZeroSaves() throws IOException {
        CountingRepository repository = new CountingRepository(folder);
        GameController controller = new GameController(repository);

        simulateWindowClose(controller);

        assertEquals(0, repository.saveAttempts());
        assertEquals(0, repository.successfulSaves());
    }

    private void simulateWindowClose(GameController controller) throws IOException {
        controller.surrenderBattleIfActive();
        controller.saveNow();
    }

    private GameController newController(DataRepository repository) {
        GameController controller = new GameController(repository);
        controller.register("Deo", "secret");
        controller.createCharacter("Warrior", "Deo");
        return controller;
    }

    private static BossQuest createSlimeBoss(GameController controller) {
        return controller.createBossQuest("Boss Uji", "Slime uji", LocalDate.now().plusDays(5),
                Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));
    }

    private static final class CountingRepository implements DataRepository {
        private final FileDataRepository delegate;
        private int saveAttempts;
        private int successfulSaves;
        private boolean failNextSave;

        CountingRepository(Path folder) {
            this.delegate = new FileDataRepository(folder);
        }

        @Override
        public void save(GameState state) throws IOException {
            saveAttempts++;
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Simulasi gagal simpan disk.");
            }
            delegate.save(state);
            successfulSaves++;
        }

        @Override
        public GameState load(String username) throws IOException {
            return delegate.load(username);
        }

        @Override
        public boolean exists(String username) {
            return delegate.exists(username);
        }

        int saveAttempts() {
            return saveAttempts;
        }

        int successfulSaves() {
            return successfulSaves;
        }

        void failNextSave() {
            this.failNextSave = true;
        }
    }
}
