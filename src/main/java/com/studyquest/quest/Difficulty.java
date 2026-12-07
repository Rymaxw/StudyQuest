package com.studyquest.quest;

/**
 * Tingkat kesulitan quest beserta nilai reward dasar (PRD §8).
 */
public enum Difficulty {
    EASY(20, 10),
    MEDIUM(40, 20),
    HARD(70, 35),
    EXTREME(100, 50);

    private final int baseXp;
    private final int baseGold;

    Difficulty(int baseXp, int baseGold) {
        this.baseXp = baseXp;
        this.baseGold = baseGold;
    }

    public int getBaseXp() {
        return baseXp;
    }

    public int getBaseGold() {
        return baseGold;
    }

    public Reward toBaseReward() {
        return new Reward(baseXp, baseGold);
    }
}
