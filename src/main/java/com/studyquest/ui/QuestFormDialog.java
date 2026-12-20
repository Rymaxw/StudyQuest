package com.studyquest.ui;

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
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/**
 * Dialog S07: Formulir untuk menambah atau mengubah quest.
 */
public final class QuestFormDialog {
    private QuestFormDialog() {
    }

    public static Optional<Quest> showCreate(GameController controller, Window owner) {
        return showDialog(controller, null, owner);
    }

    public static Optional<Quest> showEdit(GameController controller, Quest existing, Window owner) {
        return showDialog(controller, existing, owner);
    }

    private static Optional<Quest> showDialog(GameController controller, Quest existing, Window owner) {
        boolean editMode = existing != null;
        Dialog<Quest> dialog = new Dialog<>();
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setTitle(editMode ? "Ubah Quest" : "Tambah Quest");
        dialog.setHeaderText(null);

        ButtonType saveType = new ButtonType("Simpan", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("Batal", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType, cancelType);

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

        DatePicker deadlinePicker = new DatePicker(LocalDate.now().plusDays(7));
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

        TextArea subTasksArea = new TextArea();
        subTasksArea.setId("quest-form-subtasks");
        subTasksArea.setPromptText("Satu sub-tugas per baris (minimal 1 untuk Weekly dan Boss)");
        subTasksArea.setPrefRowCount(4);
        subTasksArea.setWrapText(true);

        Label errorLabel = new Label();
        errorLabel.setId("quest-form-error");
        errorLabel.setStyle("-fx-text-fill: #9b1c1c; -fx-font-weight: bold;");
        errorLabel.setWrapText(true);

        VBox deadlineBox = new VBox(6, new Label("Deadline"), deadlinePicker, dailyDeadlineNote);
        VBox bossSection = new VBox(6, new Label("Jenis Boss"), bossBox);
        VBox subTasksSection = new VBox(6, new Label("Sub-tugas (satu baris per item)"), subTasksArea);

        Runnable syncVisibility = () -> {
            String selected = typeBox.getValue();
            boolean isDaily = "Daily".equals(selected);
            boolean isBoss = "Boss".equals(selected);

            deadlinePicker.setVisible(!isDaily);
            deadlinePicker.setManaged(!isDaily);
            dailyDeadlineNote.setVisible(isDaily);
            dailyDeadlineNote.setManaged(isDaily);

            bossSection.setVisible(isBoss);
            bossSection.setManaged(isBoss);

            subTasksSection.setVisible(!isDaily);
            subTasksSection.setManaged(!isDaily);
        };

        typeBox.setOnAction(event -> syncVisibility.run());

        if (editMode) {
            typeBox.setValue(existing.getType());
            typeBox.setDisable(true);
            titleField.setText(existing.getTitle());
            descriptionArea.setText(existing.getDescription());
            deadlinePicker.setValue(existing.getDeadline());
            difficultyBox.setValue(existing.getDifficulty());
            if (existing instanceof WeeklyQuest weekly) {
                subTasksArea.setText(String.join("\n", weekly.getSubTasks()));
            } else if (existing instanceof BossQuest boss) {
                bossBox.setValue(boss.getBossType());
                bossBox.setDisable(boss.isBossDefeated());
                subTasksArea.setText(String.join("\n", boss.getSubTasks()));
            }
        } else {
            typeBox.setValue("Daily");
        }
        syncVisibility.run();

        VBox content = new VBox(10,
                new VBox(6, new Label("Jenis Quest"), typeBox),
                UiSupport.field("Judul Quest", titleField),
                new VBox(6, new Label("Deskripsi"), descriptionArea),
                deadlineBox,
                new VBox(6, new Label("Tingkat Kesulitan"), difficultyBox),
                bossSection,
                subTasksSection,
                errorLabel);
        content.setPadding(new Insets(12));
        content.setPrefWidth(460);
        dialog.getDialogPane().setContent(content);

        final Quest[] resultHolder = new Quest[1];
        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveType);
        saveButton.setId("quest-form-save");
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            errorLabel.setText("");
            try {
                Quest saved = saveQuest(controller, existing, typeBox.getValue(), titleField.getText(),
                        descriptionArea.getText(), deadlinePicker.getValue(), difficultyBox.getValue(),
                        bossBox.getValue(), parseSubTasks(subTasksArea.getText()));
                resultHolder[0] = saved;
            } catch (RuntimeException exception) {
                errorLabel.setText(exception.getMessage());
                event.consume();
            }
        });

        dialog.setResultConverter(buttonType -> buttonType == saveType ? resultHolder[0] : null);
        return dialog.showAndWait();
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

        validateEditInputs(existing, title, deadline, difficulty, subTasks);
        existing.setTitle(title);
        existing.setDescription(description);
        existing.setDifficulty(difficulty);
        if (!(existing instanceof DailyQuest)) {
            existing.setDeadline(deadline);
        }
        if (existing instanceof WeeklyQuest weekly) {
            weekly.setSubTasks(subTasks);
        } else if (existing instanceof BossQuest boss) {
            boss.setSubTasks(subTasks);
            if (!boss.isBossDefeated()) {
                boss.setBossType(bossType);
            }
        }
        controller.updateQuest(existing);
        return existing;
    }

    private static void validateEditInputs(Quest existing, String title, LocalDate deadline,
            Difficulty difficulty, List<String> subTasks) {
        if (title == null || title.strip().isEmpty() || title.strip().length() > Quest.MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("Judul quest harus 1 sampai 100 karakter.");
        }
        if (difficulty == null) {
            throw new IllegalArgumentException("Tingkat kesulitan wajib diisi.");
        }
        if (!(existing instanceof DailyQuest)) {
            if (deadline == null) {
                throw new IllegalArgumentException("Deadline quest wajib diisi.");
            }
            if (deadline.isBefore(existing.getCreatedAt())) {
                throw new IllegalArgumentException("Deadline tidak boleh sebelum tanggal pembuatan.");
            }
            if (subTasks.isEmpty()) {
                throw new IllegalArgumentException("Minimal harus ada 1 sub-tugas.");
            }
        }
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
