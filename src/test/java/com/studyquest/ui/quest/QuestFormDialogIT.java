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
import com.studyquest.quest.DailyQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Quest;
import com.studyquest.quest.WeeklyQuest;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuestFormDialogIT {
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
    void createBossScrollsFits720PreservesInputsFollowsFocusAndKeepsErrorAndActionsReachable() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("s07create", "secret123");
        controller.createCharacter("Warrior", "FormTester");

        Stage owner = fx(Stage::new);
        try {
            fx(() -> {
                Scene ownerScene = new Scene(new StackPane(), 1280, 720);
                ownerScene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                owner.setScene(ownerScene);
                owner.show();

                Dialog<Quest> dialog = QuestFormDialog.createDialog(controller, null, owner, 640.0);
                DialogPane pane = dialog.getDialogPane();
                pane.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                dialog.show();
                pane.applyCss();
                pane.layout();

                ScrollPane scroll = (ScrollPane) pane.lookup("#quest-form-scroll");
                assertNotNull(scroll, "Form S07 harus dibungkus ScrollPane");
                assertTrue(scroll.isFitToWidth());
                assertEquals(ScrollPane.ScrollBarPolicy.NEVER, scroll.getHbarPolicy());
                assertEquals(ScrollPane.ScrollBarPolicy.AS_NEEDED, scroll.getVbarPolicy());
                assertFalse(scroll.isFocusTraversable(), "ScrollPane tidak boleh menjebak Tab");

                @SuppressWarnings("unchecked")
                ComboBox<String> typeBox = (ComboBox<String>) pane.lookup("#quest-form-type");
                TextField titleField = (TextField) pane.lookup("#quest-form-title");
                TextArea descArea = (TextArea) pane.lookup("#quest-form-description");
                TextArea subTasksArea = (TextArea) pane.lookup("#quest-form-subtasks");
                Label errorLabel = (Label) pane.lookup("#quest-form-error");
                Button saveBtn = (Button) pane.lookup("#quest-form-save");
                Button cancelBtn = (Button) pane.lookup("#quest-form-cancel");

                assertEquals("Daily", typeBox.getValue());
                titleField.setText("Tubes PBO");
                descArea.setText("Implementasi dan QA");

                selectType(typeBox, "Weekly");
                pane.applyCss();
                pane.layout();
                subTasksArea.setText("Desain\nImplementasi");

                selectType(typeBox, "Boss");
                pane.applyCss();
                pane.layout();
                assertEquals("Tubes PBO", titleField.getText());
                assertEquals("Implementasi dan QA", descArea.getText());
                assertEquals("Desain\nImplementasi", subTasksArea.getText());

                selectType(typeBox, "Daily");
                selectType(typeBox, "Boss");
                pane.applyCss();
                pane.layout();
                assertEquals("Tubes PBO", titleField.getText());
                assertEquals("Desain\nImplementasi", subTasksArea.getText());

                Window dialogWindow = pane.getScene().getWindow();
                assertTrue(dialogWindow.getHeight() <= 640.5,
                        "Tinggi dialog Boss harus <= 640px agar muat di layar 720px: " + dialogWindow.getHeight());
                assertButtonsWithinScene(pane, saveBtn, cancelBtn, "Boss mode");

                scroll.setVvalue(0.0);
                subTasksArea.requestFocus();
                pane.applyCss();
                pane.layout();
                assertTrue(scroll.getVvalue() > 0.0,
                        "Fokus ke Sub-tugas harus menggulir ScrollPane agar field terlihat");
                double scrolledDownV = scroll.getVvalue();
                typeBox.requestFocus();
                pane.applyCss();
                pane.layout();
                assertTrue(scroll.getVvalue() < scrolledDownV,
                        "Fokus kembali ke Jenis Quest harus menggulir ScrollPane naik");

                subTasksArea.setText("");
                saveBtn.fire();
                pane.applyCss();
                pane.layout();
                assertTrue(errorLabel.isVisible() && !errorLabel.getText().isBlank(),
                        "Error validasi sub-tugas kosong harus tampil");
                assertTrue(dialogWindow.getHeight() <= 640.5,
                        "Tinggi dialog saat error harus tetap <= 640px: " + dialogWindow.getHeight());
                assertWithinScene(pane, errorLabel, "Error label");
                assertButtonsWithinScene(pane, saveBtn, cancelBtn, "Boss validation error");

                subTasksArea.setText("Bab 1\nBab 2");
                saveBtn.fire();
                assertEquals(1, controller.getQuests().size());
                Quest created = controller.getQuests().getFirst();
                assertInstanceOf(BossQuest.class, created);
                assertEquals("Tubes PBO", created.getTitle());
                assertEquals(List.of("Bab 1", "Bab 2"), ((BossQuest) created).getSubTasks());
                dialog.close();
                return null;
            });
        } finally {
            fx(() -> {
                owner.hide();
                return null;
            });
        }
    }

    @Test
    void editModeWorksForDailyWeeklyAndBossWithReachableActions() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("s07edit", "secret123");
        controller.createCharacter("Mage", "EditTester");
        LocalDate today = controller.currentDate();
        DailyQuest daily = (DailyQuest) controller.createQuest("Daily", "Baca Modul", "Ringkas",
                null, Difficulty.EASY, null);
        WeeklyQuest weekly = (WeeklyQuest) controller.createQuest("Weekly", "Latihan", "Soal",
                today.plusDays(5), Difficulty.MEDIUM, List.of("Nomor 1"));
        BossQuest boss = controller.createBossQuest("Proyek Akhir", "Presentasi",
                today.plusDays(7), Difficulty.HARD, MonsterType.DRAGON, List.of("Slide", "Demo"));

        Stage owner = fx(Stage::new);
        try {
            fx(() -> {
                Scene ownerScene = new Scene(new StackPane(), 1280, 720);
                ownerScene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                owner.setScene(ownerScene);
                owner.show();

                for (Quest q : List.of(daily, weekly, boss)) {
                    Dialog<Quest> dialog = QuestFormDialog.createDialog(controller, q, owner, 640.0);
                    DialogPane pane = dialog.getDialogPane();
                    pane.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                    dialog.show();
                    pane.applyCss();
                    pane.layout();

                    @SuppressWarnings("unchecked")
                    ComboBox<String> typeBox = (ComboBox<String>) pane.lookup("#quest-form-type");
                    Button saveBtn = (Button) pane.lookup("#quest-form-save");
                    Button cancelBtn = (Button) pane.lookup("#quest-form-cancel");

                    assertTrue(typeBox.isDisabled(), "Jenis quest tidak boleh diubah pada mode edit");
                    assertEquals(q.getType(), typeBox.getValue());
                    assertTrue(pane.getScene().getWindow().getHeight() <= 640.5,
                            "Edit dialog " + q.getType() + " melebihi 640px");
                    assertButtonsWithinScene(pane, saveBtn, cancelBtn, "Edit " + q.getType());

                    ((TextField) pane.lookup("#quest-form-title")).setText(q.getTitle() + " Revisi");
                    saveBtn.fire();
                    assertEquals(q.getTitle() + " Revisi", controller.getQuestById(q.getId()).getTitle());
                    dialog.close();
                }
                return null;
            });
        } finally {
            fx(() -> {
                owner.hide();
                return null;
            });
        }
    }

    private static void selectType(ComboBox<String> typeBox, String value) {
        typeBox.setValue(value);
        typeBox.fireEvent(new ActionEvent());
    }

    private static void assertButtonsWithinScene(DialogPane pane, Button saveBtn, Button cancelBtn, String ctx) {
        assertNotNull(saveBtn, ctx + " save button null");
        assertNotNull(cancelBtn, ctx + " cancel button null");
        assertWithinScene(pane, saveBtn, ctx + " Simpan");
        assertWithinScene(pane, cancelBtn, ctx + " Batal");
    }

    private static void assertWithinScene(DialogPane pane, Node node, String label) {
        Scene scene = pane.getScene();
        Bounds b = node.localToScene(node.getBoundsInLocal());
        assertNotNull(b, label + " bounds null");
        assertTrue(b.getMinY() >= 0 && b.getMaxY() <= scene.getHeight() + 1.0,
                label + " terpotong vertikal: " + b + " dalam scene height " + scene.getHeight());
        assertTrue(b.getMinX() >= 0 && b.getMaxX() <= scene.getWidth() + 1.0,
                label + " terpotong horizontal: " + b + " dalam scene width " + scene.getWidth());
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(15, TimeUnit.SECONDS);
    }
}
