package com.studyquest.battle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import com.studyquest.character.Character;
import com.studyquest.item.Consumable;
import com.studyquest.item.EffectType;
import com.studyquest.item.Inventory;
import com.studyquest.item.InventoryFullException;
import com.studyquest.item.Item;
import com.studyquest.quest.Reward;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.StudyStats;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BossRewardTest {
    @TempDir Path folder;

    @Test
    void battleAndRewardDoNotRequireAcademicCompletion() throws Exception {
        GameController controller = newController();
        Character hero = controller.getState().getUser().getCharacter();
        int xpBefore = hero.getXp();
        int goldBefore = hero.getInventory().getGold();

        BattleEngine engine = controller.startBossBattle(0);
        fightToWin(controller, engine);
        assertEquals(BattleState.WON, engine.getState());
        assertStudyProgress(controller.getStats(), 0);

        Reward reward = controller.claimBossReward(0);
        assertEquals(engine.getResult().getReward().getXp(), reward.getXp());
        assertStudyProgress(controller.getStats(), reward.getXp());
        var reloaded = new GameController(new FileDataRepository(folder));
        reloaded.login("Deo", "secret");
        assertStudyProgress(reloaded.getStats(), reward.getXp());
        assertThrows(IllegalStateException.class, () -> reloaded.claimBossReward(0));
        assertStudyProgress(reloaded.getStats(), reward.getXp());
        assertEquals(xpBefore + reward.getXp(), hero.getXp());
        assertEquals(goldBefore + reward.getGold(), hero.getInventory().getGold());
        assertTrue(hero.getInventory().contains(reward.getBonusItem()));
    }

    @Test
    void secondClaimIsRejected() {
        GameController controller = newController();
        BattleEngine engine = controller.startBossBattle(0);
        fightToWin(controller, engine);
        Reward reward = controller.claimBossReward(0);

        assertThrows(IllegalStateException.class, () -> controller.claimBossReward(0));
        assertStudyProgress(controller.getStats(), reward.getXp());
    }

    @Test
    void fullInventoryRejectsClaimWithoutPartialReward() throws Exception {
        GameController controller = newController();
        Character hero = controller.getState().getUser().getCharacter();
        Inventory inventory = hero.getInventory();
        for (int index = 0; index < Inventory.INITIAL_CAPACITY; index++) {
            inventory.addItem(new Consumable("filler_" + index, "Filler " + index, 1,
                    EffectType.HEAL_HP, 5));
        }
        int xpBefore = hero.getXp();
        int goldBefore = inventory.getGold();

        BattleEngine engine = controller.startBossBattle(0);
        fightToWin(controller, engine);
        assertTrue(inventory.isFull());

        assertThrows(InventoryFullException.class, () -> controller.claimBossReward(0));
        assertStudyProgress(controller.getStats(), 0);
        assertEquals(xpBefore, hero.getXp());
        assertEquals(goldBefore, inventory.getGold());
        assertTrue(inventory.isFull());

        Item removed = inventory.getItems().getFirst();
        inventory.removeItem(removed);
        Reward reward = controller.claimBossReward(0);
        assertStudyProgress(controller.getStats(), reward.getXp());
        assertEquals(xpBefore + reward.getXp(), hero.getXp());
        assertEquals(goldBefore + reward.getGold(), inventory.getGold());
        assertTrue(inventory.contains(reward.getBonusItem()));
    }

    @Test
    void failedSaveRollsBackPayoutAndLeavesRewardAvailable() throws Exception {
        GameController controller = newController();
        Character hero = controller.getState().getUser().getCharacter();
        hero.gainXP(90);
        BattleEngine engine = controller.startBossBattle(0);
        fightToWin(controller, engine);
        assertEquals(BattleState.WON, engine.getState());
        int hpBefore = hero.getHp();
        int attackBefore = hero.getAttack();
        int maxHpBefore = hero.getMaxHp();
        var stats = controller.getStats();

        Path blockedTemporary = Files.createDirectory(folder.resolve("deo.dat.tmp"));
        Path blocker = Files.createFile(blockedTemporary.resolve("blocker"));
        assertThrows(UncheckedIOException.class, () -> controller.claimBossReward(0));
        assertStudyProgress(stats, 0);
        assertStudyProgress(new FileDataRepository(folder).load("deo").getStats(), 0);
        assertEquals(1, hero.getLevel());
        assertEquals(90, hero.getXp());
        assertEquals(hpBefore, hero.getHp());
        assertEquals(attackBefore, hero.getAttack());
        assertEquals(maxHpBefore, hero.getMaxHp());
        assertEquals(0, hero.getInventory().getGold());
        assertEquals(0, hero.getInventory().size());

        Files.delete(blocker);
        Files.delete(blockedTemporary);
        Reward reward = controller.claimBossReward(0);
        assertEquals(2, hero.getLevel());
        assertEquals(90 + reward.getXp() - Character.BASE_XP, hero.getXp());
        assertStudyProgress(stats, reward.getXp());
        assertStudyProgress(new FileDataRepository(folder).load("deo").getStats(), reward.getXp());
    }

    private static void assertStudyProgress(StudyStats stats, int expectedXp) {
        assertEquals(expectedXp, stats.getTotalXpEarned());
        assertEquals(expectedXp, stats.getWeeklySummary().get(LocalDate.now()));
        assertEquals(0, stats.getTotalCompleted());
        assertEquals(0, stats.getTotalFailed());
        assertEquals(0, stats.getCurrentStreak());
        assertEquals(0, stats.getLongestStreak());
    }

    private GameController newController() {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("Deo", "secret");
        controller.createCharacter("Warrior", "Deo");
        return controller;
    }

    private static void fightToWin(GameController controller, BattleEngine engine) {
        while (engine.getState() == BattleState.PLAYER_TURN) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }
    }
}
