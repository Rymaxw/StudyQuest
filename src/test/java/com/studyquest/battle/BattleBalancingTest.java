package com.studyquest.battle;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import com.studyquest.character.Character;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Reward;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BattleBalancingTest {
    private static final int MAX_TURNS = 500;

    @TempDir Path folder;

    @Test
    void warriorLevelOneCanBeatSlimeUsingOnlyAttacks() throws Exception {
        assertEquals(BattleState.WON,
                runBattle("Warrior", Difficulty.EASY, MonsterType.SLIME, false, 1).getState());
    }

    @Test
    void mageAndArcherLevelOneCanBeatSlime() throws Exception {
        assertEquals(BattleState.WON,
                runBattle("Mage", Difficulty.EASY, MonsterType.SLIME, false, 1).getState());
        assertEquals(BattleState.WON,
                runBattle("Archer", Difficulty.EASY, MonsterType.SLIME, false, 1).getState());
    }

    @Test
    void dragonIsHarsherThanSlimeForLevelOneWarrior() throws Exception {
        BattleEngine slime = runBattle("Warrior", Difficulty.EASY, MonsterType.SLIME, false, 1);
        BattleEngine dragon = runBattle("Warrior", Difficulty.EXTREME, MonsterType.DRAGON, false, 1);
        assertEquals(BattleState.WON, slime.getState(), "Slime harus bisa dikalahkan Warrior Lv1.");
        assertEquals(BattleState.LOST, dragon.getState(), "Warrior Lv1 tanpa strategi harus kalah dari Dragon.");
        assertFalse(dragon.getResult().isSurrendered());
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
        assertEquals(30, hero.getLevel());
        BossQuest boss = controller.createBossQuest("Boss Dragon", "", LocalDate.now().plusDays(5),
                Difficulty.EXTREME, MonsterType.DRAGON, List.of("Sub 1"));
        BattleEngine engine = controller.startBossBattle(boss.getId());
        fightWithStrategy(controller, engine, true);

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
        assertEquals(8, slime.getAttack());
        assertEquals(100, goblin.getMaxHp());
        assertEquals(14, goblin.getAttack());
        assertEquals(250, dragon.getMaxHp());
        assertEquals(25, dragon.getAttack());
    }

    @Test
    void monsterRewardOrderAndStaysBelowAcademicBossRewardAtLevelOne() {
        Reward slime = MonsterFactory.create(MonsterType.SLIME, 1).getReward();
        Reward goblin = MonsterFactory.create(MonsterType.GOBLIN, 1).getReward();
        Reward dragon = MonsterFactory.create(MonsterType.DRAGON, 1).getReward();

        assertTrue(slime.getXp() < goblin.getXp());
        assertTrue(goblin.getXp() < dragon.getXp());
        assertTrue(slime.getGold() < goblin.getGold());
        assertTrue(goblin.getGold() < dragon.getGold());

        MonsterType[] types = {MonsterType.SLIME, MonsterType.GOBLIN, MonsterType.DRAGON};
        Difficulty[] difficulties = {Difficulty.EASY, Difficulty.MEDIUM, Difficulty.EXTREME};
        for (int i = 0; i < types.length; i++) {
            Reward monsterReward = MonsterFactory.create(types[i], 1).getReward();
            BossQuest boss = new BossQuest(i + 1, "Boss " + types[i], "",
                    LocalDate.now().plusDays(5), difficulties[i], types[i], List.of("Sub 1"));
            Reward academicReward = boss.calculateReward();

            assertTrue(monsterReward.getXp() < academicReward.getXp(),
                    types[i] + " XP harus lebih kecil dari reward akademik Boss pada Lv1.");
            assertTrue(monsterReward.getGold() < academicReward.getGold(),
                    types[i] + " gold harus lebih kecil dari reward akademik Boss pada Lv1.");
        }
    }

    @Test
    void dragonRewardCrossoversAndFreePairingBoundariesMatchBsdAndTrd() {
        BossQuest easyBoss = new BossQuest(1, "Boss Easy", "",
                LocalDate.now().plusDays(5), Difficulty.EASY, MonsterType.DRAGON, List.of("Sub 1"));
        BossQuest mediumBoss = new BossQuest(2, "Boss Medium", "",
                LocalDate.now().plusDays(5), Difficulty.MEDIUM, MonsterType.DRAGON, List.of("Sub 1"));
        BossQuest hardBoss = new BossQuest(3, "Boss Hard", "",
                LocalDate.now().plusDays(5), Difficulty.HARD, MonsterType.DRAGON, List.of("Sub 1"));
        BossQuest extremeBoss = new BossQuest(4, "Boss Extreme", "",
                LocalDate.now().plusDays(5), Difficulty.EXTREME, MonsterType.DRAGON, List.of("Sub 1"));

        Reward easyAcademic = easyBoss.calculateReward();
        Reward mediumAcademic = mediumBoss.calculateReward();
        Reward hardAcademic = hardBoss.calculateReward();
        Reward extremeAcademic = extremeBoss.calculateReward();

        assertEquals(80, easyAcademic.getXp());
        assertEquals(40, easyAcademic.getGold());
        assertEquals(160, mediumAcademic.getXp());
        assertEquals(80, mediumAcademic.getGold());
        assertEquals(280, hardAcademic.getXp());
        assertEquals(140, hardAcademic.getGold());
        assertEquals(400, extremeAcademic.getXp());
        assertEquals(200, extremeAcademic.getGold());

        // Pasangan bebas pada Lv1: Dragon 150/80 vs Easy/Medium/Hard/Extreme
        Reward dragonLv1 = MonsterFactory.create(MonsterType.DRAGON, 1).getReward();
        assertEquals(150, dragonLv1.getXp());
        assertEquals(80, dragonLv1.getGold());
        assertTrue(dragonLv1.getXp() > easyAcademic.getXp() && dragonLv1.getGold() > easyAcademic.getGold());
        assertTrue(dragonLv1.getXp() < mediumAcademic.getXp() && dragonLv1.getGold() == mediumAcademic.getGold());
        assertTrue(dragonLv1.getXp() < hardAcademic.getXp() && dragonLv1.getGold() < hardAcademic.getGold());

        // Titik persilangan Dragon vs Extreme tepat waktu (400 XP / 200 Gold)
        Reward dragonLv16 = MonsterFactory.create(MonsterType.DRAGON, 16).getReward();
        assertEquals(375, dragonLv16.getXp());
        assertEquals(200, dragonLv16.getGold());
        assertEquals(extremeAcademic.getGold(), dragonLv16.getGold());
        assertTrue(dragonLv16.getXp() < extremeAcademic.getXp());

        Reward dragonLv17 = MonsterFactory.create(MonsterType.DRAGON, 17).getReward();
        assertEquals(390, dragonLv17.getXp());
        assertEquals(208, dragonLv17.getGold());
        assertTrue(dragonLv17.getGold() > extremeAcademic.getGold());
        assertTrue(dragonLv17.getXp() < extremeAcademic.getXp());

        Reward dragonLv18 = MonsterFactory.create(MonsterType.DRAGON, 18).getReward();
        assertEquals(405, dragonLv18.getXp());
        assertEquals(216, dragonLv18.getGold());
        assertTrue(dragonLv18.getXp() > extremeAcademic.getXp());
        assertTrue(dragonLv18.getGold() > extremeAcademic.getGold());
    }

    @Test
    void weakeningHelpsButDragonStillNeedsLevels() throws Exception {
        int[] expectedHp = {250, 200, 150};
        double[] expectedProgress = {0.0, 0.5, 1.0};

        for (int toggled = 0; toggled <= 2; toggled++) {
            Path userFolder = folder.resolve("dragon-weaken-" + toggled);
            GameController controller = new GameController(new FileDataRepository(userFolder));
            controller.register("weaken" + toggled, "secret123");
            controller.createCharacter("Warrior", "Uji");
            BossQuest boss = controller.createBossQuest("Boss Dragon " + toggled, "",
                    LocalDate.now().plusDays(5), Difficulty.EXTREME, MonsterType.DRAGON,
                    List.of("Sub 1", "Sub 2"));
            for (int index = 0; index < toggled; index++) {
                controller.toggleSubTask(boss.getId(), index);
            }

            BossQuest updated = (BossQuest) controller.getQuestById(boss.getId());
            assertEquals(expectedProgress[toggled], updated.getSubTaskProgress(), 1e-9,
                    "Progres sub-tugas harus sesuai jumlah centang sebelum battle.");

            BattleEngine engine = controller.startBossBattle(boss.getId());
            Monster monster = engine.getMonster();
            assertEquals(expectedHp[toggled], monster.getMaxHp(),
                    "HP maks Dragon harus melemah sesuai progres sub-tugas (maks 40%).");
            assertEquals(expectedHp[toggled], monster.getHp(),
                    "HP awal Dragon harus mengikuti HP maks hasil pelemahan.");
            assertEquals(25, monster.getAttack(),
                    "ATK Dragon tidak boleh berubah karena pelemahan.");

            fightWithStrategy(controller, engine, true);
            assertEquals(BattleState.LOST, engine.getState(),
                    "Dragon Lv1 tetap di luar jangkauan Warrior Lv1 dengan strategi dasar ini.");
            assertFalse(engine.getResult().isWon());
            assertFalse(engine.getResult().isSurrendered());
        }
    }

    private BattleEngine runBattle(String job, Difficulty difficulty, MonsterType type,
            boolean useStrategy, int level) throws Exception {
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

        BattleEngine engine = controller.startBossBattle(boss.getId());
        fightWithStrategy(controller, engine, useStrategy);
        return engine;
    }

    private static void fightWithStrategy(GameController controller, BattleEngine engine,
            boolean useStrategy) {
        Character hero = controller.getState().getUser().getCharacter();
        int skillCost = hero.getSkills().get(0).getMpCost();
        int turns = 0;
        boolean defended = false;
        while (engine.getState() == BattleState.PLAYER_TURN && turns++ < MAX_TURNS) {
            if (!defended && hero.getHp() * 2 <= hero.getMaxHp()) {
                defended = true;
                controller.battleAction(BattleAction.DEFEND, 0);
            } else if (useStrategy && hero.getMp() >= skillCost) {
                controller.battleAction(BattleAction.SKILL, 0);
            } else {
                controller.battleAction(BattleAction.ATTACK, 0);
            }
        }
        assertTrue(turns < MAX_TURNS, "Battle tidak boleh berputar tanpa akhir.");
        assertTrue(engine.getState() == BattleState.WON || engine.getState() == BattleState.LOST,
                "Battle harus berakhir pada state terminal WON atau LOST.");
    }
}
