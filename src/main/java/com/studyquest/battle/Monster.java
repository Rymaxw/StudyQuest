package com.studyquest.battle;

import java.util.Objects;
import com.studyquest.quest.Reward;

public abstract class Monster {
    public static final double MAX_WEAKENING = 0.4;
    private static final Reward NO_REWARD = new Reward(0, 0);

    private final String name;
    private final int baseMaxHp;
    private int maxHp;
    private int hp;
    private final int attack;
    private final Reward reward;
    private int level = 1;
    private int monsterTurns;
    private String lastActionName = "Serangan";

    protected Monster(String name, int maxHp, int attack) {
        this(name, maxHp, attack, NO_REWARD);
    }

    protected Monster(String name, int maxHp, int attack, Reward reward) {
        if (maxHp <= 0 || attack < 0) {
            throw new IllegalArgumentException("Stat monster tidak valid.");
        }
        this.name = Objects.requireNonNull(name);
        this.baseMaxHp = maxHp;
        this.maxHp = maxHp;
        this.hp = maxHp;
        this.attack = attack;
        this.reward = Objects.requireNonNull(reward, "Reward monster wajib diisi.");
    }

    public void takeDamage(int damage) {
        if (damage < 0) {
            throw new IllegalArgumentException("Damage tidak boleh negatif.");
        }
        hp = Math.max(0, hp - damage);
    }

    public final void applyWeakening(double progress) {
        if (!Double.isFinite(progress) || Double.compare(progress, 0.0) < 0
                || Double.compare(progress, 1.0) > 0) {
            throw new IllegalArgumentException("Progres pelemahan harus antara 0 dan 1.");
        }
        long weakenedMaxHp = Math.max(1L, Math.round(baseMaxHp * (1.0 - MAX_WEAKENING * progress)));
        this.maxHp = (int) weakenedMaxHp;
        this.hp = this.maxHp;
    }

    public abstract boolean chooseAction();

    public abstract int attack();

    public abstract int specialAbility();

    public final Reward getReward() {
        return reward;
    }

    public String getName() { return name; }
    public int getLevel() { return level; }
    public int getHp() { return hp; }
    public int getMaxHp() { return maxHp; }
    public int getAttack() { return attack; }

    void setLevel(int level) {
        if (level < 1) {
            throw new IllegalArgumentException("Level monster minimal 1.");
        }
        this.level = level;
    }

    public final String getLastActionName() {
        return lastActionName;
    }

    public final int getTurnCount() {
        return monsterTurns;
    }

    protected final int nextTurn() {
        return ++monsterTurns;
    }

    protected final void setLastActionName(String actionName) {
        this.lastActionName = Objects.requireNonNull(actionName);
    }

    protected final void regenerate(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Regenerasi tidak boleh negatif.");
        }
        hp = (int) Math.min(maxHp, (long) hp + amount);
    }
}
