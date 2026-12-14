package com.studyquest.battle;

/** Status pertarungan bergiliran (TRD §7). */
public enum BattleState {
    PLAYER_TURN,
    MONSTER_TURN,
    WON,
    LOST;

    /** True jika pertarungan sudah selesai (menang atau kalah). */
    public boolean isFinished() {
        return this == WON || this == LOST;
    }
}
