package com.studyquest.battle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.Random;
import org.junit.jupiter.api.Test;

class MonsterTest {

    @Test
    void statsScaleWithPlayerLevel() {
        Monster slime = MonsterFactory.create(MonsterType.SLIME, 5);
        assertEquals(84, slime.getMaxHp());
        assertEquals(11, slime.getAttack());

        Monster goblin = MonsterFactory.create(MonsterType.GOBLIN, 5);
        assertEquals(140, goblin.getMaxHp());
        assertEquals(20, goblin.getAttack());

        Monster dragon = MonsterFactory.create(MonsterType.DRAGON, 5);
        assertEquals(350, dragon.getMaxHp());
        assertEquals(35, dragon.getAttack());

        assertEquals(28, slime.getReward().getXp());
        assertEquals(14, slime.getReward().getGold());
        assertTrue(slime.getReward().getBonusItem() != null);
        assertThrows(IllegalArgumentException.class, () -> MonsterFactory.create(MonsterType.SLIME, 0));
    }

    @Test
    void weakeningReducesHpByAtMostFortyPercentAndKeepsAttack() {
        Monster full = MonsterFactory.createWeakened(MonsterType.SLIME, 1, 0.0);
        assertEquals(60, full.getMaxHp());
        assertEquals(60, full.getHp());
        assertEquals(8, full.getAttack());

        Monster half = MonsterFactory.createWeakened(MonsterType.SLIME, 1, 0.5);
        assertEquals(48, half.getMaxHp());
        assertEquals(48, half.getHp());
        assertEquals(8, half.getAttack());

        Monster maximum = MonsterFactory.createWeakened(MonsterType.SLIME, 1, 1.0);
        assertEquals(36, maximum.getMaxHp());
        assertEquals(36, maximum.getHp());
        assertEquals(8, maximum.getAttack());

        assertThrows(IllegalArgumentException.class,
                () -> MonsterFactory.createWeakened(MonsterType.SLIME, 1, 1.1));
        assertThrows(IllegalArgumentException.class,
                () -> MonsterFactory.createWeakened(MonsterType.SLIME, 1, -0.1));
        assertThrows(IllegalArgumentException.class,
                () -> MonsterFactory.createWeakened(MonsterType.SLIME, 1, Double.NaN));
    }

    @Test
    void slimeRegeneratesEverySecondMonsterTurn() {
        Slime slime = new Slime(60, 8);
        slime.takeDamage(30);

        assertFalse(slime.chooseAction());
        assertEquals(30, slime.getHp());
        assertTrue(slime.chooseAction());
        assertEquals(36, slime.getHp());
        assertEquals(0, slime.specialAbility());
    }

    @Test
    void goblinCriticalUsesInjectedRandom() {
        Goblin critical = new Goblin(100, 14, new FixedRandom(0.10));
        assertTrue(critical.chooseAction());
        assertEquals(28, critical.specialAbility());

        Goblin normal = new Goblin(100, 14, new FixedRandom(0.90));
        assertFalse(normal.chooseAction());
        assertEquals(14, normal.attack());
    }

    @Test
    void dragonUsesFireBreathEveryThirdMonsterTurn() {
        Dragon dragon = new Dragon(250, 25);
        assertFalse(dragon.chooseAction());
        assertFalse(dragon.chooseAction());
        assertTrue(dragon.chooseAction());
        assertEquals(50, dragon.specialAbility());
    }

    @Test
    void dragonEnragesBelowHalfHp() {
        Dragon dragon = new Dragon(250, 25);
        assertFalse(dragon.isEnraged());
        assertEquals(25, dragon.attack());

        dragon.takeDamage(126);
        assertEquals(124, dragon.getHp());
        assertTrue(dragon.isEnraged());
        assertTrue(dragon.attack() > 25);
    }

    @Test
    void monsterTypeSurvivesSerialization() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(MonsterType.GOBLIN);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            assertEquals(MonsterType.GOBLIN, in.readObject());
        }
    }

    @Test
    void monsterStoresFactoryLevel() {
        Monster goblin = MonsterFactory.createWeakened(MonsterType.GOBLIN, 4, 0.5);
        assertEquals(4, goblin.getLevel());
    }

    private static final class FixedRandom extends Random {
        private static final long serialVersionUID = 1L;
        private final double value;

        FixedRandom(double value) {
            this.value = value;
        }

        @Override
        public double nextDouble() {
            return value;
        }
    }
}
