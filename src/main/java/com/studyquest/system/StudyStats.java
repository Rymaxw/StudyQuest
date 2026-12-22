package com.studyquest.system;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Riwayat belajar satu akun. Satuan streak adalah jumlah tugas tepat waktu. */
public final class StudyStats implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final int DAYS_PER_WEEK = 7;

    private int totalCompleted;
    private int totalFailed;
    private int currentStreak;
    private int longestStreak;
    private int bossesDefeated;
    private int totalXpEarned;
    private final Map<LocalDate, Integer> dailyHistory = new HashMap<>();

    /**
     * Catat satu penyelesaian akademik. XP yang dicatat adalah reward quest yang diterima.
     * Selesai telat tetap dihitung selesai. Pemutusan streak terjadi saat overdue.
     */
    public void recordCompleted(LocalDate date, int xp, boolean onTime) {
        Objects.requireNonNull(date, "Tanggal selesai wajib diisi.");
        if (xp < 0) {
            throw new IllegalArgumentException("XP quest tidak boleh negatif.");
        }
        int newCompleted = Math.incrementExact(totalCompleted);
        recordXp(date, xp);
        totalCompleted = newCompleted;
        if (onTime) {
            currentStreak++;
            longestStreak = Math.max(longestStreak, currentStreak);
        }
    }

    private void recordXp(LocalDate date, int xp) {
        int newTotal = Math.addExact(totalXpEarned, xp);
        dailyHistory.merge(date, xp, Math::addExact);
        totalXpEarned = newTotal;
    }

    /** Catat XP bonus bersama simpanannya, tanpa mengubah statistik penyelesaian quest. */
    void recordBonusXp(int xp, LocalDate date, Runnable save) {
        if (xp <= 0) {
            save.run();
            return;
        }
        int previousTotal = totalXpEarned;
        Integer previousDaily = dailyHistory.get(date);
        recordXp(Objects.requireNonNull(date), xp);
        try {
            save.run();
        } catch (RuntimeException exception) {
            totalXpEarned = previousTotal;
            if (previousDaily == null) {
                dailyHistory.remove(date);
            } else {
                dailyHistory.put(date, previousDaily);
            }
            throw exception;
        }
    }

    /** Putuskan rentetan saat Weekly atau Boss pertama kali melewati tenggat. */
    public void recordOverdue() {
        currentStreak = 0;
    }

    /** Catat kegagalan tanpa memutus lagi rentetan baru atau mengurangi XP karakter. */
    public void recordFailed() {
        totalFailed = Math.incrementExact(totalFailed);
    }

    /** Kemenangan battle terpisah dari penyelesaian tugas akademik. */
    public void recordBossDefeated() {
        bossesDefeated = Math.incrementExact(bossesDefeated);
    }

    /** Proporsi 0 sampai 1 dari quest yang sudah berakhir. Quest aktif belum dinilai. */
    public double getCompletionRate() {
        long finished = (long) totalCompleted + totalFailed;
        return finished == 0 ? 0.0 : (double) totalCompleted / finished;
    }

    /** Tujuh tanggal berurutan hingga hari ini, termasuk hari tanpa XP. */
    public Map<LocalDate, Integer> getWeeklySummary() {
        return getWeeklySummary(LocalDate.now());
    }

    /** Tujuh tanggal berurutan hingga tanggal acuan yang diberikan, termasuk hari tanpa XP. */
    public Map<LocalDate, Integer> getWeeklySummary(LocalDate today) {
        Map<LocalDate, Integer> summary = new LinkedHashMap<>();
        for (int offset = DAYS_PER_WEEK - 1; offset >= 0; offset--) {
            LocalDate day = today.minusDays(offset);
            summary.put(day, dailyHistory.getOrDefault(day, 0));
        }
        return Collections.unmodifiableMap(summary);
    }

    public int getTotalCompleted() { return totalCompleted; }
    public int getTotalFailed() { return totalFailed; }
    public int getCurrentStreak() { return currentStreak; }
    public int getLongestStreak() { return longestStreak; }
    public int getBossesDefeated() { return bossesDefeated; }
    public int getTotalXpEarned() { return totalXpEarned; }
}
