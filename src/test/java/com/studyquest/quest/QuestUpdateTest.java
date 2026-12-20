package com.studyquest.quest;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.MonsterType;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Uji pembatasan updateQuest hanya pada atribut yang boleh diedit (Fix D).
 */
class QuestUpdateTest {
    @TempDir Path folder;

    @Test
    void replacementObjectCannotReopenCompletedDailyOrChangeTypeOrForeignId() {
        GameController controller = newController();
        DailyQuest daily = (DailyQuest) controller.createQuest("Daily", "Baca Bab 1", "Catatan",
                null, Difficulty.EASY, null);
        controller.completeQuest(daily.getId());
        assertEquals(QuestStatus.COMPLETED, controller.getQuestById(daily.getId()).getStatus());

        // Mencoba mengganti Daily selesai dengan objek baru ber-ID sama -> ditolak
        DailyQuest fakeFreshDaily = new DailyQuest(daily.getId(), "Daily Baru", "", Difficulty.HARD);
        assertThrows(IllegalStateException.class, () -> controller.updateQuest(fakeFreshDaily));
        assertEquals(QuestStatus.COMPLETED, controller.getQuestById(daily.getId()).getStatus());
        assertThrows(IllegalStateException.class, () -> controller.completeQuest(daily.getId()));

        // ID asing ditolak
        DailyQuest foreign = new DailyQuest(999, "Asing", "", Difficulty.EASY);
        assertThrows(IllegalArgumentException.class, () -> controller.updateQuest(foreign));

        // Tipe berbeda dengan ID sama ditolak
        WeeklyQuest activeWeekly = (WeeklyQuest) controller.createQuest("Weekly", "Tugas 1", "",
                LocalDate.now().plusDays(4), Difficulty.MEDIUM, List.of("A", "B"));
        DailyQuest wrongType = new DailyQuest(activeWeekly.getId(), "Ganti Tipe", "", Difficulty.EASY);
        assertThrows(IllegalArgumentException.class, () -> controller.updateQuest(wrongType));
    }

    @Test
    void updatePreservesDefeatedBossStatePendingRewardDuplicateSubtasksAndPenaltyFlags() {
        GameController controller = newController();
        LocalDate today = LocalDate.now();
        BossQuest boss = controller.createBossQuest("Tubes PBO", "Awal", today.plusDays(5),
                Difficulty.HARD, MonsterType.SLIME, List.of("Latihan", "Latihan", "Laporan"));
        controller.toggleSubTask(boss.getId(), 0); // centang "Latihan" pertama saja

        // Kalahkan boss terlebih dahulu (akademik masih ACTIVE)
        BattleEngine engine = controller.startBossBattle(boss.getId());
        while (engine.getState() == BattleState.PLAYER_TURN) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }
        Reward wonReward = engine.getResult().getReward();

        // Edit judul, deskripsi, dan urutkan ulang sub-tugas berulang -> bossDefeated & pendingReward tetap utuh
        Quest updated = controller.updateQuest(boss.getId(), "Tubes PBO Revisi", "Deskripsi baru",
                today.plusDays(6), Difficulty.EXTREME, MonsterType.SLIME,
                List.of("Laporan", "Latihan", "Latihan"));
        assertSame(controller.getQuestById(boss.getId()), updated);
        BossQuest after = (BossQuest) updated;
        assertEquals("Tubes PBO Revisi", after.getTitle());
        assertTrue(after.isBossDefeated());
        assertEquals(wonReward, after.getPendingBattleReward());
        assertFalse(after.isBattleRewardClaimed());
        assertEquals(List.of(false, true, false), after.getDoneFlags());

        // Mengubah tipe monster setelah boss kalah -> ditolak
        assertThrows(IllegalStateException.class, () -> controller.updateQuest(
                boss.getId(), "Tubes PBO Revisi", "Deskripsi", today.plusDays(6),
                Difficulty.EXTREME, MonsterType.DRAGON, List.of("Laporan", "Latihan")));

        // Validasi batas panjang judul 0, 100, 101 dan deadline sebelum pembuatan
        String hundred = "a".repeat(100);
        String hundredOne = "a".repeat(101);
        assertThrows(IllegalArgumentException.class, () -> controller.updateQuest(
                boss.getId(), "   ", "", today.plusDays(6), Difficulty.EASY, MonsterType.SLIME, List.of("A")));
        assertThrows(IllegalArgumentException.class, () -> controller.updateQuest(
                boss.getId(), hundredOne, "", today.plusDays(6), Difficulty.EASY, MonsterType.SLIME, List.of("A")));
        assertThrows(IllegalArgumentException.class, () -> controller.updateQuest(
                boss.getId(), hundred, "", boss.getCreatedAt().minusDays(1), Difficulty.EASY,
                MonsterType.SLIME, List.of("A")));

        Quest exact100 = controller.updateQuest(boss.getId(), hundred, "", today.plusDays(6),
                Difficulty.EASY, MonsterType.SLIME, List.of("A"));
        assertEquals(100, exact100.getTitle().length());
    }

    private GameController newController() {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("dtester", "secret123");
        controller.createCharacter("Warrior", "HeroD");
        return controller;
    }
}
