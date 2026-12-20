package com.studyquest.system;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class StudyStatsTest {
    private static final LocalDate DAY = LocalDate.of(2027, 1, 2);
    private final StudyStats stats = new StudyStats();

    @Test
    void streakCountsTasksRatherThanCalendarDays() {
        stats.recordCompleted(DAY, 10, true);
        stats.recordCompleted(DAY, 20, true);
        stats.recordCompleted(DAY.plusDays(4), 10, true);
        assertEquals(3, stats.getCurrentStreak());
        assertEquals(3, stats.getLongestStreak());

        var tracker = new AchievementTracker(stats);
        var overdue = new GameEvent(EventType.QUEST_OVERDUE, 0, DAY.plusDays(5), false);
        tracker.onEvent(overdue);
        tracker.onEvent(overdue);
        assertEquals(0, stats.getCurrentStreak());
        assertEquals(3, stats.getLongestStreak());
        stats.recordCompleted(DAY.plusDays(5), 20, true);
        stats.recordCompleted(DAY.plusDays(5), 5, false);
        stats.recordFailed();
        assertEquals(1, stats.getCurrentStreak());
        assertEquals(3, stats.getLongestStreak());
        assertEquals(5, stats.getTotalCompleted());
        assertEquals(65, stats.getTotalXpEarned());
    }

    @Test
    void completionRateUsesOnlyFinishedQuests() {
        assertEquals(0.0, stats.getCompletionRate());
        stats.recordFailed();
        stats.recordBossDefeated();
        stats.recordOverdue();
        assertEquals(0.0, stats.getCompletionRate());
        stats.recordCompleted(DAY, 10, true);
        stats.recordCompleted(DAY, 5, false);
        stats.recordCompleted(DAY, 0, true);
        assertEquals(1, stats.getTotalFailed());
        assertEquals(1, stats.getBossesDefeated());
        assertEquals(0.75, stats.getCompletionRate());
    }

    @Test
    void weekSpansYearBoundaryAndAggregatesDaysWithoutDroppingHistory() {
        stats.recordCompleted(DAY.minusDays(7), 90, true);
        stats.recordCompleted(DAY.minusDays(6), 2, true);
        stats.recordBonusXp(3, DAY.minusDays(6), () -> {});
        stats.recordCompleted(DAY, 25, true);
        stats.recordCompleted(DAY, 10, false);
        stats.recordCompleted(DAY.plusDays(1), 1, true);
        var summary = stats.getWeeklySummary(DAY);
        assertEquals(DAY.minusDays(6).datesUntil(DAY.plusDays(1)).toList(), List.copyOf(summary.keySet()));
        assertEquals(List.of(5, 0, 0, 0, 0, 0, 35), List.copyOf(summary.values()));
        assertEquals(90, stats.getWeeklySummary(DAY.minusDays(1)).get(DAY.minusDays(7)));
        assertEquals(131, stats.getTotalXpEarned());
        assertEquals(5, stats.getTotalCompleted());
        assertThrows(UnsupportedOperationException.class, () -> summary.put(DAY, 0));
    }

    @Test
    void invalidCompletionCannotPartlyChangeHistory() {
        assertThrows(NullPointerException.class, () -> stats.recordCompleted(null, 10, true));
        assertThrows(IllegalArgumentException.class, () -> stats.recordCompleted(DAY, -1, true));
        stats.recordCompleted(DAY, Integer.MAX_VALUE, true);
        assertThrows(ArithmeticException.class, () -> stats.recordCompleted(DAY, 1, true));
        assertEquals(1, stats.getTotalCompleted());
        assertEquals(1, stats.getCurrentStreak());
        assertEquals(Integer.MAX_VALUE, stats.getWeeklySummary(DAY).get(DAY));
    }
}
