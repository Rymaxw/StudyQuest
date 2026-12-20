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
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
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
    private final Label titleLabel = new Label();
    private final Label metaLabel = new Label();
    private final Label descriptionLabel = new Label();
    private final Label rewardLabel = new Label();
    private final Label bossInfoLabel = new Label();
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

        titleLabel.setId("quest-detail-title");
        titleLabel.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");
        titleLabel.setWrapText(true);

        metaLabel.setId("quest-detail-meta");
        metaLabel.setWrapText(true);

        descriptionLabel.setId("quest-detail-description");
        descriptionLabel.setWrapText(true);

        rewardLabel.setId("quest-detail-reward");
        rewardLabel.setWrapText(true);

        bossInfoLabel.setId("quest-detail-boss");
        bossInfoLabel.setWrapText(true);

        progressLabel.setId("quest-detail-progress");
        statusLabel.setId("quest-detail-status");
        statusLabel.setStyle("-fx-text-fill: #9b1c1c; -fx-font-weight: bold;");
        statusLabel.setWrapText(true);

        ScrollPane subTaskScroll = new ScrollPane(subTaskBox);
        subTaskScroll.setFitToWidth(true);
        subTaskScroll.setPrefHeight(200);
        VBox.setVgrow(subTaskScroll, Priority.ALWAYS);

        actionRow.setAlignment(Pos.CENTER_LEFT);

        sheet.getChildren().addAll(header, titleLabel, metaLabel, descriptionLabel, rewardLabel,
                bossInfoLabel, progressLabel, subTaskScroll, actionRow, statusLabel);
        view.getChildren().add(sheet);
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
        subTaskBox.getChildren().clear();
        actionRow.getChildren().clear();

        Quest quest = controller.getState() != null && currentQuestId >= 0
                ? controller.getQuestById(currentQuestId)
                : null;
        if (quest == null) {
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

        titleLabel.setText(quest.getTitle());
        long daysLate = quest.getDaysLate(LocalDate.now());
        String lateNote = daysLate > 0 ? "  •  Telat " + daysLate + " hari" : "";
        metaLabel.setText("Jenis: " + quest.getType()
                + "  •  Kesulitan: " + quest.getDifficulty()
                + "  •  Deadline: " + quest.getDeadline()
                + "  •  Status: " + quest.getStatus()
                + lateNote);
        descriptionLabel.setText(quest.getDescription().isEmpty()
                ? "(Tanpa deskripsi)"
                : quest.getDescription());

        Reward fullReward = quest.calculateReward();
        Reward actualPreview = daysLate >= 1 && daysLate <= Quest.LATE_MAX_DAYS
                ? fullReward.multiply(Quest.REWARD_LATE_MULTIPLIER)
                : fullReward;
        rewardLabel.setText("Reward akademik: " + actualPreview.getXp() + " XP, "
                + actualPreview.getGold() + " gold"
                + (daysLate >= 1 && daysLate <= Quest.LATE_MAX_DAYS ? " (potongan telat 50%)" : ""));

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
            bossInfoLabel.setText("Boss: " + boss.getBossType().getDisplayName()
                    + "  •  Melemah " + weakenPercent + "% dari maksimal " + MAX_WEAKENING_PERCENT + "%"
                    + "\nTugas akademik: " + (boss.isAcademicDone() ? "Selesai" : "Belum selesai")
                    + "  •  Status battle: " + (boss.isBossDefeated() ? "Boss Dikalahkan" : "Belum Dikalahkan"));

            renderSubTasks(boss.getId(), boss.getSubTasks(), boss.getDoneFlags(),
                    boss.getSubTaskProgress(), boss.getStatus() == QuestStatus.ACTIVE);

            Button academicBtn = UiSupport.button("Tandai Tugas Selesai", "quest-detail-complete",
                    () -> handleComplete(boss.getId()));
            academicBtn.setDisable(boss.getStatus() != QuestStatus.ACTIVE
                    || boss.isAcademicDone()
                    || !boss.areAllSubTasksDone());

            Button battleBtn = UiSupport.button("Mulai Battle", "quest-detail-battle",
                    () -> router.show("S10"));
            battleBtn.setDisable(boss.isBossDefeated());

            actionRow.getChildren().addAll(academicBtn, battleBtn);

            if (boss.isBossDefeated() && !boss.isBattleRewardClaimed()) {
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
                    statusLabel.setText(exception.getMessage());
                    refresh();
                }
            });
            subTaskBox.getChildren().add(checkBox);
        }
    }

    private void handleComplete(int questId) {
        try {
            Reward reward = controller.completeQuest(questId);
            refresh();
            router.inform("Quest Selesai", "Quest selesai! +" + reward.getXp()
                    + " XP, +" + reward.getGold() + " gold.");
        } catch (RuntimeException exception) {
            statusLabel.setText(exception.getMessage());
        }
    }

    private void handleClaimBossReward(int questId) {
        try {
            Reward reward = controller.claimBossReward(questId);
            refresh();
            router.inform("Reward Boss Diterima", "Hadiah battle diterima: +" + reward.getXp()
                    + " XP, +" + reward.getGold() + " gold.");
        } catch (InventoryFullException exception) {
            statusLabel.setText("Kosongkan 1 slot tas terlebih dahulu sebelum mengklaim reward.");
        } catch (RuntimeException exception) {
            statusLabel.setText(exception.getMessage());
        }
    }
}
