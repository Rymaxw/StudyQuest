package com.studyquest.ui.quest;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import com.studyquest.battle.MonsterType;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.DailyQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Quest;
import com.studyquest.quest.WeeklyQuest;
import com.studyquest.system.GameController;
import com.studyquest.ui.common.JournalArt;
import com.studyquest.ui.common.UiSupport;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/**
 * Dialog S07: Formulir untuk menambah atau mengubah quest.
 */
public final class QuestFormDialog {
    private static final double DIALOG_CONTENT_WIDTH = 460;

    private QuestFormDialog() {
    }

    public static Optional<Quest> showCreate(GameController controller, Window owner) {
        return showDialog(controller, null, owner);
    }

    public static Optional<Quest> showEdit(GameController controller, Quest existing, Window owner) {
        return showDialog(controller, existing, owner);
    }

    private static Optional<Quest> showDialog(GameController controller, Quest existing, Window owner) {
        return createDialog(controller, existing, owner, resolveMaxDialogHeight(owner)).showAndWait();
    }

    static double resolveMaxDialogHeight(Window owner) {
        return QuestDialogViewport.resolveMaxDialogHeight(owner);
    }

    private record FormControls(
            ComboBox<String> typeBox,
            TextField titleField,
            TextArea descriptionArea,
            DatePicker deadlinePicker,
            Label dailyDeadlineNote,
            ComboBox<Difficulty> difficultyBox,
            ComboBox<MonsterType> bossBox,
            TextArea subTasksArea,
            Label errorLabel,
            VBox bossSection,
            VBox subTasksSection,
            VBox content
    ) {}

