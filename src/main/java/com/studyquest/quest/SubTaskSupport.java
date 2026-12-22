package com.studyquest.quest;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Helper stateless bersama untuk pengelolaan sub-tugas pada WeeklyQuest dan BossQuest. */
final class SubTaskSupport {
    private SubTaskSupport() {
    }

    static List<String> validateSubTasks(List<String> sourceSubTasks, String emptyMessage) {
        if (sourceSubTasks == null || sourceSubTasks.isEmpty()) {
            throw new IllegalArgumentException(emptyMessage);
        }
        List<String> validated = new ArrayList<>();
        for (String task : sourceSubTasks) {
            if (task == null || task.strip().isEmpty()) {
                throw new IllegalArgumentException("Nama sub-tugas tidak boleh kosong.");
            }
            validated.add(task.strip());
        }
        return validated;
    }

    static void initialize(
            List<String> subTasks,
            List<Boolean> doneFlags,
            List<String> sourceSubTasks,
            String emptyMessage
    ) {
        List<String> validated = validateSubTasks(sourceSubTasks, emptyMessage);
        subTasks.clear();
        doneFlags.clear();
        subTasks.addAll(validated);
        for (int i = 0; i < validated.size(); i++) {
            doneFlags.add(Boolean.FALSE);
        }
    }

    static void replacePreservingDoneFlags(
            List<String> subTasks,
            List<Boolean> doneFlags,
            List<String> newSubTasks,
            QuestStatus status,
            String emptyMessage
    ) {
        if (status != QuestStatus.ACTIVE) {
            throw new IllegalStateException("Sub-tugas hanya dapat diubah saat quest masih aktif.");
        }
        List<String> validated = validateSubTasks(newSubTasks, emptyMessage);
        Map<String, Deque<Boolean>> previousDone = new HashMap<>();
        for (int i = 0; i < subTasks.size(); i++) {
            previousDone.computeIfAbsent(subTasks.get(i), key -> new ArrayDeque<>())
                    .addLast(Boolean.TRUE.equals(doneFlags.get(i)));
        }
        subTasks.clear();
        doneFlags.clear();
        for (String task : validated) {
            subTasks.add(task);
            Deque<Boolean> flags = previousDone.get(task);
            boolean preserved = flags != null && !flags.isEmpty() && Boolean.TRUE.equals(flags.removeFirst());
            doneFlags.add(preserved);
        }
    }

    static void toggle(List<String> subTasks, List<Boolean> doneFlags, int index, QuestStatus status) {
        validateEditable(subTasks, index, status);
        boolean current = Boolean.TRUE.equals(doneFlags.get(index));
        doneFlags.set(index, !current);
    }

    static void setDone(List<String> subTasks, List<Boolean> doneFlags, int index, boolean done, QuestStatus status) {
        validateEditable(subTasks, index, status);
        doneFlags.set(index, done);
    }

    static boolean areAllDone(List<Boolean> doneFlags) {
        for (Boolean done : doneFlags) {
            if (!Boolean.TRUE.equals(done)) {
                return false;
            }
        }
        return true;
    }

    static double progress(List<String> subTasks, List<Boolean> doneFlags) {
        int doneCount = 0;
        for (Boolean done : doneFlags) {
            if (Boolean.TRUE.equals(done)) {
                doneCount++;
            }
        }
        return (double) doneCount / subTasks.size();
    }

    private static void validateEditable(List<String> subTasks, int index, QuestStatus status) {
        if (status != QuestStatus.ACTIVE) {
            throw new IllegalStateException("Sub-tugas tidak dapat diubah setelah quest selesai atau gagal.");
        }
        if (index < 0 || index >= subTasks.size()) {
            throw new IllegalArgumentException("Indeks sub-tugas tidak valid.");
        }
    }
}
