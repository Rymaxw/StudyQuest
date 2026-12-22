package com.studyquest.ui.battle;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import com.studyquest.MainApp;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.MonsterType;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Quest;
import com.studyquest.quest.QuestStatus;
import com.studyquest.system.DataRepository;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import java.util.concurrent.atomic.AtomicInteger;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Router;

class BossRouteIT {
    @TempDir Path folder;

    @BeforeAll
    static void startFx() {
        Platform.startup(() -> Platform.setImplicitExit(false));
    }

    @AfterAll
    static void stopFx() {
        Platform.exit();
    }

    @Test
    void startBattleFromQuestDetailUsesRealBossIdAndWeakening() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("maxtest", "secret123");
        controller.createCharacter("Warrior", "Max");

        LocalDate today = LocalDate.now();
        Quest daily = controller.createQuest("Daily", "Baca Modul", "", null, Difficulty.EASY, null);
        Quest weekly = controller.createQuest("Weekly", "Tugas Dihapus", "", today.plusDays(3),
                Difficulty.MEDIUM, List.of("Sub 1"));
        controller.deleteQuest(weekly.getId());
        BossQuest slimeBoss = controller.createBossQuest("Tubes PBO", "Slime nyata",
                today.plusDays(5), Difficulty.HARD, MonsterType.SLIME, List.of("Bagian 1", "Bagian 2"));
        BossQuest slimeTwo = controller.createBossQuest("UTS PBO", "Slime kedua",
                today.plusDays(6), Difficulty.EASY, MonsterType.SLIME, List.of("Latihan"));

        assertEquals(1, daily.getId());
        assertEquals(3, slimeBoss.getId());
        controller.toggleSubTask(slimeBoss.getId(), 0);

        FutureTask<Void> task = new FutureTask<>(() -> {
            StackPane root = new StackPane();
            Scene scene = new Scene(root, 1280, 720);
            scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
            Stage stage = new Stage();
            stage.setScene(scene);
            Router router = new Router(controller, stage, root);

            router.show("S10");
            root.applyCss();
            root.layout();
            assertEquals("S10", router.getCurrentScreen());
            Button bossBtn3 = (Button) root.lookup("#battle-start-quest-" + slimeBoss.getId());
            Button bossBtn4 = (Button) root.lookup("#battle-start-quest-" + slimeTwo.getId());
            assertNotNull(bossBtn3);
            assertNotNull(bossBtn4);
            assertTrue(bossBtn3.getText().contains("#" + slimeBoss.getId()));
            assertTrue(bossBtn3.getText().contains("Tubes PBO"));
            assertTrue(bossBtn4.getText().contains("#" + slimeTwo.getId()));
            assertTrue(bossBtn4.getText().contains("UTS PBO"));

            router.showQuestDetail(slimeBoss.getId());
            root.applyCss();
            root.layout();
            assertEquals("S06", router.getCurrentScreen());
            assertEquals("Tubes PBO", ((Label) root.lookup("#quest-detail-title")).getText());

            Button startBattleBtn = (Button) root.lookup("#quest-detail-battle");
            assertNotNull(startBattleBtn);
            startBattleBtn.fire();
            root.applyCss();
            root.layout();

            assertEquals("S10", router.getCurrentScreen());
            Label values = (Label) root.lookup("#battle-values");
            assertNotNull(values, "Battle harus langsung dimulai untuk boss dari S06");
            assertTrue(values.getText().contains("48 / 48"),
                    "Slime Lv 1 progres 50% harus memiliki HP 48/48, aktual: " + values.getText());

            controller.surrenderBattle();
            router.show("S10");
            root.applyCss();
            root.layout();
            Button backToDetail = (Button) root.lookup("#battle-back-detail");
            assertNotNull(backToDetail, "Hasil kalah/menyerah dari S06 harus menyediakan tombol kembali ke S06");
            backToDetail.fire();
            root.applyCss();
            root.layout();
            assertEquals("S06", router.getCurrentScreen());
            assertEquals("Tubes PBO", ((Label) root.lookup("#quest-detail-title")).getText());

            stage.close();
            return null;
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);
    }

