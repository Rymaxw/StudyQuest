package com.studyquest.system;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Character;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.DailyQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Quest;
import com.studyquest.quest.QuestManager;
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
        int expectedNextId = weekly.getId() + 1;

        // Gagal create -> nextId tidak melompat
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.createBossQuest("Boss Gagal", "",
                LocalDate.now().plusDays(5), Difficulty.HARD, MonsterType.SLIME, List.of("S1")));
        assertEquals(1, controller.getQuests().size());

        DailyQuest second = (DailyQuest) controller.createQuest("Daily", "Tugas 2", "",
                null, Difficulty.EASY, null);
        assertEquals(expectedNextId, second.getId(),
                "Rollback createQuest harus memulihkan nextId agar tidak melompat");

        DailyQuest third = (DailyQuest) controller.createQuest("Daily", "Tugas 3", "",
                null, Difficulty.EASY, null);
        assertEquals(List.of(weekly.getId(), second.getId(), third.getId()),
                controller.getQuests().stream().map(Quest::getId).toList());

        // Gagal toggle
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.toggleSubTask(weekly.getId(), 0));
        assertFalse(((WeeklyQuest) controller.getQuestById(weekly.getId())).getDoneFlags().get(0));

        // Gagal delete pada quest tengah -> urutan daftar tetap utuh
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.deleteQuest(second.getId()));
        assertNotNull(controller.getQuestById(second.getId()));
        assertEquals(List.of(weekly.getId(), second.getId(), third.getId()),
                controller.getQuests().stream().map(Quest::getId).toList(),
                "Rollback deleteQuest harus mempertahankan urutan daftar quest");
    }

    @Test
    void repeatedCreateAndDeleteKeepOnlyLiveTrackerAndPreserveLegitimateListenersWithoutDuplicates() throws Exception {
        FaultyRepository repo = new FaultyRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("res1user", "secret123");
        controller.createCharacter("Warrior", "ListenerHero");

        GameState state = controller.getState();
        Character heroBefore = state.getUser().getCharacter();
        AchievementTracker liveTracker = state.getTracker();
        assertEquals(List.of(liveTracker), state.getQuestManager().getListeners());

        // 1. Repeated create/delete without custom listener -> always exactly 1 listener (liveTracker)
        DailyQuest q1 = (DailyQuest) controller.createQuest("Daily", "Q1", "", null, Difficulty.EASY, null);
        DailyQuest q2 = (DailyQuest) controller.createQuest("Daily", "Q2", "", null, Difficulty.EASY, null);
        assertSame(heroBefore, controller.getState().getUser().getCharacter());
        assertEquals(List.of(liveTracker), controller.getState().getQuestManager().getListeners());

        assertTrue(controller.deleteQuest(q1.getId()));
        assertEquals(List.of(liveTracker), controller.getState().getQuestManager().getListeners());

        // 2. Attach legitimate custom listener, then perform repeated create/delete + failed rollbacks
        List<GameEvent> customEvents = new ArrayList<>();
        GameEventListener customListener = customEvents::add;
        controller.getState().getQuestManager().addListener(customListener);

        BossQuest boss = controller.createBossQuest("Boss L1", "", LocalDate.now().plusDays(5),
                Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));
        DailyQuest q3 = (DailyQuest) controller.createQuest("Daily", "Q3", "", null, Difficulty.EASY, null);

        int expectedNextId = q3.getId() + 1;
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class,
                () -> controller.createQuest("Daily", "Q_FAIL", "", null, Difficulty.EASY, null));
        DailyQuest q4 = (DailyQuest) controller.createQuest("Daily", "Q4", "", null, Difficulty.EASY, null);
        assertEquals(expectedNextId, q4.getId());

        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.deleteQuest(q3.getId()));
        assertEquals(List.of(q2.getId(), boss.getId(), q3.getId(), q4.getId()),
                controller.getQuests().stream().map(Quest::getId).toList());
        assertTrue(controller.deleteQuest(q3.getId()));

        List<GameEventListener> listenersAfterOps = controller.getState().getQuestManager().getListeners();
        assertEquals(2, listenersAfterOps.size());
        assertEquals(List.of(liveTracker), listenersAfterOps.stream()
                .filter(AchievementTracker.class::isInstance).toList(),
                "Replaced QuestManager harus hanya menyimpan satu live AchievementTracker tanpa kandidat stale");
        assertTrue(listenersAfterOps.contains(customListener),
                "Listener sah non-tracker harus dipertahankan melintasi create/delete");
        assertSame(heroBefore, controller.getState().getUser().getCharacter());

        // 3. Direct replaceQuestManager strips foreign tracker while preserving legitimate listeners on both sides
        GameState candidateCopy = state.deepCopy();
        List<GameEvent> updatedSideEvents = new ArrayList<>();
        GameEventListener updatedSideListener = updatedSideEvents::add;
        QuestManager candidateQm = candidateCopy.getQuestManager();
        candidateQm.addListener(updatedSideListener);
        state.replaceQuestManager(candidateQm);

        List<GameEventListener> mergedListeners = state.getQuestManager().getListeners();
        assertEquals(3, mergedListeners.size());
        assertEquals(List.of(liveTracker), mergedListeners.stream()
                .filter(AchievementTracker.class::isInstance).toList());
        assertTrue(mergedListeners.contains(customListener));
        assertTrue(mergedListeners.contains(updatedSideListener));

        // 4. Direct domain notifications fire once per live listener with zero duplicate notifications
        LocalDate today = LocalDate.of(2026, 12, 22);
        state.getQuestManager().completeQuest(q2.getId(), heroBefore, today);
        state.getQuestManager().recordBossDefeated(boss.getId(), today);

        assertEquals(1, state.getStats().getTotalCompleted());
        assertEquals(1, state.getStats().getBossesDefeated());
        assertEquals(2, customEvents.size());
        assertEquals(2, updatedSideEvents.size());
        assertEquals(EventType.QUEST_COMPLETED, customEvents.get(0).getType());
        assertEquals(EventType.BOSS_DEFEATED, customEvents.get(1).getType());

        // 5. Save and reload compatibility preserves quest list and single live tracker
        controller.saveNow();
        GameState reloaded = repo.load("res1user");
        assertEquals(List.of(q2.getId(), boss.getId(), q4.getId()),
                reloaded.getQuestManager().getAllQuests().stream().map(Quest::getId).toList());
        assertEquals(List.of(reloaded.getTracker()), reloaded.getQuestManager().getListeners());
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
