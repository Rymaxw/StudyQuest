package com.studyquest.battle;

import java.util.Objects;
import com.studyquest.quest.Reward;

/** Hasil akhir pertarungan: kemenangan beserta reward, atau kekalahan tanpa reward. */
public final class BattleResult {
    private final boolean won;
    private final Reward reward;
    private final boolean surrendered;
    private final String message;

    public BattleResult(boolean won, Reward reward, boolean surrendered, String message) {
        this.won = won;
        this.reward = Objects.requireNonNull(reward, "Reward hasil wajib diisi.");
        this.surrendered = surrendered;
        this.message = Objects.requireNonNull(message, "Pesan hasil wajib diisi.");
    }

    public boolean isWon() { return won; }
    public Reward getReward() { return reward; }
    public boolean isSurrendered() { return surrendered; }
    public String getMessage() { return message; }
}
