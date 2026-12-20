package com.studyquest.system;

/** Jumlah quest akademik yang berhasil diselesaikan, termasuk yang terlambat. */
public final class QuestCountAchievement extends Achievement {
    private static final long serialVersionUID = 1L;

    public QuestCountAchievement(String title, int requiredCount) {
        super("QC_" + requiredCount, title, "Selesaikan " + requiredCount + " quest.", requiredCount);
    }

    @Override
    protected int count(StudyStats stats) {
        return stats.getTotalCompleted();
    }
}
