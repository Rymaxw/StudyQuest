package com.studyquest.ui.quest;

import java.time.LocalDate;
import java.util.List;
import com.studyquest.item.InventoryFullException;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Quest;
import com.studyquest.quest.QuestStatus;
import com.studyquest.quest.Reward;
import com.studyquest.quest.WeeklyQuest;
import com.studyquest.system.GameController;
import com.studyquest.ui.Panel;
import com.studyquest.ui.Router;
import com.studyquest.ui.common.JournalArt;
import com.studyquest.ui.common.RewardSummary;
import com.studyquest.ui.common.SceneBackdrop;
import com.studyquest.ui.common.UiSupport;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Panel S06: Detail quest, daftar sub-tugas, indikator pelemahan boss, dan penyelesaian quest.
 */
public final class QuestDetailPanel implements Panel {
    private final GameController controller;
    private final Router router;
    private final StackPane view = new StackPane();
    private final VBox sheet = new VBox(14);
    private final ImageView bannerView = new ImageView();
    private final Label titleLabel = new Label();
    private final Label metaLabel = new Label();
    private final Label descriptionLabel = new Label();
    private final Label rewardLabel = new Label();
    private final Label bossInfoLabel = new Label();
    private final Label recoveryLabel = new Label();
    private final VBox subTaskBox = new VBox(8);
    private final Label progressLabel = new Label();
    private final HBox actionRow = new HBox(10);
    private final Label statusLabel = new Label();

    private int currentQuestId = -1;

    public QuestDetailPanel(GameController controller, Router router) {
        this.controller = controller;
        this.router = router;

        view.setPadding(new Insets(24, 44, 24, 44));
        sheet.getStyleClass().add("paper");
        sheet.setMaxWidth(980);

        HBox header = buildHeader();
        configureLabels();
        ScrollPane bodyScroll = buildBodyScroll();
        actionRow.setAlignment(Pos.CENTER_LEFT);

        sheet.getChildren().addAll(header, bodyScroll, actionRow, statusLabel);
        view.getChildren().add(sheet);
        view.getStyleClass().add("scene-quest-detail");
        SceneBackdrop.install(view, SceneBackdrop.Art.STUDY, true);
    }

