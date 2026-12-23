package com.studyquest.ui.quest;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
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
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Router;
import com.studyquest.ui.common.JournalArt;

class QuestBannerIT {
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
    void questBoardAndDetailRenderAllFiveBannersAndRefreshWhenBossMonsterChanges() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("qbanner", "secret123");
        controller.createCharacter("Warrior", "BannerHero");
        LocalDate due = controller.currentDate().plusDays(3);

        Quest daily = controller.createQuest("Daily", "Latihan Harian", "", null, Difficulty.EASY, null);
        Quest weekly = controller.createQuest("Weekly", "Tugas Mingguan", "", due, Difficulty.MEDIUM, List.of("Sub 1"));
        BossQuest slimeBoss = controller.createBossQuest("Judul Sama", "Deskripsi",
                due, Difficulty.HARD, MonsterType.SLIME, List.of("Sub 1"));
        BossQuest goblinBoss = controller.createBossQuest("Judul Sama", "Deskripsi 2",
                due, Difficulty.HARD, MonsterType.GOBLIN, List.of("Sub 1"));
        BossQuest dragonBoss = controller.createBossQuest("Boss Akhir", "Deskripsi 3",
                due, Difficulty.EXTREME, MonsterType.DRAGON, List.of("Sub 1"));

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.show("S05");
                stage.setX(-2000);
                stage.setY(-2000);
                stage.show();
                root.applyCss();
                root.layout();
                return r;
            });

            fx(() -> {
                @SuppressWarnings("unchecked")
                TableView<Quest> table = (TableView<Quest>) root.lookup("#quest-table");
                assertEquals(7, table.getColumns().size(), "Table must have Panji + 6 original columns");
                assertEquals("Panji", table.getColumns().getFirst().getText());
                long renderedBanners = table.lookupAll(".quest-banner-cell").stream()
                        .filter(TableCell.class::isInstance)
                        .map(TableCell.class::cast)
                        .filter(c -> !c.isEmpty() && c.getGraphic() instanceof ImageView iv && iv.getImage() != null)
                        .count();
                assertEquals(5, renderedBanners, "All 5 quests must display compact banners in S05");
                return null;
            });

            controller.updateQuest(slimeBoss.getId(), "Judul Sama", "Deskripsi", due, Difficulty.HARD,
                    MonsterType.DRAGON, List.of("Sub 1"));
            fx(() -> {
                router.show("S05");
                root.applyCss();
                root.layout();
                router.showQuestDetail(slimeBoss.getId());
                root.applyCss();
                root.layout();
                ImageView detailBanner = (ImageView) root.lookup("#quest-detail-banner");
                assertNotNull(detailBanner);
                assertTrue(detailBanner.isVisible());
                assertSame(JournalArt.bannerWideImage(JournalArt.Banner.DRAGON), detailBanner.getImage(),
                        "Edited BossQuest must display Dragon wide banner in S06");

                router.showQuestDetail(daily.getId());
                root.applyCss();
                root.layout();
                assertSame(JournalArt.bannerWideImage(JournalArt.Banner.DAILY), detailBanner.getImage());

                router.showQuestDetail(weekly.getId());
                root.applyCss();
                root.layout();
                assertSame(JournalArt.bannerWideImage(JournalArt.Banner.WEEKLY), detailBanner.getImage());

                router.showQuestDetail(goblinBoss.getId());
                root.applyCss();
                root.layout();
                assertSame(JournalArt.bannerWideImage(JournalArt.Banner.GOBLIN), detailBanner.getImage());
                return null;
            });
            assertNotNull(dragonBoss);
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void questBoardTitleColumnDisplaysTypicalTitlesWithoutTruncationAndFits1280x720() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("qtitlefit", "secret123");
        controller.createCharacter("Warrior", "LayoutHero");
        LocalDate due = controller.currentDate().plusDays(4);

        String qa152Title = "Proyek Refactor Modul";
        String mediumTitle = "Implementasi Modul Manajemen Quest PBO";
        String longTitle = "Evaluasi Integrasi Lengkap Sistem Gamifikasi Tugas Kuliah StudyQuest Versi Release Candidate";

        Quest q1 = controller.createQuest("Weekly", qa152Title, "", due, Difficulty.HARD, List.of("Sub 1"));
        controller.toggleSubTask(q1.getId(), 0);
        controller.completeQuest(q1.getId());
        controller.createQuest("Weekly", mediumTitle, "", due.plusDays(1), Difficulty.EXTREME, List.of("Sub 1"));
        controller.createBossQuest(longTitle, "Deskripsi panjang", due.plusDays(2),
                Difficulty.EXTREME, MonsterType.DRAGON, List.of("Sub 1"));

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router router = new Router(controller, stage, root);
                router.show("S05");
                stage.setX(-2000);
                stage.setY(-2000);
                stage.show();
                root.applyCss();
                root.layout();
                return null;
            });

            fx(() -> {
                @SuppressWarnings("unchecked")
                TableView<Quest> table = (TableView<Quest>) root.lookup("#quest-table");
                assertNotNull(table);
                assertEquals(7, table.getColumns().size());
                assertEquals(
                        List.of("Panji", "Judul", "Jenis", "Kesulitan", "Deadline", "Status", "Progres"),
                        table.getColumns().stream().map(TableColumn::getText).toList()
                );

                TableColumn<Quest, ?> titleCol = table.getColumns().get(1);
                assertTrue(titleCol.getWidth() >= 400.0,
                        "Kolom Judul harus cukup lebar (>= 400px), aktual: " + titleCol.getWidth());

                double totalColWidth = table.getColumns().stream().mapToDouble(TableColumn::getWidth).sum();
                assertTrue(totalColWidth <= table.getWidth() + 2.0,
                        "Total lebar kolom melebihi lebar tabel: " + totalColWidth + " vs " + table.getWidth());

                Bounds tableBounds = table.localToScene(table.getLayoutBounds());
                assertTrue(tableBounds.getMinX() >= -1.0 && tableBounds.getMaxX() <= 1281.0,
                        "Tabel keluar batas horizontal 1280px: " + tableBounds);
                assertTrue(tableBounds.getMinY() >= -1.0 && tableBounds.getMaxY() <= 721.0,
                        "Tabel keluar batas vertikal 720px: " + tableBounds);

                List<TableCell<?, ?>> titleCells = new ArrayList<>();
                for (Node node : table.lookupAll(".table-cell")) {
                    if (node instanceof TableCell<?, ?> cell && !cell.isEmpty() && cell.getTableColumn() == titleCol) {
                        titleCells.add(cell);
                    }
                }
                assertEquals(3, titleCells.size());

                TableCell<?, ?> qa152Cell = titleCells.stream()
                        .filter(c -> qa152Title.equals(c.getText()))
                        .findFirst()
                        .orElseThrow();
                assertCellNotTruncated(qa152Cell, qa152Title);

                TableCell<?, ?> mediumCell = titleCells.stream()
                        .filter(c -> mediumTitle.equals(c.getText()))
                        .findFirst()
                        .orElseThrow();
                assertCellNotTruncated(mediumCell, mediumTitle);

                TableCell<?, ?> longCell = titleCells.stream()
                        .filter(c -> longTitle.equals(c.getText()))
                        .findFirst()
                        .orElseThrow();
                assertNotNull(longCell.getTooltip(), "Judul panjang harus memiliki Tooltip judul utuh");
                assertEquals(longTitle, longCell.getTooltip().getText());
                return null;
            });
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    private static void assertCellNotTruncated(TableCell<?, ?> cell, String expectedTitle) {
        Node textNode = cell.lookup(".text");
        assertInstanceOf(Text.class, textNode, "Node teks sel Judul tidak ditemukan");
        String rendered = ((Text) textNode).getText();
        assertEquals(expectedTitle, rendered,
                "Judul quest tidak boleh terpotong elipsis di S05; terender: " + rendered);
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(15, TimeUnit.SECONDS);
    }
}
