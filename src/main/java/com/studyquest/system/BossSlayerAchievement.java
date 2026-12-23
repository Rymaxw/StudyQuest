package com.studyquest.system;

public final class BossSlayerAchievement extends Achievement {
    private static final long serialVersionUID = 1L;

    public BossSlayerAchievement(String title, int requiredKills) {
        super("BS_" + requiredKills, title, "Kalahkan " + requiredKills + " boss.", requiredKills);
    }

    @Override
    protected int count(StudyStats stats) {
        return stats.getBossesDefeated();
    }
}
