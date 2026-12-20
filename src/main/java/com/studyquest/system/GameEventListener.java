package com.studyquest.system;

/** Penerima kejadian dari QuestManager. */
@FunctionalInterface
public interface GameEventListener {
    /**
     * Menerima satu kejadian setelah perubahan status berhasil.
     * Penerbit mengirim QUEST_OVERDUE sekali per quest, sebelum penyelesaian telat atau gagal.
     *
     * @param event kejadian yang akan diproses
     */
    void onEvent(GameEvent event);
}
