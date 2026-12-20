package com.studyquest.battle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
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
        BossQuest alphaBoss = createBoss(controller, "Alpha Boss", MonsterType.SLIME);
        BattleEngine alphaBattle = controller.startBossBattle(alphaBoss.getId());
        fightToWin(controller, alphaBattle);
        controller.logout();

        controller.register("beta", "secret");
        controller.createCharacter("Warrior", "Beta");
        BossQuest betaBoss = createBoss(controller, "Beta Boss", MonsterType.SLIME);
        assertEquals(alphaBoss.getId(), betaBoss.getId());
        assertThrows(IllegalStateException.class, () -> controller.claimBossReward(betaBoss.getId()));

        BattleEngine betaBattle = controller.startBossBattle(betaBoss.getId());
        fightToWin(controller, betaBattle);
        Reward betaReward = controller.claimBossReward(betaBoss.getId());
        assertNotNull(betaReward);
    }

    @Test
    void loginClearsUnfinishedBattleAndClaimedIdsFromPreviousSession() {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("beta", "secret");
        controller.createCharacter("Warrior", "Beta");
        BossQuest betaBoss = createBoss(controller, "Beta Boss", MonsterType.SLIME);
        controller.logout();

        controller.register("alpha", "secret");
        controller.createCharacter("Warrior", "Alpha");
        BossQuest alphaFirst = createBoss(controller, "Alpha 1", MonsterType.SLIME);
        BossQuest alphaSecond = createBoss(controller, "Alpha 2", MonsterType.GOBLIN);
        BattleEngine alphaWin = controller.startBossBattle(alphaFirst.getId());
        fightToWin(controller, alphaWin);
        controller.claimBossReward(alphaFirst.getId());
        controller.startBossBattle(alphaSecond.getId());

        controller.login("beta", "secret");
        BattleEngine betaBattle = controller.startBossBattle(betaBoss.getId());
        fightToWin(controller, betaBattle);
        Reward betaReward = controller.claimBossReward(betaBoss.getId());
        assertNotNull(betaReward);
    }

    @Test
    void failedLoginPreservesCurrentSessionBattleState() {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("alpha", "secret");
        controller.createCharacter("Warrior", "Alpha");
        BossQuest alphaBoss = createBoss(controller, "Alpha Boss", MonsterType.SLIME);
        BattleEngine battle = controller.startBossBattle(alphaBoss.getId());
        fightToWin(controller, battle);

        assertThrows(IllegalArgumentException.class, () -> controller.login("alpha", "wrongpass"));

        Reward reward = controller.claimBossReward(alphaBoss.getId());
        assertEquals(BattleState.WON, battle.getState());
        assertNotNull(reward);
    }

    private static BossQuest createBoss(GameController controller, String title, MonsterType type) {
        return controller.createBossQuest(title, "Uji isolasi", LocalDate.now().plusDays(5),
                Difficulty.MEDIUM, type, List.of("Sub 1"));
    }

    private static void fightToWin(GameController controller, BattleEngine engine) {
        while (engine.getState() == BattleState.PLAYER_TURN) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }
    }
}
