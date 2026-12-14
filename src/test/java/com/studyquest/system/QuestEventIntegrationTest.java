package com.studyquest.system;

import static org.junit.jupiter.api.Assertions.*;

import com.studyquest.character.Warrior;
import com.studyquest.quest.DailyQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.WeeklyQuest;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Memakai reward asli Modul 2. Peran penerbit event disimulasikan sampai QuestManager tersedia. */
class QuestEventIntegrationTest {
    @Test
    void lateWeeklyUsesAdjustedRewardAndDoesNotResetANewerStreak() {
        var stats = new StudyStats();
        GameEventListener listener = new AchievementTracker(stats);
        var player = new Warrior("Pelajar");
        var deadline = LocalDate.of(2026, 12, 10);
        var today = deadline.plusDays(2);
        var weekly = new WeeklyQuest(1, "Laporan", "", deadline, Difficulty.EASY,
                List.of("Kumpulkan"), deadline.minusDays(3));
        var daily = new DailyQuest(2, "Baca", "", Difficulty.EASY, today);

        assertTrue(weekly.isOverdue(today));
        listener.onEvent(new GameEvent(EventType.QUEST_OVERDUE, 0, today, false));
        var dailyReward = daily.complete(player, today);
        listener.onEvent(new GameEvent(EventType.QUEST_COMPLETED, dailyReward.getXp(), today, true));
        weekly.toggleSubTask(0);
        var weeklyReward = weekly.complete(player, today);
        listener.onEvent(new GameEvent(EventType.QUEST_COMPLETED, weeklyReward.getXp(), today, false));

        assertEquals(25, weeklyReward.getXp());
        assertEquals(45, stats.getTotalXpEarned());
        assertEquals(45, stats.getWeeklySummary(today).get(today));
        assertEquals(2, stats.getTotalCompleted());
        assertEquals(1, stats.getCurrentStreak());
        assertThrows(IllegalStateException.class, () -> weekly.complete(player, today));
    }
}
