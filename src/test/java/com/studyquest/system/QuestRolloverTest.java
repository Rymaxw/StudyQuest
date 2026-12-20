package com.studyquest.system;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import com.studyquest.battle.MonsterType;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.DailyQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.QuestStatus;
import com.studyquest.quest.Reward;
import com.studyquest.quest.WeeklyQuest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Uji pergantian tanggal sebelum edit/hapus/toggle/selesai dengan Clock terkendali (Fix F).
 */
class QuestRolloverTest {
    private static final ZoneId ZONE = ZoneId.of("Asia/Jakarta");

    @TempDir Path folder;

    @Test
    void deletingWeeklyAfterMidnightBreaksStreakFirstAndAvoidsDuplicatePenalties() {
        MutableClock clock = new MutableClock(LocalDateTime.of(2026, 12, 10, 23, 59));
        CountingRepo repo = new CountingRepo(folder);
        GameController controller = new GameController(repo, clock);
        controller.register("roll1", "secret123");
        controller.createCharacter("Warrior", "Roll");

        DailyQuest daily = (DailyQuest) controller.createQuest("Daily", "Daily 1", "", null, Difficulty.EASY, null);
        WeeklyQuest weekly = (WeeklyQuest) controller.createQuest("Weekly", "Weekly Besok", "",
                LocalDate.of(2026, 12, 10), Difficulty.EASY, List.of("Sub 1"));
        controller.completeQuest(daily.getId());
        assertEquals(1, controller.getStats().getCurrentStreak());

        // Pemindaian hari yang sama tidak menulis disk sama sekali
        int writesBefore = repo.writes;
        assertEquals(0, controller.processOverdue());
        assertEquals(writesBefore, repo.writes);

        // Lewati tengah malam tanpa login ulang: 23:59 -> 00:01 (D+1)
        clock.set(LocalDateTime.of(2026, 12, 11, 0, 1));
        controller.deleteQuest(weekly.getId());

        // Streak sudah putus menjadi 0 sebelum hapus, dan Daily kembali ACTIVE
        assertEquals(0, controller.getStats().getCurrentStreak());
        assertEquals(QuestStatus.ACTIVE, controller.getQuestById(daily.getId()).getStatus());

        // Selesaikan Daily di hari baru -> streak jadi 1, penyelesaian kedua di hari sama ditolak
        controller.completeQuest(daily.getId());
        assertEquals(1, controller.getStats().getCurrentStreak());
        assertThrows(IllegalStateException.class, () -> controller.completeQuest(daily.getId()));

        // Lewatkan 2 hari Daily (12 dan 13 Des) -> streak tetap 1, tidak ada penalti XP
        int xpBefore = controller.getState().getUser().getCharacter().getXp();
        clock.set(LocalDateTime.of(2026, 12, 13, 9, 0));
        controller.processOverdue();
        assertEquals(1, controller.getStats().getCurrentStreak());
        assertEquals(xpBefore, controller.getState().getUser().getCharacter().getXp());
        assertEquals(QuestStatus.ACTIVE, controller.getQuestById(daily.getId()).getStatus());
    }

