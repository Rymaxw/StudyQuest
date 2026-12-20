package com.studyquest.quest;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Character;
import com.studyquest.character.Warrior;
import com.studyquest.system.AchievementTracker;
import com.studyquest.system.EventType;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameEvent;
import com.studyquest.system.GameState;
import com.studyquest.system.StudyStats;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BossQuestAndManagerTest {
    private static final LocalDate BASE_DATE = LocalDate.of(2026, 11, 20);

    @TempDir Path folder;

    @Test
    void bossQuestRewardsMatchAllDifficultiesAndLatePenalties() {
        Character hero = new Warrior("Nabil");
        assertBossReward(hero, Difficulty.EASY, 80, 40);
        assertBossReward(hero, Difficulty.MEDIUM, 160, 80);
        assertBossReward(hero, Difficulty.HARD, 280, 140);
        assertBossReward(hero, Difficulty.EXTREME, 400, 200);

        LocalDate deadline = BASE_DATE.plusDays(4);
        BossQuest lateBoss = new BossQuest(10, "UAS PBO", "Persiapan", deadline,
                Difficulty.MEDIUM, MonsterType.GOBLIN, List.of("Belajar"), BASE_DATE);
        lateBoss.toggleSubTask(0);
        Reward half = lateBoss.complete(hero, deadline.plusDays(2));
        assertEquals(80, half.getXp());
        assertEquals(40, half.getGold());
    }

    @Test
    void bossQuestProgressWeakeningAcademicAndBattleClaimRules() {
        Character hero = new Warrior("Nabil");
        BossQuest boss = new BossQuest(11, "Tubes PBO", "Sprint", BASE_DATE.plusDays(7),
                Difficulty.HARD, MonsterType.DRAGON, List.of("Desain", "Coding"), BASE_DATE);

        assertEquals(0, Double.compare(0.0, boss.getSubTaskProgress()));
        assertThrows(IllegalStateException.class, boss::markAcademicCompleted);
        assertThrows(IllegalStateException.class, () -> boss.complete(hero, BASE_DATE));

        boss.toggleSubTask(0);
        assertEquals(0, Double.compare(0.5, boss.getSubTaskProgress()));
        assertThrows(IllegalStateException.class, boss::markAcademicCompleted);

        // Menang battle tidak mengubah academicDone dan tetap terpisah
        boss.markBossDefeated();
        assertTrue(boss.isBossDefeated());
        assertFalse(boss.isAcademicDone());
        assertEquals(QuestStatus.ACTIVE, boss.getStatus());

        // Klaim kedua ditolak
        assertFalse(boss.isBattleRewardClaimed());
        boss.markBattleRewardClaimed();
        assertTrue(boss.isBattleRewardClaimed());
        assertThrows(IllegalStateException.class, boss::markBattleRewardClaimed);

        // Semua sub-tugas dicentang -> akademik bisa diselesaikan
        boss.toggleSubTask(1);
        assertEquals(0, Double.compare(1.0, boss.getSubTaskProgress()));
        Reward academicReward = boss.complete(hero, BASE_DATE);
        assertEquals(280, academicReward.getXp());
        assertEquals(140, academicReward.getGold());
        assertTrue(boss.isAcademicDone());
        assertEquals(QuestStatus.COMPLETED, boss.getStatus());
    }

    @Test
    void questFactoryCreatesAllTypesAndRejectsInvalidType() {
        Quest daily = QuestFactory.create("Daily", "Review", "Catat",
                null, Difficulty.EASY, null, BASE_DATE);
        assertTrue(daily instanceof DailyQuest);
        assertEquals(BASE_DATE, daily.getDeadline());

        Quest weekly = QuestFactory.create("Weekly", "Tugas 1", "Desc",
                BASE_DATE.plusDays(5), Difficulty.MEDIUM, List.of("Sub 1"), BASE_DATE);
        assertTrue(weekly instanceof WeeklyQuest);

        BossQuest boss = QuestFactory.createBoss("Ujian Akhir", "",
                BASE_DATE.plusDays(10), Difficulty.EXTREME, MonsterType.DRAGON,
                List.of("Ringkas materi"), BASE_DATE);
        assertEquals(MonsterType.DRAGON, boss.getBossType());

        BossQuest quickBoss = QuestFactory.createBoss("Boss Kilat", MonsterType.SLIME);
        assertEquals(MonsterType.SLIME, quickBoss.getBossType());

        assertThrows(IllegalArgumentException.class, () ->
                QuestFactory.create("Unknown", "Judul", "", BASE_DATE, Difficulty.EASY, null, BASE_DATE));
    }

    @Test
    void checkOverdueIsIdempotentAndFailsAfterThreeDaysWithXpPenalty() {
        Character hero = new Warrior("Nabil");
        hero.gainXP(25);
        QuestManager manager = new QuestManager();
        List<GameEvent> events = new ArrayList<>();
        manager.addListener(events::add);

        LocalDate deadline = BASE_DATE.plusDays(2);
        WeeklyQuest lateTwoDays = new WeeklyQuest(0, "Tugas Telat 2 Hari", "",
                deadline, Difficulty.EASY, List.of("Sub"), BASE_DATE);
        WeeklyQuest lateFourDays = new WeeklyQuest(0, "Tugas Telat 4 Hari", "",
                deadline.minusDays(2), Difficulty.EASY, List.of("Sub"), BASE_DATE.minusDays(2));
        DailyQuest missedDaily = new DailyQuest(0, "Daily Terlewat", "", Difficulty.EASY, BASE_DATE);

        manager.addQuest(lateTwoDays);
        manager.addQuest(lateFourDays);
        manager.addQuest(missedDaily);

        LocalDate checkDay = deadline.plusDays(2); // lateTwoDays: +2 hari, lateFourDays: +4 hari
        int firstRun = manager.checkOverdue(hero, checkDay);
        assertEquals(2, firstRun);
        assertEquals(QuestStatus.ACTIVE, lateTwoDays.getStatus());
        assertEquals(QuestStatus.FAILED, lateFourDays.getStatus());
        assertEquals(QuestStatus.ACTIVE, missedDaily.getStatus());
        assertEquals(checkDay, missedDaily.getDeadline());
        assertEquals(15, hero.getXp()); // 25 - 10 penalti FAILED (hanya sekali)

        long overdueEvents = events.stream().filter(e -> e.getType() == EventType.QUEST_OVERDUE).count();
        long failedEvents = events.stream().filter(e -> e.getType() == EventType.QUEST_FAILED).count();
        assertEquals(2, overdueEvents);
        assertEquals(1, failedEvents);

        // Panggilan kedua di hari yang sama tidak mengirim event atau mengurangi XP lagi
        int secondRun = manager.checkOverdue(hero, checkDay);
        assertEquals(0, secondRun);
        assertEquals(15, hero.getXp());
        assertEquals(3, events.size());

        // loseXP pada karakter tidak boleh negatif
        hero.loseXP(100);
        assertEquals(0, hero.getXp());
    }

    @Test
    void checkOverdueSingleQuestCalledTwiceFiresOnlyOneOverdueEvent() {
        Character hero = new Warrior("Nabil");
        QuestManager manager = new QuestManager();
        StudyStats stats = new StudyStats();
        AchievementTracker tracker = new AchievementTracker(stats);
        List<GameEvent> events = new ArrayList<>();
        manager.addListener(tracker);
        manager.addListener(events::add);

        DailyQuest daily = new DailyQuest(0, "Latihan", "", Difficulty.EASY, BASE_DATE);
        manager.addQuest(daily);
        manager.completeQuest(daily.getId(), hero, BASE_DATE);
        assertEquals(1, stats.getCurrentStreak());

        LocalDate deadline = BASE_DATE.plusDays(2);
        WeeklyQuest weekly = new WeeklyQuest(0, "Laporan", "", deadline,
                Difficulty.MEDIUM, List.of("Draft"), BASE_DATE);
        manager.addQuest(weekly);

        LocalDate lateDay = deadline.plusDays(1);
        assertEquals(1, manager.checkOverdue(hero, lateDay));
        assertEquals(0, manager.checkOverdue(hero, lateDay));
        assertEquals(1, events.stream().filter(e -> e.getType() == EventType.QUEST_OVERDUE).count());
        assertEquals(0, stats.getCurrentStreak());

        // Mengubah deadline atau menghapus quest tidak mengembalikan streak yang sudah pecah
        weekly.setDeadline(lateDay.plusDays(5));
        assertTrue(weekly.isOverduePenaltyApplied());
        assertTrue(manager.removeQuest(weekly.getId()));
        assertEquals(0, stats.getCurrentStreak());
    }

    @Test
    void missedDailyDoesNotBreakStreakAndCanBeFilteredAndSorted() {
        Character hero = new Warrior("Nabil");
        QuestManager manager = new QuestManager();
        StudyStats stats = new StudyStats();
        manager.addListener(new AchievementTracker(stats));

        DailyQuest daily = new DailyQuest(0, "Baca Jurnal", "", Difficulty.EASY, BASE_DATE);
        WeeklyQuest weeklyEarly = new WeeklyQuest(0, "Tugas Awal", "", BASE_DATE.plusDays(2),
                Difficulty.EASY, List.of("S1"), BASE_DATE);
        BossQuest bossLater = new BossQuest(0, "Tubes Akhir", "", BASE_DATE.plusDays(8),
                Difficulty.HARD, MonsterType.GOBLIN, List.of("S1"), BASE_DATE);

        manager.addQuest(bossLater);
        manager.addQuest(daily);
        manager.addQuest(weeklyEarly);

        manager.completeQuest(daily.getId(), hero, BASE_DATE);
        assertEquals(1, stats.getCurrentStreak());

        // Terlewat di BASE_DATE + 1, cek pada BASE_DATE + 2 -> streak tetap 1, XP tidak berkurang
        int xpBefore = hero.getXp();
        LocalDate twoDaysLater = BASE_DATE.plusDays(2);
        manager.checkOverdue(hero, twoDaysLater);
        assertEquals(1, stats.getCurrentStreak());
        assertEquals(xpBefore, hero.getXp());
        assertEquals(QuestStatus.ACTIVE, daily.getStatus());
        assertEquals(twoDaysLater, daily.getDeadline());

        // Selesaikan lagi di hari baru -> streak jadi 2
        manager.completeQuest(daily.getId(), hero, twoDaysLater);
        assertEquals(2, stats.getCurrentStreak());

        assertEquals(1, manager.filterByType("Daily").size());
        assertEquals(1, manager.filterByType("Weekly").size());
        assertEquals(1, manager.filterByType("Boss").size());
        assertEquals(QuestStatus.COMPLETED, daily.getStatus());
        assertEquals(2, manager.getActiveQuests().size());

        List<Quest> sorted = manager.sortByDeadline();
        assertEquals(daily.getId(), sorted.get(0).getId());
        assertEquals(weeklyEarly.getId(), sorted.get(1).getId());
        assertEquals(bossLater.getId(), sorted.get(2).getId());
    }

    @Test
    void gameControllerPersistsQuestsRewiresListenerAndIntegratesBossBattle() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("nabil", "secret123");
        controller.createCharacter("Warrior", "Nabil");

        LocalDate today = LocalDate.now();
        Quest daily = controller.createQuest("Daily", "Latihan PBO", "30 menit",
                null, Difficulty.EASY, null);
        BossQuest boss = controller.createBossQuest("Tubes StudyQuest", "Modul 2",
                today.plusDays(7), Difficulty.HARD, MonsterType.SLIME, List.of("Kode", "Test"));

        controller.toggleSubTask(boss.getId(), 0);
        controller.toggleSubTask(boss.getId(), 1);
        assertEquals(0, Double.compare(1.0, ((BossQuest) controller.getQuestById(boss.getId())).getSubTaskProgress()));

        Reward dailyReward = controller.completeQuest(daily.getId());
        assertEquals(20, dailyReward.getXp());
        assertEquals(1, controller.getStats().getCurrentStreak());

        // Mulai battle memakai BossQuest -> pelemahan 40% dari HP dasar Slime (60 -> 36), ATK tetap 8
        BattleEngine engine = controller.startBossBattle(boss.getId());
        assertEquals(36, engine.getMonster().getMaxHp());
        assertEquals(8, engine.getMonster().getAttack());

        while (engine.getState() == BattleState.PLAYER_TURN) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }
        assertEquals(BattleState.WON, engine.getState());
        assertTrue(((BossQuest) controller.getQuestById(boss.getId())).isBossDefeated());
        assertFalse(((BossQuest) controller.getQuestById(boss.getId())).isAcademicDone());
        assertEquals(1, controller.getStats().getBossesDefeated());

        controller.claimBossReward(boss.getId());
        assertTrue(((BossQuest) controller.getQuestById(boss.getId())).isBattleRewardClaimed());
        assertThrows(IllegalStateException.class, () -> controller.claimBossReward(boss.getId()));

        // Logout lalu login ulang -> GameState.rewire() pasang listener ulang tanpa duplikasi
        controller.logout();
        GameController reopened = new GameController(new FileDataRepository(folder));
        reopened.login("nabil", "secret123");
        GameState loadedState = reopened.getState();
        loadedState.rewire();

        assertEquals(2, reopened.getQuests().size());
        assertEquals(1, reopened.getStats().getCurrentStreak());
        assertEquals(1, reopened.getStats().getBossesDefeated());

        Reward bossAcademicReward = reopened.completeQuest(boss.getId());
        assertEquals(280, bossAcademicReward.getXp());
        assertEquals(2, reopened.getStats().getTotalCompleted());
        assertEquals(2, reopened.getStats().getCurrentStreak());
    }

    @Test
    void markAcademicCompletedUnifiesStatusCompletedAtAndPreventsLaterFailure() {
        Character hero = new Warrior("Nabil");
        hero.gainXP(20);
        LocalDate deadline = BASE_DATE.plusDays(2);
        BossQuest boss = new BossQuest(0, "Tubes Unified", "Cek transisi", deadline,
                Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1", "Sub 2"), BASE_DATE);
        QuestManager manager = new QuestManager();
        manager.addQuest(boss);

        // Belum semua sub-tugas dicentang -> ditolak
        boss.toggleSubTask(0);
        assertThrows(IllegalStateException.class, () -> boss.markAcademicCompleted(deadline));
        assertEquals(QuestStatus.ACTIVE, boss.getStatus());
        assertFalse(boss.isAcademicDone());
        assertNull(boss.getCompletedAt());

        // D+4 ditolak
        boss.toggleSubTask(1);
        assertThrows(IllegalStateException.class, () -> boss.markAcademicCompleted(deadline.plusDays(4)));
        assertEquals(QuestStatus.ACTIVE, boss.getStatus());

        // D+3 diterima dan menyatukan COMPLETED + completedAt + academicDone tanpa mengubah status battle
        boss.markAcademicCompleted(deadline.plusDays(3));
        assertEquals(QuestStatus.COMPLETED, boss.getStatus());
        assertTrue(boss.isAcademicDone());
        assertEquals(deadline.plusDays(3), boss.getCompletedAt());
        assertFalse(boss.isBossDefeated());
        assertNull(boss.getPendingBattleReward());
        assertFalse(boss.isAcademicStateInconsistent());

        // Pemanggilan ganda ditolak
        assertThrows(IllegalStateException.class, () -> boss.markAcademicCompleted(deadline.plusDays(3)));

        // Pemindaian overdue D+5 tidak menghukum atau mengubah status menjadi FAILED
        int processed = manager.checkOverdue(hero, deadline.plusDays(5));
        assertEquals(0, processed);
        assertEquals(QuestStatus.COMPLETED, boss.getStatus());
        assertEquals(20, hero.getXp());
    }

    private static void assertBossReward(Character hero, Difficulty difficulty, int expectedXp, int expectedGold) {
        BossQuest boss = new BossQuest(1, "Boss " + difficulty, "", BASE_DATE.plusDays(3),
                difficulty, MonsterType.SLIME, List.of("Sub 1"), BASE_DATE);
        boss.toggleSubTask(0);
        Reward reward = boss.complete(hero, BASE_DATE);
        assertEquals(expectedXp, reward.getXp());
        assertEquals(expectedGold, reward.getGold());
    }
}