    @Test
    void rejectsMissingNonBossDefeatedAndConcurrentBattlesAndHandlesEmptyList() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("alpha", "secret123");
        controller.createCharacter("Warrior", "Alpha");

        LocalDate today = LocalDate.now();
        Quest daily = controller.createQuest("Daily", "Daily 1", "", null, Difficulty.EASY, null);
        Quest deleted = controller.createBossQuest("Boss Hapus", "", today.plusDays(4),
                Difficulty.EASY, MonsterType.GOBLIN, List.of("Sub"));
        controller.deleteQuest(deleted.getId());

        assertThrows(IllegalArgumentException.class, () -> controller.startBossBattle(0));
        assertThrows(IllegalArgumentException.class, () -> controller.startBossBattle(-1));
        assertThrows(IllegalArgumentException.class, () -> controller.startBossBattle(daily.getId()));
        assertThrows(IllegalArgumentException.class, () -> controller.startBossBattle(deleted.getId()));
        assertThrows(IllegalArgumentException.class, () -> controller.startBossBattle(999));

        FutureTask<Void> emptyCheck = new FutureTask<>(() -> {
            StackPane root = new StackPane();
            Scene scene = new Scene(root, 1280, 720);
            Stage stage = new Stage();
            stage.setScene(scene);
            Router router = new Router(controller, stage, root);
            router.show("S10");
            assertEquals("S10", router.getCurrentScreen());
            assertNotNull(root.lookup("#battle-empty"));
            stage.close();
            return null;
        });
        Platform.runLater(emptyCheck);
        emptyCheck.get(20, TimeUnit.SECONDS);

        BossQuest boss = controller.createBossQuest("Boss Nyata", "", today.plusDays(4),
                Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1", "Sub 2"));
        BattleEngine engine = controller.startBossBattle(boss.getId());
        assertEquals(60, engine.getMonster().getMaxHp());
        assertEquals(8, engine.getMonster().getAttack());
        assertThrows(IllegalStateException.class, () -> controller.startBossBattle(boss.getId()));

        while (engine.getState() == BattleState.PLAYER_TURN) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }
        assertEquals(BattleState.WON, engine.getState());
        assertTrue(((BossQuest) controller.getQuestById(boss.getId())).isBossDefeated());
        assertEquals(1, controller.getStats().getBossesDefeated());

        assertThrows(IllegalStateException.class, () -> controller.startBossBattle(boss.getId()));

