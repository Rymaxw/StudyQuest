package com.studyquest.quest;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Quest harian yang otomatis berdeadline hari ini, selesai maksimal sekali per hari,
 * aktif lagi keesokan harinya, dan jika terlewat hangus tanpa penalti (O-DAILY).
 */
public class DailyQuest extends Quest {
    private static final long serialVersionUID = 1L;

    public static final double DAILY_REWARD_MULTIPLIER = 1.0;

    private LocalDate lastCompletedDate;

    public DailyQuest(int id, String title, String description, Difficulty difficulty) {
        this(id, title, description, difficulty, LocalDate.now());
    }

    public DailyQuest(int id, String title, String description, Difficulty difficulty, LocalDate today) {
        super(id, title, description, today, difficulty, today);
        this.lastCompletedDate = null;
    }

    @Override
    public Reward calculateReward() {
        return getDifficulty().toBaseReward().multiply(DAILY_REWARD_MULTIPLIER);
    }

    @Override
    public String getType() {
        return "Daily";
    }

    /**
     * Memperbarui status Daily Quest saat hari berganti.
     * Jika hari sudah berganti dan quest belum diselesaikan hari ini, status kembali ACTIVE.
     *
     * @param today tanggal acuan saat ini
     */
    public void refreshForDate(LocalDate today) {
        Objects.requireNonNull(today, "Tanggal hari ini wajib diisi.");
        if (today.isAfter(getDeadline())) {
            updateDeadlineInternal(today);
            if (lastCompletedDate == null || lastCompletedDate.isBefore(today)) {
                this.status = QuestStatus.ACTIVE;
                this.completedAt = null;
            }
        }
    }

    public boolean isCompletedOn(LocalDate date) {
        return lastCompletedDate != null && lastCompletedDate.equals(date);
    }

    public LocalDate getLastCompletedDate() {
        return lastCompletedDate;
    }

    @Override
    public boolean isOverdue(LocalDate today) {
        return false;
    }

    @Override
    public long getDaysLate(LocalDate today) {
        return 0;
    }

    @Override
    public void setDeadline(LocalDate deadline) {
        throw new UnsupportedOperationException("Deadline Daily quest otomatis mengikuti hari ini.");
    }

    @Override
    protected Reward applyLatePenalty(Reward reward, LocalDate today) {
        return reward;
    }

    @Override
    protected void validateBeforeComplete(LocalDate today) {
        if (today.isBefore(getCreatedAt())) {
            throw new IllegalArgumentException("Tanggal penyelesaian tidak boleh sebelum tanggal pembuatan quest.");
        }
        if (status == QuestStatus.FAILED) {
            throw new IllegalStateException("Quest yang sudah gagal tidak dapat diselesaikan.");
        }
        refreshForDate(today);
        if (lastCompletedDate != null && !lastCompletedDate.isBefore(today)) {
            throw new IllegalStateException("Daily quest sudah diselesaikan hari ini.");
        }
    }

    @Override
    protected void markCompletedState(LocalDate today) {
        super.markCompletedState(today);
        this.lastCompletedDate = today;
    }
}
