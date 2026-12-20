package com.studyquest.battle;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import com.studyquest.character.Character;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Uji balancing Modul 4 terhadap angka PRD §8.
 *
 * <p>Goblin memakai {@link java.util.Random} sehingga hasil pertarungan melawannya tidak
 * deterministik; perilaku critical Goblin diuji di {@code MonsterTest} dengan Random yang
 * bisa diatur. Di sini hanya dipakai monster deterministik (Slime, Dragon) lewat
 * {@link GameController} agar hasil uji stabil.</p>
 */
class BattleBalancingTest {
    @TempDir Path folder;

    @Test
    void warriorLevelOneCanBeatSlimeUsingOnlyAttacks() throws Exception {
        assertTrue(fightBoss("Warrior", Difficulty.EASY, MonsterType.SLIME, false, 1));
    }

    @Test
    void mageAndArcherLevelOneCanBeatSlime() throws Exception {
        assertTrue(fightBoss("Mage", Difficulty.EASY, MonsterType.SLIME, false, 1));
        assertTrue(fightBoss("Archer", Difficulty.EASY, MonsterType.SLIME, false, 1));
    }

    @Test
    void warriorLevelOneCannotBeatDragon() throws Exception {
        assertFalse(fightBoss("Warrior", Difficulty.EXTREME, MonsterType.DRAGON, true, 1),
                "Dragon 250 HP / 25 ATK memang di luar jangkauan pemain level 1 (PRD §8).");
    }

    @Test
    void dragonIsHarsherThanSlimeForLevelOneWarrior() throws Exception {
        int slimeLoss = runBattle("Warrior", Difficulty.EASY, MonsterType.SLIME, false, 1);
        int dragonLoss = runBattle("Warrior", Difficulty.EXTREME, MonsterType.DRAGON, false, 1);
        assertTrue(slimeLoss < Integer.MAX_VALUE, "Slime harus bisa dikalahkan Warrior Lv1.");
        assertEquals(Integer.MAX_VALUE, dragonLoss, "Warrior Lv1 tanpa strategi harus kalah dari Dragon.");
    }

    @Test
    void warriorLevelThirtyWithStrategyBeatsDragonAndCanClaimReward() throws Exception {
        Path userFolder = folder.resolve("dragon-high");
        GameController controller = new GameController(new FileDataRepository(userFolder));
        controller.register("balancing", "secret123");
        controller.createCharacter("Warrior", "Uji");
        Character hero = controller.getState().getUser().getCharacter();
        while (hero.getLevel() < 30) {
            hero.gainXP(hero.xpToNextLevel());
        }
        BossQuest boss = controller.createBossQuest("Boss Dragon", "", LocalDate.now().plusDays(5),
                Difficulty.EXTREME, MonsterType.DRAGON, List.of("Sub 1"));
        BattleEngine engine = controller.startBossBattle(boss.getId());
        int turns = 0;
        boolean defended = false;
        while (engine.getState() == BattleState.PLAYER_TURN && turns++ < 500) {
            if (!defended && hero.getHp() * 2 <= hero.getMaxHp()) {
                defended = true;
                controller.battleAction(BattleAction.DEFEND, 0);
            } else if (hero.getMp() >= 10) {
                controller.battleAction(BattleAction.SKILL, 0);
            } else {
                controller.battleAction(BattleAction.ATTACK, 0);
            }
        }
        assertEquals(BattleState.WON, engine.getState(),
                "Warrior Lv30 dengan skill dan satu Defend harus bisa mengalahkan Dragon");
        BossQuest defeated = (BossQuest) controller.getQuestById(boss.getId());
        assertTrue(defeated.isBossDefeated());
        assertTrue(defeated.hasPendingBattleReward());
        assertNotNull(controller.claimBossReward(boss.getId()));
    }

    @Test
    void monsterStatOrderFollowsSlimeGoblinDragon() {
        Monster slime = MonsterFactory.create(MonsterType.SLIME, 1);
        Monster goblin = MonsterFactory.create(MonsterType.GOBLIN, 1);
        Monster dragon = MonsterFactory.create(MonsterType.DRAGON, 1);
        assertTrue(slime.getMaxHp() < goblin.getMaxHp());
        assertTrue(goblin.getMaxHp() < dragon.getMaxHp());
        assertTrue(slime.getAttack() < goblin.getAttack());
        assertTrue(goblin.getAttack() < dragon.getAttack());
        assertEquals(60, slime.getMaxHp());
        assertEquals(100, goblin.getMaxHp());
        assertEquals(250, dragon.getMaxHp());
    }

    @Test
    void weakeningHelpsButDragonStillNeedsLevels() throws Exception {
        Monster weakenedDragon = MonsterFactory.createWeakened(MonsterType.DRAGON, 1, 1.0);
        assertEquals(150, weakenedDragon.getMaxHp(), "Pelemahan 100% = 40% dari 250 HP.");
        assertEquals(25, weakenedDragon.getAttack(), "ATK tidak boleh berubah karena pelemahan.");
        assertFalse(fightBoss("Warrior", Difficulty.EXTREME, MonsterType.DRAGON, true, 1));
    }

    private boolean fightBoss(String job, Difficulty difficulty, MonsterType type, boolean useStrategy,
            int level) throws Exception {
        return runBattle(job, difficulty, type, useStrategy, level) < Integer.MAX_VALUE;
    }

    /**
     * Menjalankan satu battle wajar lewat GameController.
     *
     * @return HP yang hilang jika menang, atau Integer.MAX_VALUE jika kalah
     */
    private int runBattle(String job, Difficulty difficulty, MonsterType type, boolean useStrategy, int level)
            throws Exception {
        Path userFolder = folder.resolve(job + "-" + type + "-" + useStrategy + "-L" + level);
        GameController controller = new GameController(new FileDataRepository(userFolder));
        controller.register("balancing", "secret123");
        controller.createCharacter(job, "Uji");
        Character hero = controller.getState().getUser().getCharacter();
        while (hero.getLevel() < level) {
            hero.gainXP(hero.xpToNextLevel());
        }
        assertEquals(level, hero.getLevel());
        BossQuest boss = controller.createBossQuest("Boss Uji", "", LocalDate.now().plusDays(5),
                difficulty, type, List.of("Sub 1"));
        int hpBefore = hero.getHp();

        BattleEngine engine = controller.startBossBattle(boss.getId());
        int turns = 0;
        boolean defended = false;
        while (engine.getState() == BattleState.PLAYER_TURN && turns++ < 500) {
            if (!defended && hero.getHp() * 2 <= hero.getMaxHp()) {
                defended = true;
                controller.battleAction(BattleAction.DEFEND, 0);
            } else if (useStrategy && hero.getMp() >= 10) {
                controller.battleAction(BattleAction.SKILL, 0);
            } else {
                controller.battleAction(BattleAction.ATTACK, 0);
            }
        }
        assertTrue(turns < 500, "Battle tidak boleh berputar tanpa akhir.");
        return engine.getState() == BattleState.WON ? hpBefore - hero.getHp() : Integer.MAX_VALUE;
    }
}