    @Test
    void weeklyEasyPayoutsAcrossD0D1D3D4AndXpPenaltyFloorsAtZero() {
        LocalDate base = LocalDate.of(2026, 12, 1);

        // D+0 -> 50 XP
        MutableClock clock0 = new MutableClock(base.atTime(10, 0));
        GameController c0 = newController(clock0, "d0user");
        WeeklyQuest w0 = (WeeklyQuest) c0.createQuest("Weekly", "W0", "", base, Difficulty.EASY, List.of("S"));
        c0.toggleSubTask(w0.getId(), 0);
        Reward r0 = c0.completeQuest(w0.getId());
        assertEquals(50, r0.getXp());

        // D+1 -> 25 XP
        MutableClock clock1 = new MutableClock(base.atTime(10, 0));
        GameController c1 = newController(clock1, "d1user");
        WeeklyQuest w1 = (WeeklyQuest) c1.createQuest("Weekly", "W1", "", base, Difficulty.EASY, List.of("S"));
        c1.toggleSubTask(w1.getId(), 0);
        clock1.set(base.plusDays(1).atTime(8, 0));
        Reward r1 = c1.completeQuest(w1.getId());
        assertEquals(25, r1.getXp());

        // D+3 -> 25 XP
        MutableClock clock3 = new MutableClock(base.atTime(10, 0));
        GameController c3 = newController(clock3, "d3user");
        WeeklyQuest w3 = (WeeklyQuest) c3.createQuest("Weekly", "W3", "", base, Difficulty.EASY, List.of("S"));
        c3.toggleSubTask(w3.getId(), 0);
        clock3.set(base.plusDays(3).atTime(8, 0));
        Reward r3 = c3.completeQuest(w3.getId());
        assertEquals(25, r3.getXp());

        // D+4 dengan XP awal 15 -> FAILED tanpa reward, XP menjadi 5 (tidak berkurang lagi pada scan ulang)
        MutableClock clock4 = new MutableClock(base.atTime(10, 0));
        GameController c4 = newController(clock4, "d4user");
        c4.getState().getUser().getCharacter().gainXP(15);
        WeeklyQuest w4 = (WeeklyQuest) c4.createQuest("Weekly", "W4", "", base, Difficulty.EASY, List.of("S"));
        c4.toggleSubTask(w4.getId(), 0);
        clock4.set(base.plusDays(4).atTime(8, 0));
        assertThrows(IllegalStateException.class, () -> c4.completeQuest(w4.getId()));
        assertEquals(QuestStatus.FAILED, c4.getQuestById(w4.getId()).getStatus());
        assertEquals(5, c4.getState().getUser().getCharacter().getXp());
        assertEquals(0, c4.processOverdue());
        assertEquals(5, c4.getState().getUser().getCharacter().getXp());

        // D+4 dengan XP awal 5 -> XP menjadi 0 (floor di 0)
        MutableClock clockFloor = new MutableClock(base.atTime(10, 0));
        GameController cFloor = newController(clockFloor, "flooruser");
        cFloor.getState().getUser().getCharacter().gainXP(5);
        BossQuest boss4 = cFloor.createBossQuest("Boss4", "", base, Difficulty.EASY, MonsterType.SLIME, List.of("S"));
        clockFloor.set(base.plusDays(4).atTime(8, 0));
        cFloor.processOverdue();
        assertEquals(QuestStatus.FAILED, cFloor.getQuestById(boss4.getId()).getStatus());
        assertEquals(0, cFloor.getState().getUser().getCharacter().getXp());
    }

    @Test
    void rolloverFailureAbortsActionAndValidRolloverPersistsEvenWhenSubsequentActionFails() throws Exception {
        MutableClock clock = new MutableClock(LocalDateTime.of(2026, 12, 10, 23, 59));
        CountingRepo repo = new CountingRepo(folder);
        GameController controller = new GameController(repo, clock);
        controller.register("rollerr", "secret123");
        controller.createCharacter("Warrior", "Err");

        DailyQuest daily = (DailyQuest) controller.createQuest("Daily", "D", "", null, Difficulty.EASY, null);
        WeeklyQuest weekly = (WeeklyQuest) controller.createQuest("Weekly", "W", "",
                LocalDate.of(2026, 12, 10), Difficulty.EASY, List.of("S1"));
        controller.completeQuest(daily.getId());
        assertEquals(1, controller.getStats().getCurrentStreak());

        // Lewati ke D+4 lalu gagal simpan rollover -> aksi dibatalkan, state memori bersih
        clock.set(LocalDateTime.of(2026, 12, 14, 10, 0));
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.completeQuest(weekly.getId()));
        assertEquals(1, controller.getStats().getCurrentStreak());
        assertEquals(QuestStatus.ACTIVE, controller.getQuestById(weekly.getId()).getStatus());

