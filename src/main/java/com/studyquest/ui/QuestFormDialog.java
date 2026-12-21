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
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.event.ActionEvent;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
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
import javafx.stage.Screen;
import javafx.stage.Window;

/**
 * Dialog S07: Formulir untuk menambah atau mengubah quest.
 */
public final class QuestFormDialog {
    private static final double DIALOG_CONTENT_WIDTH = 460;
    private static final double MAX_DIALOG_HEIGHT_CAP = 640;
    private static final double SCREEN_HEIGHT_MARGIN = 80;
    private static final double DIALOG_CHROME_RESERVE = 170;
    private static final double MIN_VIEWPORT_HEIGHT = 240;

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
        Screen screen = Screen.getPrimary();
        if (owner != null && owner.isShowing()) {
            List<Screen> screens = Screen.getScreensForRectangle(
                    owner.getX(), owner.getY(),
                    Math.max(1, owner.getWidth()), Math.max(1, owner.getHeight()));
            if (!screens.isEmpty()) {
                screen = screens.getFirst();
            }
        }
        double visualHeight = screen != null ? screen.getVisualBounds().getHeight() : 720.0;
        return Math.min(MAX_DIALOG_HEIGHT_CAP, Math.max(460.0, visualHeight - SCREEN_HEIGHT_MARGIN));
    }

    static Dialog<Quest> createDialog(GameController controller, Quest existing, Window owner, double maxDialogHeight) {
        boolean editMode = existing != null;
        double safeMaxDialogHeight = Math.min(MAX_DIALOG_HEIGHT_CAP, Math.max(460.0, maxDialogHeight));
        double maxViewportHeight = Math.max(MIN_VIEWPORT_HEIGHT, safeMaxDialogHeight - DIALOG_CHROME_RESERVE);

        Dialog<Quest> dialog = new Dialog<>();
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setTitle(editMode ? "Ubah Quest" : "Tambah Quest");
        dialog.setHeaderText(null);
        dialog.setResizable(true);

        ButtonType saveType = new ButtonType("Simpan", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("Batal", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType, cancelType);
        dialog.getDialogPane().getStyleClass().add("quest-journal");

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

        ScrollPane scrollPane = new ScrollPane(content);
        scrollPane.setId("quest-form-scroll");
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollPane.setFocusTraversable(false);
        scrollPane.setPrefWidth(DIALOG_CONTENT_WIDTH + 24);
        scrollPane.setMaxHeight(maxViewportHeight);

        VBox wrapper = new VBox(8, scrollPane, errorLabel);
        VBox.setVgrow(scrollPane, Priority.ALWAYS);
        wrapper.setPrefWidth(DIALOG_CONTENT_WIDTH + 24);
        dialog.getDialogPane().setContent(wrapper);
        dialog.getDialogPane().setMaxHeight(safeMaxDialogHeight);

        Runnable resizeDialog = () -> {
            content.applyCss();
            content.layout();
            double prefContentH = content.prefHeight(DIALOG_CONTENT_WIDTH);
            double viewportH = Math.min(maxViewportHeight, Math.max(MIN_VIEWPORT_HEIGHT, prefContentH + 8));
            scrollPane.setPrefViewportHeight(viewportH);
            scrollPane.setMaxHeight(maxViewportHeight);
            if (dialog.getDialogPane().getScene() != null
                    && dialog.getDialogPane().getScene().getWindow() != null) {
                dialog.getDialogPane().applyCss();
                dialog.getDialogPane().layout();
                Window window = dialog.getDialogPane().getScene().getWindow();
                window.sizeToScene();
                if (window.getHeight() > safeMaxDialogHeight) {
                    window.setHeight(safeMaxDialogHeight);
                }
            }
        };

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

            resizeDialog.run();
        };

        ChangeListener<Node> focusOwnerListener = (obs, prevOwner, nextOwner) -> {
            if (nextOwner != null && isDescendantOf(nextOwner, content)) {
                scrollNodeIntoView(scrollPane, content, nextOwner);
            }
        };
        Scene initialScene = dialog.getDialogPane().getScene();
        if (initialScene != null) {
            initialScene.focusOwnerProperty().addListener(focusOwnerListener);
        }
        dialog.getDialogPane().sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (oldScene != null) {
                oldScene.focusOwnerProperty().removeListener(focusOwnerListener);
            }
            if (newScene != null) {
                newScene.focusOwnerProperty().addListener(focusOwnerListener);
            }
        });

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
        dialog.setOnShown(event -> Platform.runLater(resizeDialog));

        final Quest[] resultHolder = new Quest[1];
        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveType);
        saveButton.setId("quest-form-save");
        Button cancelButton = (Button) dialog.getDialogPane().lookupButton(cancelType);
        if (cancelButton != null) {
            cancelButton.setId("quest-form-cancel");
        }
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            errorLabel.setText("");
            errorLabel.setVisible(false);
            errorLabel.setManaged(false);
            try {
                Quest saved = saveQuest(controller, existing, typeBox.getValue(), titleField.getText(),
                        descriptionArea.getText(), deadlinePicker.getValue(), difficultyBox.getValue(),
                        bossBox.getValue(), parseSubTasks(subTasksArea.getText()));
                resultHolder[0] = saved;
            } catch (RuntimeException exception) {
                errorLabel.setText(exception.getMessage());
                errorLabel.setVisible(true);
                errorLabel.setManaged(true);
                resizeDialog.run();
                event.consume();
            }
        });

        dialog.setResultConverter(buttonType -> buttonType == saveType ? resultHolder[0] : null);
        return dialog;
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

    private static boolean isDescendantOf(Node node, Node ancestor) {
        Node current = node;
        while (current != null) {
            if (current == ancestor) {
                return true;
            }
            current = current.getParent();
        }
        return false;
    }

    private static void scrollNodeIntoView(ScrollPane scrollPane, VBox content, Node node) {
        scrollPane.applyCss();
        scrollPane.layout();
        double contentHeight = content.getBoundsInLocal().getHeight();
        double viewportHeight = scrollPane.getViewportBounds().getHeight();
        if (contentHeight <= viewportHeight || viewportHeight <= 0) {
            return;
        }
        Bounds nodeBounds = content.sceneToLocal(node.localToScene(node.getBoundsInLocal()));
        if (nodeBounds == null) {
            return;
        }
        double scrollableRange = contentHeight - viewportHeight;
        double currentTop = scrollPane.getVvalue() * scrollableRange;
        double currentBottom = currentTop + viewportHeight;
        if (nodeBounds.getMinY() < currentTop) {
            scrollPane.setVvalue(Math.max(0.0, (nodeBounds.getMinY() - 8) / scrollableRange));
        } else if (nodeBounds.getMaxY() > currentBottom) {
            scrollPane.setVvalue(Math.min(1.0, (nodeBounds.getMaxY() + 8 - viewportHeight) / scrollableRange));
        }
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