    private HBox buildHeader() {
        Button backToBoard = UiSupport.button("Kembali ke Papan Quest", "quest-detail-back",
                () -> router.show("S05"));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(16, UiSupport.title("Detail Quest"), spacer, backToBoard);
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    private void configureLabels() {
        bannerView.setId("quest-detail-banner");
        bannerView.getStyleClass().add("quest-banner");
        bannerView.setFitWidth(JournalArt.BANNER_WIDE_W);
        bannerView.setFitHeight(JournalArt.BANNER_WIDE_H);
        bannerView.setPreserveRatio(true);
        bannerView.setSmooth(false);
        bannerView.setMouseTransparent(true);
        bannerView.setFocusTraversable(false);
        bannerView.setVisible(false);
        bannerView.setManaged(false);

        configureWrappingLabel(titleLabel, "quest-detail-title");
        titleLabel.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");
        configureWrappingLabel(metaLabel, "quest-detail-meta");
        configureWrappingLabel(descriptionLabel, "quest-detail-description");
        configureWrappingLabel(rewardLabel, "quest-detail-reward");
        configureWrappingLabel(bossInfoLabel, "quest-detail-boss");

        configureWrappingLabel(recoveryLabel, "quest-detail-recovery");
        recoveryLabel.setStyle("-fx-text-fill: #8a4b08; -fx-font-weight: bold;");
        recoveryLabel.setVisible(false);
        recoveryLabel.setManaged(false);

        progressLabel.setId("quest-detail-progress");
        configureWrappingLabel(statusLabel, "quest-detail-status");
        statusLabel.setStyle("-fx-text-fill: #9b1c1c; -fx-font-weight: bold;");
    }

    private static void configureWrappingLabel(Label label, String id) {
        label.setId(id);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
    }

    private ScrollPane buildBodyScroll() {
        VBox detailBody = new VBox(10,
                bannerView, titleLabel, metaLabel, descriptionLabel, rewardLabel,
                bossInfoLabel, recoveryLabel, progressLabel, subTaskBox);
        detailBody.setPadding(new Insets(4, 8, 4, 4));

        ScrollPane bodyScroll = new ScrollPane(detailBody);
        bodyScroll.setId("quest-detail-scroll");
        bodyScroll.setFitToWidth(true);
        VBox.setVgrow(bodyScroll, Priority.ALWAYS);
        return bodyScroll;
    }

    public void setQuestId(int questId) {
        this.currentQuestId = questId;
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        resetTransientViews();

        if (controller.getState() != null) {
            try {
                controller.processOverdue();
            } catch (RuntimeException exception) {
                statusLabel.setText(exception.getMessage());
            }
        }

        Quest quest = controller.getState() != null && currentQuestId >= 0
                ? controller.getQuestById(currentQuestId)
                : null;
        if (quest == null) {
            renderEmptyQuestState();
            return;
        }

        renderBanner(quest);
        renderRewardSummary(quest, controller.currentDate());

        if (quest instanceof WeeklyQuest weekly) {
            renderWeeklyActions(weekly);
        } else if (quest instanceof BossQuest boss) {
            renderBossSection(boss);
        } else {
            renderDailyActions(quest);
        }
    }

    private void resetTransientViews() {
        statusLabel.setText("");
        recoveryLabel.setText("");
        recoveryLabel.setVisible(false);
        recoveryLabel.setManaged(false);
        bossInfoLabel.setGraphic(null);
        bossInfoLabel.setContentDisplay(ContentDisplay.LEFT);
        subTaskBox.getChildren().clear();
        actionRow.getChildren().clear();
    }

    private void renderEmptyQuestState() {
        bannerView.setImage(null);
        bannerView.setVisible(false);
        bannerView.setManaged(false);
        titleLabel.setText("Quest tidak ditemukan");
        metaLabel.setText("");
        descriptionLabel.setText("Pilih quest dari Papan Quest terlebih dahulu.");
        rewardLabel.setText("");
        bossInfoLabel.setVisible(false);
        bossInfoLabel.setManaged(false);
        progressLabel.setVisible(false);
        progressLabel.setManaged(false);
    }

    private void renderBanner(Quest quest) {
        JournalArt.Banner banner = JournalArt.bannerFor(quest);
        Image bannerImage = JournalArt.bannerWideImage(banner);
        if (bannerImage != null) {
            bannerView.setImage(bannerImage);
            bannerView.setAccessibleText(banner.accessibleLabel());
            bannerView.setVisible(true);
            bannerView.setManaged(true);
        } else {
            bannerView.setImage(null);
            bannerView.setAccessibleText(null);
            bannerView.setVisible(false);
            bannerView.setManaged(false);
        }
    }

    private void renderRewardSummary(Quest quest, LocalDate today) {
        QuestDetailPresenter.RewardPresentation presentation = QuestDetailPresenter.presentReward(quest, today);
        titleLabel.setText(presentation.titleText());
        metaLabel.setText(presentation.metaText());
        descriptionLabel.setText(presentation.descriptionText());
        rewardLabel.setText(presentation.rewardText());
    }

    private void renderWeeklyActions(WeeklyQuest weekly) {
        bossInfoLabel.setVisible(false);
        bossInfoLabel.setManaged(false);
        renderSubTasks(weekly.getId(), weekly.getSubTasks(), weekly.getDoneFlags(),
                weekly.getSubTaskProgress(), weekly.getStatus() == QuestStatus.ACTIVE);
        Button completeBtn = UiSupport.button("Selesaikan Quest", "quest-detail-complete",
                () -> handleComplete(weekly.getId()));
        completeBtn.setDisable(weekly.getStatus() != QuestStatus.ACTIVE || !weekly.areAllSubTasksDone());
        actionRow.getChildren().add(completeBtn);
    }

    private void renderBossSection(BossQuest boss) {
        QuestDetailPresenter.BossPresentation presentation = QuestDetailPresenter.presentBoss(boss);
        bossInfoLabel.setVisible(true);
        bossInfoLabel.setManaged(true);
        if (presentation.pendingRewardItem() != null) {
            bossInfoLabel.setGraphic(JournalArt.createItemView(presentation.pendingRewardItem(), 24));
            bossInfoLabel.setGraphicTextGap(8);
        }
        bossInfoLabel.setText(presentation.infoText());

        if (presentation.recoveryText() != null) {
            recoveryLabel.setText(presentation.recoveryText());
            recoveryLabel.setVisible(true);
            recoveryLabel.setManaged(true);
        }

        renderSubTasks(boss.getId(), boss.getSubTasks(), boss.getDoneFlags(),
                boss.getSubTaskProgress(), boss.getStatus() == QuestStatus.ACTIVE);

        Button academicBtn = UiSupport.button("Tandai Tugas Selesai", "quest-detail-complete",
                () -> handleComplete(boss.getId()));
        academicBtn.setDisable(boss.getStatus() != QuestStatus.ACTIVE
                || boss.isAcademicDone()
                || !boss.areAllSubTasksDone());

        Button battleBtn = UiSupport.button("Mulai Battle", "quest-detail-battle",
                () -> router.showBossBattle(boss.getId()));
        battleBtn.setDisable(boss.isBossDefeated() || boss.isBattleStateInconsistent());

        actionRow.getChildren().addAll(academicBtn, battleBtn);

        if (boss.hasPendingBattleReward()) {
            Button claimBtn = UiSupport.button("Klaim Reward Battle", "quest-detail-claim",
                    () -> handleClaimBossReward(boss.getId()));
            actionRow.getChildren().add(claimBtn);
        }
    }

    private void renderDailyActions(Quest quest) {
        bossInfoLabel.setVisible(false);
        bossInfoLabel.setManaged(false);
        progressLabel.setVisible(false);
        progressLabel.setManaged(false);
        Button completeBtn = UiSupport.button("Selesaikan Quest", "quest-detail-complete",
                () -> handleComplete(quest.getId()));
        completeBtn.setDisable(quest.getStatus() != QuestStatus.ACTIVE);
        actionRow.getChildren().add(completeBtn);
    }

    private void renderSubTasks(int questId, List<String> subTasks, List<Boolean> doneFlags,
            double progress, boolean editable) {
        progressLabel.setVisible(true);
        progressLabel.setManaged(true);
        int doneCount = 0;
        for (Boolean done : doneFlags) {
            if (Boolean.TRUE.equals(done)) {
                doneCount++;
            }
        }
        int percent = (int) Math.round(progress * 100);
        progressLabel.setText("Sub-tugas (" + doneCount + "/" + subTasks.size() + " — " + percent + "%)");

        for (int i = 0; i < subTasks.size(); i++) {
            final int index = i;
            CheckBox checkBox = new CheckBox(subTasks.get(i));
            checkBox.setId("quest-subtask-" + i);
            checkBox.setSelected(Boolean.TRUE.equals(doneFlags.get(i)));
            checkBox.setDisable(!editable);
            checkBox.setOnAction(event -> {
                try {
                    controller.toggleSubTask(questId, index);
                    refresh();
                } catch (RuntimeException exception) {
                    refresh();
                    statusLabel.setText(exception.getMessage());
                }
            });
            subTaskBox.getChildren().add(checkBox);
        }
    }

    private void handleComplete(int questId) {
        try {
            RewardSummary.Snapshot before = RewardSummary.Snapshot.capture(
                    controller.getState().getUser().getCharacter());
            Reward reward = controller.completeQuest(questId);
            String summary = RewardSummary.format(before, controller.getState().getUser().getCharacter(), reward);
            refresh();
            router.inform("Quest Selesai", summary);
        } catch (RuntimeException exception) {
            statusLabel.setText(exception.getMessage());
        }
    }

    private void handleClaimBossReward(int questId) {
        try {
            RewardSummary.Snapshot before = RewardSummary.Snapshot.capture(
                    controller.getState().getUser().getCharacter());
            Reward reward = controller.claimBossReward(questId);
            String summary = RewardSummary.format(before, controller.getState().getUser().getCharacter(), reward);
            refresh();
            router.inform("Reward Boss Diterima", summary);
        } catch (InventoryFullException exception) {
            statusLabel.setText("Kosongkan 1 slot tas terlebih dahulu sebelum mengklaim reward.");
        } catch (RuntimeException exception) {
            statusLabel.setText(exception.getMessage());
        }
    }
}