        // Coba lagi -> rollover tersimpan sah (FAILED & streak 0), meski completeQuest kemudian ditolak
        assertThrows(IllegalStateException.class, () -> controller.completeQuest(weekly.getId()));
        assertEquals(0, controller.getStats().getCurrentStreak());
        assertEquals(QuestStatus.FAILED, controller.getQuestById(weekly.getId()).getStatus());
        assertEquals(QuestStatus.FAILED, repo.load("rollerr").getQuestManager().findById(weekly.getId()).getStatus());
    }

    @Test
    void editingDeadlineToPastDateProcessesOverdueImpactImmediately() {
        MutableClock clock = new MutableClock(LocalDateTime.of(2026, 12, 10, 10, 0));
        GameController controller = newController(clock, "editpast");
        DailyQuest daily = (DailyQuest) controller.createQuest("Daily", "D", "", null, Difficulty.EASY, null);
        WeeklyQuest weekly = (WeeklyQuest) controller.createQuest("Weekly", "W", "",
                LocalDate.of(2026, 12, 15), Difficulty.EASY, List.of("S1"));
        controller.completeQuest(daily.getId());
        assertEquals(1, controller.getStats().getCurrentStreak());

        // Maju 2 hari ke 12 Des, lalu ubah deadline weekly mundur ke 10 Des (>= createdAt, tapi sudah lewat hari ini)
        clock.set(LocalDateTime.of(2026, 12, 12, 10, 0));
        controller.updateQuest(weekly.getId(), "W", "", LocalDate.of(2026, 12, 10),
                Difficulty.EASY, null, List.of("S1"));
        assertEquals(0, controller.getStats().getCurrentStreak());
        assertTrue(((WeeklyQuest) controller.getQuestById(weekly.getId())).isOverduePenaltyApplied());
    }

    @Test
    void loginFromBackupPreservesRecoveryFlagAcrossOverdueAndDailyRollover() throws Exception {
        LocalDate day1 = LocalDate.of(2026, 12, 10);
        MutableClock clock = new MutableClock(day1.atTime(10, 0));
        FileDataRepository repo = new FileDataRepository(folder);
        GameController controller = new GameController(repo, clock);
        controller.register("bakroll", "secret123");
        controller.createCharacter("Warrior", "Backup");

        DailyQuest daily = (DailyQuest) controller.createQuest("Daily", "Daily Kemarin", "",
                null, Difficulty.EASY, null);
        WeeklyQuest weekly = (WeeklyQuest) controller.createQuest("Weekly", "Weekly Lewat", "",
                day1, Difficulty.EASY, List.of("Sub 1"));
        controller.completeQuest(daily.getId());
        controller.saveNow(); // pastikan .dat dan .bak sama-sama memuat progres hari ke-1
        controller.logout();

        // Rusak .dat agar login memulihkan dari .bak, lalu maju ke hari berikutnya
        Files.writeString(folder.resolve("bakroll.dat"), "corrupted-primary");
        clock.set(day1.plusDays(1).atTime(9, 0));

        GameController reopened = new GameController(repo, clock);
        reopened.login("bakroll", "secret123");

        assertTrue(reopened.getState().isRecoveredFromBackup(),
                "Flag pemulihan backup harus tetap true setelah rollover saat login");
        assertEquals(QuestStatus.ACTIVE, reopened.getQuestById(daily.getId()).getStatus());
        assertEquals(day1.plusDays(1), reopened.getQuestById(daily.getId()).getDeadline());
        assertTrue(((WeeklyQuest) reopened.getQuestById(weekly.getId())).isOverduePenaltyApplied());
        assertEquals(0, reopened.getStats().getCurrentStreak());
    }

    private GameController newController(MutableClock clock, String username) {
        GameController controller = new GameController(new FileDataRepository(folder), clock);
        controller.register(username, "secret123");
        controller.createCharacter("Warrior", "Hero");
        return controller;
    }

    private static final class MutableClock extends Clock {
        private Instant instant;

        MutableClock(LocalDateTime initial) {
            this.instant = initial.atZone(ZONE).toInstant();
        }

        void set(LocalDateTime dateTime) {
            this.instant = dateTime.atZone(ZONE).toInstant();
        }

        @Override
        public ZoneId getZone() {
            return ZONE;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    private static final class CountingRepo implements DataRepository {
        private final FileDataRepository delegate;
        int writes;
        boolean failNextSave;

        CountingRepo(Path folder) {
            this.delegate = new FileDataRepository(folder);
        }

        @Override
        public void save(GameState state) throws IOException {
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Simulasi gagal simpan rollover.");
            }
            delegate.save(state);
            writes++;
        }

        @Override
        public GameState load(String username) throws IOException {
            return delegate.load(username);
        }

        @Override
        public boolean exists(String username) {
            return delegate.exists(username);
        }
    }
}
