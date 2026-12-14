package com.studyquest.battle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.nio.file.Path;
import com.studyquest.quest.Reward;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Isolasi battle dan reward antar akun pada satu instance GameController. */
class BattleSessionIsolationTest {
    @TempDir Path folder;

    @Test
    void logoutClearsPendingClaimedAndActiveBattleForNextAccount() {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("alpha", "secret");
        controller.createCharacter("Warrior", "Alpha");
        BattleEngine alphaBattle = controller.startBossBattle(0);
        fightToWin(controller, alphaBattle);
        controller.logout();

        controller.register("beta", "secret");
        controller.createCharacter("Warrior", "Beta");
        assertThrows(IllegalStateException.class, () -> controller.claimBossReward(0));

        BattleEngine betaBattle = controller.startBossBattle(0);
        fightToWin(controller, betaBattle);
        Reward betaReward = controller.claimBossReward(0);
        assertNotNull(betaReward);
    }

    @Test
    void loginClearsUnfinishedBattleAndClaimedIdsFromPreviousSession() {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("beta", "secret");
        controller.createCharacter("Warrior", "Beta");
        controller.logout();

        controller.register("alpha", "secret");
        controller.createCharacter("Warrior", "Alpha");
        BattleEngine alphaWin = controller.startBossBattle(0);
        fightToWin(controller, alphaWin);
        controller.claimBossReward(0);
        controller.startBossBattle(1);

        controller.login("beta", "secret");
        BattleEngine betaBattle = controller.startBossBattle(0);
        fightToWin(controller, betaBattle);
        Reward betaReward = controller.claimBossReward(0);
        assertNotNull(betaReward);
    }

    @Test
    void failedLoginPreservesCurrentSessionBattleState() {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("alpha", "secret");
        controller.createCharacter("Warrior", "Alpha");
        BattleEngine battle = controller.startBossBattle(0);
        fightToWin(controller, battle);

        assertThrows(IllegalArgumentException.class, () -> controller.login("alpha", "wrongpass"));

        Reward reward = controller.claimBossReward(0);
        assertEquals(BattleState.WON, battle.getState());
        assertNotNull(reward);
    }

    private static void fightToWin(GameController controller, BattleEngine engine) {
        while (engine.getState() == BattleState.PLAYER_TURN) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }
    }
}
