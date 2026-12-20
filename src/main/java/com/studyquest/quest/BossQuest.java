package com.studyquest.quest;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import com.studyquest.battle.MonsterType;

/**
 * Boss Quest untuk tugas besar atau ujian dengan sub-tugas pelemah boss,
 * reward akademik 4x, serta status battle dan klaim reward terpisah (O-CLAIM).
 */
public class BossQuest extends Quest {
    private static final long serialVersionUID = 1L;

    public static final double BOSS_REWARD_MULTIPLIER = 4.0;

    private MonsterType bossType;
    private final List<String> subTasks;
    private final List<Boolean> doneFlags;
    private boolean academicDone;
    private boolean bossDefeated;
    private boolean battleRewardClaimed;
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
        replaceSubTasks(subTasks);
        this.academicDone = false;
        this.bossDefeated = false;
        this.battleRewardClaimed = false;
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
        validateEditableSubTask(index);
        boolean current = Boolean.TRUE.equals(doneFlags.get(index));
        doneFlags.set(index, !current);
    }

    public void setSubTaskDone(int index, boolean done) {
        validateEditableSubTask(index);
        doneFlags.set(index, done);
    }

    public boolean areAllSubTasksDone() {
        for (Boolean done : doneFlags) {
            if (!Boolean.TRUE.equals(done)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Menghitung progres penyelesaian sub-tugas pada rentang 0,0 sampai 1,0 (TRD §7).
     *
     * @return rasio sub-tugas yang sudah dicentang
     */
    public double getSubTaskProgress() {
        int doneCount = 0;
        for (Boolean done : doneFlags) {
            if (Boolean.TRUE.equals(done)) {
                doneCount++;
            }
        }
        return (double) doneCount / subTasks.size();
    }

    public List<String> getSubTasks() {
        return Collections.unmodifiableList(subTasks);
    }

    public List<Boolean> getDoneFlags() {
        return Collections.unmodifiableList(doneFlags);
    }

    public void setSubTasks(List<String> newSubTasks) {
        if (status != QuestStatus.ACTIVE) {
            throw new IllegalStateException("Sub-tugas hanya dapat diubah saat quest masih aktif.");
        }
        List<String> validated = validateSubTasks(newSubTasks);
        Map<String, Deque<Boolean>> previousDone = new HashMap<>();
        for (int i = 0; i < subTasks.size(); i++) {
            previousDone.computeIfAbsent(subTasks.get(i), key -> new ArrayDeque<>())
                    .addLast(Boolean.TRUE.equals(doneFlags.get(i)));
        }
        subTasks.clear();
        doneFlags.clear();
        for (String task : validated) {
            subTasks.add(task);
            Deque<Boolean> flags = previousDone.get(task);
            boolean preserved = flags != null && !flags.isEmpty() && Boolean.TRUE.equals(flags.removeFirst());
            doneFlags.add(preserved);
        }
    }

    /**
     * Menandai tugas akademik Boss Quest telah selesai (TRD §7).
     * Hanya diizinkan jika seluruh sub-tugas sudah dicentang (O-CLAIM).
     */
    public void markAcademicCompleted() {
        if (status == QuestStatus.FAILED) {
            throw new IllegalStateException("Quest yang sudah gagal tidak dapat diselesaikan.");
        }
        if (academicDone) {
            throw new IllegalStateException("Tugas akademik Boss quest sudah diselesaikan.");
        }
        if (!areAllSubTasksDone()) {
            throw new IllegalStateException("Semua sub-tugas harus dicentang sebelum menyelesaikan tugas akademik.");
        }
        this.academicDone = true;
    }

    /**
     * Menandai monster pada Boss Quest telah dikalahkan di battle (TRD §7).
     * Tidak mengubah status tugas akademik maupun sub-tugas.
     */
    public void markBossDefeated() {
        this.bossDefeated = true;
    }

    /**
     * Mengecek apakah reward battle monster pada Boss Quest sudah diklaim (TRD §7).
     *
     * @return true jika reward battle sudah diklaim
     */
    public boolean isBattleRewardClaimed() {
        return battleRewardClaimed;
    }

    /**
     * Menandai reward battle monster sudah diklaim dan menolak klaim kedua (TRD §7).
     */
    public void markBattleRewardClaimed() {
        if (battleRewardClaimed) {
            throw new IllegalStateException("Reward battle boss sudah diklaim.");
        }
        this.battleRewardClaimed = true;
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
        super.markCompletedState(today);
        this.academicDone = true;
    }

    private void validateEditableSubTask(int index) {
        if (status != QuestStatus.ACTIVE) {
            throw new IllegalStateException("Sub-tugas tidak dapat diubah setelah quest selesai atau gagal.");
        }
        if (index < 0 || index >= subTasks.size()) {
            throw new IllegalArgumentException("Indeks sub-tugas tidak valid.");
        }
    }

    private void replaceSubTasks(List<String> sourceSubTasks) {
        List<String> validated = validateSubTasks(sourceSubTasks);
        subTasks.clear();
        doneFlags.clear();
        subTasks.addAll(validated);
        for (int i = 0; i < validated.size(); i++) {
            doneFlags.add(Boolean.FALSE);
        }
    }

    private List<String> validateSubTasks(List<String> sourceSubTasks) {
        if (sourceSubTasks == null || sourceSubTasks.isEmpty()) {
            throw new IllegalArgumentException("Boss quest wajib memiliki minimal 1 sub-tugas.");
        }
        List<String> validated = new ArrayList<>();
        for (String task : sourceSubTasks) {
            if (task == null || task.strip().isEmpty()) {
                throw new IllegalArgumentException("Nama sub-tugas tidak boleh kosong.");
            }
            validated.add(task.strip());
        }
        return validated;
    }
}
