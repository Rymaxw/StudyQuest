package com.studyquest.ui.quest;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import com.studyquest.MainApp;
import com.studyquest.quest.DailyQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Quest;
import com.studyquest.quest.QuestStatus;
import com.studyquest.quest.WeeklyQuest;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Router;

/**
 * Uji UI S05/S06/S12 melewati pergantian hari dengan Clock terkendali tanpa mengubah jam OS (Fix F).
 */
class QuestRolloverIT {
    private static final ZoneId ZONE = ZoneId.of("Asia/Jakarta");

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
    void boardDetailAndStatsReflectRolloverAfterMidnightWithoutRelogin() throws Exception {
        MutableClock clock = new MutableClock(LocalDateTime.of(2026, 12, 10, 23, 59));
        FileDataRepository repo = new FileDataRepository(folder);
        GameController controller = new GameController(repo, clock);
        controller.register("uiroll", "secret123");
        controller.createCharacter("Warrior", "RollUI");

        DailyQuest daily = (DailyQuest) controller.createQuest("Daily", "Daily Harian", "",
                null, Difficulty.EASY, null);
        WeeklyQuest weekly = (WeeklyQuest) controller.createQuest("Weekly", "Weekly Deadline Hari Ini", "",
                LocalDate.of(2026, 12, 10), Difficulty.EASY, List.of("Sub 1"));
        controller.completeQuest(daily.getId());
        assertEquals(1, controller.getStats().getCurrentStreak());

        FutureTask<Void> task = new FutureTask<>(() -> {
            StackPane root = new StackPane();
            Scene scene = new Scene(root, 1280, 720);
            scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
            Stage stage = new Stage();
            stage.setScene(scene);
            Router router = new Router(controller, stage, root);

            // Buka S05 pada 23:59
            router.show("S05");
            root.applyCss();
            root.layout();

            // Majukan clock ke 00:01 keesokan hari dan kembali/refresh S05
            clock.set(LocalDateTime.of(2026, 12, 11, 0, 1));
            router.show("S05");
            root.applyCss();
            root.layout();

            @SuppressWarnings("unchecked")
            TableView<Quest> table = (TableView<Quest>) root.lookup("#quest-table");
            assertEquals(2, table.getItems().size());
            assertEquals(QuestStatus.ACTIVE, controller.getQuestById(daily.getId()).getStatus());
            assertEquals(0, controller.getStats().getCurrentStreak());

            // Hapus weekly sesudah tengah malam dan cek S12 -> streak 0
            controller.deleteQuest(weekly.getId());
            router.show("S12");
            root.applyCss();
            root.layout();
            assertEquals("0 tugas", ((Label) root.lookup("#stats-streak")).getText());

            // Selesaikan Daily di hari baru -> S12 menampilkan streak 1
            controller.completeQuest(daily.getId());
            router.show("S12");
            root.applyCss();
            root.layout();
            assertEquals("1 tugas", ((Label) root.lookup("#stats-streak")).getText());

            stage.close();
            return null;
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);

        // Login ulang -> streak 1 tetap tersimpan
        controller.logout();
        GameController reopened = new GameController(repo, clock);
        reopened.login("uiroll", "secret123");
        assertEquals(1, reopened.getStats().getCurrentStreak());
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
