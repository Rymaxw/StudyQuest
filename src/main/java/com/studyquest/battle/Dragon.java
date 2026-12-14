package com.studyquest.battle;

import com.studyquest.quest.Reward;

/** Dragon: Fire Breath tiap 3 giliran dan amukan saat HP di bawah 50%. */
public final class Dragon extends Monster {
    public static final int FIRE_BREATH_EVERY_TURNS = 3;
    public static final double FIRE_BREATH_MULTIPLIER = 2.0;
    public static final double ENRAGED_HP_FRACTION = 0.5;
    public static final double ENRAGED_DAMAGE_MULTIPLIER = 1.5;

    public Dragon(int maxHp, int attack) {
        super("Dragon", maxHp, attack);
    }

    public Dragon(int maxHp, int attack, Reward reward) {
        super("Dragon", maxHp, attack, reward);
    }

    /** True jika HP saat ini di bawah 50% HP maksimum. */
    public boolean isEnraged() {
        return Double.compare(getHp(), getMaxHp() * ENRAGED_HP_FRACTION) < 0;
    }

    @Override
    public boolean chooseAction() {
        if (nextTurn() % FIRE_BREATH_EVERY_TURNS == 0) {
            setLastActionName("Fire Breath");
            return true;
        }
        setLastActionName(isEnraged() ? "Serangan Marah" : "Serangan");
        return false;
    }

    @Override
    public int attack() {
        double damage = getAttack() * (isEnraged() ? ENRAGED_DAMAGE_MULTIPLIER : 1.0);
        return (int) Math.round(damage);
    }

    @Override
    public int specialAbility() {
        double damage = getAttack() * FIRE_BREATH_MULTIPLIER
                * (isEnraged() ? ENRAGED_DAMAGE_MULTIPLIER : 1.0);
        return (int) Math.round(damage);
    }
}
