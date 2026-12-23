package com.studyquest.ui.quest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Quest;
import com.studyquest.quest.QuestManager;
import com.studyquest.quest.QuestStatus;
import com.studyquest.quest.WeeklyQuest;
import com.studyquest.system.GameController;
import com.studyquest.ui.Panel;
import com.studyquest.ui.Router;
import com.studyquest.ui.common.JournalArt;
import com.studyquest.ui.common.SceneBackdrop;
import com.studyquest.ui.common.UiSupport;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Panel S05: Daftar quest, filter jenis/status, urutkan deadline, dan aksi CRUD.
 */
public final class QuestBoardPanel implements Panel {
    private static final double BANNER_COL_WIDTH = 116;
    private static final double TITLE_COL_MIN_WIDTH = 320;
    private static final double TITLE_COL_PREF_WIDTH = 432;
    private static final double TYPE_COL_MIN_WIDTH = 84;
    private static final double TYPE_COL_PREF_WIDTH = 90;
    private static final double TYPE_COL_MAX_WIDTH = 96;
    private static final double DIFF_COL_MIN_WIDTH = 108;
    private static final double DIFF_COL_PREF_WIDTH = 112;
    private static final double DIFF_COL_MAX_WIDTH = 118;
    private static final double DEADLINE_COL_MIN_WIDTH = 114;
    private static final double DEADLINE_COL_PREF_WIDTH = 120;
    private static final double DEADLINE_COL_MAX_WIDTH = 126;
    private static final double STATUS_COL_MIN_WIDTH = 116;
    private static final double STATUS_COL_PREF_WIDTH = 120;
    private static final double STATUS_COL_MAX_WIDTH = 126;
    private static final double PROGRESS_COL_MIN_WIDTH = 86;
    private static final double PROGRESS_COL_PREF_WIDTH = 90;
    private static final double PROGRESS_COL_MAX_WIDTH = 96;

    private final GameController controller;
    private final Router router;

    private final StackPane view = new StackPane();
    private final VBox sheet = new VBox(14);
    private final ComboBox<String> typeFilter = new ComboBox<>();
    private final ComboBox<String> statusFilter = new ComboBox<>();
    private final CheckBox sortByDeadlineCheck = new CheckBox("Urutkan Deadline Terdekat");
    private final TableView<Quest> questTable = new TableView<>();
    private final Label statusLabel = new Label();

    private final Button detailButton;
    private final Button editButton;
    private final Button deleteButton;

    public QuestBoardPanel(GameController controller, Router router) {
        this.controller = controller;
        this.router = router;

        view.setPadding(new Insets(24, 44, 24, 44));
        sheet.getStyleClass().add("paper");
        sheet.setMaxWidth(1160);

        Button addButton = UiSupport.button("Tambah Quest", "quest-add", this::openCreateDialog);
        detailButton = UiSupport.button("Detail", "quest-detail", this::openDetail);
        editButton = UiSupport.button("Ubah", "quest-edit", this::openEditDialog);
        deleteButton = UiSupport.button("Hapus", "quest-delete", this::deleteSelectedQuest);
        Button backButton = UiSupport.button("Kembali ke markas", "quest-back", router::backToHub);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(10, UiSupport.title("Papan Quest"), spacer,
                addButton, detailButton, editButton, deleteButton, backButton);
        header.setAlignment(Pos.CENTER_LEFT);

        typeFilter.setId("quest-filter-type");
        typeFilter.getItems().addAll("Semua", "Daily", "Weekly", "Boss");
        typeFilter.setValue("Semua");
        typeFilter.setOnAction(event -> refresh());

        statusFilter.setId("quest-filter-status");
        statusFilter.getItems().addAll("Semua", "ACTIVE", "COMPLETED", "FAILED");
        statusFilter.setValue("Semua");
        statusFilter.setOnAction(event -> refresh());

        sortByDeadlineCheck.setId("quest-sort-deadline");
        sortByDeadlineCheck.setOnAction(event -> refresh());

        HBox filterBar = new HBox(12,
                new Label("Jenis:"), typeFilter,
                new Label("Status:"), statusFilter,
                sortByDeadlineCheck);
        filterBar.setAlignment(Pos.CENTER_LEFT);

        configureTable();
        VBox.setVgrow(questTable, Priority.ALWAYS);

        statusLabel.setId("quest-board-status");
        statusLabel.setStyle("-fx-text-fill: #9b1c1c; -fx-font-weight: bold;");
        statusLabel.setWrapText(true);

        sheet.getChildren().addAll(header, filterBar, questTable, statusLabel);
        view.getChildren().add(sheet);
        view.getStyleClass().add("scene-quest-board");
        SceneBackdrop.install(view, SceneBackdrop.Art.STUDY, true);
    }

