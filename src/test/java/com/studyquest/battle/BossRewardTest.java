package com.studyquest.battle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import com.studyquest.character.Character;
import com.studyquest.item.Consumable;
import com.studyquest.item.EffectType;
import com.studyquest.item.Inventory;
import com.studyquest.item.InventoryFullException;
import com.studyquest.item.Item;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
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

        BossQuest boss = createSlimeBoss(controller);
        BattleEngine engine = controller.startBossBattle(boss.getId());
        fightToWin(controller, engine);
        assertEquals(BattleState.WON, engine.getState());
        assertStudyProgress(controller.getStats(), 0);

        Reward reward = controller.claimBossReward(boss.getId());
        Character heroAfter = controller.getState().getUser().getCharacter();
        assertEquals(engine.getResult().getReward().getXp(), reward.getXp());
        assertStudyProgress(controller.getStats(), reward.getXp());
        var reloaded = new GameController(new FileDataRepository(folder));
        reloaded.login("Deo", "secret");
        assertStudyProgress(reloaded.getStats(), reward.getXp());
        assertThrows(IllegalStateException.class, () -> reloaded.claimBossReward(boss.getId()));
        assertStudyProgress(reloaded.getStats(), reward.getXp());
        assertEquals(xpBefore + reward.getXp(), heroAfter.getXp());
        assertEquals(goldBefore + reward.getGold(), heroAfter.getInventory().getGold());
        assertTrue(heroAfter.getInventory().contains(reward.getBonusItem()));
    }

    @Test
    void secondClaimIsRejected() {
        GameController controller = newController();
        BossQuest boss = createSlimeBoss(controller);
        BattleEngine engine = controller.startBossBattle(boss.getId());
        fightToWin(controller, engine);
        Reward reward = controller.claimBossReward(boss.getId());

        assertThrows(IllegalStateException.class, () -> controller.claimBossReward(boss.getId()));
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

        BossQuest boss = createSlimeBoss(controller);
        BattleEngine engine = controller.startBossBattle(boss.getId());
        fightToWin(controller, engine);
        Character heroAfterWin = controller.getState().getUser().getCharacter();
        Inventory inventoryAfterWin = heroAfterWin.getInventory();
        assertTrue(inventoryAfterWin.isFull());

        assertThrows(InventoryFullException.class, () -> controller.claimBossReward(boss.getId()));
        assertStudyProgress(controller.getStats(), 0);
        assertEquals(xpBefore, heroAfterWin.getXp());
        assertEquals(goldBefore, inventoryAfterWin.getGold());
        assertTrue(inventoryAfterWin.isFull());

        Item removed = inventoryAfterWin.getItems().getFirst();
        inventoryAfterWin.removeItem(removed);
        Reward reward = controller.claimBossReward(boss.getId());
        assertStudyProgress(controller.getStats(), reward.getXp());
        assertEquals(xpBefore + reward.getXp(), heroAfterWin.getXp());
        assertEquals(goldBefore + reward.getGold(), inventoryAfterWin.getGold());
        assertTrue(inventoryAfterWin.contains(reward.getBonusItem()));
    }

    @Test
    void failedSaveRollsBackPayoutAndLeavesRewardAvailable() throws Exception {
        GameController controller = newController();
        Character hero = controller.getState().getUser().getCharacter();
        hero.gainXP(90);
        BossQuest boss = createSlimeBoss(controller);
        BattleEngine engine = controller.startBossBattle(boss.getId());
        fightToWin(controller, engine);
        assertEquals(BattleState.WON, engine.getState());
        Character heroAfterWin = controller.getState().getUser().getCharacter();
        int hpBefore = heroAfterWin.getHp();
        int attackBefore = heroAfterWin.getAttack();
        int maxHpBefore = heroAfterWin.getMaxHp();
        var stats = controller.getStats();

        Path blockedTemporary = Files.createDirectory(folder.resolve("deo.dat.tmp"));
        Path blocker = Files.createFile(blockedTemporary.resolve("blocker"));
        assertThrows(UncheckedIOException.class, () -> controller.claimBossReward(boss.getId()));
        assertStudyProgress(stats, 0);
        assertStudyProgress(new FileDataRepository(folder).load("deo").getStats(), 0);
        assertEquals(1, heroAfterWin.getLevel());
        assertEquals(90, heroAfterWin.getXp());
        assertEquals(hpBefore, heroAfterWin.getHp());
        assertEquals(attackBefore, heroAfterWin.getAttack());
        assertEquals(maxHpBefore, heroAfterWin.getMaxHp());
        assertEquals(0, heroAfterWin.getInventory().getGold());
        assertEquals(0, heroAfterWin.getInventory().size());

        Files.delete(blocker);
        Files.delete(blockedTemporary);
        Reward reward = controller.claimBossReward(boss.getId());
        assertEquals(2, heroAfterWin.getLevel());
        assertEquals(90 + reward.getXp() - Character.BASE_XP, heroAfterWin.getXp());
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

    private static BossQuest createSlimeBoss(GameController controller) {
        return controller.createBossQuest("Boss Uji", "Slime uji", LocalDate.now().plusDays(5),
                Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));
    }

    private static void fightToWin(GameController controller, BattleEngine engine) {
        while (engine.getState() == BattleState.PLAYER_TURN) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }
    }
}
