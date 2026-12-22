package com.studyquest.battle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Reward;
import com.studyquest.system.DataRepository;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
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

    @Test
    void createQuestApisAreBlockedDuringActiveBattleAndPendingSaves() {
        FaultyRepository repo = new FaultyRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("guardcreate", "secret");
        controller.createCharacter("Warrior", "Guard");
        BossQuest boss1 = createBoss(controller, "Boss Guard 1", MonsterType.SLIME);
        BossQuest boss2 = createBoss(controller, "Boss Guard 2", MonsterType.SLIME);

        // 1. Active unfinished battle blocks both createQuest and createBossQuest
        BattleEngine active = controller.startBossBattle(boss1.getId());
        int countBefore = controller.getQuests().size();
        int savesBefore = repo.saveAttempts;
        assertThrows(IllegalStateException.class, () -> controller.createQuest(
                "Daily", "Blocked Daily", "", null, Difficulty.EASY, null));
        assertThrows(IllegalStateException.class, () -> controller.createBossQuest(
                "Blocked Boss", "", LocalDate.now().plusDays(5), Difficulty.MEDIUM, MonsterType.GOBLIN, List.of("S1")));
        assertEquals(countBefore, controller.getQuests().size());
        assertEquals(savesBefore, repo.saveAttempts);

        // 2. battleVictorySavePending blocks both createQuest and createBossQuest
        while (active.getState() == BattleState.PLAYER_TURN && active.getMonster().getHp() > 20) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> {
            while (active.getState() == BattleState.PLAYER_TURN) {
                controller.battleAction(BattleAction.ATTACK, 0);
            }
        });
        assertTrue(controller.isBattleVictorySavePending());
        int savesDuringVictoryPending = repo.saveAttempts;
        assertThrows(IllegalStateException.class, () -> controller.createQuest(
                "Daily", "Blocked Victory Daily", "", null, Difficulty.EASY, null));
        assertThrows(IllegalStateException.class, () -> controller.createBossQuest(
                "Blocked Victory Boss", "", LocalDate.now().plusDays(5), Difficulty.MEDIUM, MonsterType.SLIME, List.of("S1")));
        assertEquals(countBefore, controller.getQuests().size());
        assertEquals(savesDuringVictoryPending, repo.saveAttempts);
        controller.retrySaveBattleResult();

        // 3. battleLossSavePending (via surrenderBattleIfActive + failed saveNow) blocks both APIs
        controller.startBossBattle(boss2.getId());
        controller.surrenderBattleIfActive();
        repo.failNextSave = true;
        assertThrows(IOException.class, controller::saveNow);
        assertTrue(controller.isBattleLossSavePending());
        int savesDuringLossPending = repo.saveAttempts;
        assertThrows(IllegalStateException.class, () -> controller.createQuest(
                "Daily", "Blocked Loss Daily", "", null, Difficulty.EASY, null));
        assertThrows(IllegalStateException.class, () -> controller.createBossQuest(
                "Blocked Loss Boss", "", LocalDate.now().plusDays(5), Difficulty.MEDIUM, MonsterType.SLIME, List.of("S1")));
        assertEquals(countBefore, controller.getQuests().size());
        assertEquals(savesDuringLossPending, repo.saveAttempts);

        // After retry succeeds, creation works again
        controller.retrySaveBattleResult();
        assertNotNull(controller.createQuest("Daily", "Allowed Daily", "", null, Difficulty.EASY, null));
        assertNotNull(createBoss(controller, "Allowed Boss", MonsterType.SLIME));
        assertEquals(countBefore + 2, controller.getQuests().size());
    }

    @Test
    void logoutIsBlockedDuringActiveBattleAndPendingSavesWithoutMutationAndSucceedsAfterResolution()
            throws Exception {
        FaultyRepository repo = new FaultyRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("guardlogout", "secret");
        controller.createCharacter("Warrior", "LogoutGuard");
        controller.getState().getUser().getCharacter().getInventory().addGold(100);
        controller.saveNow();
        controller.buyItem("POT_HP");
        BossQuest boss1 = createBoss(controller, "Boss Logout 1", MonsterType.SLIME);
        BossQuest boss2 = createBoss(controller, "Boss Logout 2", MonsterType.SLIME);

        // 1. Active unfinished battle blocks logout before saving or changing session
        BattleEngine active = controller.startBossBattle(boss1.getId());
        controller.battleAction(BattleAction.ATTACK, 0);
        controller.battleAction(BattleAction.USE_ITEM, 0);
        assertEquals(BattleState.PLAYER_TURN, active.getState());
        GameState stateBeforeActiveLogout = controller.getState();
        int savesBeforeActiveLogout = repo.saveAttempts;

        assertThrows(IllegalStateException.class, controller::logout);
        assertEquals(savesBeforeActiveLogout, repo.saveAttempts,
                "logout() saat battle aktif tidak boleh memanggil save()");
        assertSame(stateBeforeActiveLogout, controller.getState());
        assertSame(active, controller.getActiveBattle());
        assertEquals(boss1.getId(), controller.getActiveQuestId());
        assertEquals(BattleState.PLAYER_TURN, active.getState());
        GameState diskDuringActive = repo.load("guardlogout");
        assertEquals(120, diskDuringActive.getUser().getCharacter().getHp());
        assertEquals(1, diskDuringActive.getUser().getCharacter().getInventory().getItems().size());

        // 2. battleVictorySavePending blocks logout without saving or clearing session
        while (active.getState() == BattleState.PLAYER_TURN && active.getMonster().getHp() > 20) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> {
            while (active.getState() == BattleState.PLAYER_TURN) {
                controller.battleAction(BattleAction.ATTACK, 0);
            }
        });
        assertTrue(controller.isBattleVictorySavePending());
        GameState stateDuringVictoryPending = controller.getState();
        int savesBeforeVictoryLogout = repo.saveAttempts;

        assertThrows(IllegalStateException.class, controller::logout);
        assertEquals(savesBeforeVictoryLogout, repo.saveAttempts);
        assertSame(stateDuringVictoryPending, controller.getState());
        assertTrue(controller.isBattleVictorySavePending());
        assertFalse(((BossQuest) repo.load("guardlogout").getQuestManager().findById(boss1.getId())).isBossDefeated());

        // Resolve victory pending save -> normal logout succeeds
        controller.retrySaveBattleResult();
        assertFalse(controller.isBattleVictorySavePending());
        controller.logout();
        assertNull(controller.getState());
        assertNull(controller.getActiveBattle());

        // 3. battleLossSavePending via window-close surrenderBattleIfActive + failed saveNow blocks logout
        controller.login("guardlogout", "secret");
        BattleEngine second = controller.startBossBattle(boss2.getId());
        controller.surrenderBattleIfActive();
        repo.failNextSave = true;
        assertThrows(IOException.class, controller::saveNow);
        assertTrue(controller.isBattleLossSavePending());
        GameState stateDuringCloseLossPending = controller.getState();
        int savesBeforeCloseLossLogout = repo.saveAttempts;

        assertThrows(IllegalStateException.class, controller::logout);
        assertEquals(savesBeforeCloseLossLogout, repo.saveAttempts);
        assertSame(stateDuringCloseLossPending, controller.getState());
        assertSame(second, controller.getActiveBattle());
        assertTrue(controller.isBattleLossSavePending());

        // Resolve loss pending save -> normal logout succeeds and disk has HP=1
        controller.retrySaveBattleResult();
        assertFalse(controller.isBattleLossSavePending());
        controller.logout();
        assertNull(controller.getState());
        assertNull(controller.getActiveBattle());
        assertEquals(1, repo.load("guardlogout").getUser().getCharacter().getHp());

        // 4. battleLossSavePending via explicit surrenderBattle failure blocks logout, then resolves
        controller.login("guardlogout", "secret");
        controller.startBossBattle(boss2.getId());
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, controller::surrenderBattle);
        assertTrue(controller.isBattleLossSavePending());
        int savesBeforeExplicitLossLogout = repo.saveAttempts;

        assertThrows(IllegalStateException.class, controller::logout);
        assertEquals(savesBeforeExplicitLossLogout, repo.saveAttempts);
        assertNotNull(controller.getState());
        assertTrue(controller.isBattleLossSavePending());

        controller.retrySaveBattleResult();
        controller.logout();
        assertNull(controller.getState());
        assertNull(controller.getActiveBattle());
    }

    private static final class FaultyRepository implements DataRepository {
        private final FileDataRepository delegate;
        boolean failNextSave;
        int saveAttempts;

        FaultyRepository(Path folder) {
            this.delegate = new FileDataRepository(folder);
        }

        @Override
        public void save(GameState state) throws IOException {
            saveAttempts++;
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Simulasi gagal simpan.");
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
