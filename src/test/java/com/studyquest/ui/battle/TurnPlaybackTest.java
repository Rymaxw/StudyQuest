package com.studyquest.ui.battle;

import static org.junit.jupiter.api.Assertions.*;

import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.Dragon;
import com.studyquest.battle.Slime;
import com.studyquest.character.Archer;
import com.studyquest.character.Warrior;
import com.studyquest.item.Consumable;
import com.studyquest.item.EffectType;
import org.junit.jupiter.api.Test;

class TurnPlaybackTest {
    @Test
    void phaseBoundariesAndProgressMatch950msTimeline() {
        Warrior hero = new Warrior("Ksatria");
        Dragon dragon = new Dragon(500, 10);
        BattleEngine engine = new BattleEngine();
        engine.start(hero, dragon);

        TurnPlayback.Snapshot before = TurnPlayback.Snapshot.capture(engine);
        engine.playerAction(BattleAction.ATTACK, 0);
        TurnPlayback.Snapshot after = TurnPlayback.Snapshot.capture(engine);
        TurnPlayback pb = TurnPlayback.create(engine, BattleAction.ATTACK, "ATTACK", null, before, after);

        assertSame(engine, pb.engine());
        assertFalse(pb.isWon());
        assertFalse(pb.isLost());
        assertTrue(pb.hasMonsterResponse());
        assertEquals("Serangan", pb.responseName());
        assertEquals(950L, pb.durationMs());

        assertEquals(TurnPlayback.Phase.WINDUP, pb.phaseAt(0));
        assertEquals(TurnPlayback.Phase.WINDUP, pb.phaseAt(159));
        assertEquals(TurnPlayback.Phase.STRIKE, pb.phaseAt(160));
        assertEquals(TurnPlayback.Phase.STRIKE, pb.phaseAt(339));
        assertEquals(TurnPlayback.Phase.HIT, pb.phaseAt(340));
        assertEquals(TurnPlayback.Phase.HIT, pb.phaseAt(449));
        assertEquals(TurnPlayback.Phase.RESPONSE, pb.phaseAt(450));
        assertEquals(TurnPlayback.Phase.RESPONSE, pb.phaseAt(819));
        assertEquals(TurnPlayback.Phase.SETTLE, pb.phaseAt(820));
        assertEquals(TurnPlayback.Phase.SETTLE, pb.phaseAt(949));
        assertEquals(TurnPlayback.Phase.DONE, pb.phaseAt(950));
        assertTrue(pb.isComplete(950));

        assertEquals(0.0, pb.progressAt(0), 1e-6);
        assertEquals(1.0, pb.progressAt(950), 1e-6);
        assertEquals(1.0, pb.progressAt(1200), 1e-6);

        assertTrue(pb.isBossCalloutNumeric());
        assertEquals("-" + (before.monsterHp() - after.monsterHp()), pb.bossCallout());
        assertTrue(pb.isHeroCalloutNumeric());
        assertEquals("-" + (before.playerHp() - after.playerHp()), pb.heroCallout());
    }

    @Test
    void wonSkipsMonsterResponseAndCompletesAtHitEnd() {
        Warrior hero = new Warrior("Winner");
        Slime slime = new Slime(5, 8);
        BattleEngine engine = new BattleEngine();
        engine.start(hero, slime);

        TurnPlayback.Snapshot before = TurnPlayback.Snapshot.capture(engine);
        engine.playerAction(BattleAction.ATTACK, 0);
        TurnPlayback.Snapshot after = TurnPlayback.Snapshot.capture(engine);
        TurnPlayback pb = TurnPlayback.create(engine, BattleAction.ATTACK, "ATTACK", null, before, after);

        assertEquals(BattleState.WON, after.state());
        assertTrue(pb.isWon());
        assertFalse(pb.hasMonsterResponse());
        assertEquals("", pb.responseName());
        assertEquals(TurnPlayback.HIT_END_MS, pb.durationMs());
        assertTrue(pb.isComplete(450));
        assertEquals(TurnPlayback.Phase.DONE, pb.phaseAt(450));
        assertTrue(pb.isBossCalloutNumeric());
        assertEquals("-5", pb.bossCallout());
        assertEquals("", pb.heroCallout());
    }

