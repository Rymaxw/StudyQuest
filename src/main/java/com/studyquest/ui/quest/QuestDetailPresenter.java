package com.studyquest.ui.quest;

import java.time.LocalDate;
import com.studyquest.battle.Monster;
import com.studyquest.item.Item;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Quest;
import com.studyquest.quest.QuestStatus;
import com.studyquest.quest.Reward;

/** Presenter murni (bebas JavaFX) untuk ringkasan reward dan status boss pada QuestDetailPanel (S06). */
final class QuestDetailPresenter {
    private static final int MAX_WEAKENING_PERCENT = (int) Math.round(Monster.MAX_WEAKENING * 100);

    record RewardPresentation(String titleText, String metaText, String descriptionText, String rewardText) {}

    record BossPresentation(String infoText, String recoveryText, Item pendingRewardItem) {}

    private QuestDetailPresenter() {
    }

    static RewardPresentation presentReward(Quest quest, LocalDate today) {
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

        String metaText = "Jenis: " + quest.getType()
                + "  •  Kesulitan: " + quest.getDifficulty()
                + "  •  Deadline: " + quest.getDeadline()
                + "  •  Status: " + status
                + statusNote;
        String descriptionText = quest.getDescription().isEmpty()
                ? "(Tanpa deskripsi)"
                : quest.getDescription();
        return new RewardPresentation(quest.getTitle(), metaText, descriptionText, rewardText);
    }

    static BossPresentation presentBoss(BossQuest boss) {
        int weakenPercent = (int) Math.round(boss.getSubTaskProgress() * MAX_WEAKENING_PERCENT);
        Item pendingItem = null;
        String battleRewardStatus;
        if (boss.isBattleStateInconsistent()) {
            battleRewardStatus = "Status reward tidak konsisten";
        } else if (boss.isBattleRewardClaimed()) {
            battleRewardStatus = "Reward battle sudah diklaim";
        } else if (boss.hasPendingBattleReward()) {
            Reward pending = boss.getPendingBattleReward();
            pendingItem = pending.getBonusItem();
            battleRewardStatus = "Reward battle tertunda: " + pending.getXp() + " XP, "
                    + pending.getGold() + " gold"
                    + (pendingItem != null ? ", item " + pendingItem.getName() : "");
        } else if (boss.isBattleRewardAmbiguous()) {
            battleRewardStatus = "Status klaim reward lama belum dapat dipastikan";
        } else {
            battleRewardStatus = "Belum ada reward battle";
        }

        String infoText = "Boss: " + boss.getBossType().getDisplayName()
                + "  •  Melemah " + weakenPercent + "% dari maksimal " + MAX_WEAKENING_PERCENT + "%"
                + "\nTugas akademik: " + (boss.isAcademicDone() ? "Selesai" : "Belum selesai")
                + "  •  Status battle: " + (boss.isBossDefeated() ? "Boss Dikalahkan" : "Belum Dikalahkan")
                + "  •  " + battleRewardStatus;

        String recoveryText = null;
        if (boss.isBattleRewardAmbiguous()) {
            recoveryText = "Riwayat klaim reward battle dari simpanan lama tidak dapat dipastikan. "
                    + "Data asli dipertahankan tanpa pembayaran otomatis; simpan salinan berkas untuk peninjauan.";
        } else if (boss.isBattleStateInconsistent()) {
            recoveryText = "Status battle dan klaim reward tidak konsisten. "
                    + "Data dipertahankan tanpa pembayaran otomatis.";
        }
        return new BossPresentation(infoText, recoveryText, pendingItem);
    }
}
