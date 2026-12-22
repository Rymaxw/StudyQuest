package com.studyquest.ui.quest;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import com.studyquest.MainApp;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.WeeklyQuest;
import com.studyquest.system.DataRepository;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Router;

/**
 * Uji UI S06 saat gagal simpan toggle sub-tugas: pesan error tetap terlihat dan checkbox kembali ke keadaan awal (Fix E).
 */
class QuestSaveFailureIT {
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
    void failedToggleSaveShowsErrorMessageAndRevertsCheckBoxThenRetrySucceeds() throws Exception {
        FailOnceRepository repo = new FailOnceRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("uifail", "secret123");
        controller.createCharacter("Warrior", "UI");

        WeeklyQuest weekly = (WeeklyQuest) controller.createQuest("Weekly", "Tugas UI", "",
                LocalDate.now().plusDays(4), Difficulty.EASY, List.of("Sub A", "Sub B"));

        FutureTask<Void> task = new FutureTask<>(() -> {
            StackPane root = new StackPane();
            Scene scene = new Scene(root, 1280, 720);
            scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
            Stage stage = new Stage();
            stage.setScene(scene);
            Router router = new Router(controller, stage, root);

            router.showQuestDetail(weekly.getId());
            root.applyCss();
            root.layout();

            repo.failNextSave = true;
            CheckBox sub0 = (CheckBox) root.lookup("#quest-subtask-0");
            assertNotNull(sub0);
            assertFalse(sub0.isSelected());
            sub0.fire();
            root.applyCss();
            root.layout();

            // Pesan gagal simpan harus tetap tampil (tidak terhapus oleh refresh) dan checkbox kembali tidak tercentang
            Label status = (Label) root.lookup("#quest-detail-status");
            assertFalse(status.getText().isBlank(), "Pesan kesalahan gagal simpan harus terlihat di S06");
            CheckBox sub0AfterFail = (CheckBox) root.lookup("#quest-subtask-0");
            assertFalse(sub0AfterFail.isSelected(), "Checkbox harus kembali ke posisi awal sesudah gagal simpan");

            // Coba klik lagi sekarang berhasil
            sub0AfterFail.fire();
            root.applyCss();
            root.layout();
            CheckBox sub0AfterRetry = (CheckBox) root.lookup("#quest-subtask-0");
            assertTrue(sub0AfterRetry.isSelected());
            assertEquals("", ((Label) root.lookup("#quest-detail-status")).getText());

            stage.close();
            return null;
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);
    }

    private static final class FailOnceRepository implements DataRepository {
        private final FileDataRepository delegate;
        boolean failNextSave;

        FailOnceRepository(Path folder) {
            this.delegate = new FileDataRepository(folder);
        }

        @Override
        public void save(GameState state) throws IOException {
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Gagal simpan sementara.");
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
