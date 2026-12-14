package com.studyquest.battle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.nio.file.Path;
import com.studyquest.character.Character;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** G7: menutup aplikasi di tengah battle sama dengan menyerah. */
class SurrenderOnCloseTest {
    @TempDir Path folder;

    @Test
    void closingDuringBattleSurrendersAndLeavesHpOne() {
        GameController controller = newController();
        Character hero = controller.getState().getUser().getCharacter();
        BattleEngine engine = controller.startBossBattle(0);
        controller.battleAction(BattleAction.ATTACK, 0);
        assertTrue(engine.getState() == BattleState.PLAYER_TURN
                || engine.getState() == BattleState.MONSTER_TURN);

        controller.surrenderBattleIfActive();

        assertEquals(BattleState.LOST, engine.getState());
        assertTrue(engine.getResult().isSurrendered());
        assertEquals(1, hero.getHp());
    }

    @Test
    void closingOutsideBattleChangesNothing() {
        GameController controller = newController();
        Character hero = controller.getState().getUser().getCharacter();
        int hpBefore = hero.getHp();

        controller.surrenderBattleIfActive();

        assertEquals(hpBefore, hero.getHp());
    }

    @Test
    void closingAfterWonBattleKeepsRewardPending() {
        GameController controller = newController();
        BattleEngine engine = controller.startBossBattle(0);
        while (engine.getState() == BattleState.PLAYER_TURN) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }
        assertEquals(BattleState.WON, engine.getState());
        int hpAfterWin = controller.getState().getUser().getCharacter().getHp();

        controller.surrenderBattleIfActive();

        assertEquals(BattleState.WON, engine.getState());
        assertEquals(hpAfterWin, controller.getState().getUser().getCharacter().getHp());
    }

    private GameController newController() {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("Deo", "secret");
        controller.createCharacter("Warrior", "Deo");
        return controller;
    }
}
