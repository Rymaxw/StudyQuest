package com.studyquest.system;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class AchievementTrackerTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 14);
    private final StudyStats stats = new StudyStats();
    private final AchievementTracker tracker = new AchievementTracker(stats);

    @Test
    void eachAchievementUnlocksOnTheExactEventAndKeepsItsOriginalDate() {
        assertEquals(8, tracker.getLocked().size());
        for (int n = 1; n <= 50; n++) {
            LocalDate date = DAY.plusDays(n);
            tracker.onEvent(new GameEvent(EventType.QUEST_COMPLETED, 20, date, true));
            tracker.onEvent(new GameEvent(EventType.BOSS_DEFEATED, 0, date, false));
            checkThreshold("QC_", List.of(1, 10, 50), n);
            checkThreshold("ST_", List.of(3, 7, 30), n);
            checkThreshold("BS_", List.of(1, 5), n);
        }
        assertEquals(8, tracker.getUnlocked().size());
        assertTrue(tracker.getLocked().isEmpty());
        assertEquals(50, stats.getTotalCompleted());
        assertEquals(50, stats.getBossesDefeated());
        assertEquals(1000, stats.getTotalXpEarned());
    }

    private void checkThreshold(String prefix, List<Integer> targets, int count) {
        for (int target : targets) {
            Achievement badge = find(prefix + target);
            assertEquals(count >= target, badge.isUnlocked());
            assertEquals(count >= target ? DAY.plusDays(target) : null, badge.getUnlockedDate());
            assertEquals(Math.min(1.0, (double) count / target), badge.getProgress(stats));
        }
    }

    @Test
    void repeatedOverdueKeepsEarnedStreakAchievementAndResetsPendingOne() {
        for (int i = 0; i < 3; i++) {
            tracker.onEvent(new GameEvent(EventType.QUEST_COMPLETED, 10, DAY, true));
        }
        tracker.onEvent(new GameEvent(EventType.QUEST_OVERDUE, 0, DAY.plusDays(1), false));
        tracker.onEvent(new GameEvent(EventType.QUEST_OVERDUE, 0, DAY.plusDays(1), false));
        assertEquals(0, stats.getCurrentStreak());
        assertEquals(3, stats.getLongestStreak());
        assertEquals(1.0, find("ST_3").getProgress(stats));
        assertEquals(DAY, find("ST_3").getUnlockedDate());
        assertEquals(0.0, find("ST_7").getProgress(stats));
        tracker.onEvent(new GameEvent(EventType.QUEST_COMPLETED, 5, DAY.plusDays(2), false));
        assertEquals(0, stats.getCurrentStreak());
        assertEquals(4, stats.getTotalCompleted());
        assertEquals(35, stats.getTotalXpEarned());
    }

    @Test
    void bossFailureShopAndLevelEventsDoNotAwardQuestXp() {
        tracker.onEvent(new GameEvent(EventType.BOSS_DEFEATED, 80, DAY, false));
        tracker.onEvent(new GameEvent(EventType.QUEST_FAILED, -10, DAY, false));
        tracker.onEvent(new GameEvent(EventType.LEVEL_UP, 2, DAY, false));
        tracker.onEvent(new GameEvent(EventType.ITEM_BOUGHT, 50, DAY, false));
        assertEquals(1, stats.getBossesDefeated());
        assertEquals(1, stats.getTotalFailed());
        assertEquals(0, stats.getTotalCompleted());
        assertEquals(0, stats.getTotalXpEarned());
        assertEquals(List.of(find("BS_1")), tracker.getUnlocked());
    }

    @Test
    void invalidTargetsAndDuplicateIdsCannotChangeTheCatalog() {
        assertThrows(IllegalArgumentException.class, () -> new QuestCountAchievement("Salah", 0));
        assertThrows(IllegalArgumentException.class, () -> tracker.register(new StreakAchievement("Sama", 3)));
        assertThrows(UnsupportedOperationException.class, () -> tracker.getAchievements().clear());
        assertEquals(8, tracker.getLocked().size());
    }

    private Achievement find(String id) {
        return tracker.getAchievements().stream().filter(a -> a.getId().equals(id)).findFirst().orElseThrow();
    }
}
