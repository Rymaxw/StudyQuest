package com.studyquest.system;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Character;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Quest;
import com.studyquest.quest.QuestManager;
import com.studyquest.quest.Reward;
import com.studyquest.quest.WeeklyQuest;

/** Delegasi internal GameController untuk transaksi CRUD, sub-tugas, penyelesaian, dan rollover Quest (Modul 2). */
final class QuestFacadeService {
    @FunctionalInterface
    interface IoSaver {
        void save() throws IOException;
    }

    record OverduePreparation(GameState state, int processedCount) {}
    record CreateQuestResult(GameState state, Quest quest) {}
    record UpdateQuestResult(GameState state, boolean updated) {}
    record UpdateQuestFieldsResult(GameState state, Quest quest) {}
    record DeleteQuestResult(GameState state, boolean removed) {}
    record CompleteQuestResult(GameState state, Reward reward) {}

    private final DataRepository repository;

    QuestFacadeService(DataRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    CreateQuestResult persistNewQuest(GameState state, Quest quest) {
        GameState candidate = state.deepCopy();
        Quest added = candidate.getQuestManager().addQuest(quest);
        try {
            repository.save(candidate);
        } catch (IOException exception) {
            throw new UncheckedIOException("Quest belum tersimpan. Coba lagi.", exception);
        }
        state.replaceQuestManager(candidate.getQuestManager());
        return new CreateQuestResult(state, added);
    }

    UpdateQuestResult updateQuest(GameState state, Quest quest, LocalDate today) {
        GameState candidate = state.deepCopy();
        boolean updated = candidate.getQuestManager().updateQuest(quest);
        if (updated) {
            commitUpdatedCandidate(candidate, today);
            return new UpdateQuestResult(candidate, true);
        }
        return new UpdateQuestResult(state, false);
    }

    UpdateQuestFieldsResult updateQuestFields(
            GameState state,
            int questId,
            String title,
            String description,
            LocalDate deadline,
            Difficulty difficulty,
            MonsterType bossType,
            List<String> subTasks,
            LocalDate today
    ) {
        GameState candidate = state.deepCopy();
        Quest updated = candidate.getQuestManager().updateQuestFields(
                questId, title, description, deadline, difficulty, bossType, subTasks);
        commitUpdatedCandidate(candidate, today);
        return new UpdateQuestFieldsResult(candidate, updated);
    }

    DeleteQuestResult deleteQuest(GameState state, int id) {
        Quest existing = state.getQuestManager().findById(id);
        String blockedReason = QuestManager.getDeletionBlockedReason(existing);
        if (blockedReason != null) {
            throw new IllegalStateException(blockedReason);
        }
        if (existing == null) {
            return new DeleteQuestResult(state, false);
        }
        GameState candidate = state.deepCopy();
        boolean removed = candidate.getQuestManager().removeQuest(id);
        if (removed) {
            try {
                repository.save(candidate);
            } catch (IOException exception) {
                throw new UncheckedIOException("Penghapusan quest belum tersimpan. Coba lagi.", exception);
            }
            state.replaceQuestManager(candidate.getQuestManager());
            return new DeleteQuestResult(state, true);
        }
        return new DeleteQuestResult(state, false);
    }

    void toggleSubTask(GameState state, int questId, int index, IoSaver saveNow) {
        Quest quest = state.getQuestManager().findById(questId);
        if (quest instanceof WeeklyQuest weekly) {
            weekly.toggleSubTask(index);
            saveSubTaskToggleOrRollback(() -> weekly.toggleSubTask(index), saveNow);
        } else if (quest instanceof BossQuest boss) {
            boss.toggleSubTask(index);
            saveSubTaskToggleOrRollback(() -> boss.toggleSubTask(index), saveNow);
        } else if (quest == null) {
            throw new IllegalArgumentException("Quest dengan id " + questId + " tidak ditemukan.");
        } else {
            throw new IllegalArgumentException("Quest ini tidak memiliki sub-tugas.");
        }
    }

    CompleteQuestResult completeQuest(GameState state, int questId, LocalDate today) {
        GameState candidate = state.deepCopy();
        Character candidateCharacter = candidate.getUser().getCharacter();
        Reward reward = candidate.getQuestManager().completeQuest(questId, candidateCharacter, today);
        try {
            repository.save(candidate);
        } catch (IOException exception) {
            throw new UncheckedIOException("Penyelesaian quest belum tersimpan. Coba lagi.", exception);
        }
        return new CompleteQuestResult(candidate, reward);
    }

    OverduePreparation prepareOverdue(GameState session, LocalDate today) {
        Character character = session.getUser().getCharacter();
        if (character == null || !session.getQuestManager().hasPendingOverdue(today)) {
            return new OverduePreparation(session, 0);
        }
        GameState candidate = session.deepCopy();
        int processed = candidate.getQuestManager().checkOverdue(candidate.getUser().getCharacter(), today);
        try {
            repository.save(candidate);
        } catch (IOException exception) {
            throw new UncheckedIOException("Pembaruan status quest belum tersimpan. Coba lagi.", exception);
        }
        return new OverduePreparation(candidate, processed);
    }

    private void commitUpdatedCandidate(GameState candidate, LocalDate today) {
        if (candidate.getQuestManager().hasPendingOverdue(today)) {
            candidate.getQuestManager().checkOverdue(candidate.getUser().getCharacter(), today);
        }
        try {
            repository.save(candidate);
        } catch (IOException exception) {
            throw new UncheckedIOException("Perubahan quest belum tersimpan. Coba lagi.", exception);
        }
    }

    private static void saveSubTaskToggleOrRollback(Runnable rollback, IoSaver saveNow) {
        try {
            saveNow.save();
        } catch (IOException exception) {
            rollback.run();
            throw new UncheckedIOException("Perubahan sub-tugas belum tersimpan. Coba lagi.", exception);
        }
    }
}
