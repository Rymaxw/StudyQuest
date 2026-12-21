package com.studyquest.system;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.MonsterType;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.DailyQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.QuestStatus;
import com.studyquest.quest.WeeklyQuest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LoginRolloverTest {
    private static final ZoneId ZONE = ZoneId.of("Asia/Jakarta");

    @TempDir Path folder;

    @Test
    void failedRolloverSaveOnFreshControllerKeepsSessionNullAndCloseDoesNotWrite() throws Exception {
        LocalDate day1 = LocalDate.of(2026, 12, 10);
        MutableClock clock = new MutableClock(day1.atTime(10, 0));
        ControlledRepository repo = new ControlledRepository(folder);

        GameController setup = new GameController(repo, clock);
        setup.register("acctb", "secret123");
        setup.createCharacter("Warrior", "HeroB");
        DailyQuest daily = (DailyQuest) setup.createQuest("Daily", "Daily B", "", null, Difficulty.EASY, null);
        WeeklyQuest weekly = (WeeklyQuest) setup.createQuest("Weekly", "Weekly B", "",
                day1, Difficulty.EASY, List.of("Sub 1"));
        setup.completeQuest(daily.getId());
        setup.logout();

        clock.set(day1.plusDays(4).atTime(9, 0));
        GameController fresh = new GameController(repo, clock);
        repo.failNextSaveFor("acctb");
        int writesBeforeFail = repo.successfulSaves;

        UncheckedIOException error = assertThrows(UncheckedIOException.class,
                () -> fresh.login("acctb", "secret123"));
        assertFalse(error.getMessage().toLowerCase().contains("password"));
        assertNull(fresh.getState());
        assertNull(fresh.getActiveBattle());
        assertEquals(-1, fresh.getActiveQuestId());
        assertFalse(fresh.isBattleVictorySavePending());
        assertEquals(writesBeforeFail, repo.successfulSaves);

        int attemptsBeforeClose = repo.saveAttempts;
        fresh.surrenderBattleIfActive();
        fresh.saveNow();
        assertEquals(attemptsBeforeClose, repo.saveAttempts);

        fresh.login("acctb", "secret123");
        assertNotNull(fresh.getState());
        assertEquals("acctb", fresh.getState().getUser().getUsername());
        assertEquals(writesBeforeFail + 1, repo.successfulSaves);
        assertEquals(QuestStatus.ACTIVE, fresh.getQuestById(daily.getId()).getStatus());
        assertEquals(QuestStatus.FAILED, fresh.getQuestById(weekly.getId()).getStatus());
        assertEquals(0, fresh.getStats().getCurrentStreak());
        assertEquals(10, fresh.getState().getUser().getCharacter().getXp());

        int writesAfterRetry = repo.successfulSaves;
        fresh.logout();
        int writesAfterLogout = repo.successfulSaves;
        GameController reopened = new GameController(repo, clock);
        reopened.login("acctb", "secret123");
        assertEquals(writesAfterLogout, repo.successfulSaves);
        assertEquals(10, reopened.getState().getUser().getCharacter().getXp());
        assertEquals(QuestStatus.FAILED, reopened.getQuestById(weekly.getId()).getStatus());
        assertTrue(writesAfterRetry < writesAfterLogout);
    }

    @Test
    void failedRolloverSavePreservesActiveAccountAAndItsActiveBattle() {
        LocalDate day1 = LocalDate.of(2026, 12, 10);
        MutableClock clock = new MutableClock(day1.atTime(10, 0));
        ControlledRepository repo = new ControlledRepository(folder);

        GameController controller = new GameController(repo, clock);
        controller.register("acctb", "secret123");
        controller.createCharacter("Warrior", "HeroB");
        DailyQuest bDaily = (DailyQuest) controller.createQuest("Daily", "Daily B", "", null, Difficulty.EASY, null);
        controller.completeQuest(bDaily.getId());
        controller.logout();

        controller.register("accta", "secret123");
        controller.createCharacter("Warrior", "HeroA");
        BossQuest aBoss = controller.createBossQuest("Boss A", "", day1.plusDays(5),
                Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));
        BattleEngine aBattle = controller.startBossBattle(aBoss.getId());
        GameState aState = controller.getState();

        clock.set(day1.plusDays(1).atTime(9, 0));
        repo.failNextSaveFor("acctb");

        assertThrows(UncheckedIOException.class, () -> controller.login("acctb", "secret123"));

        assertSame(aState, controller.getState());
        assertEquals("accta", controller.getState().getUser().getUsername());
        assertNotNull(controller.getQuestById(aBoss.getId()));
        assertSame(aBattle, controller.getActiveBattle());
        assertEquals(aBoss.getId(), controller.getActiveQuestId());
        assertFalse(controller.isBattleVictorySavePending());

        int savesBeforeRetry = repo.successfulSaves;
        controller.login("acctb", "secret123");
        assertEquals("acctb", controller.getState().getUser().getUsername());
        assertEquals("acctb", repo.lastSavedUsername);
        assertEquals(savesBeforeRetry + 1, repo.successfulSaves);
        assertNull(controller.getActiveBattle());
        assertEquals(-1, controller.getActiveQuestId());
        assertFalse(controller.isBattleVictorySavePending());
        assertEquals(QuestStatus.ACTIVE, controller.getQuestById(bDaily.getId()).getStatus());
    }

    @Test
    void failedRolloverSavePreservesActiveAccountAAndPendingBattleVictoryFlag() {
        LocalDate day1 = LocalDate.of(2026, 12, 10);
        MutableClock clock = new MutableClock(day1.atTime(10, 0));
        ControlledRepository repo = new ControlledRepository(folder);

        GameController controller = new GameController(repo, clock);
        controller.register("acctb", "secret123");
        controller.createCharacter("Warrior", "HeroB");
        DailyQuest bDaily = (DailyQuest) controller.createQuest("Daily", "Daily B", "", null, Difficulty.EASY, null);
        controller.completeQuest(bDaily.getId());
        controller.logout();

        controller.register("accta", "secret123");
        controller.createCharacter("Warrior", "HeroA");
        BossQuest aBoss = controller.createBossQuest("Boss A", "", day1.plusDays(5),
                Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));
        BattleEngine aBattle = controller.startBossBattle(aBoss.getId());
        while (aBattle.getState() == BattleState.PLAYER_TURN && aBattle.getMonster().getHp() > 20) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }
        repo.failNextSaveFor("accta");
        assertThrows(UncheckedIOException.class, () -> {
            while (aBattle.getState() == BattleState.PLAYER_TURN) {
                controller.battleAction(BattleAction.ATTACK, 0);
            }
        });
        assertTrue(controller.isBattleVictorySavePending());
        GameState aState = controller.getState();

        clock.set(day1.plusDays(1).atTime(9, 0));
        repo.failNextSaveFor("acctb");

        assertThrows(UncheckedIOException.class, () -> controller.login("acctb", "secret123"));

        assertSame(aState, controller.getState());
        assertSame(aBattle, controller.getActiveBattle());
        assertEquals(aBoss.getId(), controller.getActiveQuestId());
        assertTrue(controller.isBattleVictorySavePending());

        controller.login("acctb", "secret123");
        assertEquals("acctb", controller.getState().getUser().getUsername());
        assertNull(controller.getActiveBattle());
        assertEquals(-1, controller.getActiveQuestId());
        assertFalse(controller.isBattleVictorySavePending());
    }

    @Test
    void backupRecoveryWrongPasswordNoCharacterAndDailyOnlyRolloverBehaveCleanly() throws Exception {
        LocalDate day1 = LocalDate.of(2026, 12, 10);
        MutableClock clock = new MutableClock(day1.atTime(10, 0));
        ControlledRepository repo = new ControlledRepository(folder);

        GameController setup = new GameController(repo, clock);
        setup.register("nochar", "secret123");
        setup.logout();
        int writesBeforeNoChar = repo.successfulSaves;
        setup.login("nochar", "secret123");
        assertNull(setup.getState().getUser().getCharacter());
        assertEquals(writesBeforeNoChar, repo.successfulSaves);
        setup.logout();

        setup.register("dailybak", "secret123");
        setup.createCharacter("Warrior", "DailyHero");
        DailyQuest daily = (DailyQuest) setup.createQuest("Daily", "Harian", "", null, Difficulty.EASY, null);
        setup.completeQuest(daily.getId());
        setup.saveNow();
        setup.logout();

        Files.writeString(folder.resolve("dailybak.dat"), "corrupted");
        clock.set(day1.plusDays(1).atTime(8, 0));

        GameController reopened = new GameController(repo, clock);
        IllegalArgumentException badCreds = assertThrows(IllegalArgumentException.class,
                () -> reopened.login("dailybak", "wrongpass"));
        assertTrue(badCreds.getMessage().toLowerCase().contains("salah"));
        assertNull(reopened.getState());

        int writesBeforeBak = repo.successfulSaves;
        reopened.login("dailybak", "secret123");
        assertTrue(reopened.getState().isRecoveredFromBackup());
        assertEquals(writesBeforeBak + 1, repo.successfulSaves);
        assertEquals(QuestStatus.ACTIVE, reopened.getQuestById(daily.getId()).getStatus());
        assertEquals(day1.plusDays(1), reopened.getQuestById(daily.getId()).getDeadline());
    }

    private static final class ControlledRepository implements DataRepository {
        private final FileDataRepository delegate;
        int saveAttempts;
        int successfulSaves;
        String failNextUsername;
        String lastSavedUsername;

        ControlledRepository(Path folder) {
            this.delegate = new FileDataRepository(folder);
        }

        void failNextSaveFor(String username) {
            this.failNextUsername = username.toLowerCase();
        }

        @Override
        public void save(GameState state) throws IOException {
            saveAttempts++;
            String username = state.getUser().getUsername();
            if (username.equals(failNextUsername)) {
                failNextUsername = null;
                throw new IOException("Simulasi gagal tulis akun " + username);
            }
            delegate.save(state);
            successfulSaves++;
            lastSavedUsername = username;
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

    private static final class MutableClock extends Clock {
        private Instant instant;

        MutableClock(LocalDateTime initial) {
            this.instant = initial.atZone(ZONE).toInstant();
        }

        void set(LocalDateTime dateTime) {
            this.instant = dateTime.atZone(ZONE).toInstant();
        }

        @Override
        public ZoneId getZone() {
            return ZONE;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
