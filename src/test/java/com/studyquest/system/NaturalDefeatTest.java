package com.studyquest.system;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.UncheckedIOException;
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
import com.studyquest.item.Item;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.QuestStatus;
import com.studyquest.quest.Reward;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NaturalDefeatTest {
    private static final int MAX_TURNS = 200;

    @TempDir Path folder;

    @Test
    void naturalDefeatLeavesHpOneWithoutRewardSavesOnceAndAllowsRematch() throws Exception {
        CountingRepository repository = new CountingRepository(folder.resolve("natural-defeat"));
        GameController controller = new GameController(repository);
        controller.register("defeattest", "secret123");
        controller.createCharacter("Mage", "Kalah");
        Character hero = controller.getState().getUser().getCharacter();
        BossQuest boss = controller.createBossQuest("Boss Kalah", "", LocalDate.now().plusDays(5),
                Difficulty.EASY, MonsterType.DRAGON, List.of("Sub 1"));

        BattleEngine engine = controller.startBossBattle(boss.getId());
        int attemptsBefore = repository.saveAttempts();
        int successesBefore = repository.successfulSaves();
        int hpBefore = hero.getHp();
        int xpBefore = hero.getXp();
        int levelBefore = hero.getLevel();
        int goldBefore = hero.getInventory().getGold();
        int inventorySizeBefore = hero.getInventory().size();
        int totalXpBefore = controller.getStats().getTotalXpEarned();
        assertTrue(hpBefore > 1);

        int turns = 0;
        while (engine.getState() == BattleState.PLAYER_TURN && turns++ < MAX_TURNS) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }
        assertTrue(turns < MAX_TURNS, "Battle harus berakhir dalam batas giliran.");

        assertEquals(BattleState.LOST, engine.getState());
        assertFalse(engine.getResult().isWon());
        assertFalse(engine.getResult().isSurrendered());
        assertEquals(1, hero.getHp());
        Reward defeatReward = engine.getResult().getReward();
        assertEquals(0, defeatReward.getXp());
        assertEquals(0, defeatReward.getGold());
        assertNull(defeatReward.getBonusItem());

        assertEquals(xpBefore, hero.getXp());
        assertEquals(levelBefore, hero.getLevel());
        assertEquals(goldBefore, hero.getInventory().getGold());
        assertEquals(inventorySizeBefore, hero.getInventory().size());
        assertEquals(totalXpBefore, controller.getStats().getTotalXpEarned());
        assertEquals(0, controller.getStats().getBossesDefeated());

        BossQuest afterLoss = (BossQuest) controller.getQuestById(boss.getId());
        assertFalse(afterLoss.isBossDefeated());
        assertFalse(afterLoss.hasPendingBattleReward());
        assertFalse(afterLoss.isBattleRewardClaimed());
        assertThrows(IllegalStateException.class, () -> controller.claimBossReward(boss.getId()));
        assertEquals(1, repository.saveAttempts() - attemptsBefore);
        assertEquals(1, repository.successfulSaves() - successesBefore);

        GameController fresh = new GameController(repository);
        fresh.login("defeattest", "secret123");
        Character reloadedHero = fresh.getState().getUser().getCharacter();
        assertEquals(1, reloadedHero.getHp());
        assertEquals(xpBefore, reloadedHero.getXp());
        assertEquals(levelBefore, reloadedHero.getLevel());
        assertEquals(goldBefore, reloadedHero.getInventory().getGold());
        assertEquals(inventorySizeBefore, reloadedHero.getInventory().size());
        assertEquals(totalXpBefore, fresh.getStats().getTotalXpEarned());
        assertEquals(0, fresh.getStats().getBossesDefeated());

        BossQuest reloadedBoss = (BossQuest) fresh.getQuestById(boss.getId());
        assertFalse(reloadedBoss.isBossDefeated());
        assertFalse(reloadedBoss.hasPendingBattleReward());
        assertFalse(reloadedBoss.isBattleRewardClaimed());
        assertThrows(IllegalStateException.class, () -> fresh.claimBossReward(boss.getId()));

        BattleEngine rematch = fresh.startBossBattle(boss.getId());
        assertNotNull(rematch);
        assertEquals(BattleState.PLAYER_TURN, rematch.getState());
    }

    @Test
    void windowCloseSavesPendingVictoryOnceAndAllowsClaimAfterRelogin() throws Exception {
        verifyPendingVictorySaveAcrossWindowClose("closeonce", false);
    }

    @Test
    void windowCloseRetriesPendingVictoryAfterSecondSaveFailureAndAllowsClaim() throws Exception {
        verifyPendingVictorySaveAcrossWindowClose("closeretry", true);
    }

    private void verifyPendingVictorySaveAcrossWindowClose(String username, boolean failFirstClose)
            throws Exception {
        CountingRepository repository = new CountingRepository(folder.resolve(username));
        GameController controller = new GameController(repository);
        controller.register(username, "secret123");
        controller.createCharacter("Warrior", "Penutup");
        BossQuest boss = controller.createBossQuest("Boss Tutup", "", LocalDate.now().plusDays(5),
                Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));

        Character heroBefore = controller.getState().getUser().getCharacter();
        int xpBefore = heroBefore.getXp();
        int goldBefore = heroBefore.getInventory().getGold();
        int inventorySizeBefore = heroBefore.getInventory().size();

        BattleEngine engine = controller.startBossBattle(boss.getId());
        int attemptsBefore = repository.saveAttempts();
        int successesBefore = repository.successfulSaves();

        repository.failNextSave();
        assertThrows(UncheckedIOException.class, () -> {
            int turns = 0;
            while (engine.getState() == BattleState.PLAYER_TURN && turns++ < MAX_TURNS) {
                controller.battleAction(BattleAction.ATTACK, 0);
            }
            assertTrue(turns < MAX_TURNS, "Battle harus berakhir dalam batas giliran.");
        });

        assertEquals(BattleState.WON, engine.getState());
        assertFalse(engine.getResult().isSurrendered());
        assertTrue(controller.isBattleVictorySavePending());
        assertEquals(1, repository.saveAttempts() - attemptsBefore);
        assertEquals(0, repository.successfulSaves() - successesBefore);

        Character heroPending = controller.getState().getUser().getCharacter();
        int hpAfterWin = heroPending.getHp();
        Reward expectedReward = engine.getResult().getReward();
        assertTrue(expectedReward.getXp() > 0);
        assertTrue(expectedReward.getGold() > 0);
        assertNotNull(expectedReward.getBonusItem());
        assertEquals(0, controller.getStats().getBossesDefeated());
        assertEquals(xpBefore, heroPending.getXp());
        assertEquals(goldBefore, heroPending.getInventory().getGold());
        assertEquals(inventorySizeBefore, heroPending.getInventory().size());
        assertThrows(IllegalStateException.class, () -> controller.claimBossReward(boss.getId()));

        if (failFirstClose) {
            repository.failNextSave();
            controller.surrenderBattleIfActive();
            assertThrows(IOException.class, controller::saveNow);
            assertEquals(2, repository.saveAttempts() - attemptsBefore);
            assertEquals(0, repository.successfulSaves() - successesBefore);
            assertTrue(controller.isBattleVictorySavePending());
            assertEquals(BattleState.WON, engine.getState());
            assertFalse(engine.getResult().isSurrendered());
            assertEquals(hpAfterWin, controller.getState().getUser().getCharacter().getHp());
            assertEquals(0, controller.getStats().getBossesDefeated());
            assertThrows(IllegalStateException.class, () -> controller.claimBossReward(boss.getId()));

            GameState onDisk = repository.load(username);
            assertEquals(0, onDisk.getStats().getBossesDefeated());
            BossQuest diskBoss = (BossQuest) onDisk.getQuestManager().findById(boss.getId());
            assertFalse(diskBoss.isBossDefeated());
            assertFalse(diskBoss.hasPendingBattleReward());
        }

        controller.surrenderBattleIfActive();
        controller.saveNow();

        int expectedCloseAttempts = failFirstClose ? 3 : 2;
        assertEquals(expectedCloseAttempts, repository.saveAttempts() - attemptsBefore);
        assertEquals(1, repository.successfulSaves() - successesBefore);
        assertFalse(controller.isBattleVictorySavePending());
        assertEquals(BattleState.WON, engine.getState());
        assertFalse(engine.getResult().isSurrendered());

        Character heroSaved = controller.getState().getUser().getCharacter();
        BossQuest bossSaved = (BossQuest) controller.getQuestById(boss.getId());
        assertEquals(hpAfterWin, heroSaved.getHp());
        assertEquals(1, controller.getStats().getBossesDefeated());
        assertTrue(bossSaved.isBossDefeated());
        assertTrue(bossSaved.hasPendingBattleReward());
        assertFalse(bossSaved.isBattleRewardClaimed());

        int attemptsAfterSave = repository.saveAttempts();
        int successesAfterSave = repository.successfulSaves();
        assertThrows(IllegalStateException.class, controller::retrySaveBattleResult);
        assertEquals(attemptsAfterSave, repository.saveAttempts());
        assertEquals(successesAfterSave, repository.successfulSaves());

        GameController fresh = new GameController(repository);
        fresh.login(username, "secret123");
        Character freshHero = fresh.getState().getUser().getCharacter();
        assertEquals(hpAfterWin, freshHero.getHp());
        assertEquals(1, fresh.getStats().getBossesDefeated());
        assertEquals(xpBefore, freshHero.getXp());
        assertEquals(goldBefore, freshHero.getInventory().getGold());
        assertEquals(inventorySizeBefore, freshHero.getInventory().size());
        BossQuest reloaded = (BossQuest) fresh.getQuestById(boss.getId());
        assertTrue(reloaded.isBossDefeated());
        assertTrue(reloaded.hasPendingBattleReward());
        assertFalse(reloaded.isBattleRewardClaimed());

        int claimAttemptsBefore = repository.saveAttempts();
        int claimSuccessesBefore = repository.successfulSaves();
        Reward claimed = fresh.claimBossReward(boss.getId());
        assertEquals(expectedReward.getXp(), claimed.getXp());
        assertEquals(expectedReward.getGold(), claimed.getGold());
        assertNotNull(claimed.getBonusItem());
        assertEquals(expectedReward.getBonusItem().getId(), claimed.getBonusItem().getId());
        assertEquals(expectedReward.getBonusItem().getName(), claimed.getBonusItem().getName());
        assertEquals(1, repository.saveAttempts() - claimAttemptsBefore);
        assertEquals(1, repository.successfulSaves() - claimSuccessesBefore);

        Character claimedHero = fresh.getState().getUser().getCharacter();
        BossQuest claimedBoss = (BossQuest) fresh.getQuestById(boss.getId());
        assertEquals(xpBefore + claimed.getXp(), claimedHero.getXp());
        assertEquals(goldBefore + claimed.getGold(), claimedHero.getInventory().getGold());
        assertEquals(inventorySizeBefore + 1, claimedHero.getInventory().size());
        assertEquals(claimed.getXp(), fresh.getStats().getTotalXpEarned());
        assertFalse(claimedBoss.hasPendingBattleReward());
        assertTrue(claimedBoss.isBattleRewardClaimed());

        int attemptsAfterClaim = repository.saveAttempts();
        int successesAfterClaim = repository.successfulSaves();
        assertThrows(IllegalStateException.class, () -> fresh.claimBossReward(boss.getId()));
        assertEquals(attemptsAfterClaim, repository.saveAttempts());
        assertEquals(successesAfterClaim, repository.successfulSaves());
        assertEquals(xpBefore + claimed.getXp(), claimedHero.getXp());
        assertEquals(goldBefore + claimed.getGold(), claimedHero.getInventory().getGold());
        assertEquals(inventorySizeBefore + 1, claimedHero.getInventory().size());

        GameController secondFresh = new GameController(repository);
        secondFresh.login(username, "secret123");
        Character persistedHero = secondFresh.getState().getUser().getCharacter();
        BossQuest persistedBoss = (BossQuest) secondFresh.getQuestById(boss.getId());
        assertEquals(xpBefore + claimed.getXp(), persistedHero.getXp());
        assertEquals(goldBefore + claimed.getGold(), persistedHero.getInventory().getGold());
        assertEquals(inventorySizeBefore + 1, persistedHero.getInventory().size());
        assertEquals(claimed.getXp(), secondFresh.getStats().getTotalXpEarned());
        assertTrue(persistedBoss.isBattleRewardClaimed());
        assertFalse(persistedBoss.hasPendingBattleReward());
        assertThrows(IllegalStateException.class, () -> secondFresh.claimBossReward(boss.getId()));
    }

    @Test
    void naturalDefeatSaveFailureRetriesAndPersistsHpOneAndConsumedPotion() throws Exception {
        verifyLossSaveFailureRetryAndRelogin("lossnatural", false);
    }

    @Test
    void explicitSurrenderSaveFailureRetriesAndPersistsHpOneAndConsumedPotion() throws Exception {
        verifyLossSaveFailureRetryAndRelogin("losssurrender", true);
    }

    private void verifyLossSaveFailureRetryAndRelogin(String username, boolean explicitSurrender) throws Exception {
        Path saveDir = folder.resolve(username);
        CountingRepository repository = new CountingRepository(saveDir);
        GameController controller = new GameController(repository);
        controller.register(username, "secret123");
        controller.createCharacter("Mage", "Penyihir");
        controller.getState().getUser().getCharacter().getInventory().addGold(100);
        controller.buyItem("POT_HP");
        BossQuest boss = controller.createBossQuest("Boss Naga Uji", "Kalah simpan",
                LocalDate.now().plusDays(5), Difficulty.HARD, MonsterType.DRAGON, List.of("Sub 1"));

        Character baselineHero = controller.getState().getUser().getCharacter();
        int hpBefore = baselineHero.getHp();
        int xpBefore = baselineHero.getXp();
        int levelBefore = baselineHero.getLevel();
        int goldBefore = baselineHero.getInventory().getGold();
        int totalXpBefore = controller.getStats().getTotalXpEarned();
        assertTrue(hpBefore > 1);
        assertEquals(1, countConsumables(baselineHero));

        BattleEngine engine = controller.startBossBattle(boss.getId());
        int attemptsBefore = repository.saveAttempts();
        int successesBefore = repository.successfulSaves();

        boolean potionUsed = false;
        if (explicitSurrender) {
            controller.battleAction(BattleAction.ATTACK, 0);
            assertEquals(BattleState.PLAYER_TURN, engine.getState());
            int potionIndex = findPotionIndex(engine.getPlayer());
            assertTrue(potionIndex >= 0);
            controller.battleAction(BattleAction.USE_ITEM, potionIndex);
            potionUsed = true;
            assertEquals(BattleState.PLAYER_TURN, engine.getState());
            repository.failNextSave();
            assertThrows(UncheckedIOException.class, controller::surrenderBattle);
        } else {
            repository.failNextSave();
            int turns = 0;
            UncheckedIOException saveFailure = null;
            while (engine.getState() == BattleState.PLAYER_TURN && turns++ < MAX_TURNS) {
                try {
                    if (!potionUsed && engine.getPlayer().getHp() < engine.getPlayer().getMaxHp()) {
                        int potionIndex = findPotionIndex(engine.getPlayer());
                        if (potionIndex >= 0) {
                            potionUsed = true;
                            controller.battleAction(BattleAction.USE_ITEM, potionIndex);
                            continue;
                        }
                    }
                    controller.battleAction(BattleAction.ATTACK, 0);
                } catch (UncheckedIOException exception) {
                    saveFailure = exception;
                    break;
                }
            }
            assertTrue(turns < MAX_TURNS);
            assertNotNull(saveFailure);
        }

        assertTrue(potionUsed);
        assertTrue(controller.isBattleLossSavePending());
        assertEquals(BattleState.LOST, engine.getState());
        assertFalse(engine.getResult().isWon());
        assertEquals(explicitSurrender, engine.getResult().isSurrendered());
        assertEquals(1, repository.saveAttempts() - attemptsBefore);
        assertEquals(0, repository.successfulSaves() - successesBefore);

        Character heroAfterLoss = controller.getState().getUser().getCharacter();
        assertEquals(1, heroAfterLoss.getHp());
        assertEquals(0, countConsumables(heroAfterLoss));
        int mpAfterLoss = heroAfterLoss.getMp();
        int bagSizeAfterLoss = heroAfterLoss.getInventory().size();
        List<String> logAfterLoss = List.copyOf(engine.getLog().getEntries());
        String resultMessage = engine.getResult().getMessage();

        GameState diskBeforeRetry = new FileDataRepository(saveDir).load(username);
        assertEquals(hpBefore, diskBeforeRetry.getUser().getCharacter().getHp());
        assertEquals(1, countConsumables(diskBeforeRetry.getUser().getCharacter()));

        assertThrows(IllegalStateException.class, () -> controller.startBossBattle(boss.getId()));
        assertThrows(IllegalStateException.class, () -> controller.toggleSubTask(boss.getId(), 0));
        assertThrows(IllegalStateException.class, () -> controller.claimBossReward(boss.getId()));

        repository.failNextSave();
        assertThrows(UncheckedIOException.class, controller::retrySaveBattleResult);
        assertTrue(controller.isBattleLossSavePending());
        assertEquals(2, repository.saveAttempts() - attemptsBefore);
        assertEquals(0, repository.successfulSaves() - successesBefore);
        assertEquals(BattleState.LOST, engine.getState());
        assertEquals(explicitSurrender, engine.getResult().isSurrendered());
        assertEquals(resultMessage, engine.getResult().getMessage());
        assertEquals(logAfterLoss, engine.getLog().getEntries());
        assertEquals(1, heroAfterLoss.getHp());
        assertEquals(mpAfterLoss, heroAfterLoss.getMp());
        assertEquals(bagSizeAfterLoss, heroAfterLoss.getInventory().size());
        assertEquals(0, countConsumables(heroAfterLoss));
        assertEquals(xpBefore, heroAfterLoss.getXp());
        assertEquals(levelBefore, heroAfterLoss.getLevel());
        assertEquals(goldBefore, heroAfterLoss.getInventory().getGold());
        assertEquals(totalXpBefore, controller.getStats().getTotalXpEarned());
        assertEquals(0, controller.getStats().getBossesDefeated());

        GameState diskAfterFailedRetry = new FileDataRepository(saveDir).load(username);
        assertEquals(hpBefore, diskAfterFailedRetry.getUser().getCharacter().getHp());
        assertEquals(1, countConsumables(diskAfterFailedRetry.getUser().getCharacter()));
        assertThrows(IllegalStateException.class, () -> controller.startBossBattle(boss.getId()));
        assertThrows(IllegalStateException.class, () -> controller.claimBossReward(boss.getId()));

        controller.retrySaveBattleResult();
        assertFalse(controller.isBattleLossSavePending());
        assertEquals(3, repository.saveAttempts() - attemptsBefore);
        assertEquals(1, repository.successfulSaves() - successesBefore);
        assertEquals(BattleState.LOST, engine.getState());
        assertEquals(explicitSurrender, engine.getResult().isSurrendered());
        assertEquals(resultMessage, engine.getResult().getMessage());
        assertEquals(logAfterLoss, engine.getLog().getEntries());
        assertEquals(1, heroAfterLoss.getHp());
        assertEquals(mpAfterLoss, heroAfterLoss.getMp());
        assertEquals(bagSizeAfterLoss, heroAfterLoss.getInventory().size());
        assertEquals(0, countConsumables(heroAfterLoss));
        assertEquals(xpBefore, heroAfterLoss.getXp());
        assertEquals(levelBefore, heroAfterLoss.getLevel());
        assertEquals(goldBefore, heroAfterLoss.getInventory().getGold());
        assertEquals(totalXpBefore, controller.getStats().getTotalXpEarned());
        assertEquals(0, controller.getStats().getBossesDefeated());

        int attemptsAfterSuccess = repository.saveAttempts();
        int successesAfterSuccess = repository.successfulSaves();
        assertThrows(IllegalStateException.class, controller::retrySaveBattleResult);
        assertEquals(attemptsAfterSuccess, repository.saveAttempts());
        assertEquals(successesAfterSuccess, repository.successfulSaves());

        GameController reopened = new GameController(new FileDataRepository(saveDir));
        reopened.login(username, "secret123");
        Character reloadedHero = reopened.getState().getUser().getCharacter();
        assertEquals(1, reloadedHero.getHp());
        assertEquals(0, countConsumables(reloadedHero));
        assertEquals(xpBefore, reloadedHero.getXp());
        assertEquals(levelBefore, reloadedHero.getLevel());
        assertEquals(goldBefore, reloadedHero.getInventory().getGold());
        assertEquals(totalXpBefore, reopened.getStats().getTotalXpEarned());
        assertEquals(0, reopened.getStats().getBossesDefeated());

        BossQuest reloadedBoss = (BossQuest) reopened.getQuestById(boss.getId());
        assertEquals(QuestStatus.ACTIVE, reloadedBoss.getStatus());
        assertFalse(reloadedBoss.isBossDefeated());
        assertFalse(reloadedBoss.hasPendingBattleReward());
        assertFalse(reloadedBoss.isBattleRewardClaimed());
        assertThrows(IllegalStateException.class, () -> reopened.claimBossReward(boss.getId()));

        BattleEngine rematch = reopened.startBossBattle(boss.getId());
        assertNotNull(rematch);
        assertEquals(BattleState.PLAYER_TURN, rematch.getState());
    }

    private static int findPotionIndex(Character character) {
        List<Item> items = character.getInventory().getItems();
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i) instanceof Consumable) {
                return i;
            }
        }
        return -1;
    }

    private static long countConsumables(Character character) {
        return character.getInventory().getItems().stream().filter(Consumable.class::isInstance).count();
    }

    private static final class CountingRepository implements DataRepository {
        private final FileDataRepository delegate;
        private final AtomicInteger attempts = new AtomicInteger();
        private final AtomicInteger successes = new AtomicInteger();
        private boolean failNextSave;

        CountingRepository(Path dir) {
            this.delegate = new FileDataRepository(dir);
        }

        void failNextSave() {
            this.failNextSave = true;
        }

        int saveAttempts() {
            return attempts.get();
        }

        int successfulSaves() {
            return successes.get();
        }

        @Override
        public void save(GameState state) throws IOException {
            attempts.incrementAndGet();
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Injeksi kegagalan simpan disk.");
            }
            delegate.save(state);
            successes.incrementAndGet();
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
