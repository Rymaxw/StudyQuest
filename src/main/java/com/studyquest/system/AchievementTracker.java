package com.studyquest.system;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Memperbarui statistik sekali, lalu memeriksa semua pencapaian pada tanggal kejadian. */
public final class AchievementTracker implements GameEventListener, Serializable {
    private static final long serialVersionUID = 1L;

    private final StudyStats stats;
    private final List<Achievement> achievements = new ArrayList<>();

    public AchievementTracker(StudyStats stats) {
        this.stats = Objects.requireNonNull(stats);
        registerDefaults();
    }

    /** Nilai awal untuk tiga kelompok pencapaian sesuai BSD bagian 9. */
    private void registerDefaults() {
        register(new QuestCountAchievement("First Blood", 1));
        register(new QuestCountAchievement("Rajin Pangkal Pandai", 10));
        register(new QuestCountAchievement("Legenda Kampus", 50));
        register(new StreakAchievement("Mulai Konsisten", 3));
        register(new StreakAchievement("On Fire", 7));
        register(new StreakAchievement("Tak Terhentikan", 30));
        register(new BossSlayerAchievement("Pemburu Boss", 1));
        register(new BossSlayerAchievement("Penakluk Dragon", 5));
    }

    void register(Achievement achievement) {
        Objects.requireNonNull(achievement);
        if (achievements.stream().anyMatch(existing -> existing.getId().equals(achievement.getId()))) {
            throw new IllegalArgumentException("ID pencapaian sudah terdaftar.");
        }
        achievements.add(achievement);
    }

    /** Event selain progres akademik dan kemenangan tidak menambah XP quest. */
    @Override
    public void onEvent(GameEvent event) {
        switch (event.getType()) {
            case QUEST_COMPLETED -> stats.recordCompleted(event.getDate(), event.getValue(), event.isOnTime());
            case QUEST_OVERDUE -> stats.recordOverdue();
            case QUEST_FAILED -> stats.recordFailed();
            case BOSS_DEFEATED -> stats.recordBossDefeated();
            case LEVEL_UP, ITEM_BOUGHT -> {
                return;
            }
        }
        for (Achievement achievement : achievements) {
            achievement.evaluate(stats, event.getDate());
        }
    }

    StudyStats getStats() { return stats; }

    public List<Achievement> getAchievements() {
        return List.copyOf(achievements);
    }

    public List<Achievement> getUnlocked() {
        return achievements.stream().filter(Achievement::isUnlocked).toList();
    }

    public List<Achievement> getLocked() {
        return achievements.stream().filter(achievement -> !achievement.isUnlocked()).toList();
    }
}