    static Dialog<Quest> createDialog(GameController controller, Quest existing, Window owner, double maxDialogHeight) {
        double safeMaxDialogHeight = QuestDialogViewport.clampMaxDialogHeight(maxDialogHeight);
        double maxViewportHeight = QuestDialogViewport.maxViewportHeight(safeMaxDialogHeight);

        Dialog<Quest> dialog = new Dialog<>();
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setTitle(existing != null ? "Ubah Quest" : "Tambah Quest");
        dialog.setHeaderText(null);
        dialog.setResizable(true);

        ButtonType saveType = new ButtonType("Simpan", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("Batal", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType, cancelType);
        dialog.getDialogPane().getStyleClass().add("quest-journal");

        FormControls controls = buildFormControls(controller);
        ScrollPane scrollPane = QuestDialogViewport.buildScrollPane(
                controls.content(), DIALOG_CONTENT_WIDTH, maxViewportHeight);

        VBox wrapper = new VBox(8, scrollPane, controls.errorLabel());
        VBox.setVgrow(scrollPane, Priority.ALWAYS);
        wrapper.setPrefWidth(DIALOG_CONTENT_WIDTH + 24);
        dialog.getDialogPane().setContent(wrapper);
        dialog.getDialogPane().setMaxHeight(safeMaxDialogHeight);

        Runnable resizeDialog = () -> QuestDialogViewport.resizeDialogToContent(
                dialog, scrollPane, controls.content(), DIALOG_CONTENT_WIDTH, safeMaxDialogHeight, maxViewportHeight);
        Runnable syncVisibility = () -> {
            updateSectionVisibility(controls);
            resizeDialog.run();
        };

        QuestDialogViewport.installFocusAutoScroll(dialog, scrollPane, controls.content());
        controls.typeBox().setOnAction(event -> syncVisibility.run());
        populateInitialValues(existing, controls);
        syncVisibility.run();
        dialog.setOnShown(event -> Platform.runLater(resizeDialog));
        bindSaveAction(dialog, saveType, cancelType, controller, existing, controls, resizeDialog);

        return dialog;
    }

    private static FormControls buildFormControls(GameController controller) {
        ComboBox<String> typeBox = new ComboBox<>();
        typeBox.setId("quest-form-type");
        typeBox.getItems().addAll("Daily", "Weekly", "Boss");
        typeBox.setMaxWidth(Double.MAX_VALUE);

        TextField titleField = new TextField();
        titleField.setId("quest-form-title");
        titleField.setPromptText("Judul quest (1-100 karakter)");

        TextArea descriptionArea = new TextArea();
        descriptionArea.setId("quest-form-description");
        descriptionArea.setPromptText("Deskripsi tugas (opsional)");
        descriptionArea.setPrefRowCount(3);
        descriptionArea.setWrapText(true);

        DatePicker deadlinePicker = new DatePicker(controller.currentDate().plusDays(7));
        deadlinePicker.setId("quest-form-deadline");
        deadlinePicker.setMaxWidth(Double.MAX_VALUE);
        Label dailyDeadlineNote = new Label("Deadline Daily quest otomatis mengikuti hari ini.");
        dailyDeadlineNote.setWrapText(true);

        ComboBox<Difficulty> difficultyBox = new ComboBox<>();
        difficultyBox.setId("quest-form-difficulty");
        difficultyBox.getItems().addAll(Difficulty.values());
        difficultyBox.setValue(Difficulty.MEDIUM);
        difficultyBox.setMaxWidth(Double.MAX_VALUE);

        ComboBox<MonsterType> bossBox = new ComboBox<>();
        bossBox.setId("quest-form-boss");
        bossBox.getItems().addAll(MonsterType.values());
        bossBox.setValue(MonsterType.SLIME);
        bossBox.setMaxWidth(Double.MAX_VALUE);
        bossBox.setCellFactory(lv -> createBossOptionCell());
        bossBox.setButtonCell(createBossOptionCell());

        TextArea subTasksArea = new TextArea();
        subTasksArea.setId("quest-form-subtasks");
        subTasksArea.setPromptText("Satu sub-tugas per baris (minimal 1 untuk Weekly dan Boss)");
        subTasksArea.setPrefRowCount(4);
        subTasksArea.setWrapText(true);

        Label errorLabel = new Label();
        errorLabel.setId("quest-form-error");
        errorLabel.setStyle("-fx-text-fill: #9b1c1c; -fx-font-weight: bold;");
        errorLabel.setWrapText(true);
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);

        VBox deadlineBox = new VBox(6, new Label("Deadline"), deadlinePicker, dailyDeadlineNote);
        VBox bossSection = new VBox(6, new Label("Jenis Boss"), bossBox);
        VBox subTasksSection = new VBox(6, new Label("Sub-tugas (satu baris per item)"), subTasksArea);

        VBox content = new VBox(10,
                new VBox(6, new Label("Jenis Quest"), typeBox),
                UiSupport.field("Judul Quest", titleField),
                new VBox(6, new Label("Deskripsi"), descriptionArea),
                deadlineBox,
                new VBox(6, new Label("Tingkat Kesulitan"), difficultyBox),
                bossSection,
                subTasksSection);
        content.setPadding(new Insets(12));
        content.setPrefWidth(DIALOG_CONTENT_WIDTH);

        return new FormControls(
                typeBox, titleField, descriptionArea, deadlinePicker, dailyDeadlineNote,
                difficultyBox, bossBox, subTasksArea, errorLabel, bossSection, subTasksSection, content);
    }

    private static void updateSectionVisibility(FormControls controls) {
        String selected = controls.typeBox().getValue();
        boolean isDaily = "Daily".equals(selected);
        boolean isBoss = "Boss".equals(selected);

        controls.deadlinePicker().setVisible(!isDaily);
        controls.deadlinePicker().setManaged(!isDaily);
        controls.dailyDeadlineNote().setVisible(isDaily);
        controls.dailyDeadlineNote().setManaged(isDaily);

        controls.bossSection().setVisible(isBoss);
        controls.bossSection().setManaged(isBoss);

        controls.subTasksSection().setVisible(!isDaily);
        controls.subTasksSection().setManaged(!isDaily);
    }

