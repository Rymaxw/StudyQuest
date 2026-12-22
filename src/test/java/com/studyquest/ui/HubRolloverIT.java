package com.studyquest.ui;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import com.studyquest.MainApp;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.MonsterType;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.DailyQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.QuestStatus;
import com.studyquest.quest.WeeklyQuest;
import com.studyquest.system.DataRepository;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HubRolloverIT {
    private static final ZoneId ZONE = ZoneId.of("Asia/Jakarta");

    @TempDir Path folder;

    @BeforeAll
    static void startFx() {
        Platform.startup(() -> Platform.setImplicitExit(false));
    }

    @AfterAll
    static void stopFx() throws Exception {
        fx(() -> {
            new ArrayList<>(Window.getWindows()).forEach(Window::hide);
            return null;
        });
        Platform.exit();
    }

    @Test
    void profileToHubToStatsWithoutQuestBoardUpdatesStreakDailyAndHudIdempotently() throws Exception {
        LocalDate day0 = LocalDate.of(2026, 12, 10);
        MutableClock clock = new MutableClock(day0.atTime(23, 55));
        CountingRepository repo = new CountingRepository(folder);
        GameController controller = new GameController(repo, clock);
        controller.register("hubroll", "secret123");
        controller.createCharacter("Warrior", "HubHero");

        DailyQuest daily = (DailyQuest) controller.createQuest("Daily", "Daily Harian", "",
                null, Difficulty.EASY, null);
        WeeklyQuest weekly = (WeeklyQuest) controller.createQuest("Weekly", "Weekly Deadline Hari Ini", "",
                day0, Difficulty.EASY, List.of("Sub 1"));
        BossQuest boss = controller.createBossQuest("Boss Deadline Hari Ini", "",
                day0, Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));
        controller.getState().getUser().getCharacter().gainXP(15);
        controller.saveNow();
        controller.completeQuest(daily.getId());
        assertEquals(35, controller.getState().getUser().getCharacter().getXp());
        assertEquals(1, controller.getStats().getCurrentStreak());
        assertEquals(1, controller.getStats().getLongestStreak());

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.show("PROFILE");
                return r;
            });

            clock.set(day0.plusDays(1).atTime(0, 5));
            int writesBeforeD1 = repo.successfulSaves;
            fx(() -> {
                router.backToHub();
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals("S04", fx(router::getCurrentScreen));
            assertEquals(writesBeforeD1 + 1, repo.successfulSaves);
            assertEquals(QuestStatus.ACTIVE, controller.getQuestById(daily.getId()).getStatus());
            assertEquals(0, controller.getStats().getCurrentStreak());
            assertEquals(1, controller.getStats().getLongestStreak());
            assertEquals(35, controller.getState().getUser().getCharacter().getXp());
            assertTrue(fx(() -> ((Label) root.lookup("#hub-hud")).getText()).contains("XP 35/100"));

            fx(() -> {
                router.show("S12");
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals("0 tugas", fx(() -> ((Label) root.lookup("#stats-streak")).getText()));

            int writesBeforeRepeat = repo.successfulSaves;
            fx(() -> {
                router.show("S04");
                router.backToHub();
                return null;
            });
            assertEquals(writesBeforeRepeat, repo.successfulSaves);

            clock.set(day0.plusDays(3).atTime(9, 0));
            int writesBeforeD3 = repo.successfulSaves;
            fx(() -> {
                router.show("S04");
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals(writesBeforeD3 + 1, repo.successfulSaves);
            assertEquals(QuestStatus.ACTIVE, controller.getQuestById(weekly.getId()).getStatus());
            assertEquals(QuestStatus.ACTIVE, controller.getQuestById(boss.getId()).getStatus());
            assertEquals(35, controller.getState().getUser().getCharacter().getXp());

            clock.set(day0.plusDays(4).atTime(9, 0));
            int writesBeforeD4 = repo.successfulSaves;
            fx(() -> {
                router.show("S04");
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals(writesBeforeD4 + 1, repo.successfulSaves);
            assertEquals(QuestStatus.FAILED, controller.getQuestById(weekly.getId()).getStatus());
            assertEquals(QuestStatus.FAILED, controller.getQuestById(boss.getId()).getStatus());
            assertEquals(1, controller.getState().getUser().getCharacter().getLevel());
            assertEquals(15, controller.getState().getUser().getCharacter().getXp());
            assertTrue(fx(() -> ((Label) root.lookup("#hub-hud")).getText()).contains("XP 15/100"));

            int writesAfterD4 = repo.successfulSaves;
            fx(() -> {
                router.show("S04");
                return null;
            });
            assertEquals(writesAfterD4, repo.successfulSaves);
            controller.logout();
            int writesAfterLogout = repo.successfulSaves;
            GameController reopened = new GameController(repo, clock);
            reopened.login("hubroll", "secret123");
            assertEquals(writesAfterLogout, repo.successfulSaves);
            assertEquals(15, reopened.getState().getUser().getCharacter().getXp());
            assertEquals(1, reopened.getStats().getLongestStreak());
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void failedOverdueSaveHoldsOffHubUntilRetrySucceeds() throws Exception {
        LocalDate day0 = LocalDate.of(2026, 12, 10);
        MutableClock clock = new MutableClock(day0.atTime(10, 0));
        CountingRepository repo = new CountingRepository(folder);
        GameController controller = new GameController(repo, clock);
        controller.register("hubretry", "secret123");
        controller.createCharacter("Warrior", "RetryHero");
        DailyQuest daily = (DailyQuest) controller.createQuest("Daily", "Daily Retry", "",
                null, Difficulty.EASY, null);
        controller.completeQuest(daily.getId());

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.show("PROFILE");
                return r;
            });

            clock.set(day0.plusDays(1).atTime(9, 0));
            repo.failNextSave = true;

            fx(() -> {
                router.backToHub();
                root.applyCss();
                root.layout();
                return null;
            });
            assertNotEquals("S04", fx(router::getCurrentScreen));
            assertNull(fx(() -> root.lookup("#hub-hud")));
            assertNotNull(fx(() -> root.lookup("#hub-recovery")));
            assertNotNull(fx(() -> root.lookup("#hub-recovery-retry")));
            assertEquals(QuestStatus.COMPLETED, repo.load("hubretry").getQuestManager().findById(daily.getId()).getStatus());

            int writesBeforeRetry = repo.successfulSaves;
            fx(() -> {
                ((Button) root.lookup("#hub-recovery-retry")).fire();
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals(writesBeforeRetry + 1, repo.successfulSaves);
            assertEquals("S04", fx(router::getCurrentScreen));
            assertNotNull(fx(() -> root.lookup("#hub-hud")));
            assertEquals(QuestStatus.ACTIVE, controller.getQuestById(daily.getId()).getStatus());
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void pendingBattleVictoryPreservesRetryAccessAcrossDateRolloverWithoutProcessingMidBattle() throws Exception {
        LocalDate day0 = LocalDate.of(2026, 12, 10);
        MutableClock clock = new MutableClock(day0.atTime(10, 0));
        CountingRepository repo = new CountingRepository(folder);
        GameController controller = new GameController(repo, clock);
        controller.register("hubbattle", "secret123");
        controller.createCharacter("Warrior", "BattleHero");
        WeeklyQuest weekly = (WeeklyQuest) controller.createQuest("Weekly", "Weekly Pending", "",
                day0, Difficulty.EASY, List.of("Sub 1"));
        BossQuest boss = controller.createBossQuest("Boss Pending", "", day0.plusDays(5),
                Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.showBossBattle(boss.getId());
                root.applyCss();
                root.layout();
                return r;
            });

            BattleEngine active = controller.getActiveBattle();
            fx(() -> {
                router.backToHub();
                router.show("S01");
                router.show("S02");
                router.show("S03");
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals("S10", fx(router::getCurrentScreen));
            assertNull(fx(() -> root.lookup("#hub-hud")));
            assertNull(fx(() -> root.lookup("#hub-logout")));
            assertNull(fx(() -> root.lookup("#login-username")));
            assertNull(fx(() -> root.lookup("#register-username")));
            assertNull(fx(() -> root.lookup("#character-name")));
            assertNotNull(fx(() -> root.lookup("#battle-attack")));

            while (active.getState() == BattleState.PLAYER_TURN && active.getMonster().getHp() > 20) {
                controller.battleAction(BattleAction.ATTACK, 0);
            }
            repo.failNextSave = true;
            fx(() -> {
                while (active.getState() == BattleState.PLAYER_TURN) {
                    ((Button) root.lookup("#battle-attack")).fire();
                    Node battlePanel = root.lookup("#battle-panel");
                    if (battlePanel != null) {
                        Event.fireEvent(battlePanel, new KeyEvent(
                                KeyEvent.KEY_PRESSED, " ", " ", KeyCode.SPACE, false, false, false, false));
                    }
                    root.applyCss();
                    root.layout();
                }
                return null;
            });
            assertTrue(controller.isBattleVictorySavePending());

            clock.set(day0.plusDays(1).atTime(9, 0));
            fx(() -> {
                router.backToHub();
                router.show("S01");
                router.show("S02");
                router.show("S03");
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals("S10", fx(router::getCurrentScreen),
                    "Navigasi saat battleVictorySavePending tidak boleh meninggalkan S10");
            assertNull(fx(() -> root.lookup("#hub-hud")));
            assertNull(fx(() -> root.lookup("#hub-logout")));
            assertNull(fx(() -> root.lookup("#login-username")));
            assertNotNull(fx(() -> root.lookup("#battle-retry-save")),
                    "Akses retry S10 harus tetap tersedia saat battleVictorySavePending");
            assertFalse(((WeeklyQuest) controller.getQuestById(weekly.getId())).isOverduePenaltyApplied(),
                    "Overdue tidak boleh diproses selama battle victory save masih tertunda");

            fx(() -> {
                router.show("S10");
                root.applyCss();
                root.layout();
                return null;
            });
            assertNotNull(fx(() -> root.lookup("#battle-retry-save")));

            fx(() -> {
                ((Button) root.lookup("#battle-retry-save")).fire();
                router.backToHub();
                root.applyCss();
                root.layout();
                return null;
            });
            assertFalse(controller.isBattleVictorySavePending());
            assertEquals("S04", fx(router::getCurrentScreen));
            assertNotNull(fx(() -> root.lookup("#hub-hud")));
            assertTrue(((WeeklyQuest) controller.getQuestById(weekly.getId())).isOverduePenaltyApplied());

            BossQuest boss2 = controller.createBossQuest("Boss Surrender Guard", "", day0.plusDays(5),
                    Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));
            fx(() -> {
                router.showBossBattle(boss2.getId());
                controller.surrenderBattleIfActive();
                router.syncBattleSurrenderSavePending(() -> {
                    controller.retrySaveBattleResult();
                    router.clearBattleSurrenderSavePending();
                });
                router.backToHub();
                router.show("S01");
                router.show("S02");
                router.show("S03");
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals("S10", fx(router::getCurrentScreen));
            assertNull(fx(() -> root.lookup("#hub-hud")));
            assertNull(fx(() -> root.lookup("#hub-logout")));
            assertNull(fx(() -> root.lookup("#login-username")));
            assertNotNull(fx(() -> root.lookup("#battle-retry-save")));
            fx(() -> {
                ((Button) root.lookup("#battle-retry-save")).fire();
                router.backToHub();
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals("S04", fx(router::getCurrentScreen));
            assertNotNull(fx(() -> root.lookup("#hub-hud")));

            fx(() -> {
                controller.logout();
                router.show("S01");
                return null;
            });
            assertEquals("S01", fx(router::getCurrentScreen));
            fx(() -> {
                router.show("S02");
                return null;
            });
            assertEquals("S02", fx(router::getCurrentScreen));
            fx(() -> {
                controller.register("nocharvalid", "secret123");
                router.show("S03");
                return null;
            });
            assertEquals("S03", fx(router::getCurrentScreen));
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void directHubToStatsAndProfileAfterMidnightProcessesOverdueAndPlusFourDays() throws Exception {
        LocalDate day0 = LocalDate.of(2026, 12, 10);
        MutableClock clock = new MutableClock(day0.atTime(23, 55));
        CountingRepository repo = new CountingRepository(folder);
        GameController controller = new GameController(repo, clock);
        controller.register("directroll", "secret123");
        controller.createCharacter("Warrior", "DirectHero");

        DailyQuest daily = (DailyQuest) controller.createQuest("Daily", "Daily Langsung", "",
                null, Difficulty.EASY, null);
        WeeklyQuest weekly = (WeeklyQuest) controller.createQuest("Weekly", "Weekly Langsung", "",
                day0, Difficulty.EASY, List.of("Sub 1"));
        controller.getState().getUser().getCharacter().gainXP(15);
        controller.saveNow();
        controller.completeQuest(daily.getId());
        assertEquals(35, controller.getState().getUser().getCharacter().getXp());
        assertEquals(1, controller.getStats().getCurrentStreak());

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.show("S04");
                root.applyCss();
                root.layout();
                return r;
            });
            assertEquals("S04", fx(router::getCurrentScreen));

            clock.set(day0.plusDays(1).atTime(0, 5));
            int writesBeforeD1 = repo.successfulSaves;
            fx(() -> {
                router.show("S12");
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals("S12", fx(router::getCurrentScreen));
            assertEquals(writesBeforeD1 + 1, repo.successfulSaves);
            assertEquals(QuestStatus.ACTIVE, controller.getQuestById(daily.getId()).getStatus());
            assertEquals(0, controller.getStats().getCurrentStreak());
            assertEquals(1, controller.getStats().getLongestStreak());
            assertEquals(35, controller.getState().getUser().getCharacter().getXp());
            assertEquals("0 tugas", fx(() -> ((Label) root.lookup("#stats-streak")).getText()));

            int writesAfterD1 = repo.successfulSaves;
            fx(() -> {
                router.show("S11");
                router.show("PROFILE");
                router.show("S04");
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals(writesAfterD1, repo.successfulSaves);

            clock.set(day0.plusDays(4).atTime(9, 0));
            int writesBeforeD4 = repo.successfulSaves;
            fx(() -> {
                router.show("PROFILE");
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals("PROFILE", fx(router::getCurrentScreen));
            assertEquals(writesBeforeD4 + 1, repo.successfulSaves);
            assertEquals(QuestStatus.FAILED, controller.getQuestById(weekly.getId()).getStatus());
            assertEquals(25, controller.getState().getUser().getCharacter().getXp());
            assertTrue(fx(() -> ((Label) root.lookup("#profile-detail")).getText()).contains("25/100"));

            int writesAfterD4 = repo.successfulSaves;
            fx(() -> {
                router.show("S11");
                router.show("S12");
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals(writesAfterD4, repo.successfulSaves);
            assertEquals("0 tugas", fx(() -> ((Label) root.lookup("#stats-streak")).getText()));

            controller.logout();
            int writesAfterLogout = repo.successfulSaves;
            GameController reopened = new GameController(repo, clock);
            reopened.login("directroll", "secret123");
            assertEquals(writesAfterLogout, repo.successfulSaves);
            assertEquals(25, reopened.getState().getUser().getCharacter().getXp());
            assertEquals(0, reopened.getStats().getCurrentStreak());
            assertEquals(1, reopened.getStats().getLongestStreak());
            assertEquals(QuestStatus.FAILED, reopened.getQuestById(weekly.getId()).getStatus());
            assertEquals(QuestStatus.ACTIVE, reopened.getQuestById(daily.getId()).getStatus());
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void failedOverdueSaveOnDirectHubToStatsShowsRecoveryUntilRetry() throws Exception {
        LocalDate day0 = LocalDate.of(2026, 12, 10);
        MutableClock clock = new MutableClock(day0.atTime(23, 55));
        CountingRepository repo = new CountingRepository(folder);
        GameController controller = new GameController(repo, clock);
        controller.register("directretry", "secret123");
        controller.createCharacter("Warrior", "DirectRetry");
        DailyQuest daily = (DailyQuest) controller.createQuest("Daily", "Daily Retry Langsung", "",
                null, Difficulty.EASY, null);
        WeeklyQuest weekly = (WeeklyQuest) controller.createQuest("Weekly", "Weekly Retry Langsung", "",
                day0, Difficulty.EASY, List.of("Sub 1"));
        controller.completeQuest(daily.getId());
        assertEquals(1, controller.getStats().getCurrentStreak());

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.show("S04");
                root.applyCss();
                root.layout();
                return r;
            });

            clock.set(day0.plusDays(1).atTime(9, 0));
            repo.failNextSave = true;
            fx(() -> {
                router.show("S12");
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals("S04_RECOVERY", fx(router::getCurrentScreen));
            assertNull(fx(() -> root.lookup("#stats-streak")));
            assertNotNull(fx(() -> root.lookup("#hub-recovery")));
            assertNotNull(fx(() -> root.lookup("#hub-recovery-retry")));
            assertEquals(QuestStatus.COMPLETED, repo.load("directretry").getQuestManager().findById(daily.getId()).getStatus());
            assertEquals(1, repo.load("directretry").getStats().getCurrentStreak());

            int writesBeforeRetry = repo.successfulSaves;
            fx(() -> {
                ((Button) root.lookup("#hub-recovery-retry")).fire();
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals(writesBeforeRetry + 1, repo.successfulSaves);
            assertEquals("S04", fx(router::getCurrentScreen));
            assertNotNull(fx(() -> root.lookup("#hub-hud")));
            assertEquals(QuestStatus.ACTIVE, controller.getQuestById(daily.getId()).getStatus());
            assertEquals(0, controller.getStats().getCurrentStreak());
            assertTrue(((WeeklyQuest) controller.getQuestById(weekly.getId())).isOverduePenaltyApplied());

            int writesAfterRetry = repo.successfulSaves;
            fx(() -> {
                router.show("S12");
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals(writesAfterRetry, repo.successfulSaves);
            assertEquals("0 tugas", fx(() -> ((Label) root.lookup("#stats-streak")).getText()));
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void hubMidnightTimerUpdatesHudAndStopsWhenLeavingHub() throws Exception {
        LocalDate day0 = LocalDate.of(2026, 12, 10);
        MutableClock clock = new MutableClock(day0.atTime(23, 59, 59, 900_000_000));
        CountingRepository repo = new CountingRepository(folder);
        GameController controller = new GameController(repo, clock);
        controller.register("hubtimer", "secret123");
        controller.createCharacter("Warrior", "TimerHero");
        DailyQuest daily = (DailyQuest) controller.createQuest("Daily", "Daily Timer", "",
                null, Difficulty.EASY, null);
        WeeklyQuest weekly = (WeeklyQuest) controller.createQuest("Weekly", "Weekly Timer", "",
                day0, Difficulty.EASY, List.of("Sub 1"));
        controller.getState().getUser().getCharacter().gainXP(15);
        controller.saveNow();
        controller.completeQuest(daily.getId());
        assertEquals(35, controller.getState().getUser().getCharacter().getXp());
        assertEquals(1, controller.getStats().getCurrentStreak());

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            int writesBeforeTimer = repo.successfulSaves;
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.show("S04");
                root.applyCss();
                root.layout();
                return r;
            });

            clock.set(day0.plusDays(1).atTime(0, 0, 1));
            Thread.sleep(350);
            fx(() -> {
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals("S04", fx(router::getCurrentScreen));
            assertEquals(writesBeforeTimer + 1, repo.successfulSaves);
            assertEquals(QuestStatus.ACTIVE, controller.getQuestById(daily.getId()).getStatus());
            assertEquals(0, controller.getStats().getCurrentStreak());
            assertTrue(fx(() -> ((Label) root.lookup("#hub-hud")).getText()).contains("XP 35/100"));

            clock.set(day0.plusDays(3).atTime(23, 59, 59, 900_000_000));
            fx(() -> {
                router.show("S04");
                router.show("S09");
                return null;
            });
            int writesAfterLeave = repo.successfulSaves;
            clock.set(day0.plusDays(4).atTime(0, 0, 1));
            Thread.sleep(350);
            fx(() -> null);
            assertEquals(writesAfterLeave, repo.successfulSaves);
            assertEquals(QuestStatus.ACTIVE, controller.getQuestById(weekly.getId()).getStatus());
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void hubFocusRecoveryAfterMidnightUpdatesHudAndRecoversOnSaveFailure() throws Exception {
        LocalDate day0 = LocalDate.of(2026, 12, 10);
        MutableClock clock = new MutableClock(day0.atTime(23, 55));
        CountingRepository repo = new CountingRepository(folder);
        GameController controller = new GameController(repo, clock);
        controller.register("hubfocus", "secret123");
        controller.createCharacter("Warrior", "FocusHero");
        DailyQuest daily = (DailyQuest) controller.createQuest("Daily", "Daily Fokus", "",
                null, Difficulty.EASY, null);
        WeeklyQuest weekly = (WeeklyQuest) controller.createQuest("Weekly", "Weekly Fokus", "",
                day0, Difficulty.EASY, List.of("Sub 1"));
        controller.getState().getUser().getCharacter().gainXP(15);
        controller.saveNow();
        controller.completeQuest(daily.getId());
        assertEquals(35, controller.getState().getUser().getCharacter().getXp());
        assertEquals(1, controller.getStats().getCurrentStreak());

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.show("S04");
                root.applyCss();
                root.layout();
                return r;
            });

            clock.set(day0.plusDays(1).atTime(9, 0));
            repo.failNextSave = true;
            fx(() -> {
                router.handleWindowFocusRecovered();
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals("S04_RECOVERY", fx(router::getCurrentScreen));
            assertNotNull(fx(() -> root.lookup("#hub-recovery-retry")));
            assertEquals(QuestStatus.COMPLETED, repo.load("hubfocus").getQuestManager().findById(daily.getId()).getStatus());

            int writesBeforeRetry = repo.successfulSaves;
            fx(() -> {
                ((Button) root.lookup("#hub-recovery-retry")).fire();
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals(writesBeforeRetry + 1, repo.successfulSaves);
            assertEquals("S04", fx(router::getCurrentScreen));
            assertEquals(QuestStatus.ACTIVE, controller.getQuestById(daily.getId()).getStatus());
            assertEquals(0, controller.getStats().getCurrentStreak());
            assertTrue(fx(() -> ((Label) root.lookup("#hub-hud")).getText()).contains("XP 35/100"));

            clock.set(day0.plusDays(4).atTime(9, 0));
            int writesBeforeD4 = repo.successfulSaves;
            fx(() -> {
                router.handleWindowFocusRecovered();
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals(writesBeforeD4 + 1, repo.successfulSaves);
            assertEquals("S04", fx(router::getCurrentScreen));
            assertEquals(QuestStatus.FAILED, controller.getQuestById(weekly.getId()).getStatus());
            assertEquals(25, controller.getState().getUser().getCharacter().getXp());
            assertTrue(fx(() -> ((Label) root.lookup("#hub-hud")).getText()).contains("XP 25/100"));

            int writesAfterD4 = repo.successfulSaves;
            fx(() -> {
                router.handleWindowFocusRecovered();
                return null;
            });
            assertEquals(writesAfterD4, repo.successfulSaves);
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void idleRolloverOnStatsAchievementsAndProfileRefreshesAutomaticallyOnFocusRecovery() throws Exception {
        LocalDate day0 = LocalDate.of(2026, 12, 10);
        MutableClock clock = new MutableClock(day0.atTime(23, 55));
        CountingRepository repo = new CountingRepository(folder);
        GameController controller = new GameController(repo, clock);
        controller.register("datedviews", "secret123");
        controller.createCharacter("Warrior", "DatedHero");

        DailyQuest daily = (DailyQuest) controller.createQuest("Daily", "Daily Dated", "",
                null, Difficulty.EASY, null);
        WeeklyQuest weekly = (WeeklyQuest) controller.createQuest("Weekly", "Weekly Dated", "",
                day0, Difficulty.EASY, List.of("Sub 1"));
        controller.completeQuest(daily.getId());
        assertEquals(1, controller.getStats().getCurrentStreak());

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.show("S12");
                root.applyCss();
                root.layout();
                return r;
            });
            assertEquals("1 tugas", fx(() -> ((Label) root.lookup("#stats-streak")).getText()));

            // 1. Idle di S12 melewati tengah malam -> streak pecah & label refresh otomatis
            clock.set(day0.plusDays(1).atTime(0, 5));
            int writesBeforeS12 = repo.successfulSaves;
            fx(() -> {
                router.handleWindowFocusRecovered();
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals("S12", fx(router::getCurrentScreen));
            assertEquals(writesBeforeS12 + 1, repo.successfulSaves);
            assertEquals("0 tugas", fx(() -> ((Label) root.lookup("#stats-streak")).getText()));
            assertEquals(QuestStatus.ACTIVE, controller.getQuestById(daily.getId()).getStatus());

            // 2. Idle di S11 melewati 3 hari (day0+4) -> weekly FAILED, XP turun 10, refresh otomatis
            fx(() -> {
                router.show("S11");
                root.applyCss();
                root.layout();
                return null;
            });
            clock.set(day0.plusDays(4).atTime(9, 0));
            int writesBeforeS11 = repo.successfulSaves;
            fx(() -> {
                router.handleWindowFocusRecovered();
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals("S11", fx(router::getCurrentScreen));
            assertEquals(writesBeforeS11 + 1, repo.successfulSaves);
            assertEquals(QuestStatus.FAILED, controller.getQuestById(weekly.getId()).getStatus());
            assertEquals(10, controller.getState().getUser().getCharacter().getXp());

            // 3. Idle di PROFILE melewati hari berikutnya -> daily yang diselesaikan kembali ACTIVE
            controller.completeQuest(daily.getId());
            fx(() -> {
                router.show("PROFILE");
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals(QuestStatus.COMPLETED, controller.getQuestById(daily.getId()).getStatus());

            clock.set(day0.plusDays(5).atTime(8, 0));
            int writesBeforeProfile = repo.successfulSaves;
            fx(() -> {
                router.handleWindowFocusRecovered();
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals("PROFILE", fx(router::getCurrentScreen));
            assertEquals(writesBeforeProfile + 1, repo.successfulSaves);
            assertEquals(QuestStatus.ACTIVE, controller.getQuestById(daily.getId()).getStatus());
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(15, TimeUnit.SECONDS);
    }

    private static final class CountingRepository implements DataRepository {
        private final FileDataRepository delegate;
        int successfulSaves;
        boolean failNextSave;

        CountingRepository(Path folder) {
            this.delegate = new FileDataRepository(folder);
        }

        @Override
        public void save(GameState state) throws IOException {
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Simulasi gagal simpan overdue");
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