    private void configureTable() {
        questTable.setId("quest-table");
        questTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        questTable.setPlaceholder(new Label("Belum ada quest. Klik Tambah Quest untuk mencatat tugas kuliahmu."));

        TableColumn<Quest, JournalArt.Banner> bannerCol = createBannerColumn();
        TableColumn<Quest, String> titleCol = createTitleColumn();

        TableColumn<Quest, String> typeCol = new TableColumn<>("Jenis");
        typeCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getType()));
        configureFixedRangeColumn(typeCol, TYPE_COL_MIN_WIDTH, TYPE_COL_PREF_WIDTH, TYPE_COL_MAX_WIDTH);

        TableColumn<Quest, String> diffCol = new TableColumn<>("Kesulitan");
        diffCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getDifficulty().name()));
        configureFixedRangeColumn(diffCol, DIFF_COL_MIN_WIDTH, DIFF_COL_PREF_WIDTH, DIFF_COL_MAX_WIDTH);

        TableColumn<Quest, String> deadlineCol = new TableColumn<>("Deadline");
        deadlineCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getDeadline().toString()));
        configureFixedRangeColumn(deadlineCol, DEADLINE_COL_MIN_WIDTH, DEADLINE_COL_PREF_WIDTH, DEADLINE_COL_MAX_WIDTH);

        TableColumn<Quest, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getStatus().name()));
        configureFixedRangeColumn(statusCol, STATUS_COL_MIN_WIDTH, STATUS_COL_PREF_WIDTH, STATUS_COL_MAX_WIDTH);

        TableColumn<Quest, String> progressCol = new TableColumn<>("Progres");
        progressCol.setCellValueFactory(data -> new SimpleStringProperty(formatProgress(data.getValue())));
        configureFixedRangeColumn(progressCol, PROGRESS_COL_MIN_WIDTH, PROGRESS_COL_PREF_WIDTH, PROGRESS_COL_MAX_WIDTH);

        questTable.getColumns().addAll(bannerCol, titleCol, typeCol, diffCol, deadlineCol, statusCol, progressCol);
        configureRowFactory();
        questTable.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> updateActionButtons());
    }

    private TableColumn<Quest, String> createTitleColumn() {
        TableColumn<Quest, String> titleCol = new TableColumn<>("Judul");
        titleCol.setMinWidth(TITLE_COL_MIN_WIDTH);
        titleCol.setPrefWidth(TITLE_COL_PREF_WIDTH);
        titleCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getTitle()));
        titleCol.setCellFactory(col -> new TableCell<>() {
            private final Tooltip fullTitleTooltip = new Tooltip();

            @Override
            protected void updateItem(String title, boolean empty) {
                super.updateItem(title, empty);
                if (empty || title == null) {
                    setText(null);
                    setTooltip(null);
                    return;
                }
                setText(title);
                fullTitleTooltip.setText(title);
                setTooltip(fullTitleTooltip);
            }
        });
        return titleCol;
    }

    private static void configureFixedRangeColumn(
            TableColumn<Quest, ?> column, double minWidth, double prefWidth, double maxWidth) {
        column.setMinWidth(minWidth);
        column.setPrefWidth(prefWidth);
        column.setMaxWidth(maxWidth);
    }

    private TableColumn<Quest, JournalArt.Banner> createBannerColumn() {
        TableColumn<Quest, JournalArt.Banner> bannerCol = new TableColumn<>("Panji");
        bannerCol.setMinWidth(BANNER_COL_WIDTH);
        bannerCol.setPrefWidth(BANNER_COL_WIDTH);
        bannerCol.setMaxWidth(BANNER_COL_WIDTH);
        bannerCol.setSortable(false);
        bannerCol.setResizable(false);
        bannerCol.setCellValueFactory(data -> new ReadOnlyObjectWrapper<>(JournalArt.bannerFor(data.getValue())));
        bannerCol.setCellFactory(col -> new TableCell<>() {
            {
                getStyleClass().add("quest-banner-cell");
                setAlignment(Pos.CENTER);
            }

            @Override
            protected void updateItem(JournalArt.Banner banner, boolean empty) {
                super.updateItem(banner, empty);
                setText(null);
                if (empty || banner == null) {
                    setGraphic(null);
                    setAccessibleText(null);
                    return;
                }
                ImageView bannerIcon = JournalArt.createCompactBannerView(banner, 96, 28);
                setGraphic(bannerIcon);
                setAccessibleText(banner.accessibleLabel());
            }
        });
        return bannerCol;
    }

    private void configureRowFactory() {
        questTable.setRowFactory(table -> {
            TableRow<Quest> row = new TableRow<>() {
                @Override
                protected void updateItem(Quest quest, boolean empty) {
                    super.updateItem(quest, empty);
                    if (empty || quest == null) {
                        setStyle("");
                    } else if (quest.isOverdue(controller.currentDate())) {
                        setStyle("-fx-background-color: #ffe0b2;");
                    } else {
                        setStyle("");
                    }
                }
            };
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    openDetail();
                }
            });
            return row;
        });
    }

    private static String formatProgress(Quest quest) {
        if (quest instanceof WeeklyQuest weekly) {
            return Math.round(weekly.getSubTaskProgress() * 100) + "%";
        }
        if (quest instanceof BossQuest boss) {
            return Math.round(boss.getSubTaskProgress() * 100) + "%";
        }
        return quest.getStatus() == QuestStatus.COMPLETED ? "100%" : "-";
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        statusLabel.setText("");
        if (controller.getState() == null) {
            questTable.getItems().clear();
            updateActionButtons();
            return;
        }
        try {
            controller.processOverdue();
        } catch (RuntimeException exception) {
            statusLabel.setText(exception.getMessage());
        }
        QuestManager manager = controller.getState().getQuestManager();

        List<Quest> source = sortByDeadlineCheck.isSelected()
                ? manager.sortByDeadline()
                : manager.getAllQuests();

        String selectedType = typeFilter.getValue();
        String selectedStatus = statusFilter.getValue();
        List<Quest> filtered = new ArrayList<>();
        for (Quest quest : source) {
            boolean matchesType = "Semua".equals(selectedType) || quest.getType().equalsIgnoreCase(selectedType);
            boolean matchesStatus = "Semua".equals(selectedStatus)
                    || quest.getStatus().name().equals(selectedStatus);
            if (matchesType && matchesStatus) {
                filtered.add(quest);
            }
        }
        questTable.getItems().setAll(filtered);
        questTable.refresh();
        updateActionButtons();
    }

    private void updateActionButtons() {
        Quest selected = questTable.getSelectionModel().getSelectedItem();
        boolean hasSelection = selected != null;
        String deleteBlockedReason = QuestManager.getDeletionBlockedReason(selected);
        detailButton.setDisable(!hasSelection);
        deleteButton.setDisable(!hasSelection || deleteBlockedReason != null);
        editButton.setDisable(!hasSelection || selected.getStatus() != QuestStatus.ACTIVE);
        if (deleteBlockedReason != null) {
            statusLabel.setText(deleteBlockedReason);
        } else if (statusLabel.getText() != null && statusLabel.getText().contains("Boss Quest tidak dapat dihapus")) {
            statusLabel.setText("");
        }
    }

    private void openCreateDialog() {
        Optional<Quest> created = QuestFormDialog.showCreate(controller, view.getScene().getWindow());
        if (created.isPresent()) {
            refresh();
        }
    }

    private void openEditDialog() {
        Quest selected = questTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        Optional<Quest> updated = QuestFormDialog.showEdit(controller, selected, view.getScene().getWindow());
        if (updated.isPresent()) {
            refresh();
        }
    }

    private void openDetail() {
        Quest selected = questTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        router.showQuestDetail(selected.getId());
    }

    private void deleteSelectedQuest() {
        Quest selected = questTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        String blockedReason = QuestManager.getDeletionBlockedReason(selected);
        if (blockedReason != null) {
            statusLabel.setText(blockedReason);
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Yakin ingin menghapus quest \"" + selected.getTitle() + "\"?",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.initOwner(view.getScene().getWindow());
        confirm.setTitle("Konfirmasi Hapus Quest");
        confirm.setHeaderText(null);
        Optional<ButtonType> choice = confirm.showAndWait();
        if (choice.isPresent() && choice.get() == ButtonType.OK) {
            try {
                controller.deleteQuest(selected.getId());
                refresh();
            } catch (RuntimeException exception) {
                statusLabel.setText(exception.getMessage());
            }
        }
    }
}
