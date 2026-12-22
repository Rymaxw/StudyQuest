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
    private static final String EMPTY_SUBTASKS_MESSAGE = "Weekly quest wajib memiliki minimal 1 sub-tugas.";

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
        SubTaskSupport.initialize(this.subTasks, this.doneFlags, subTasks, EMPTY_SUBTASKS_MESSAGE);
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
        if (!areAllSubTasksDone()) {
            throw new IllegalStateException("Semua sub-tugas harus dicentang sebelum menyelesaikan quest.");
        }
    }
}
