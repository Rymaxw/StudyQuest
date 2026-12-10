package com.studyquest.quest;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.LocalDate;
import java.util.List;
import com.studyquest.character.Character;
import com.studyquest.character.Warrior;
import com.studyquest.item.Item;
import org.junit.jupiter.api.Test;

class QuestDomainTest {
    private static final LocalDate BASE_DATE = LocalDate.of(2026, 11, 15);

    @Test
    void dailyQuestRewardsMatchAllDifficulties() {
        Character hero = new Warrior("Nabil");
        assertDailyReward(hero, Difficulty.EASY, 20, 10);
        assertDailyReward(hero, Difficulty.MEDIUM, 40, 20);
        assertDailyReward(hero, Difficulty.HARD, 70, 35);
        assertDailyReward(hero, Difficulty.EXTREME, 100, 50);
    }

    @Test
    void weeklyQuestRewardsMatchAllDifficulties() {
        Character hero = new Warrior("Nabil");
        assertWeeklyReward(hero, Difficulty.EASY, 50, 25);
        assertWeeklyReward(hero, Difficulty.MEDIUM, 100, 50);
        assertWeeklyReward(hero, Difficulty.HARD, 175, 88);
        assertWeeklyReward(hero, Difficulty.EXTREME, 250, 125);
    }

    @Test
    void weeklyQuestLateByTwoDaysGivesHalfReward() {
        Character hero = new Warrior("Nabil");
        LocalDate deadline = BASE_DATE.plusDays(3);
        WeeklyQuest weekly = new WeeklyQuest(
                1, "Tugas PBO", "Kerjakan modul 2", deadline,
                Difficulty.MEDIUM, List.of("Sub 1"), BASE_DATE);
        weekly.toggleSubTask(0);

        Reward reward = weekly.complete(hero, deadline.plusDays(2));
        assertEquals(50, reward.getXp());
        assertEquals(25, reward.getGold());
        assertEquals(QuestStatus.COMPLETED, weekly.getStatus());
        assertEquals(deadline.plusDays(2), weekly.getCompletedAt());
    }

    @Test
    void weeklyQuestMoreThanThreeDaysLateCannotBeCompleted() {
        Character hero = new Warrior("Nabil");
        LocalDate deadline = BASE_DATE.plusDays(2);
        WeeklyQuest weekly = new WeeklyQuest(
                2, "Laporan", "", deadline,
                Difficulty.EASY, List.of("Draft"), BASE_DATE);
        weekly.toggleSubTask(0);

        assertThrows(IllegalStateException.class, () -> weekly.complete(hero, deadline.plusDays(4)));
        assertEquals(QuestStatus.ACTIVE, weekly.getStatus());
    }

    @Test
    void weeklyQuestRequiresAllSubTasksCheckedAndTracksProgress() {
        Character hero = new Warrior("Nabil");
        WeeklyQuest weekly = new WeeklyQuest(
                3, "Proyek PBO", "Checklist", BASE_DATE.plusDays(5),
                Difficulty.HARD, List.of("Desain", "Implementasi"), BASE_DATE);

        assertEquals(0, Double.compare(0.0, weekly.getSubTaskProgress()));
        assertThrows(IllegalStateException.class, () -> weekly.complete(hero, BASE_DATE));

        weekly.toggleSubTask(0);
        assertEquals(0, Double.compare(0.5, weekly.getSubTaskProgress()));
        assertThrows(IllegalStateException.class, () -> weekly.complete(hero, BASE_DATE));

        weekly.toggleSubTask(1);
        assertEquals(0, Double.compare(1.0, weekly.getSubTaskProgress()));

        Reward reward = weekly.complete(hero, BASE_DATE);
        assertEquals(175, reward.getXp());
        assertEquals(88, reward.getGold());
    }

    @Test
    void dailyQuestCannotCompleteTwiceSameDayAndResetsNextDay() {
        Character hero = new Warrior("Nabil");
        DailyQuest daily = new DailyQuest(4, "Baca materi", "30 menit", Difficulty.EASY, BASE_DATE);

        Reward firstReward = daily.complete(hero, BASE_DATE);
        assertEquals(20, firstReward.getXp());
        assertEquals(10, firstReward.getGold());
        assertEquals(QuestStatus.COMPLETED, daily.getStatus());
        assertEquals(BASE_DATE, daily.getLastCompletedDate());

        assertThrows(IllegalStateException.class, () -> daily.complete(hero, BASE_DATE));

        LocalDate nextDay = BASE_DATE.plusDays(1);
        daily.refreshForDate(nextDay);
        assertEquals(QuestStatus.ACTIVE, daily.getStatus());
        assertEquals(nextDay, daily.getDeadline());

        Reward secondReward = daily.complete(hero, nextDay);
        assertEquals(20, secondReward.getXp());
        assertEquals(nextDay, daily.getLastCompletedDate());
    }

