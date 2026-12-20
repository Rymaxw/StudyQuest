package com.studyquest.battle;

import java.util.Objects;
import java.util.Random;
import com.studyquest.item.Consumable;
import com.studyquest.item.EffectType;
import com.studyquest.item.Item;
import com.studyquest.quest.Reward;

/** Membuat monster dengan stat diskalakan level pemain (PRD §8). */
public final class MonsterFactory {
    /** Kenaikan stat per level di atas level 1. */
    public static final double LEVEL_SCALE_STEP = 0.1;

    private MonsterFactory() {}

    /**
     * Membuat monster dengan stat dasar dikali {@code 1 + 0,1 x (level - 1)}.
     *
     * @param type jenis monster
     * @param level level pemain minimal 1
     * @return monster baru dengan HP penuh
     */
    public static Monster create(MonsterType type, int level) {
        return create(type, level, new Random());
    }

    /**
     * Varian {@link #create(MonsterType, int)} dengan sumber acak yang bisa diatur test.
     *
     * @param random sumber acak untuk perilaku monster (misalnya critical Goblin)
     */
    public static Monster create(MonsterType type, int level, Random random) {
        Objects.requireNonNull(type, "Jenis monster wajib diisi.");
        Objects.requireNonNull(random, "Random wajib diisi.");
        if (level < 1) {
            throw new IllegalArgumentException("Level monster minimal 1.");
        }
        double scale = 1.0 + LEVEL_SCALE_STEP * (level - 1);
        int maxHp = scaled(type.getBaseHp(), scale);
        int attack = scaled(type.getBaseAttack(), scale);
        Reward reward = new Reward(
                scaled(type.getBaseXpReward(), scale),
                scaled(type.getBaseGoldReward(), scale),
                createDrop(type));
        Monster monster = switch (type) {
            case SLIME -> new Slime(maxHp, attack, reward);
            case GOBLIN -> new Goblin(maxHp, attack, random, reward);
            case DRAGON -> new Dragon(maxHp, attack, reward);
        };
        monster.setLevel(level);
        return monster;
    }

    /**
     * Membuat monster yang dilemahkan progres sub-tugas (O-WEAKEN).
     * Progres hanya mengurangi HP; ATK tetap.
     *
     * @param type jenis monster
     * @param level level pemain minimal 1
     * @param progress progres sub-tugas 0 sampai 1
     * @return monster dengan HP maksimum dan HP awal hasil pelemahan
     */
    public static Monster createWeakened(MonsterType type, int level, double progress) {
        Monster monster = create(type, level);
        monster.applyWeakening(progress);
        return monster;
    }

    private static int scaled(int base, double scale) {
        return Math.max(1, (int) Math.round(base * scale));
    }

    /** Satu item drop per jenis monster; objek baru setiap reward. */
    private static Item createDrop(MonsterType type) {
        return switch (type) {
            case SLIME -> new Consumable("slime_gel", "Gel Slime", 10, EffectType.HEAL_HP, 20);
            case GOBLIN -> new Consumable("goblin_fang", "Taring Goblin", 20, EffectType.RESTORE_MP, 15);
            case DRAGON -> new Consumable("dragon_scale", "Sisik Dragon", 50, EffectType.HEAL_HP, 50);
        };
    }
}
