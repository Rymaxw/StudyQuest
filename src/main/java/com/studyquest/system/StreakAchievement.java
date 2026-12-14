package com.studyquest.system;

/** Rentetan tugas tepat waktu, tanpa syarat login harian. */
public final class StreakAchievement extends Achievement {
    private static final long serialVersionUID = 1L;

    public StreakAchievement(String title, int requiredOnTimeTasks) {
        super("ST_" + requiredOnTimeTasks, title,
                "Selesaikan " + requiredOnTimeTasks + " tugas tepat waktu berturut-turut.", requiredOnTimeTasks);
    }

    @Override
    protected int count(StudyStats stats) {
        return stats.getCurrentStreak();
    }
}
