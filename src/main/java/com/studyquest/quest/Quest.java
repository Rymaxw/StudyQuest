package com.studyquest.quest;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import com.studyquest.character.Character;

/**
 * Kelas dasar abstrak untuk seluruh jenis quest (Template Method pada complete).
 */
public abstract class Quest implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final int MAX_TITLE_LENGTH = 100;
    public static final double REWARD_LATE_MULTIPLIER = 0.5;
    public static final int LATE_MAX_DAYS = 3;
    public static final int FAILED_XP_PENALTY = 10;

    private int id;
    private String title;
    private String description;
    private LocalDate deadline;
    private Difficulty difficulty;
    protected QuestStatus status;
    private final LocalDate createdAt;
    protected LocalDate completedAt;

    protected Quest(int id, String title, String description, LocalDate deadline,
            Difficulty difficulty, LocalDate createdAt) {
        if (id < 0) {
            throw new IllegalArgumentException("ID quest tidak boleh negatif.");
        }
        this.id = id;
        this.createdAt = Objects.requireNonNull(createdAt, "Tanggal pembuatan quest wajib diisi.");
        this.status = QuestStatus.ACTIVE;
        this.completedAt = null;
        setTitle(title);
        setDescription(description);
        setDifficulty(difficulty);
        validateAndSetDeadline(deadline);
    }

    /**
     * Menyelesaikan quest untuk karakter berdasarkan tanggal sistem saat ini (TRD §7).
     *
     * @param character karakter yang menyelesaikan quest
     * @return reward yang dihasilkan setelah aturan keterlambatan diterapkan
     */
    public final Reward complete(Character character) {
        return complete(character, LocalDate.now());
    }

    /**
     * Menyelesaikan quest untuk karakter pada tanggal tertentu (untuk pengujian deterministik).
     *
     * @param character karakter yang menyelesaikan quest
     * @param today tanggal penyelesaian
     * @return reward yang dihasilkan setelah aturan keterlambatan diterapkan
     */
    public final Reward complete(Character character, LocalDate today) {
        Objects.requireNonNull(character, "Karakter wajib diisi.");
        Objects.requireNonNull(today, "Tanggal penyelesaian wajib diisi.");
        validateBeforeComplete(today);
        Reward reward = calculateReward();
        reward = applyLatePenalty(reward, today);
        markCompletedState(today);
        return reward;
    }

    /**
     * Menghitung reward dasar sesuai jenis dan kesulitan quest.
     *
     * @return reward penuh sebelum penalti keterlambatan
     */
    public abstract Reward calculateReward();

    /**
     * Mengembalikan nama jenis quest (Daily, Weekly, atau Boss).
     *
     * @return jenis quest
     */
    public abstract String getType();

    protected void validateBeforeComplete(LocalDate today) {
        if (status == QuestStatus.COMPLETED) {
            throw new IllegalStateException("Quest sudah diselesaikan.");
        }
        if (status == QuestStatus.FAILED) {
            throw new IllegalStateException("Quest yang sudah gagal tidak dapat diselesaikan.");
        }
        if (getDaysLate(today) > LATE_MAX_DAYS) {
            throw new IllegalStateException("Quest sudah melewati batas keterlambatan dan berstatus gagal.");
        }
    }

    protected Reward applyLatePenalty(Reward reward, LocalDate today) {
        long daysLate = getDaysLate(today);
        if (daysLate >= 1 && daysLate <= LATE_MAX_DAYS) {
            return reward.multiply(REWARD_LATE_MULTIPLIER);
        }
        return reward;
    }

    protected void markCompletedState(LocalDate today) {
        this.status = QuestStatus.COMPLETED;
        this.completedAt = today;
    }

    protected final void requireActiveForEdit() {
        if (status != QuestStatus.ACTIVE) {
            throw new IllegalStateException("Quest yang sudah selesai atau gagal tidak dapat diubah.");
        }
    }

    protected final void updateDeadlineInternal(LocalDate newDeadline) {
        this.deadline = Objects.requireNonNull(newDeadline, "Deadline quest wajib diisi.");
    }

    private void validateAndSetDeadline(LocalDate newDeadline) {
        Objects.requireNonNull(newDeadline, "Deadline quest wajib diisi.");
        if (newDeadline.isBefore(createdAt)) {
            throw new IllegalArgumentException("Deadline tidak boleh sebelum tanggal pembuatan.");
        }
        this.deadline = newDeadline;
    }

    public boolean isOverdue(LocalDate today) {
        return status == QuestStatus.ACTIVE && today != null && today.isAfter(deadline);
    }

    public long getDaysLate(LocalDate today) {
        if (today == null || !today.isAfter(deadline)) {
            return 0;
        }
        return ChronoUnit.DAYS.between(deadline, today);
    }

    public int getId() {
        return id;
    }

    void assignId(int newId) {
        if (this.id != 0) {
            throw new IllegalStateException("ID quest sudah ditetapkan.");
        }
        if (newId <= 0) {
            throw new IllegalArgumentException("ID quest harus lebih dari 0.");
        }
        this.id = newId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        requireActiveForEdit();
        if (title == null || title.strip().isEmpty() || title.strip().length() > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("Judul quest harus 1 sampai 100 karakter.");
        }
        this.title = title.strip();
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        requireActiveForEdit();
        this.description = description == null ? "" : description.strip();
    }

    public LocalDate getDeadline() {
        return deadline;
    }

    public void setDeadline(LocalDate deadline) {
        requireActiveForEdit();
        validateAndSetDeadline(deadline);
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(Difficulty difficulty) {
        requireActiveForEdit();
        this.difficulty = Objects.requireNonNull(difficulty, "Tingkat kesulitan wajib diisi.");
    }

    public QuestStatus getStatus() {
        return status;
    }

    public LocalDate getCreatedAt() {
        return createdAt;
    }

    public LocalDate getCompletedAt() {
        return completedAt;
    }
}
