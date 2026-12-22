package com.studyquest.ui.quest;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import com.studyquest.MainApp;
import com.studyquest.battle.MonsterType;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Quest;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.TableView;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Router;

/**
 * Uji UI S05/S07 untuk edit quest tanpa mutasi entitas sebelum simpan dan persistensi setelah login ulang (Fix D).
 */
class QuestEditIT {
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
    void invalidEditLeavesActiveEntityUntouchedAndValidEditPersistsToBoardAndReload() throws Exception {
        FileDataRepository repo = new FileDataRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("edituser", "secret123");
        controller.createCharacter("Warrior", "Editor");

        LocalDate today = LocalDate.now();
        BossQuest boss = controller.createBossQuest("Judul Awal", "Deskripsi", today.plusDays(4),
                Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1", "Sub 2"));
        controller.toggleSubTask(boss.getId(), 0);

        // Edit tidak valid tidak memutasi entitas aktif sama sekali
        assertThrows(IllegalArgumentException.class, () -> controller.updateQuest(
                boss.getId(), "Judul Gagal", "Desc baru", today.minusDays(2),
                Difficulty.HARD, MonsterType.GOBLIN, List.of("Sub Baru")));
        BossQuest stillOriginal = (BossQuest) controller.getQuestById(boss.getId());
        assertEquals("Judul Awal", stillOriginal.getTitle());
        assertEquals(Difficulty.MEDIUM, stillOriginal.getDifficulty());
        assertEquals(MonsterType.SLIME, stillOriginal.getBossType());
        assertEquals(List.of("Sub 1", "Sub 2"), stillOriginal.getSubTasks());
        assertEquals(List.of(true, false), stillOriginal.getDoneFlags());

        // Edit valid memperbarui papan S05 dan bertahan sesudah logout/login
        controller.updateQuest(boss.getId(), "Judul Baru", "Deskripsi Baru", today.plusDays(6),
                Difficulty.HARD, MonsterType.GOBLIN, List.of("Sub 2", "Sub 1"));

        FutureTask<Void> task = new FutureTask<>(() -> {
            StackPane root = new StackPane();
            Scene scene = new Scene(root, 1280, 720);
            scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
            Stage stage = new Stage();
            stage.setScene(scene);
            Router router = new Router(controller, stage, root);
            router.show("S05");
            root.applyCss();
            root.layout();

            @SuppressWarnings("unchecked")
            TableView<Quest> table = (TableView<Quest>) root.lookup("#quest-table");
            assertEquals(1, table.getItems().size());
            assertEquals("Judul Baru", table.getItems().getFirst().getTitle());
            stage.close();
            return null;
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);

        controller.logout();
        GameController reopened = new GameController(repo);
        reopened.login("edituser", "secret123");
        BossQuest reloaded = (BossQuest) reopened.getQuestById(boss.getId());
        assertEquals("Judul Baru", reloaded.getTitle());
        assertEquals(List.of("Sub 2", "Sub 1"), reloaded.getSubTasks());
        assertEquals(List.of(false, true), reloaded.getDoneFlags());
    }
}
