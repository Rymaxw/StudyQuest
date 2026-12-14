package com.studyquest.battle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.studyquest.character.Mage;
import com.studyquest.character.Warrior;
import com.studyquest.quest.Reward;
import org.junit.jupiter.api.Test;

class BattleEngineTest {

    @Test
    void defendHalvesNextMonsterDamage() {
        Warrior hero = new Warrior("Deo");
        BattleEngine engine = new BattleEngine();
        engine.start(hero, new TestMonster(500, 25));

        engine.playerAction(BattleAction.DEFEND, 0);

        assertEquals(108, hero.getHp());
        assertEquals(BattleState.PLAYER_TURN, engine.getState());
    }

    @Test
    void mpRecoversFivePerPlayerTurn() {
        Mage hero = new Mage("Deo");
        BattleEngine engine = new BattleEngine();
        engine.start(hero, new TestMonster(500, 0));

        engine.playerAction(BattleAction.SKILL, 0);

        assertEquals(50, hero.getMp());
        assertEquals(BattleState.PLAYER_TURN, engine.getState());
    }

    @Test
    void invalidItemActionDoesNotAdvanceTurn() {
        Mage hero = new Mage("Deo");
        BattleEngine engine = new BattleEngine();
        engine.start(hero, new TestMonster(500, 20));

        assertThrows(IllegalArgumentException.class, () -> engine.playerAction(BattleAction.USE_ITEM, 0));

        assertEquals(BattleState.PLAYER_TURN, engine.getState());
        assertEquals(80, hero.getHp());
        assertEquals(60, hero.getMp());
        assertEquals(500, engine.getMonster().getHp());
    }

    @Test
    void insufficientMpDoesNotAdvanceTurn() {
        Warrior hero = new Warrior("Deo");
        BattleEngine engine = new BattleEngine();
        TestMonster monster = new TestMonster(1000, 0);
        engine.start(hero, monster);

        while (hero.getMp() >= 10) {
            engine.playerAction(BattleAction.SKILL, 0);
        }
        int monsterHp = monster.getHp();
        assertThrows(IllegalStateException.class, () -> engine.playerAction(BattleAction.SKILL, 0));

        assertEquals(BattleState.PLAYER_TURN, engine.getState());
        assertEquals(monsterHp, monster.getHp());
    }

    @Test
    void defeatSetsHpToOneAndGivesNoReward() {
        Warrior hero = new Warrior("Deo");
        BattleEngine engine = new BattleEngine();
        engine.start(hero, new TestMonster(9999, 999));

        engine.playerAction(BattleAction.ATTACK, 0);

        assertEquals(BattleState.LOST, engine.getState());
        assertEquals(1, hero.getHp());
        assertFalse(engine.getResult().isWon());
        assertEquals(0, engine.getResult().getReward().getXp());
        assertEquals(0, engine.getResult().getReward().getGold());
    }

    @Test
    void surrenderSetsHpToOneAndEndsBattle() {
        Warrior hero = new Warrior("Deo");
        BattleEngine engine = new BattleEngine();
        engine.start(hero, new TestMonster(500, 0));

        engine.surrender();

        assertEquals(BattleState.LOST, engine.getState());
        assertEquals(1, hero.getHp());
        assertTrue(engine.getResult().isSurrendered());
        assertThrows(IllegalStateException.class, () -> engine.playerAction(BattleAction.ATTACK, 0));
        assertThrows(IllegalStateException.class, engine::surrender);
    }

    @Test
    void winningBattleExposesMonsterReward() {
        Warrior hero = new Warrior("Deo");
        BattleEngine engine = new BattleEngine();
        Reward reward = new Reward(25, 15);
        engine.start(hero, new TestMonster(1, 0, reward));

        engine.playerAction(BattleAction.ATTACK, 0);

        assertEquals(BattleState.WON, engine.getState());
        assertTrue(engine.getResult().isWon());
        assertNotNull(engine.getResult().getReward());
        assertEquals(25, engine.getResult().getReward().getXp());
        assertEquals(15, engine.getResult().getReward().getGold());
        assertTrue(engine.getLog().getEntries().size() > 1);
    }

    private static final class TestMonster extends Monster {
        private final int damage;

        TestMonster(int maxHp, int damage) {
            this(maxHp, damage, new Reward(0, 0));
        }

        TestMonster(int maxHp, int damage, Reward reward) {
            super("Monster Uji", maxHp, damage, reward);
            this.damage = damage;
        }

        @Override
        public boolean chooseAction() {
            setLastActionName("Serangan");
            return false;
        }

        @Override
        public int attack() {
            return damage;
        }

        @Override
        public int specialAbility() {
            return 0;
        }
    }
}
