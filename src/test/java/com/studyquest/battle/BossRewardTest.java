package com.studyquest.battle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.nio.file.Path;
import com.studyquest.character.Character;
import com.studyquest.item.Consumable;
import com.studyquest.item.EffectType;
import com.studyquest.item.Inventory;
import com.studyquest.item.InventoryFullException;
import com.studyquest.item.Item;
import com.studyquest.quest.Reward;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BossRewardTest {
    @TempDir Path folder;

    @Test
    void battleAndRewardDoNotRequireAcademicCompletion() {
        GameController controller = newController();
        Character hero = controller.getState().getUser().getCharacter();
        int xpBefore = hero.getXp();
        int goldBefore = hero.getInventory().getGold();

        BattleEngine engine = controller.startBossBattle(0);
        fightToWin(controller, engine);
        assertEquals(BattleState.WON, engine.getState());

        Reward reward = controller.claimBossReward(0);
        assertEquals(xpBefore + reward.getXp(), hero.getXp());
        assertEquals(goldBefore + reward.getGold(), hero.getInventory().getGold());
        assertTrue(hero.getInventory().contains(reward.getBonusItem()));
    }

    @Test
    void secondClaimIsRejected() {
        GameController controller = newController();
        BattleEngine engine = controller.startBossBattle(0);
        fightToWin(controller, engine);
        controller.claimBossReward(0);

        assertThrows(IllegalStateException.class, () -> controller.claimBossReward(0));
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
        assertEquals(xpBefore, hero.getXp());
        assertEquals(goldBefore, inventory.getGold());
        assertTrue(inventory.isFull());

        Item removed = inventory.getItems().getFirst();
        inventory.removeItem(removed);
        Reward reward = controller.claimBossReward(0);
        assertEquals(xpBefore + reward.getXp(), hero.getXp());
        assertEquals(goldBefore + reward.getGold(), inventory.getGold());
        assertTrue(inventory.contains(reward.getBonusItem()));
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
