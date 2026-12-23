package com.studyquest.system;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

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

    public void recordOverdue() {
        currentStreak = 0;
    }

    /** Streak sudah diputus saat overdue sehingga gagal tidak memutus streak baru. */
    public void recordFailed() {
        totalFailed = Math.incrementExact(totalFailed);
    }

    public void recordBossDefeated() {
        bossesDefeated = Math.incrementExact(bossesDefeated);
    }

    public double getCompletionRate() {
        long finished = (long) totalCompleted + totalFailed;
        return finished == 0 ? 0.0 : (double) totalCompleted / finished;
    }

    public Map<LocalDate, Integer> getWeeklySummary() {
        return getWeeklySummary(LocalDate.now());
    }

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
