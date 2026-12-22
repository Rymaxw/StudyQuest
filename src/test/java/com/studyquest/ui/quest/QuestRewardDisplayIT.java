package com.studyquest.ui.quest;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import com.studyquest.MainApp;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.MonsterType;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.DailyQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.WeeklyQuest;
import com.studyquest.system.DataRepository;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Router;

/**
 * Uji tampilan riwayat reward di S06 sesuai status dan tanggal penyelesaian (Fix G).
 */
class QuestRewardDisplayIT {
    private static final ZoneId ZONE = ZoneId.of("Asia/Jakarta");

    @TempDir Path folder;

    @BeforeAll
    static void startFx() {
        Platform.startup(() -> Platform.setImplicitExit(false));
    }

    @AfterAll
    static void stopFx() {
        Platform.exit();
    }

    @Test
    void displaysAccurateRewardsAcrossOnTimeLateFailedDailyAndBossStatesWithoutWriting() throws Exception {
        LocalDate base = LocalDate.of(2026, 12, 1);
        MutableClock clock = new MutableClock(base.atTime(10, 0));
        WriteCountingRepo repo = new WriteCountingRepo(folder);
        GameController controller = new GameController(repo, clock);
        controller.register("rewardui", "secret123");
        controller.createCharacter("Warrior", "Display");

        // 1. Weekly EASY selesai tepat waktu pada deadline (50 XP, 25 gold)
        WeeklyQuest onTimeWeekly = (WeeklyQuest) controller.createQuest("Weekly", "Tepat Waktu", "",
                base, Difficulty.EASY, List.of("S1"));
        controller.toggleSubTask(onTimeWeekly.getId(), 0);
        controller.completeQuest(onTimeWeekly.getId());

        // 2. Weekly EASY selesai telat 1 hari (25 XP, 13 gold)
        WeeklyQuest late1Weekly = (WeeklyQuest) controller.createQuest("Weekly", "Telat 1 Hari", "",
                base, Difficulty.EASY, List.of("S1"));
        controller.toggleSubTask(late1Weekly.getId(), 0);

        // 3. Weekly EASY selesai telat 3 hari (25 XP, 13 gold)
        WeeklyQuest late3Weekly = (WeeklyQuest) controller.createQuest("Weekly", "Telat 3 Hari", "",
                base, Difficulty.EASY, List.of("S1"));
        controller.toggleSubTask(late3Weekly.getId(), 0);

        // 4. Boss EASY yang gagal akademik di D+4 tetapi boss kalah dan punya reward battle tertunda
        BossQuest failedBossWithPending = controller.createBossQuest("Boss Gagal Akademik", "",
                base, Difficulty.EASY, MonsterType.SLIME, List.of("S1"));
        BattleEngine engine = controller.startBossBattle(failedBossWithPending.getId());
        while (engine.getState() == BattleState.PLAYER_TURN) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }

        // 5. Daily EASY
        DailyQuest daily = (DailyQuest) controller.createQuest("Daily", "Daily Uji", "",
                null, Difficulty.EASY, null);

        // Selesaikan telat 1 hari pada D+1
        clock.set(base.plusDays(1).atTime(9, 0));
        controller.completeQuest(late1Weekly.getId());

        // Selesaikan telat 3 hari pada D+3
        clock.set(base.plusDays(3).atTime(9, 0));
        controller.completeQuest(late3Weekly.getId());

        // Maju ke D+5 (> D+4): proses rollover sekali, selesaikan daily hari ini
        clock.set(base.plusDays(5).atTime(9, 0));
        controller.processOverdue();
        controller.completeQuest(daily.getId());

        // Restart akun dan verifikasi S06 tidak menulis ulang saat hanya menampilkan
        controller.logout();
        GameController reopened = new GameController(repo, clock);
        reopened.login("rewardui", "secret123");
        int writesBeforeView = repo.writes;

        FutureTask<Void> task = new FutureTask<>(() -> {
            StackPane root = new StackPane();
            Scene scene = new Scene(root, 1280, 720);
            scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
            Stage stage = new Stage();
            stage.setScene(scene);
            Router router = new Router(reopened, stage, root);

            // Tepat waktu dibuka pada D+5 tetap menampilkan penuh (50 XP, 25 gold), bukan potongan telat
            router.showQuestDetail(onTimeWeekly.getId());
            root.applyCss();
            root.layout();
            String onTimeText = ((Label) root.lookup("#quest-detail-reward")).getText();
            assertTrue(onTimeText.contains("50 XP") && onTimeText.contains("25 gold") && !onTimeText.contains("50%"),
                    "Tepat waktu harus menampilkan nominal penuh: " + onTimeText);
            assertFalse(((Label) root.lookup("#quest-detail-meta")).getText().contains("Telat"));

            // Telat 1 hari tetap menampilkan potongan 50% (25 XP, 13 gold)
            router.showQuestDetail(late1Weekly.getId());
            root.applyCss();
            root.layout();
            String late1Text = ((Label) root.lookup("#quest-detail-reward")).getText();
            assertTrue(late1Text.contains("25 XP") && late1Text.contains("50%"),
                    "Telat 1 hari harus menampilkan 50%: " + late1Text);

            // Telat 3 hari tetap menampilkan potongan 50% (25 XP, 13 gold)
            router.showQuestDetail(late3Weekly.getId());
            root.applyCss();
            root.layout();
            String late3Text = ((Label) root.lookup("#quest-detail-reward")).getText();
            assertTrue(late3Text.contains("25 XP") && late3Text.contains("50%"),
                    "Telat 3 hari harus menampilkan 50%: " + late3Text);

            // FAILED menampilkan tanpa reward akademik, tetapi klaim reward battle tertunda tetap tersedia
            router.showQuestDetail(failedBossWithPending.getId());
            root.applyCss();
            root.layout();
            String failedText = ((Label) root.lookup("#quest-detail-reward")).getText();
            assertTrue(failedText.contains("tidak ada") && failedText.contains("gagal"),
                    "FAILED tidak boleh menampilkan reward akademik penuh: " + failedText);
            Button claimBtn = (Button) root.lookup("#quest-detail-claim");
            assertNotNull(claimBtn, "Klaim reward battle yang sah harus tetap tersedia walau akademik FAILED");

            // Daily selesai hari ini menampilkan nominal penuh (20 XP, 10 gold)
            router.showQuestDetail(daily.getId());
            root.applyCss();
            root.layout();
            String dailyText = ((Label) root.lookup("#quest-detail-reward")).getText();
            assertTrue(dailyText.contains("20 XP") && dailyText.contains("10 gold"),
                    "Daily selesai harus menampilkan nominal penuh: " + dailyText);

            assertTrue(root.getLayoutBounds().getWidth() <= 1280);
            assertTrue(root.getLayoutBounds().getHeight() <= 720);

            stage.close();
            return null;
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);

        assertEquals(writesBeforeView, repo.writes, "Membuka S06 tanpa rollover tidak boleh menulis disk");
    }

    private static final class MutableClock extends Clock {
        private Instant instant;

        MutableClock(LocalDateTime initial) {
            this.instant = initial.atZone(ZONE).toInstant();
        }

        void set(LocalDateTime dateTime) {
            this.instant = dateTime.atZone(ZONE).toInstant();
        }

        @Override
        public ZoneId getZone() {
            return ZONE;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    private static final class WriteCountingRepo implements DataRepository {
        private final FileDataRepository delegate;
        int writes;

        WriteCountingRepo(Path folder) {
            this.delegate = new FileDataRepository(folder);
        }

        @Override
        public void save(GameState state) throws IOException {
            delegate.save(state);
            writes++;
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
