package com.studyquest.battle;

public enum BattleState {
    PLAYER_TURN,
    MONSTER_TURN,
    WON,
    LOST;

    public boolean isFinished() {
        return this == WON || this == LOST;
    }
}