    @Test
    void missedDailyQuestDoesNotFailOrReduceXp() {
        Character hero = new Warrior("Nabil");
        hero.gainXP(50);
        DailyQuest daily = new DailyQuest(5, "Latihan soal", "", Difficulty.MEDIUM, BASE_DATE);

        LocalDate nextDay = BASE_DATE.plusDays(1);
        daily.refreshForDate(nextDay);

        assertEquals(QuestStatus.ACTIVE, daily.getStatus());
        assertEquals(nextDay, daily.getDeadline());
        assertEquals(50, hero.getXp());
        assertNull(daily.getLastCompletedDate());
    }

    @Test
    void validationAndSerializationWorkCorrectly() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> new Reward(-1, 10));
        assertThrows(IllegalArgumentException.class, () -> new Reward(10, -1));
        assertThrows(IllegalArgumentException.class, () ->
                new DailyQuest(1, "   ", "", Difficulty.EASY, BASE_DATE));
        assertThrows(IllegalArgumentException.class, () ->
                new DailyQuest(1, "a".repeat(101), "", Difficulty.EASY, BASE_DATE));
        assertThrows(IllegalArgumentException.class, () ->
                new WeeklyQuest(1, "Judul", "", BASE_DATE.minusDays(1),
                        Difficulty.EASY, List.of("Sub 1"), BASE_DATE));
        assertThrows(IllegalArgumentException.class, () ->
                new WeeklyQuest(1, "Judul", "", BASE_DATE.plusDays(1),
                        Difficulty.EASY, List.of(), BASE_DATE));

        DailyQuest daily = new DailyQuest(6, "Review PBO", "Catatan", Difficulty.HARD, BASE_DATE);
        assertThrows(UnsupportedOperationException.class, () -> daily.setDeadline(BASE_DATE.plusDays(1)));

        WeeklyQuest weekly = new WeeklyQuest(7, "Kuis", "Bab 5", BASE_DATE.plusDays(4),
                Difficulty.EXTREME, List.of("Baca", "Latihan"), BASE_DATE);
        weekly.toggleSubTask(0);

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(buffer)) {
            out.writeObject(weekly);
        }
        WeeklyQuest restored;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(buffer.toByteArray()))) {
            restored = (WeeklyQuest) in.readObject();
        }
        assertEquals(weekly.getTitle(), restored.getTitle());
        assertEquals(0, Double.compare(0.5, restored.getSubTaskProgress()));
        assertEquals(Difficulty.EXTREME, restored.getDifficulty());
    }

    @Test
    void weeklyQuestDeadlineBoundariesApplyExactRules() {
        Character hero = new Warrior("Nabil");
        LocalDate deadline = BASE_DATE.plusDays(3);

        WeeklyQuest onDeadline = new WeeklyQuest(10, "Tepat waktu", "", deadline,
                Difficulty.MEDIUM, List.of("Sub 1"), BASE_DATE);
        onDeadline.toggleSubTask(0);
        Reward full = onDeadline.complete(hero, deadline);
        assertEquals(100, full.getXp());
        assertEquals(50, full.getGold());

        WeeklyQuest oneDayLate = new WeeklyQuest(11, "Telat 1 hari", "", deadline,
                Difficulty.MEDIUM, List.of("Sub 1"), BASE_DATE);
        oneDayLate.toggleSubTask(0);
        assertTrue(oneDayLate.isOverdue(deadline.plusDays(1)));
        assertEquals(1, oneDayLate.getDaysLate(deadline.plusDays(1)));
        Reward lateOne = oneDayLate.complete(hero, deadline.plusDays(1));
        assertEquals(50, lateOne.getXp());
        assertEquals(25, lateOne.getGold());

        WeeklyQuest threeDaysLate = new WeeklyQuest(12, "Telat 3 hari", "", deadline,
                Difficulty.MEDIUM, List.of("Sub 1"), BASE_DATE);
        threeDaysLate.toggleSubTask(0);
        assertEquals(3, threeDaysLate.getDaysLate(deadline.plusDays(3)));
        Reward lateThree = threeDaysLate.complete(hero, deadline.plusDays(3));
        assertEquals(50, lateThree.getXp());
        assertEquals(25, lateThree.getGold());
    }

    @Test
    void dailyQuestNeverOverdueRejectsBackdatedCompletionAndSerializes() throws Exception {
        Character hero = new Warrior("Nabil");
        DailyQuest daily = new DailyQuest(13, "Catatan kuliah", "Ringkas", Difficulty.MEDIUM, BASE_DATE);

        assertFalse(daily.isOverdue(BASE_DATE.plusDays(1)));
        assertFalse(daily.isOverdue(BASE_DATE.plusDays(5)));
        assertEquals(0, daily.getDaysLate(BASE_DATE.plusDays(5)));

        assertThrows(IllegalArgumentException.class, () -> daily.complete(hero, BASE_DATE.minusDays(1)));

        daily.complete(hero, BASE_DATE);

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(buffer)) {
            out.writeObject(daily);
        }
        DailyQuest restored;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(buffer.toByteArray()))) {
            restored = (DailyQuest) in.readObject();
        }
        assertEquals(BASE_DATE, restored.getLastCompletedDate());
        assertEquals(QuestStatus.COMPLETED, restored.getStatus());
        assertEquals(BASE_DATE, restored.getDeadline());
    }

    @Test
    void completedAndFailedQuestsCannotBeEditedOrCompletedAgain() {
        Character hero = new Warrior("Nabil");
        LocalDate deadline = BASE_DATE.plusDays(2);

        WeeklyQuest completed = new WeeklyQuest(14, "Sudah selesai", "Desc", deadline,
                Difficulty.EASY, List.of("Sub 1"), BASE_DATE);
        completed.toggleSubTask(0);
        completed.complete(hero, BASE_DATE);

        assertThrows(IllegalStateException.class, () -> completed.complete(hero, BASE_DATE));
        assertThrows(IllegalStateException.class, () -> completed.setTitle("Ubah"));
        assertThrows(IllegalStateException.class, () -> completed.setDescription("Ubah"));
        assertThrows(IllegalStateException.class, () -> completed.setDeadline(deadline.plusDays(1)));
        assertThrows(IllegalStateException.class, () -> completed.setDifficulty(Difficulty.HARD));

        WeeklyQuest failed = new WeeklyQuest(15, "Gagal", "Desc", deadline,
                Difficulty.EASY, List.of("Sub 1"), BASE_DATE);
        failed.markOverduePenaltyApplied();
        failed.markFailedPenaltyApplied();
        failed.markFailed();

        assertTrue(failed.isOverduePenaltyApplied());
        assertTrue(failed.isFailedPenaltyApplied());
        assertEquals(QuestStatus.FAILED, failed.getStatus());
        assertThrows(IllegalStateException.class, () -> failed.complete(hero, BASE_DATE));
        assertThrows(IllegalStateException.class, () -> failed.setTitle("Ubah"));
        assertThrows(IllegalStateException.class, () -> failed.setDeadline(deadline.plusDays(1)));
    }

    @Test
    void weeklyQuestSetSubTasksPreservesProgressAndRemainsAtomicOnError() {
        WeeklyQuest weekly = new WeeklyQuest(16, "Proyek", "", BASE_DATE.plusDays(5),
                Difficulty.HARD, List.of("Desain", "Implementasi"), BASE_DATE);
        weekly.toggleSubTask(0);

        weekly.setSubTasks(List.of("Desain", "Implementasi", "Testing"));
        assertEquals(List.of("Desain", "Implementasi", "Testing"), weekly.getSubTasks());
        assertEquals(List.of(true, false, false), weekly.getDoneFlags());

        assertThrows(IllegalArgumentException.class, () -> weekly.setSubTasks(List.of("Desain", "   ")));
        assertEquals(List.of("Desain", "Implementasi", "Testing"), weekly.getSubTasks());
        assertEquals(List.of(true, false, false), weekly.getDoneFlags());
    }

    @Test
    void rewardMultiplyAndPlusValidateEdgeCases() {
        Item potion = new TestItem("item_1", "Potion", 20, 1);
        Item elixir = new TestItem("item_2", "Elixir", 50, 2);

        Reward base = new Reward(100, 50, potion);
        assertThrows(IllegalArgumentException.class, () -> base.multiply(-0.5));
        assertThrows(IllegalArgumentException.class, () -> base.multiply(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> base.multiply(Double.POSITIVE_INFINITY));
        assertThrows(ArithmeticException.class, () -> base.multiply(1e12));
        assertThrows(ArithmeticException.class, () -> base.multiply(Double.MAX_VALUE));

        Reward combined = base.plus(new Reward(40, 25));
        assertEquals(140, combined.getXp());
        assertEquals(75, combined.getGold());
        assertEquals(potion, combined.getBonusItem());

        Reward fromRight = new Reward(10, 5).plus(new Reward(20, 10, elixir));
        assertEquals(elixir, fromRight.getBonusItem());

        assertThrows(IllegalArgumentException.class, () -> base.plus(new Reward(10, 5, elixir)));
    }

    private static final class TestItem extends Item {
        private static final long serialVersionUID = 1L;

        private TestItem(String id, String name, int price, int minLevel) {
            super(id, name, price, minLevel);
        }
    }

    private static void assertDailyReward(Character hero, Difficulty difficulty, int expectedXp, int expectedGold) {
        DailyQuest quest = new DailyQuest(1, "Daily " + difficulty, "", difficulty, BASE_DATE);
        Reward reward = quest.complete(hero, BASE_DATE);
        assertEquals(expectedXp, reward.getXp());
        assertEquals(expectedGold, reward.getGold());
    }

    private static void assertWeeklyReward(Character hero, Difficulty difficulty, int expectedXp, int expectedGold) {
        WeeklyQuest quest = new WeeklyQuest(1, "Weekly " + difficulty, "", BASE_DATE.plusDays(3),
                difficulty, List.of("Sub 1"), BASE_DATE);
        quest.toggleSubTask(0);
        Reward reward = quest.complete(hero, BASE_DATE);
        assertEquals(expectedXp, reward.getXp());
        assertEquals(expectedGold, reward.getGold());
    }
}
