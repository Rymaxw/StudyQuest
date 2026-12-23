package com.studyquest.quest;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import com.studyquest.battle.MonsterType;

public class BossQuest extends Quest {
    private static final long serialVersionUID = 1L;

    public static final double BOSS_REWARD_MULTIPLIER = 4.0;
    private static final String EMPTY_SUBTASKS_MESSAGE = "Boss quest wajib memiliki minimal 1 sub-tugas.";

    private MonsterType bossType;
    private final List<String> subTasks;
    private final List<Boolean> doneFlags;
    private boolean academicDone;
    private boolean bossDefeated;
    private boolean battleRewardClaimed;
    private Reward pendingBattleReward;
    private boolean overduePenaltyApplied;
    private boolean failedPenaltyApplied;

    public BossQuest(int id, String title, String description, LocalDate deadline,
            Difficulty difficulty, MonsterType bossType, List<String> subTasks) {
        this(id, title, description, deadline, difficulty, bossType, subTasks, LocalDate.now());
    }

    public BossQuest(int id, String title, String description, LocalDate deadline,
            Difficulty difficulty, MonsterType bossType, List<String> subTasks, LocalDate createdAt) {
        super(id, title, description, deadline, difficulty, createdAt);
        this.bossType = Objects.requireNonNull(bossType, "Jenis boss wajib diisi.");
        this.subTasks = new ArrayList<>();
        this.doneFlags = new ArrayList<>();
        SubTaskSupport.initialize(this.subTasks, this.doneFlags, subTasks, EMPTY_SUBTASKS_MESSAGE);
        this.academicDone = false;
        this.bossDefeated = false;
        this.battleRewardClaimed = false;
        this.pendingBattleReward = null;
        this.overduePenaltyApplied = false;
        this.failedPenaltyApplied = false;
    }

    @Override
    public Reward calculateReward() {
        return getDifficulty().toBaseReward().multiply(BOSS_REWARD_MULTIPLIER);
    }

    @Override
    public String getType() {
        return "Boss";
    }

    public void toggleSubTask(int index) {
        SubTaskSupport.toggle(subTasks, doneFlags, index, status);
    }

    public void setSubTaskDone(int index, boolean done) {
        SubTaskSupport.setDone(subTasks, doneFlags, index, done, status);
    }

    public boolean areAllSubTasksDone() {
        return SubTaskSupport.areAllDone(doneFlags);
    }

    public double getSubTaskProgress() {
        return SubTaskSupport.progress(subTasks, doneFlags);
    }

    public List<String> getSubTasks() {
        return Collections.unmodifiableList(subTasks);
    }

    public List<Boolean> getDoneFlags() {
        return Collections.unmodifiableList(doneFlags);
    }

    public void setSubTasks(List<String> newSubTasks) {
        SubTaskSupport.replacePreservingDoneFlags(
                subTasks, doneFlags, newSubTasks, status, EMPTY_SUBTASKS_MESSAGE);
    }

    public void markAcademicCompleted() {
        markAcademicCompleted(LocalDate.now());
    }

    public void markAcademicCompleted(LocalDate today) {
        Objects.requireNonNull(today, "Tanggal penyelesaian wajib diisi.");
        validateBeforeComplete(today);
        applyAcademicCompletedState(today);
    }

    public boolean isAcademicStateInconsistent() {
        return (academicDone && status != QuestStatus.COMPLETED)
                || (!academicDone && status == QuestStatus.COMPLETED);
    }

    public void markBossDefeated() {
        this.bossDefeated = true;
    }

    public void markBossDefeated(Reward pendingReward) {
        Objects.requireNonNull(pendingReward, "Reward battle tertunda wajib diisi.");
        if (battleRewardClaimed) {
            throw new IllegalStateException("Reward battle boss sudah diklaim.");
        }
        this.bossDefeated = true;
        this.pendingBattleReward = pendingReward;
    }

    public Reward getPendingBattleReward() {
        return pendingBattleReward;
    }

    public boolean hasPendingBattleReward() {
        return bossDefeated && !battleRewardClaimed && pendingBattleReward != null;
    }

    /** Menandai simpanan lama tanpa payload reward tertunda yang tidak boleh dibayar otomatis. */
    public boolean isBattleRewardAmbiguous() {
        return bossDefeated && !battleRewardClaimed && pendingBattleReward == null;
    }

    public boolean isBattleStateInconsistent() {
        if (!bossDefeated && (battleRewardClaimed || pendingBattleReward != null)) {
            return true;
        }
        return bossDefeated && battleRewardClaimed && pendingBattleReward != null;
    }

    public boolean isBattleRewardClaimed() {
        return battleRewardClaimed;
    }

    public void markBattleRewardClaimed() {
        if (battleRewardClaimed) {
            throw new IllegalStateException("Reward battle boss sudah diklaim.");
        }
        this.battleRewardClaimed = true;
        this.pendingBattleReward = null;
    }

    public void restorePendingBattleReward(Reward pendingReward) {
        Objects.requireNonNull(pendingReward, "Reward battle tertunda wajib diisi.");
        this.battleRewardClaimed = false;
        this.pendingBattleReward = pendingReward;
    }

    public MonsterType getBossType() {
        return bossType;
    }

    public void setBossType(MonsterType bossType) {
        requireActiveForEdit();
        if (bossDefeated) {
            throw new IllegalStateException("Jenis boss tidak dapat diubah setelah boss dikalahkan.");
        }
        this.bossType = Objects.requireNonNull(bossType, "Jenis boss wajib diisi.");
    }

    public boolean isAcademicDone() {
        return academicDone;
    }

    public boolean isBossDefeated() {
        return bossDefeated;
    }

    public boolean isOverduePenaltyApplied() {
        return overduePenaltyApplied;
    }

    void markOverduePenaltyApplied() {
        this.overduePenaltyApplied = true;
    }

    public boolean isFailedPenaltyApplied() {
        return failedPenaltyApplied;
    }

    void markFailedPenaltyApplied() {
        this.failedPenaltyApplied = true;
    }

    void markFailed() {
        if (status == QuestStatus.ACTIVE) {
            this.status = QuestStatus.FAILED;
        }
    }

    @Override
    protected void validateBeforeComplete(LocalDate today) {
        super.validateBeforeComplete(today);
        if (academicDone) {
            throw new IllegalStateException("Tugas akademik Boss quest sudah diselesaikan.");
        }
        if (!areAllSubTasksDone()) {
            throw new IllegalStateException("Semua sub-tugas harus dicentang sebelum menyelesaikan quest.");
        }
    }

    @Override
    protected void markCompletedState(LocalDate today) {
        applyAcademicCompletedState(today);
    }

    private void applyAcademicCompletedState(LocalDate today) {
        super.markCompletedState(today);
        this.academicDone = true;
    }
}
