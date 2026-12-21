package com.studyquest.ui;

import java.time.LocalDate;
import java.util.List;
import com.studyquest.item.InventoryFullException;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Quest;
import com.studyquest.quest.QuestStatus;
import com.studyquest.quest.Reward;
import com.studyquest.quest.WeeklyQuest;
import com.studyquest.system.GameController;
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
    private static final int MAX_WEAKENING_PERCENT = 40;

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

        Button backToBoard = UiSupport.button("Kembali ke Papan Quest", "quest-detail-back",
                () -> router.show("S05"));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(16, UiSupport.title("Detail Quest"), spacer, backToBoard);
        header.setAlignment(Pos.CENTER_LEFT);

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

        titleLabel.setId("quest-detail-title");
        titleLabel.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");
        titleLabel.setWrapText(true);
        titleLabel.setMinHeight(Region.USE_PREF_SIZE);

        metaLabel.setId("quest-detail-meta");
        metaLabel.setWrapText(true);
        metaLabel.setMinHeight(Region.USE_PREF_SIZE);

        descriptionLabel.setId("quest-detail-description");
        descriptionLabel.setWrapText(true);
        descriptionLabel.setMinHeight(Region.USE_PREF_SIZE);

        rewardLabel.setId("quest-detail-reward");
        rewardLabel.setWrapText(true);
        rewardLabel.setMinHeight(Region.USE_PREF_SIZE);

        bossInfoLabel.setId("quest-detail-boss");
        bossInfoLabel.setWrapText(true);
        bossInfoLabel.setMinHeight(Region.USE_PREF_SIZE);

        recoveryLabel.setId("quest-detail-recovery");
        recoveryLabel.setStyle("-fx-text-fill: #8a4b08; -fx-font-weight: bold;");
        recoveryLabel.setWrapText(true);
        recoveryLabel.setMinHeight(Region.USE_PREF_SIZE);
        recoveryLabel.setVisible(false);
        recoveryLabel.setManaged(false);

        progressLabel.setId("quest-detail-progress");
        statusLabel.setId("quest-detail-status");
        statusLabel.setStyle("-fx-text-fill: #9b1c1c; -fx-font-weight: bold;");
        statusLabel.setWrapText(true);
        statusLabel.setMinHeight(Region.USE_PREF_SIZE);

        VBox detailBody = new VBox(10,
                bannerView, titleLabel, metaLabel, descriptionLabel, rewardLabel,
                bossInfoLabel, recoveryLabel, progressLabel, subTaskBox);
        detailBody.setPadding(new Insets(4, 8, 4, 4));

        ScrollPane bodyScroll = new ScrollPane(detailBody);
        bodyScroll.setId("quest-detail-scroll");
        bodyScroll.setFitToWidth(true);
        VBox.setVgrow(bodyScroll, Priority.ALWAYS);

        actionRow.setAlignment(Pos.CENTER_LEFT);

        sheet.getChildren().addAll(header, bodyScroll, actionRow, statusLabel);
        view.getChildren().add(sheet);
        view.getStyleClass().add("scene-quest-detail");
        SceneBackdrop.install(view, SceneBackdrop.Art.STUDY, true);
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
        statusLabel.setText("");
        recoveryLabel.setText("");
        recoveryLabel.setVisible(false);
        recoveryLabel.setManaged(false);
        bossInfoLabel.setGraphic(null);
        bossInfoLabel.setContentDisplay(ContentDisplay.LEFT);
        subTaskBox.getChildren().clear();
        actionRow.getChildren().clear();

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
            return;
        }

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

        titleLabel.setText(quest.getTitle());
        LocalDate today = controller.currentDate();
        QuestStatus status = quest.getStatus();
        Reward fullReward = quest.calculateReward();
        String statusNote;
        String rewardText;

        if (status == QuestStatus.ACTIVE) {
            long daysLate = quest.getDaysLate(today);
            statusNote = daysLate > 0 ? "  •  Telat " + daysLate + " hari" : "";
            if (daysLate >= 1 && daysLate <= Quest.LATE_MAX_DAYS) {
                Reward latePreview = fullReward.multiply(Quest.REWARD_LATE_MULTIPLIER);
                rewardText = "Reward akademik: " + latePreview.getXp() + " XP, "
                        + latePreview.getGold() + " gold (potongan telat 50%)";
            } else if (daysLate > Quest.LATE_MAX_DAYS) {
                rewardText = "Reward akademik: tidak ada (melewati batas keterlambatan)";
            } else {
                rewardText = "Reward akademik: " + fullReward.getXp() + " XP, "
                        + fullReward.getGold() + " gold";
            }
        } else if (status == QuestStatus.COMPLETED) {
            LocalDate completedAt = quest.getCompletedAt();
            if (completedAt == null) {
                statusNote = "";
                rewardText = "Reward akademik diterima: riwayat tidak tersedia (tanggal selesai tidak tercatat)";
            } else {
                long daysLateAtCompletion = quest.getDaysLate(completedAt);
                if (daysLateAtCompletion >= 1 && daysLateAtCompletion <= Quest.LATE_MAX_DAYS) {
                    Reward lateReceived = fullReward.multiply(Quest.REWARD_LATE_MULTIPLIER);
                    statusNote = "  •  Selesai telat " + daysLateAtCompletion + " hari (" + completedAt + ")";
                    rewardText = "Reward akademik diterima: " + lateReceived.getXp() + " XP, "
                            + lateReceived.getGold() + " gold (potongan telat 50%)";
                } else {
                    statusNote = "  •  Selesai " + completedAt;
                    rewardText = "Reward akademik diterima: " + fullReward.getXp() + " XP, "
                            + fullReward.getGold() + " gold";
                }
            }
        } else {
            statusNote = "";
            rewardText = "Reward akademik: tidak ada (quest gagal)";
        }

        metaLabel.setText("Jenis: " + quest.getType()
                + "  •  Kesulitan: " + quest.getDifficulty()
                + "  •  Deadline: " + quest.getDeadline()
                + "  •  Status: " + status
                + statusNote);
        descriptionLabel.setText(quest.getDescription().isEmpty()
                ? "(Tanpa deskripsi)"
                : quest.getDescription());
        rewardLabel.setText(rewardText);

        if (quest instanceof WeeklyQuest weekly) {
            bossInfoLabel.setVisible(false);
            bossInfoLabel.setManaged(false);
            renderSubTasks(weekly.getId(), weekly.getSubTasks(), weekly.getDoneFlags(),
                    weekly.getSubTaskProgress(), weekly.getStatus() == QuestStatus.ACTIVE);
            Button completeBtn = UiSupport.button("Selesaikan Quest", "quest-detail-complete",
                    () -> handleComplete(weekly.getId()));
            completeBtn.setDisable(weekly.getStatus() != QuestStatus.ACTIVE || !weekly.areAllSubTasksDone());
            actionRow.getChildren().add(completeBtn);
        } else if (quest instanceof BossQuest boss) {
            int weakenPercent = (int) Math.round(boss.getSubTaskProgress() * MAX_WEAKENING_PERCENT);
            bossInfoLabel.setVisible(true);
            bossInfoLabel.setManaged(true);
            String battleRewardStatus;
            if (boss.isBattleStateInconsistent()) {
                battleRewardStatus = "Status reward tidak konsisten";
            } else if (boss.isBattleRewardClaimed()) {
                battleRewardStatus = "Reward battle sudah diklaim";
            } else if (boss.hasPendingBattleReward()) {
                Reward pending = boss.getPendingBattleReward();
                battleRewardStatus = "Reward battle tertunda: " + pending.getXp() + " XP, "
                        + pending.getGold() + " gold"
                        + (pending.getBonusItem() != null ? ", item " + pending.getBonusItem().getName() : "");
                if (pending.getBonusItem() != null) {
                    bossInfoLabel.setGraphic(JournalArt.createItemView(pending.getBonusItem(), 24));
                    bossInfoLabel.setGraphicTextGap(8);
                }
            } else if (boss.isBattleRewardAmbiguous()) {
                battleRewardStatus = "Status klaim reward lama belum dapat dipastikan";
            } else {
                battleRewardStatus = "Belum ada reward battle";
            }
            bossInfoLabel.setText("Boss: " + boss.getBossType().getDisplayName()
                    + "  •  Melemah " + weakenPercent + "% dari maksimal " + MAX_WEAKENING_PERCENT + "%"
                    + "\nTugas akademik: " + (boss.isAcademicDone() ? "Selesai" : "Belum selesai")
                    + "  •  Status battle: " + (boss.isBossDefeated() ? "Boss Dikalahkan" : "Belum Dikalahkan")
                    + "  •  " + battleRewardStatus);

            if (boss.isBattleRewardAmbiguous()) {
                recoveryLabel.setText("Riwayat klaim reward battle dari simpanan lama tidak dapat dipastikan. "
                        + "Data asli dipertahankan tanpa pembayaran otomatis; simpan salinan berkas untuk peninjauan.");
                recoveryLabel.setVisible(true);
                recoveryLabel.setManaged(true);
            } else if (boss.isBattleStateInconsistent()) {
                recoveryLabel.setText("Status battle dan klaim reward tidak konsisten. "
                        + "Data dipertahankan tanpa pembayaran otomatis.");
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
        } else {
            bossInfoLabel.setVisible(false);
            bossInfoLabel.setManaged(false);
            progressLabel.setVisible(false);
            progressLabel.setManaged(false);
            Button completeBtn = UiSupport.button("Selesaikan Quest", "quest-detail-complete",
                    () -> handleComplete(quest.getId()));
            completeBtn.setDisable(quest.getStatus() != QuestStatus.ACTIVE);
            actionRow.getChildren().add(completeBtn);
        }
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
