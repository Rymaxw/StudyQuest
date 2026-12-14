package com.studyquest.battle;

import java.util.Objects;
import java.util.Random;
import com.studyquest.quest.Reward;

/** Goblin: serangan biasa dengan peluang critical yang bisa diatur lewat {@link Random}. */
public final class Goblin extends Monster {
    public static final double CRITICAL_CHANCE = 0.25;
    public static final double CRITICAL_MULTIPLIER = 2.0;

    private final Random random;

    public Goblin(int maxHp, int attack) {
        this(maxHp, attack, new Random(), new Reward(0, 0));
    }

    public Goblin(int maxHp, int attack, Reward reward) {
        this(maxHp, attack, new Random(), reward);
    }

    /**
     * @param random sumber acak; test dapat memasang implementasi tetap
     */
    public Goblin(int maxHp, int attack, Random random) {
        this(maxHp, attack, random, new Reward(0, 0));
    }

    public Goblin(int maxHp, int attack, Random random, Reward reward) {
        super("Goblin", maxHp, attack, reward);
        this.random = Objects.requireNonNull(random, "Random wajib diisi.");
    }

    @Override
    public boolean chooseAction() {
        nextTurn();
        if (Double.compare(random.nextDouble(), CRITICAL_CHANCE) < 0) {
            setLastActionName("Serangan Kritis");
            return true;
        }
        setLastActionName("Serangan");
        return false;
    }

    @Override
    public int attack() {
        return getAttack();
    }

    @Override
    public int specialAbility() {
        return (int) Math.round(getAttack() * CRITICAL_MULTIPLIER);
    }
}
