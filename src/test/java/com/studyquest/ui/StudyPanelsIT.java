package com.studyquest.ui;

import static org.junit.jupiter.api.Assertions.*;

import com.studyquest.MainApp;
import com.studyquest.system.EventType;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameEvent;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.chart.BarChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Jalankan dengan mvn -Dtest=StudyPanelsIT test dalam proses JavaFX tersendiri.
 * ModuleOneUiTest menghentikan platform JavaFX setelah pengujiannya selesai.
 */
class StudyPanelsIT {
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
    void hubOpensBothPanelsAndRefreshesAfterEventsAndLogin() throws Exception {
        var controller = new GameController(new FileDataRepository(folder));
        controller.register("student", "sample");
        controller.createCharacter("Warrior", "Pelajar");
        var task = new FutureTask<Void>(() -> {
            var root = new StackPane();
            var scene = new Scene(root, 1280, 720);
            scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
            var stage = new Stage();
            stage.setScene(scene);
            var router = new Router(controller, stage, root);
            // Pendaftaran di Router produksi milik Modul 1.
            router.registerPanel("S11", new AchievementPanel(controller, router));
            router.registerPanel("S12", new StatsPanel(controller, router));
            router.backToHub();

            click(root, "object-S12");
            assertEquals("S12", router.getCurrentScreen());
            assertEquals("Belum ada", text(root, "stats-rate"));
            assertEquals("0", text(root, "stats-xp"));
            checkChart(root, 0);
            click(root, "stats-back");
            assertEquals("S04", router.getCurrentScreen());

            var tracker = controller.getState().getTracker();
            LocalDate today = LocalDate.now();
            tracker.onEvent(new GameEvent(EventType.QUEST_COMPLETED, 30, today, true));
            tracker.onEvent(new GameEvent(EventType.QUEST_FAILED, 0, today, false));
            click(root, "object-S11");
            assertEquals("S11", router.getCurrentScreen());
            assertEquals("1 dari 8 terbuka", text(root, "achievement-summary"));
            assertEquals(8, root.lookupAll(".badge").size());
            assertEquals(1, root.lookupAll(".earned").size());
            var bar = (ProgressBar) root.lookup("#achievement-QC_10 .progress-bar");
            assertEquals(0.1, bar.getProgress());
            click(root, "achievement-back");
            assertEquals("S04", router.getCurrentScreen());

            controller.logout();
            controller.login("student", "sample");
            click(root, "object-S12");
            assertEquals("50%", text(root, "stats-rate"));
            assertEquals("1 tugas", text(root, "stats-streak"));
            assertEquals("30", text(root, "stats-xp"));
            checkChart(root, 30);
            click(root, "stats-back");
            controller.logout();
            controller.register("second", "sample");
            controller.createCharacter("Mage", "Baru");
            router.backToHub();
            click(root, "object-S11");
            assertEquals("0 dari 8 terbuka", text(root, "achievement-summary"));
            click(root, "achievement-back");
            click(root, "object-S12");
            checkChart(root, 0);
            assertEquals("0", text(root, "stats-xp"));
            stage.close();
            return null;
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);
    }

    private void click(StackPane root, String id) {
        ((Button) root.lookup("#" + id)).fire();
        root.applyCss();
        root.layout();
        assertTrue(root.getLayoutBounds().getWidth() <= 1280);
        assertTrue(root.getLayoutBounds().getHeight() <= 720);
    }

    private String text(StackPane root, String id) {
        return ((Label) root.lookup("#" + id)).getText();
    }

    private void checkChart(StackPane root, int expectedXp) {
        var chart = (BarChart<?, ?>) root.lookup("#weekly-xp");
        assertFalse(chart.getAnimated());
        assertEquals(1, chart.getData().size());
        var data = chart.getData().getFirst().getData();
        assertEquals(7, data.size());
        assertEquals(expectedXp, data.getLast().getYValue());
    }
}