    @Test
    void lostShowsNonNumericCalloutBecauseEngineResetsHpToOne() {
        Archer hero = new Archer("Fallen");
        hero.takeDamage(hero.getMaxHp() - 5);
        Dragon dragon = new Dragon(500, 30);
        BattleEngine engine = new BattleEngine();
        engine.start(hero, dragon);

        TurnPlayback.Snapshot before = TurnPlayback.Snapshot.capture(engine);
        engine.playerAction(BattleAction.ATTACK, 0);
        TurnPlayback.Snapshot after = TurnPlayback.Snapshot.capture(engine);
        TurnPlayback pb = TurnPlayback.create(engine, BattleAction.ATTACK, "ATTACK", null, before, after);

        assertEquals(BattleState.LOST, after.state());
        assertEquals(1, after.playerHp());
        assertTrue(pb.isLost());
        assertTrue(pb.hasMonsterResponse());
        assertFalse(pb.isHeroCalloutNumeric(), "LOST HP=1 must not fabricate numeric damage diff");
        assertFalse(pb.heroCallout().isEmpty());
    }

    @Test
    void slimeRegenerationDoesNotFabricateNumericDamageDiff() {
        Warrior hero = new Warrior("Slayer");
        Slime slime = new Slime(200, 8);
        BattleEngine engine = new BattleEngine();
        engine.start(hero, slime);

        engine.playerAction(BattleAction.ATTACK, 0);

        TurnPlayback.Snapshot before = TurnPlayback.Snapshot.capture(engine);
        engine.playerAction(BattleAction.ATTACK, 0);
        TurnPlayback.Snapshot after = TurnPlayback.Snapshot.capture(engine);
        TurnPlayback pb = TurnPlayback.create(engine, BattleAction.ATTACK, "ATTACK", null, before, after);

        assertTrue(pb.hasMonsterResponse());
        assertEquals("Regenerasi", pb.responseName());
        assertTrue(pb.isSlimeRegenerated());
        assertFalse(pb.isBossCalloutNumeric(), "Slime Regenerasi masks damage; must use action text");
        assertEquals("Serang!", pb.bossCallout());
        assertEquals("", pb.heroCallout());
    }

    @Test
    void potionAndCounterInSameTurnUsesActionTextInsteadOfNetDiff() {
        Warrior hero = new Warrior("Healer");
        hero.takeDamage(60);
        Consumable pot = new Consumable("POT_HP", "Potion HP", 30, EffectType.HEAL_HP, 50);
        hero.getInventory().addItem(pot);

        Dragon dragon = new Dragon(500, 15);
        BattleEngine engine = new BattleEngine();
        engine.start(hero, dragon);

        TurnPlayback.Snapshot before = TurnPlayback.Snapshot.capture(engine);
        engine.playerAction(BattleAction.USE_ITEM, 0);
        TurnPlayback.Snapshot after = TurnPlayback.Snapshot.capture(engine);
        TurnPlayback pb = TurnPlayback.create(engine, BattleAction.USE_ITEM, "USE_ITEM", pot, before, after);

        assertSame(pot, pb.usedItem());
        assertTrue(pb.hasMonsterResponse());
        assertFalse(pb.isHeroCalloutNumeric(), "Potion + counter masks damage; must use action text");
        assertEquals("Serangan", pb.heroCallout());
    }

    @Test
    void defendAndMpRegenIncludedInAfterSnapshot() {
        Warrior hero = new Warrior("Guard");
        Dragon dragon = new Dragon(500, 20);
        BattleEngine engine = new BattleEngine();
        engine.start(hero, dragon);

        engine.playerAction(BattleAction.SKILL, 0);
        TurnPlayback.Snapshot before = TurnPlayback.Snapshot.capture(engine);
        engine.playerAction(BattleAction.DEFEND, 0);
        TurnPlayback.Snapshot after = TurnPlayback.Snapshot.capture(engine);
        TurnPlayback pb = TurnPlayback.create(engine, BattleAction.DEFEND, "DEFEND", null, before, after);

        assertEquals(BattleAction.DEFEND, pb.action());
        assertTrue(after.playerMp() >= before.playerMp(), "MP akhir harus sudah termasuk regen");
        assertTrue(pb.isHeroCalloutNumeric());
        assertEquals("-10", pb.heroCallout(), "Defend cuts 20 damage in half to 10");
    }
}
