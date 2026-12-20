package com.studyquest.system;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Character;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.DailyQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Quest;
import com.studyquest.quest.QuestStatus;
import com.studyquest.quest.Reward;
import com.studyquest.quest.WeeklyQuest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Uji rollback keadaan penuh ketika penyimpanan edit, penyelesaian, buat, hapus, atau toggle quest gagal (Fix E).
 */
class QuestSaveFailureTest {
    @TempDir Path folder;

    @Test
    void failedSaveOnUpdateAndCompleteRollsBackAllMemoryStateAndAllowsCleanRetry() throws Exception {
        FaultyRepository repo = new FaultyRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("savefail", "secret123");
        controller.createCharacter("Warrior", "Tester");

        DailyQuest daily = (DailyQuest) controller.createQuest("Daily", "Judul Asli", "Desc asli",
                null, Difficulty.EASY, null);

        // 1. Injeksi IOException pada updateQuest -> judul di memori tetap "Judul Asli", tidak bocor ke saveNow()
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.updateQuest(
                daily.getId(), "Judul Ditolak", "Desc ditolak", daily.getDeadline(),
                Difficulty.HARD, null, null));
        assertEquals("Judul Asli", controller.getQuestById(daily.getId()).getTitle());
        assertEquals(Difficulty.EASY, controller.getQuestById(daily.getId()).getDifficulty());

        controller.saveNow();
        assertEquals("Judul Asli", repo.load("savefail").getQuestManager().findById(daily.getId()).getTitle());

        // 2. Injeksi IOException pada completeQuest -> status, XP, gold, streak, prestasi tetap bersih
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.completeQuest(daily.getId()));

        Quest afterFail = controller.getQuestById(daily.getId());
        Character heroAfterFail = controller.getState().getUser().getCharacter();
        assertEquals(QuestStatus.ACTIVE, afterFail.getStatus());
        assertNull(afterFail.getCompletedAt());
        assertEquals(0, heroAfterFail.getXp());
        assertEquals(0, heroAfterFail.getInventory().getGold());
        assertEquals(0, controller.getStats().getTotalCompleted());
        assertEquals(0, controller.getStats().getCurrentStreak());
        assertEquals(0, controller.getStats().getTotalXpEarned());
        assertTrue(controller.getAchievements().stream().noneMatch(Achievement::isUnlocked));

        // Simpan manual, logout, login ulang -> tetap ACTIVE di disk
        controller.saveNow();
        controller.logout();
        GameController reopened = new GameController(repo);
        reopened.login("savefail", "secret123");
        assertEquals(QuestStatus.ACTIVE, reopened.getQuestById(daily.getId()).getStatus());

        // 3. Coba lagi berhasil tepat sekali
        Reward reward = reopened.completeQuest(daily.getId());
        assertEquals(20, reward.getXp());
        assertEquals(QuestStatus.COMPLETED, reopened.getQuestById(daily.getId()).getStatus());
        assertEquals(1, reopened.getStats().getTotalCompleted());
        assertEquals(1, reopened.getStats().getCurrentStreak());
        assertEquals(20, reopened.getStats().getTotalXpEarned());
        assertThrows(IllegalStateException.class, () -> reopened.completeQuest(daily.getId()));
    }

    @Test
    void failedSaveOnCreateDeleteAndTogglePreservesConsistentState() throws Exception {
        FaultyRepository repo = new FaultyRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("rollback2", "secret123");
        controller.createCharacter("Warrior", "Roll");

        WeeklyQuest weekly = (WeeklyQuest) controller.createQuest("Weekly", "Tugas 1", "",
                LocalDate.now().plusDays(3), Difficulty.EASY, List.of("Sub 1", "Sub 2"));

        // Gagal create
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.createBossQuest("Boss Gagal", "",
                LocalDate.now().plusDays(5), Difficulty.HARD, MonsterType.SLIME, List.of("S1")));
        assertEquals(1, controller.getQuests().size());

        // Gagal toggle
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.toggleSubTask(weekly.getId(), 0));
        assertFalse(((WeeklyQuest) controller.getQuestById(weekly.getId())).getDoneFlags().get(0));

        // Gagal delete
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.deleteQuest(weekly.getId()));
        assertNotNull(controller.getQuestById(weekly.getId()));
        assertEquals(1, controller.getQuests().size());
    }

    private static final class FaultyRepository implements DataRepository {
        private final FileDataRepository delegate;
        boolean failNextSave;

        FaultyRepository(Path folder) {
            this.delegate = new FileDataRepository(folder);
        }

        @Override
        public void save(GameState state) throws IOException {
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Simulasi gagal tulis disk.");
            }
            delegate.save(state);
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
