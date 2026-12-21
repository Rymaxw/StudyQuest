package com.studyquest.system;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Character;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Uji alur kekalahan alami (HP karakter habis, bukan menyerah) pada S10 lewat GameController.
 */
class NaturalDefeatTest {
    @TempDir Path folder;

    @Test
    void naturalDefeatLeavesHpOneWithoutRewardSavesOnceAndAllowsRematch() throws Exception {
        CountingRepository repository = new CountingRepository(folder);
        GameController controller = new GameController(repository);
        controller.register("defeattest", "secret123");
        controller.createCharacter("Mage", "Kalah");
        Character hero = controller.getState().getUser().getCharacter();
        BossQuest boss = controller.createBossQuest("Boss Kalah", "", LocalDate.now().plusDays(5),
                Difficulty.EASY, MonsterType.DRAGON, List.of("Sub 1"));

        BattleEngine engine = controller.startBossBattle(boss.getId());
        int savesBefore = repository.successfulSaves();
        int hpBefore = hero.getHp();
        assertTrue(hpBefore > 1);

        // Hanya bertahan dan menyerang: Dragon Lv1 lebih kuat dari Mage Lv1 sehingga HP habis.
        while (engine.getState() == BattleState.PLAYER_TURN) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }

        assertEquals(BattleState.LOST, engine.getState());
        assertFalse(engine.getResult().isWon());
        assertFalse(engine.getResult().isSurrendered());
        assertEquals(1, hero.getHp());
        assertEquals(1, repository.successfulSaves() - savesBefore);

        BossQuest afterLoss = (BossQuest) controller.getQuestById(boss.getId());
        assertFalse(afterLoss.isBossDefeated());
        assertFalse(afterLoss.hasPendingBattleReward());
        assertEquals(0, controller.getStats().getBossesDefeated());

        // Reload dari disk: HP 1 tersimpan, boss masih bisa dilawan ulang.
        GameController fresh = new GameController(repository);
        fresh.login("defeattest", "secret123");
        assertEquals(1, fresh.getState().getUser().getCharacter().getHp());
        BossQuest reloadedBoss = (BossQuest) fresh.getQuestById(boss.getId());
        assertFalse(reloadedBoss.isBossDefeated());
        assertNotNull(fresh.startBossBattle(boss.getId()));
    }

    @Test
    void windowCloseDuringUnwonBattleWithFailingSaveStaysPendingWithoutLosingTheWin() throws Exception {
        CountingRepository repository = new CountingRepository(folder);
        GameController controller = new GameController(repository);
        controller.register("closesave", "secret123");
        controller.createCharacter("Warrior", "Penutup");
        BossQuest boss = controller.createBossQuest("Boss Tutup", "", LocalDate.now().plusDays(5),
                Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));

        BattleEngine engine = controller.startBossBattle(boss.getId());
        while (engine.getState() == BattleState.PLAYER_TURN && engine.getMonster().getHp() > 20) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }
        // Pukulan terakhir menang, tetapi disk gagal menyimpan kemenangan.
        repository.failNextSave();
        boolean caught = false;
        while (engine.getState() == BattleState.PLAYER_TURN) {
            try {
                controller.battleAction(BattleAction.ATTACK, 0);
            } catch (java.io.UncheckedIOException expected) {
                caught = true;
                break;
            }
        }
        assertTrue(caught);
        assertTrue(controller.isBattleVictorySavePending());
        assertEquals(BattleState.WON, engine.getState());
        int hpAfterWin = controller.getState().getUser().getCharacter().getHp();

        // Jendela ditutup: percobaan simpan ulang berhasil, kemenangan tidak hilang dan tidak dobel.
        controller.surrenderBattleIfActive();
        controller.saveNow();
        assertFalse(controller.isBattleVictorySavePending());
        assertEquals(BattleState.WON, engine.getState());
        assertEquals(1, controller.getStats().getBossesDefeated());

        GameController fresh = new GameController(repository);
        fresh.login("closesave", "secret123");
        assertEquals(hpAfterWin, fresh.getState().getUser().getCharacter().getHp());
        assertEquals(1, fresh.getStats().getBossesDefeated());
        BossQuest reloaded = (BossQuest) fresh.getQuestById(boss.getId());
        assertTrue(reloaded.isBossDefeated());
        assertTrue(reloaded.hasPendingBattleReward());
    }

    /** Repository yang menghitung percobaan dan keberhasilan simpan, dan bisa gagal sekali. */
    private static final class CountingRepository implements DataRepository {
        private final FileDataRepository delegate;
        private final AtomicInteger attempts = new AtomicInteger();
        private final AtomicInteger successes = new AtomicInteger();
        private boolean failNextSave;

        CountingRepository(Path dir) {
            this.delegate = new FileDataRepository(dir);
        }

        void failNextSave() {
            this.failNextSave = true;
        }

        int saveAttempts() {
            return attempts.get();
        }

        int successfulSaves() {
            return successes.get();
        }

        @Override
        public void save(GameState state) throws IOException {
            attempts.incrementAndGet();
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Injeksi kegagalan simpan disk.");
            }
            delegate.save(state);
            successes.incrementAndGet();
        }

        @Override
        public GameState load(String username) throws IOException {
            return delegate.load(username);
        }

        @Override
        public boolean exists(String username) {
            return delegate.exists(username);
        }
    }
}
