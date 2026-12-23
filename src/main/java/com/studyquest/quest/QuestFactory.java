package com.studyquest.quest;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import com.studyquest.battle.MonsterType;

public final class QuestFactory {
    private static final int DEFAULT_BOSS_DEADLINE_DAYS = 7;

    private QuestFactory() {
    }

    public static Quest create(String type, String title, String description,
            LocalDate deadline, Difficulty difficulty, List<String> subTasks) {
        return create(type, title, description, deadline, difficulty, subTasks, LocalDate.now());
    }

    public static Quest create(String type, String title, String description,
            LocalDate deadline, Difficulty difficulty, List<String> subTasks, LocalDate today) {
        Objects.requireNonNull(today, "Tanggal pembuatan quest wajib diisi.");
        String normalized = type == null ? "" : type.strip().toUpperCase(Locale.ROOT);
        switch (normalized) {
            case "DAILY":
                return new DailyQuest(0, title, description, difficulty, today);
            case "WEEKLY":
                return new WeeklyQuest(0, title, description, deadline, difficulty, subTasks, today);
            case "BOSS":
                return new BossQuest(0, title, description, deadline, difficulty,
                        defaultBossFor(difficulty), subTasks, today);
            default:
                throw new IllegalArgumentException("Jenis quest tidak dikenal: " + type);
        }
    }

    public static BossQuest createBoss(String title, MonsterType bossType) {
        LocalDate today = LocalDate.now();
        return createBoss(title, "", today.plusDays(DEFAULT_BOSS_DEADLINE_DAYS),
                Difficulty.HARD, bossType, List.of("Selesaikan persiapan tugas besar"), today);
    }

    public static BossQuest createBoss(String title, String description, LocalDate deadline,
            Difficulty difficulty, MonsterType bossType, List<String> subTasks) {
        return createBoss(title, description, deadline, difficulty, bossType, subTasks, LocalDate.now());
    }

    public static BossQuest createBoss(String title, String description, LocalDate deadline,
            Difficulty difficulty, MonsterType bossType, List<String> subTasks, LocalDate today) {
        Objects.requireNonNull(today, "Tanggal pembuatan quest wajib diisi.");
        return new BossQuest(0, title, description, deadline, difficulty, bossType, subTasks, today);
    }

    private static MonsterType defaultBossFor(Difficulty difficulty) {
        if (difficulty == null) {
            return MonsterType.SLIME;
        }
        return switch (difficulty) {
            case EASY, MEDIUM -> MonsterType.SLIME;
            case HARD -> MonsterType.GOBLIN;
            case EXTREME -> MonsterType.DRAGON;
        };
    }
}
