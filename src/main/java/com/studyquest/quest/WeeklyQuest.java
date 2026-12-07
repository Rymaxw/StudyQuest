package com.studyquest.quest;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Quest mingguan bertahap dengan minimal satu sub-tugas dan pengali reward 2,5x.
 */
public class WeeklyQuest extends Quest {
    private static final long serialVersionUID = 1L;

    public static final double WEEKLY_REWARD_MULTIPLIER = 2.5;

    private final List<String> subTasks;
    private final List<Boolean> doneFlags;
    private boolean overduePenaltyApplied;
    private boolean failedPenaltyApplied;

    public WeeklyQuest(int id, String title, String description, LocalDate deadline,
            Difficulty difficulty, List<String> subTasks) {
        this(id, title, description, deadline, difficulty, subTasks, LocalDate.now());
    }

    public WeeklyQuest(int id, String title, String description, LocalDate deadline,
            Difficulty difficulty, List<String> subTasks, LocalDate createdAt) {
        super(id, title, description, deadline, difficulty, createdAt);
        this.subTasks = new ArrayList<>();
        this.doneFlags = new ArrayList<>();
        replaceSubTasks(subTasks);
        this.overduePenaltyApplied = false;
        this.failedPenaltyApplied = false;
    }

    @Override
    public Reward calculateReward() {
        return getDifficulty().toBaseReward().multiply(WEEKLY_REWARD_MULTIPLIER);
    }

    @Override
    public String getType() {
        return "Weekly";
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
        replaceSubTasks(newSubTasks);
    }

    public boolean isOverduePenaltyApplied() {
        return overduePenaltyApplied;
    }

    public void markOverduePenaltyApplied() {
        this.overduePenaltyApplied = true;
    }

    public boolean isFailedPenaltyApplied() {
        return failedPenaltyApplied;
    }

    public void markFailedPenaltyApplied() {
        this.failedPenaltyApplied = true;
    }

    public void markFailed() {
        if (status == QuestStatus.ACTIVE) {
            this.status = QuestStatus.FAILED;
        }
    }

    @Override
    protected void validateBeforeComplete(LocalDate today) {
        super.validateBeforeComplete(today);
        if (!areAllSubTasksDone()) {
            throw new IllegalStateException("Semua sub-tugas harus dicentang sebelum menyelesaikan quest.");
        }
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
        if (sourceSubTasks == null || sourceSubTasks.isEmpty()) {
            throw new IllegalArgumentException("Weekly quest wajib memiliki minimal 1 sub-tugas.");
        }
        List<String> validated = new ArrayList<>();
        for (String task : sourceSubTasks) {
            if (task == null || task.strip().isEmpty()) {
                throw new IllegalArgumentException("Nama sub-tugas tidak boleh kosong.");
            }
            validated.add(task.strip());
        }
        subTasks.clear();
        doneFlags.clear();
        subTasks.addAll(validated);
        for (int i = 0; i < validated.size(); i++) {
            doneFlags.add(Boolean.FALSE);
        }
    }
}
