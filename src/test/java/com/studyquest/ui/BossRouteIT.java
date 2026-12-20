package com.studyquest.ui;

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
import com.studyquest.system.DataRepository;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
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

/**
 * Uji integrasi routing S06 -> S10 berdasarkan ID BossQuest nyata (Fix A).
 */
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
        controller.toggleSubTask(slimeBoss.getId(), 0); // progres 0.5 -> pelemahan 20% -> Slime Lv1 HP 48

        FutureTask<Void> task = new FutureTask<>(() -> {
            StackPane root = new StackPane();
            Scene scene = new Scene(root, 1280, 720);
            scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
            Stage stage = new Stage();
            stage.setScene(scene);
            Router router = new Router(controller, stage, root);

            // Daftar boss di S10 dari markas harus menampilkan dua Slime terpisah dengan judul dan ID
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

            // Buka S06 untuk Boss #3 lalu mulai battle -> harus langsung melawan Slime #3 ber-HP 48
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

            // Menyerah melalui controller lalu kembali ke S06 yang sesuai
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

        // Tolak ID hilang, ID bukan boss, ID negatif/nol
        assertThrows(IllegalArgumentException.class, () -> controller.startBossBattle(0));
        assertThrows(IllegalArgumentException.class, () -> controller.startBossBattle(-1));
        assertThrows(IllegalArgumentException.class, () -> controller.startBossBattle(daily.getId()));
        assertThrows(IllegalArgumentException.class, () -> controller.startBossBattle(deleted.getId()));
        assertThrows(IllegalArgumentException.class, () -> controller.startBossBattle(999));

        // Daftar kosong aman di S10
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

        // Buat boss nyata, mulai battle -> battle kedua ditolak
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

        // Boss yang sudah kalah ditolak
        assertThrows(IllegalStateException.class, () -> controller.startBossBattle(boss.getId()));

        // Akun kedua dengan ID boss sama terpisah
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
            // 1. Klik Menyerah -> klik CANCEL -> tetap di battle aktif S10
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

            // 2. Klik Menyerah -> klik OK -> HP=1 tersimpan & kembali ke S06 untuk quest yang sama (AFD §4.5)
            fireButtonAndRespondDialog(stage, "#battle-surrender", ButtonType.OK);
            FutureTask<Void> afterConfirm = new FutureTask<>(() -> {
                Router router = (Router) stage.getUserData();
                StackPane root = (StackPane) stage.getScene().getRoot();
                root.applyCss();
                root.layout();
                assertEquals("S06", router.getCurrentScreen());
                assertEquals("Boss Gerbang", ((Label) root.lookup("#quest-detail-title")).getText());
                assertEquals(1, controller.getState().getUser().getCharacter().getHp());

                // 3. Mulai lagi dari Gerbang, kalah/menyerah lewat controller -> tombol battle-back-detail tetap tersedia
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

                // 4. Menang dengan kegagalan simpan -> navigasi & klaim dikunci, retry tetap dapat dijangkau walau pindah layar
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
                    root.applyCss();
                    root.layout();
                }
                assertTrue(controller.isBattleVictorySavePending());
                assertNotNull(root.lookup("#battle-retry-save"));
                assertTrue(((Button) root.lookup("#battle-back")).isDisabled());
                assertTrue(((Button) root.lookup("#battle-back-detail")).isDisabled());
                assertTrue(((Button) root.lookup("#battle-claim")).isDisabled());

                // Pindah ke S04 lalu kembali ke S10 -> layar retry tetap utuh
                router.backToHub();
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
        boolean failNextSave;

        FailOnceRepo(Path folder) {
            this.delegate = new FileDataRepository(folder);
        }

        @Override
        public void save(GameState state) throws IOException {
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Simulasi gagal tulis disk.");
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
}