    private static void populateInitialValues(Quest existing, FormControls controls) {
        if (existing == null) {
            controls.typeBox().setValue("Daily");
            return;
        }
        controls.typeBox().setValue(existing.getType());
        controls.typeBox().setDisable(true);
        controls.titleField().setText(existing.getTitle());
        controls.descriptionArea().setText(existing.getDescription());
        controls.deadlinePicker().setValue(existing.getDeadline());
        controls.difficultyBox().setValue(existing.getDifficulty());
        if (existing instanceof WeeklyQuest weekly) {
            controls.subTasksArea().setText(String.join("\n", weekly.getSubTasks()));
        } else if (existing instanceof BossQuest boss) {
            controls.bossBox().setValue(boss.getBossType());
            controls.bossBox().setDisable(boss.isBossDefeated());
            controls.subTasksArea().setText(String.join("\n", boss.getSubTasks()));
        }
    }

    private static void bindSaveAction(
            Dialog<Quest> dialog,
            ButtonType saveType,
            ButtonType cancelType,
            GameController controller,
            Quest existing,
            FormControls controls,
            Runnable resizeDialog
    ) {
        final Quest[] resultHolder = new Quest[1];
        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveType);
        saveButton.setId("quest-form-save");
        Button cancelButton = (Button) dialog.getDialogPane().lookupButton(cancelType);
        if (cancelButton != null) {
            cancelButton.setId("quest-form-cancel");
        }
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            controls.errorLabel().setText("");
            controls.errorLabel().setVisible(false);
            controls.errorLabel().setManaged(false);
            try {
                Quest saved = saveQuest(controller, existing, controls.typeBox().getValue(),
                        controls.titleField().getText(), controls.descriptionArea().getText(),
                        controls.deadlinePicker().getValue(), controls.difficultyBox().getValue(),
                        controls.bossBox().getValue(), parseSubTasks(controls.subTasksArea().getText()));
                resultHolder[0] = saved;
            } catch (RuntimeException exception) {
                controls.errorLabel().setText(exception.getMessage());
                controls.errorLabel().setVisible(true);
                controls.errorLabel().setManaged(true);
                resizeDialog.run();
                event.consume();
            }
        });

        dialog.setResultConverter(buttonType -> buttonType == saveType ? resultHolder[0] : null);
    }

    private static ListCell<MonsterType> createBossOptionCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(MonsterType type, boolean empty) {
                super.updateItem(type, empty);
                if (empty || type == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                ImageView thumb = JournalArt.createCompactBannerView(JournalArt.bannerFor(type), 48, 14);
                setText(type.name());
                setGraphic(thumb);
                setGraphicTextGap(thumb != null ? 8 : 0);
            }
        };
    }

    private static Quest saveQuest(GameController controller, Quest existing, String type,
            String title, String description, LocalDate deadline, Difficulty difficulty,
            MonsterType bossType, List<String> subTasks) {
        if (existing == null) {
            if ("Boss".equals(type)) {
                return controller.createBossQuest(title, description, deadline, difficulty, bossType, subTasks);
            }
            return controller.createQuest(type, title, description, deadline, difficulty, subTasks);
        }

        MonsterType targetBossType = existing instanceof BossQuest boss
                ? (boss.isBossDefeated() ? boss.getBossType() : bossType)
                : null;
        return controller.updateQuest(
                existing.getId(),
                title,
                description,
                existing instanceof DailyQuest ? existing.getDeadline() : deadline,
                difficulty,
                targetBossType,
                existing instanceof DailyQuest ? null : subTasks);
    }

    private static List<String> parseSubTasks(String rawText) {
        List<String> lines = new ArrayList<>();
        if (rawText == null || rawText.isBlank()) {
            return lines;
        }
        for (String line : rawText.split("\\R")) {
            if (!line.strip().isEmpty()) {
                lines.add(line.strip());
            }
        }
        return lines;
    }
}