        controller.logout();
        controller.register("beta", "secret123");
        controller.createCharacter("Warrior", "Beta");
        BossQuest betaBoss = controller.createBossQuest("Beta Boss", "", today.plusDays(4),
                Difficulty.EASY, MonsterType.SLIME, List.of("S1"));
        BattleEngine betaEngine = controller.startBossBattle(betaBoss.getId());
        assertEquals(BattleState.PLAYER_TURN, betaEngine.getState());
    }

    @Test
    void gateSurrenderConfirmationAndLossReturnToSameQuestDetailAndFailedVictoryGuardsNavigation() throws Exception {
        FailOnceRepo repo = new FailOnceRepo(folder);
        GameController controller = new GameController(repo);
        controller.register("gateuser", "secret123");
        controller.createCharacter("Warrior", "Gate");

        BossQuest gateBoss = controller.createBossQuest("Boss Gerbang", "Uji AFD 82",
                LocalDate.now().plusDays(5), Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));

        FutureTask<Stage> setupTask = new FutureTask<>(() -> {
            StackPane root = new StackPane();
            Scene scene = new Scene(root, 1280, 720);
            scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
            Stage stage = new Stage();
            stage.setScene(scene);
            Router router = new Router(controller, stage, root);
            stage.setUserData(router);
            router.show("S10");
            root.applyCss();
            root.layout();
            ((Button) root.lookup("#battle-start-quest-" + gateBoss.getId())).fire();
            root.applyCss();
            root.layout();
            assertEquals("S10", router.getCurrentScreen());
            assertNotNull(root.lookup("#battle-surrender"));
            return stage;
        });
        Platform.runLater(setupTask);
        Stage stage = setupTask.get(20, TimeUnit.SECONDS);

        try {
            fireButtonAndRespondDialog(stage, "#battle-surrender", ButtonType.CANCEL);
            FutureTask<Void> afterCancel = new FutureTask<>(() -> {
                Router router = (Router) stage.getUserData();
                StackPane root = (StackPane) stage.getScene().getRoot();
                assertEquals("S10", router.getCurrentScreen());
                assertNotNull(root.lookup("#battle-surrender"));
                return null;
            });
            Platform.runLater(afterCancel);
            afterCancel.get(10, TimeUnit.SECONDS);

            fireButtonAndRespondDialog(stage, "#battle-surrender", ButtonType.OK);
            FutureTask<Void> afterConfirm = new FutureTask<>(() -> {
                Router router = (Router) stage.getUserData();
                StackPane root = (StackPane) stage.getScene().getRoot();
                root.applyCss();
                root.layout();
                assertEquals("S06", router.getCurrentScreen());
                assertEquals("Boss Gerbang", ((Label) root.lookup("#quest-detail-title")).getText());
                assertEquals(1, controller.getState().getUser().getCharacter().getHp());

                controller.getState().getUser().getCharacter().heal(999);
                router.show("S10");
                root.applyCss();
                root.layout();
                ((Button) root.lookup("#battle-start-quest-" + gateBoss.getId())).fire();
                controller.surrenderBattle();
                router.show("S10");
                root.applyCss();
                root.layout();
                Button backDetailFromGate = (Button) root.lookup("#battle-back-detail");
                assertNotNull(backDetailFromGate, "Hasil kalah/menyerah dari Gerbang harus menyediakan kembali ke S06");
                backDetailFromGate.fire();
                root.applyCss();
                root.layout();
                assertEquals("S06", router.getCurrentScreen());
                assertEquals("Boss Gerbang", ((Label) root.lookup("#quest-detail-title")).getText());

                controller.getState().getUser().getCharacter().heal(999);
                router.showBossBattle(gateBoss.getId());
                root.applyCss();
                root.layout();
                BattleEngine active = controller.getActiveBattle();
                while (active.getState() == BattleState.PLAYER_TURN && active.getMonster().getHp() > 20) {
                    controller.battleAction(BattleAction.ATTACK, 0);
                }
                repo.failNextSave = true;
                while (active.getState() == BattleState.PLAYER_TURN) {
                    ((Button) root.lookup("#battle-attack")).fire();
                    if (root.lookup("#battle-arena") instanceof BattleArena arena) {
                        arena.finishPlaybackNow();
                    }
                    root.applyCss();
                    root.layout();
                }
                assertTrue(controller.isBattleVictorySavePending());
                assertNotNull(root.lookup("#battle-retry-save"));
                assertTrue(((Button) root.lookup("#battle-back")).isDisabled());
                assertTrue(((Button) root.lookup("#battle-back-detail")).isDisabled());
                assertTrue(((Button) root.lookup("#battle-claim")).isDisabled());

                router.backToHub();
                root.applyCss();
                root.layout();
                assertEquals("S10", router.getCurrentScreen(),
                        "backToHub saat kemenangan belum tersimpan harus tertahan di S10");
                assertNull(root.lookup("#hub-hud"));
                assertNotNull(root.lookup("#battle-retry-save"));
                router.show("S10");
                root.applyCss();
                root.layout();
                Button retryBtn = (Button) root.lookup("#battle-retry-save");
                assertNotNull(retryBtn, "Tombol retry simpan kemenangan harus tetap terjangkau setelah pindah layar");
                retryBtn.fire();
                root.applyCss();
                root.layout();
                assertFalse(controller.isBattleVictorySavePending());
                assertFalse(((Button) root.lookup("#battle-claim")).isDisabled());
                assertFalse(((Button) root.lookup("#battle-back")).isDisabled());
                return null;
            });
            Platform.runLater(afterConfirm);
            afterConfirm.get(20, TimeUnit.SECONDS);
        } finally {
            FutureTask<Void> close = new FutureTask<>(() -> {
                new ArrayList<>(Window.getWindows()).forEach(Window::hide);
                return null;
            });
            Platform.runLater(close);
            close.get(10, TimeUnit.SECONDS);
        }
    }

    @Test
    void s10ClaimDisplaysSharedLevelAndStatSummaryOnce() throws Exception {
        FailOnceRepo repo = new FailOnceRepo(folder);
        GameController controller = new GameController(repo);
        controller.register("s10summary", "secret123");
        controller.createCharacter("Warrior", "DeoHero");
        controller.getState().getUser().getCharacter().gainXP(90);
        controller.saveNow();

        BossQuest slimeBoss = controller.createBossQuest("Boss Slime Ringkas", "",
                LocalDate.now().plusDays(5), Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));

        FutureTask<Void> run = new FutureTask<>(() -> {
            StackPane root = new StackPane();
            Scene scene = new Scene(root, 1280, 720);
            Stage stage = new Stage();
            stage.setScene(scene);
            Router router = new Router(controller, stage, root);
            router.showBossBattle(slimeBoss.getId());
            root.applyCss();
            root.layout();

            BattleEngine active = controller.getActiveBattle();
            while (active.getState() == BattleState.PLAYER_TURN) {
                ((Button) root.lookup("#battle-attack")).fire();
                if (root.lookup("#battle-arena") instanceof BattleArena arena) {
                    arena.finishPlaybackNow();
                }
                root.applyCss();
                root.layout();
            }
            ((Button) root.lookup("#battle-claim")).fire();
            root.applyCss();
            root.layout();

            String statusText = ((Label) root.lookup("#battle-status")).getText();
            assertTrue(statusText.contains("+30 XP"), statusText);
            assertTrue(statusText.contains("+15 gold"), statusText);
            assertTrue(statusText.contains("Item: Gel Slime"), statusText);
            assertTrue(statusText.contains("Level 1 → 2 (+1)"), statusText);
            assertTrue(statusText.contains("HP maks 120 → 140"), statusText);
            assertTrue(statusText.contains("ATK 14 → 18"), statusText);
            assertTrue(statusText.contains("INT 4 → 5"), statusText);
            assertTrue(statusText.contains("HP/MP penuh"), statusText);
            assertTrue(((Button) root.lookup("#battle-claim")).isDisabled());

            router.show("S10");
            root.applyCss();
            root.layout();
            assertEquals("", ((Label) root.lookup("#battle-status")).getText());
            stage.close();
            return null;
        });
        Platform.runLater(run);
        run.get(20, TimeUnit.SECONDS);
    }

    @Test
    void retrySaveVictoryRestoresFocusAndClaimRewardRendersOnce() throws Exception {
        FailOnceRepo repo = new FailOnceRepo(folder);
        GameController controller = new GameController(repo);
        controller.register("focusclaim", "secret123");
        controller.createCharacter("Warrior", "FocusHero");
        BossQuest slimeBoss = controller.createBossQuest("Boss Focus", "",
                LocalDate.now().plusDays(5), Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));

        FutureTask<Void> run = new FutureTask<>(() -> {
            StackPane root = new StackPane();
            Scene scene = new Scene(root, 1280, 720);
            Stage stage = new Stage();
            stage.setScene(scene);
            stage.show();
            try {
                Router router = new Router(controller, stage, root);
                router.showBossBattle(slimeBoss.getId());
                root.applyCss();
                root.layout();

                BattleEngine active = controller.getActiveBattle();
                while (active.getState() == BattleState.PLAYER_TURN && active.getMonster().getHp() > 20) {
                    controller.battleAction(BattleAction.ATTACK, 0);
                }
                repo.failNextSave = true;
                while (active.getState() == BattleState.PLAYER_TURN) {
                    ((Button) root.lookup("#battle-attack")).fire();
                    if (root.lookup("#battle-arena") instanceof BattleArena arena) {
                        arena.finishPlaybackNow();
                    }
                    root.applyCss();
                    root.layout();
                }
                assertTrue(controller.isBattleVictorySavePending());
                Button retryBtn = (Button) root.lookup("#battle-retry-save");
                assertNotNull(retryBtn);
                retryBtn.fire();
                root.applyCss();
                root.layout();
                assertFalse(controller.isBattleVictorySavePending());
                Button claimBtn = (Button) root.lookup("#battle-claim");
                assertNotNull(claimBtn);
                assertFalse(claimBtn.isDisabled());
                assertSame(claimBtn, scene.getFocusOwner(),
                        "retrySaveVictory harus memulihkan fokus ke tombol klaim reward");

                // Verifikasi langsung BattleSaveRetryHandler.claimReward hanya memanggil render 1 kali
                AtomicInteger renderCount = new AtomicInteger();
                AtomicInteger claimedFlag = new AtomicInteger();
                BattleSaveRetryHandler handler = new BattleSaveRetryHandler(controller);
                assertTrue(handler.claimReward(
                        slimeBoss.getId(),
                        msg -> {},
                        claimedFlag::incrementAndGet,
                        renderCount::incrementAndGet));
                assertEquals(1, claimedFlag.get());
                assertEquals(1, renderCount.get(),
                        "Klaim reward sukses harus memicu render tepat satu kali");
            } finally {
                stage.hide();
            }
            return null;
        });
        Platform.runLater(run);
        run.get(20, TimeUnit.SECONDS);
    }

    @Test
    void repeatedShowBossBattleWhileActivePreservesEngineOriginAndControls() throws Exception {
        FailOnceRepo repo = new FailOnceRepo(folder);
        GameController controller = new GameController(repo);
        controller.register("repeatlaunch", "secret123");
        controller.createCharacter("Warrior", "GuardHero");

        BossQuest bossA = controller.createBossQuest("Boss A Aktif", "",
                LocalDate.now().plusDays(5), Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));
        BossQuest bossB = controller.createBossQuest("Boss B Kedua", "",
                LocalDate.now().plusDays(5), Difficulty.MEDIUM, MonsterType.GOBLIN, List.of("Sub 1"));

        FutureTask<Void> run = new FutureTask<>(() -> {
            StackPane root = new StackPane();
            Scene scene = new Scene(root, 1280, 720);
            Stage stage = new Stage();
            stage.setScene(scene);
            Router router = new Router(controller, stage, root);

            router.showBossBattle(bossA.getId());
            root.applyCss();
            root.layout();
            BattleEngine engineA = controller.getActiveBattle();
            assertNotNull(engineA);
            assertEquals(BattleState.PLAYER_TURN, engineA.getState());

            router.showBossBattle(bossB.getId());
            root.applyCss();
            root.layout();
            assertSame(engineA, controller.getActiveBattle());
            assertEquals(bossA.getId(), controller.getActiveQuestId());
            assertEquals("S10", router.getCurrentScreen());
            assertNotNull(root.lookup("#battle-attack"), "Tombol Serang A harus tetap ada setelah showBossBattle(B)");
            assertNotNull(root.lookup("#battle-surrender"), "Tombol Menyerah A harus tetap ada setelah showBossBattle(B)");

            router.showBossBattle(bossA.getId());
            root.applyCss();
            root.layout();
            assertSame(engineA, controller.getActiveBattle());
            assertEquals(bossA.getId(), controller.getActiveQuestId());
            assertNotNull(root.lookup("#battle-attack"), "Tombol Serang A harus tetap ada setelah showBossBattle(A)");
            assertNotNull(root.lookup("#battle-surrender"), "Tombol Menyerah A harus tetap ada setelah showBossBattle(A)");

            while (engineA.getState() == BattleState.PLAYER_TURN) {
                ((Button) root.lookup("#battle-attack")).fire();
                if (root.lookup("#battle-arena") instanceof BattleArena arena) {
                    arena.finishPlaybackNow();
                }
                root.applyCss();
                root.layout();
            }
            assertEquals(BattleState.WON, engineA.getState());
            Button backDetail = (Button) root.lookup("#battle-back-detail");
            assertNotNull(backDetail, "Asal S06 untuk Boss A harus tetap terjaga");
            backDetail.fire();
            root.applyCss();
            root.layout();
            assertEquals("S06", router.getCurrentScreen());
            assertEquals("Boss A Aktif", ((Label) root.lookup("#quest-detail-title")).getText());

            router.backToHub();
            root.applyCss();
            root.layout();
            assertEquals("S04", router.getCurrentScreen());
            stage.close();
            return null;
        });
        Platform.runLater(run);
        run.get(20, TimeUnit.SECONDS);
    }

    @Test
    void failedExplicitSurrenderFromGateAndDetailLocksRoutesRetriesAndAllowsReturnAndRematch() throws Exception {
        verifyFailedLossRouteFlow("surrenderdetail", true, true);
        verifyFailedLossRouteFlow("surrendergate", true, false);
    }

    @Test
    void failedNaturalDefeatFromGateAndDetailLocksRoutesRetriesAndAllowsReturnAndRematch() throws Exception {
        verifyFailedLossRouteFlow("naturaldetail", false, true);
        verifyFailedLossRouteFlow("naturalgate", false, false);
    }

    private void verifyFailedLossRouteFlow(String username, boolean explicitSurrender, boolean fromDetail)
            throws Exception {
        FailOnceRepo repo = new FailOnceRepo(folder.resolve(username));
        GameController controller = new GameController(repo);
        controller.register(username, "secret123");
        controller.createCharacter("Mage", "PenyihirRoute");

        BossQuest bossA = controller.createBossQuest("Boss A Route", "Boss utama",
                LocalDate.now().plusDays(5), Difficulty.HARD, MonsterType.DRAGON, List.of("Sub 1"));
        BossQuest bossB = controller.createBossQuest("Boss B Lain", "Boss kedua",
                LocalDate.now().plusDays(6), Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));

        FutureTask<Stage> setupTask = new FutureTask<>(() -> {
            StackPane root = new StackPane();
            Scene scene = new Scene(root, 1280, 720);
            scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
            Stage stage = new Stage();
            stage.setScene(scene);
            Router router = new Router(controller, stage, root);
            stage.setUserData(router);
            if (fromDetail) {
                router.showQuestDetail(bossA.getId());
                root.applyCss();
                root.layout();
                ((Button) root.lookup("#quest-detail-battle")).fire();
            } else {
                router.show("S10");
                root.applyCss();
                root.layout();
                ((Button) root.lookup("#battle-start-quest-" + bossA.getId())).fire();
            }
            root.applyCss();
            root.layout();
            assertEquals("S10", router.getCurrentScreen());
            assertNotNull(root.lookup("#battle-attack"));
            return stage;
        });
        Platform.runLater(setupTask);
        Stage stage = setupTask.get(20, TimeUnit.SECONDS);

        try {
            int attemptsBeforeLoss = repo.saveAttempts.get();
            int successesBeforeLoss = repo.successfulSaves.get();
            BattleEngine activeEngine = controller.getActiveBattle();

            if (explicitSurrender) {
                fireButtonAndRespondDialog(stage, "#battle-surrender", ButtonType.CANCEL);
                FutureTask<Void> afterCancel = new FutureTask<>(() -> {
                    Router router = (Router) stage.getUserData();
                    StackPane root = (StackPane) stage.getScene().getRoot();
                    assertEquals("S10", router.getCurrentScreen());
                    assertSame(activeEngine, controller.getActiveBattle());
                    assertEquals(BattleState.PLAYER_TURN, activeEngine.getState());
                    assertNotNull(root.lookup("#battle-surrender"));
                    assertEquals(attemptsBeforeLoss, repo.saveAttempts.get());
                    return null;
                });
                Platform.runLater(afterCancel);
                afterCancel.get(10, TimeUnit.SECONDS);

                repo.failNextSave = true;
                fireButtonAndRespondDialog(stage, "#battle-surrender", ButtonType.OK);
            } else {
                repo.failNextSave = true;
                FutureTask<Void> playToDefeat = new FutureTask<>(() -> {
                    StackPane root = (StackPane) stage.getScene().getRoot();
                    int guard = 0;
                    while (activeEngine.getState() == BattleState.PLAYER_TURN && guard++ < 200) {
                        ((Button) root.lookup("#battle-attack")).fire();
                        if (root.lookup("#battle-arena") instanceof BattleArena arena) {
                            arena.finishPlaybackNow();
                        }
                        root.applyCss();
                        root.layout();
                    }
                    assertEquals(BattleState.LOST, activeEngine.getState());
                    return null;
                });
                Platform.runLater(playToDefeat);
                playToDefeat.get(20, TimeUnit.SECONDS);
            }

            FutureTask<Void> verifyLockedAndRecover = new FutureTask<>(() -> {
                Router router = (Router) stage.getUserData();
                StackPane root = (StackPane) stage.getScene().getRoot();
                root.applyCss();
                root.layout();

                assertEquals("S10", router.getCurrentScreen());
                assertEquals(attemptsBeforeLoss + 1, repo.saveAttempts.get());
                assertEquals(successesBeforeLoss, repo.successfulSaves.get());
                assertNotNull(root.lookup("#battle-result"));
                assertNull(root.lookup("#battle-claim"));
                assertNull(root.lookup("#battle-attack"));
                Label warning = (Label) root.lookup("#battle-unsaved-warning");
                assertNotNull(warning);
                if (explicitSurrender) {
                    assertTrue(warning.getText().contains("menyerah"), warning.getText());
                } else {
                    assertTrue(warning.getText().contains("kekalahan"), warning.getText());
                }
                Button firstRetryBtn = (Button) root.lookup("#battle-retry-save");
                assertNotNull(firstRetryBtn);
                assertTrue(((Button) root.lookup("#battle-back")).isDisabled());
                assertTrue(((Button) root.lookup("#battle-back-detail")).isDisabled());
                assertTrue(((Button) root.lookup("#battle-again")).isDisabled());

                router.backToHub();
                assertEquals("S10", router.getCurrentScreen());
                assertNull(root.lookup("#hub-hud"));

                router.showQuestDetail(bossA.getId());
                assertEquals("S10", router.getCurrentScreen());
                assertNull(root.lookup("#quest-detail-title"));

                router.showQuestDetail(bossB.getId());
                assertEquals("S10", router.getCurrentScreen());

                router.showBossBattle(bossA.getId());
                assertEquals("S10", router.getCurrentScreen());
                assertSame(activeEngine, controller.getActiveBattle());

                router.showBossBattle(bossB.getId());
                assertEquals("S10", router.getCurrentScreen());
                assertSame(activeEngine, controller.getActiveBattle());

                router.show("S10");
                root.applyCss();
                root.layout();
                Button staleRetryBtn = (Button) root.lookup("#battle-retry-save");
                assertNotNull(staleRetryBtn);

                repo.failNextSave = true;
                staleRetryBtn.fire();
                root.applyCss();
                root.layout();
                assertEquals(attemptsBeforeLoss + 2, repo.saveAttempts.get());
                assertEquals(successesBeforeLoss, repo.successfulSaves.get());
                assertNotNull(root.lookup("#battle-unsaved-warning"));
                assertTrue(((Button) root.lookup("#battle-back")).isDisabled());
                assertTrue(((Button) root.lookup("#battle-back-detail")).isDisabled());
                assertTrue(((Button) root.lookup("#battle-again")).isDisabled());

                staleRetryBtn.fire();
                assertEquals(attemptsBeforeLoss + 2, repo.saveAttempts.get());
                assertEquals(successesBeforeLoss, repo.successfulSaves.get());

                Button liveRetryBtn = (Button) root.lookup("#battle-retry-save");
                assertNotNull(liveRetryBtn);
                assertNotSame(staleRetryBtn, liveRetryBtn);
                liveRetryBtn.fire();
                root.applyCss();
                root.layout();

                assertEquals(attemptsBeforeLoss + 3, repo.saveAttempts.get());
                assertEquals(successesBeforeLoss + 1, repo.successfulSaves.get());
                assertNull(root.lookup("#battle-unsaved-warning"));
                assertNull(root.lookup("#battle-retry-save"));
                assertNotNull(root.lookup("#battle-result"));
                assertFalse(((Button) root.lookup("#battle-back")).isDisabled());
                assertFalse(((Button) root.lookup("#battle-back-detail")).isDisabled());
                assertFalse(((Button) root.lookup("#battle-again")).isDisabled());

                liveRetryBtn.fire();
                assertEquals(attemptsBeforeLoss + 3, repo.saveAttempts.get());

                ((Button) root.lookup("#battle-back-detail")).fire();
                root.applyCss();
                root.layout();
                assertEquals("S06", router.getCurrentScreen());
                assertEquals("Boss A Route", ((Label) root.lookup("#quest-detail-title")).getText());
                assertEquals(QuestStatus.ACTIVE, controller.getQuestById(bossA.getId()).getStatus());

                controller.getState().getUser().getCharacter().heal(999);
                router.showBossBattle(bossA.getId());
                root.applyCss();
                root.layout();
                assertEquals("S10", router.getCurrentScreen());
                assertNotNull(root.lookup("#battle-attack"));
                assertNotSame(activeEngine, controller.getActiveBattle());
                return null;
            });
            Platform.runLater(verifyLockedAndRecover);
            verifyLockedAndRecover.get(20, TimeUnit.SECONDS);
        } finally {
            FutureTask<Void> close = new FutureTask<>(() -> {
                new ArrayList<>(Window.getWindows()).forEach(Window::hide);
                return null;
            });
            Platform.runLater(close);
            close.get(10, TimeUnit.SECONDS);
        }
    }

    private static void fireButtonAndRespondDialog(Stage stage, String buttonSelector, ButtonType response) throws Exception {
        Platform.runLater(() -> {
            StackPane root = (StackPane) stage.getScene().getRoot();
            ((Button) root.lookup(buttonSelector)).fire();
        });
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < deadline) {
            FutureTask<Boolean> responded = new FutureTask<>(() -> {
                for (Window w : new ArrayList<>(Window.getWindows())) {
                    if (w.isShowing() && w.getScene() != null && w.getScene().getRoot() instanceof DialogPane pane) {
                        Button btn = (Button) pane.lookupButton(response);
                        if (btn != null) {
                            btn.fire();
                            return true;
                        }
                    }
                }
                return false;
            });
            Platform.runLater(responded);
            if (responded.get(5, TimeUnit.SECONDS)) {
                return;
            }
            Thread.sleep(25);
        }
        fail("Dialog konfirmasi tidak muncul tepat waktu");
    }

    private static final class FailOnceRepo implements DataRepository {
        private final FileDataRepository delegate;
        final AtomicInteger saveAttempts = new AtomicInteger();
        final AtomicInteger successfulSaves = new AtomicInteger();
        boolean failNextSave;

        FailOnceRepo(Path folder) {
            this.delegate = new FileDataRepository(folder);
        }

        @Override
        public void save(GameState state) throws IOException {
            saveAttempts.incrementAndGet();
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Simulasi gagal tulis disk.");
            }
            delegate.save(state);
            successfulSaves.incrementAndGet();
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
