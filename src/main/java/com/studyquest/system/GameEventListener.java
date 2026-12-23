package com.studyquest.system;

@FunctionalInterface
public interface GameEventListener {
    /** Penerbit mengirim QUEST_OVERDUE tepat sekali sebelum penyelesaian telat atau gagal. */
    void onEvent(GameEvent event);
}
