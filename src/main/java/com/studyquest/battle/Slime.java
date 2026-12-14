package com.studyquest.battle;

import com.studyquest.quest.Reward;

/** Slime: menyerang biasa dan meregenerasi 10% HP maksimum tiap dua giliran monster. */
public final class Slime extends Monster {
    public static final int REGEN_EVERY_TURNS = 2;
    public static final double REGEN_FRACTION = 0.10;

    public Slime(int maxHp, int attack) {
        super("Slime", maxHp, attack);
    }

    public Slime(int maxHp, int attack, Reward reward) {
        super("Slime", maxHp, attack, reward);
    }

    @Override
    public boolean chooseAction() {
        if (nextTurn() % REGEN_EVERY_TURNS == 0) {
            regenerate((int) Math.round(getMaxHp() * REGEN_FRACTION));
            setLastActionName("Regenerasi");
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
        return 0;
    }
}
