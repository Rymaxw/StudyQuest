package com.studyquest.system;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/** Pencapaian menyimpan tanggal pertama ambang tercapai, termasuk setelah streak putus. */
public abstract class Achievement implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private final String title;
    private final String description;
    private final int target;
    private LocalDate unlockedDate;

    protected Achievement(String id, String title, String description, int target) {
        if (target < 1) {
            throw new IllegalArgumentException("Target pencapaian minimal satu.");
        }
        this.id = Objects.requireNonNull(id);
        this.title = Objects.requireNonNull(title);
        this.description = Objects.requireNonNull(description);
        this.target = target;
    }

    protected abstract int count(StudyStats stats);

    public final boolean checkCondition(StudyStats stats) {
        return count(stats) >= target;
    }

    final void evaluate(StudyStats stats, LocalDate date) {
        if (!isUnlocked() && checkCondition(stats)) {
            unlockedDate = Objects.requireNonNull(date);
        }
    }

    public final int getProgressCount(StudyStats stats) {
        return isUnlocked() ? target : Math.min(target, count(stats));
    }

    public final double getProgress(StudyStats stats) {
        return (double) getProgressCount(stats) / target;
    }

    public final String getId() { return id; }
    public final String getTitle() { return title; }
    public final String getDescription() { return description; }
    public final int getTarget() { return target; }
    public final boolean isUnlocked() { return unlockedDate != null; }
    public final LocalDate getUnlockedDate() { return unlockedDate; }
}
