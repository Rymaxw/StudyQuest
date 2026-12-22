package com.studyquest.battle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.studyquest.item.Consumable;
import com.studyquest.item.EffectType;
import com.studyquest.item.Item;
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

        assertEquals(42, slime.getReward().getXp());
        assertEquals(21, slime.getReward().getGold());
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

    @Test
    void baseRewardsMatchBsdAndScaleWithLevel() {
        Monster slimeLv1 = MonsterFactory.create(MonsterType.SLIME, 1);
        assertEquals(30, slimeLv1.getReward().getXp());
        assertEquals(15, slimeLv1.getReward().getGold());
        assertDrop(slimeLv1.getReward().getBonusItem(), "slime_gel", "Gel Slime", 10, EffectType.HEAL_HP, 20);

        Monster goblinLv1 = MonsterFactory.create(MonsterType.GOBLIN, 1);
        assertEquals(60, goblinLv1.getReward().getXp());
        assertEquals(30, goblinLv1.getReward().getGold());
        assertDrop(goblinLv1.getReward().getBonusItem(), "goblin_fang", "Taring Goblin", 20, EffectType.RESTORE_MP, 15);

        Monster dragonLv1 = MonsterFactory.create(MonsterType.DRAGON, 1);
        assertEquals(150, dragonLv1.getReward().getXp());
        assertEquals(80, dragonLv1.getReward().getGold());
        assertDrop(dragonLv1.getReward().getBonusItem(), "dragon_scale", "Sisik Dragon", 50, EffectType.HEAL_HP, 50);

        // Pembulatan ke bilangan bulat terdekat untuk pecahan .5 (15 x 1,1 = 16,5 -> 17)
        Monster slimeLv2 = MonsterFactory.create(MonsterType.SLIME, 2);
        assertEquals(33, slimeLv2.getReward().getXp());
        assertEquals(17, slimeLv2.getReward().getGold());
        assertNotSame(slimeLv1.getReward().getBonusItem(), slimeLv2.getReward().getBonusItem(),
                "Setiap pembuatan monster harus menghasilkan objek drop baru.");

        Monster goblinLv2 = MonsterFactory.create(MonsterType.GOBLIN, 2);
        assertEquals(66, goblinLv2.getReward().getXp());
        assertEquals(33, goblinLv2.getReward().getGold());

        Monster dragonLv2 = MonsterFactory.create(MonsterType.DRAGON, 2);
        assertEquals(165, dragonLv2.getReward().getXp());
        assertEquals(88, dragonLv2.getReward().getGold());

        Monster slimeLv5 = MonsterFactory.create(MonsterType.SLIME, 5);
        assertEquals(42, slimeLv5.getReward().getXp());
        assertEquals(21, slimeLv5.getReward().getGold());

        Monster goblinLv5 = MonsterFactory.create(MonsterType.GOBLIN, 5);
        assertEquals(84, goblinLv5.getReward().getXp());
        assertEquals(42, goblinLv5.getReward().getGold());

        Monster dragonLv5 = MonsterFactory.create(MonsterType.DRAGON, 5);
        assertEquals(210, dragonLv5.getReward().getXp());
        assertEquals(112, dragonLv5.getReward().getGold());
    }

    private static void assertDrop(
            Item item,
            String expectedId,
            String expectedName,
            int expectedPrice,
            EffectType expectedEffect,
            int expectedValue
    ) {
        Consumable drop = assertInstanceOf(Consumable.class, item);
        assertEquals(expectedId, drop.getId());
        assertEquals(expectedName, drop.getName());
        assertEquals(expectedPrice, drop.getPrice());
        assertEquals(expectedEffect, drop.getEffectType());
        assertEquals(expectedValue, drop.getEffectValue());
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
