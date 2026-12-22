package com.studyquest.ui.quest;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import com.studyquest.MainApp;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Character;
import com.studyquest.item.Consumable;
import com.studyquest.item.EffectType;
import com.studyquest.item.Inventory;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.DailyQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.WeeklyQuest;
import com.studyquest.system.DataRepository;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Router;

class QuestLevelSummaryIT {
    private static final ZoneId ZONE = ZoneId.of("Asia/Jakarta");

    @TempDir Path folder;

    @BeforeAll
    static void startFx() {
        Platform.startup(() -> Platform.setImplicitExit(false));
    }

    @AfterAll
    static void stopFx() throws Exception {
        fx(() -> {
            new ArrayList<>(Window.getWindows()).forEach(Window::hide);
            return null;
        });
        Platform.exit();
    }

    @Test
    void weeklyExtremeSmallExactLateAndAcademicBossSummariesMatchDomainWithoutExtraSaves() throws Exception {
        LocalDate day0 = LocalDate.of(2026, 12, 10);
        MutableClock clock = new MutableClock(day0.atTime(10, 0));
        CountingRepository repo = new CountingRepository(folder);
        GameController controller = new GameController(repo, clock);
        controller.register("lvlweekly", "secret123");
        controller.createCharacter("Warrior", "MaxHero");

        WeeklyQuest extreme = (WeeklyQuest) controller.createQuest("Weekly", "Tugas Extreme", "",
                day0, Difficulty.EXTREME, List.of("Sub 1"));
        controller.toggleSubTask(extreme.getId(), 0);

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                stage.show();
                return new Router(controller, stage, root);
            });

            fx(() -> {
                router.showQuestDetail(extreme.getId());
                root.applyCss();
                root.layout();
                return null;
            });
            int writesBeforeExtreme = repo.successfulSaves;
            String extremeMsg = clickAndCaptureSingleAlert(root, "#quest-detail-complete");
            assertEquals("+250 XP · +125 gold · Level 1 → 3 (+2) · HP maks 120 → 160 · ATK 14 → 22 · INT 4 → 6 · HP/MP penuh",
                    extremeMsg);
            assertEquals(writesBeforeExtreme + 1, repo.successfulSaves);
            Character hero = controller.getState().getUser().getCharacter();
            assertEquals(3, hero.getLevel());
            assertEquals(0, hero.getXp());
            assertEquals(160, hero.getMaxHp());
            assertEquals(22, hero.getAttack());
            assertEquals(6, hero.getIntelligence());

            controller.logout();
            GameController reopened = new GameController(repo, clock);
            reopened.login("lvlweekly", "secret123");
            assertEquals(3, reopened.getState().getUser().getCharacter().getLevel());
            assertEquals(0, reopened.getState().getUser().getCharacter().getXp());
            assertEquals(160, reopened.getState().getUser().getCharacter().getMaxHp());

            Router router2 = fx(() -> new Router(reopened, stage, root));
            DailyQuest smallDaily = (DailyQuest) reopened.createQuest("Daily", "Daily Kecil", "",
                    null, Difficulty.EASY, null);
            fx(() -> {
                router2.showQuestDetail(smallDaily.getId());
                root.applyCss();
                root.layout();
                return null;
            });
            String smallMsg = clickAndCaptureSingleAlert(root, "#quest-detail-complete");
            assertEquals("+20 XP · +10 gold", smallMsg);
            assertFalse(smallMsg.contains("Level"));

            reopened.logout();
            GameController exactCtrl = new GameController(repo, clock);
            exactCtrl.register("lvlexact", "secret123");
            exactCtrl.createCharacter("Warrior", "ExactHero");
            exactCtrl.getState().getUser().getCharacter().gainXP(80);
            exactCtrl.saveNow();
            DailyQuest exactDaily = (DailyQuest) exactCtrl.createQuest("Daily", "Tepat Ambang", "",
                    null, Difficulty.EASY, null);
            WeeklyQuest lateWeekly = (WeeklyQuest) exactCtrl.createQuest("Weekly", "Telat Satu Hari", "",
                    day0, Difficulty.EASY, List.of("Sub 1"));
            exactCtrl.toggleSubTask(lateWeekly.getId(), 0);
            BossQuest academicBoss = exactCtrl.createBossQuest("Boss Akademik", "",
                    day0.plusDays(2), Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));
            exactCtrl.toggleSubTask(academicBoss.getId(), 0);

            Router exactRouter = fx(() -> new Router(exactCtrl, stage, root));
            fx(() -> {
                exactRouter.showQuestDetail(exactDaily.getId());
                root.applyCss();
                root.layout();
                return null;
            });
            String exactMsg = clickAndCaptureSingleAlert(root, "#quest-detail-complete");
            assertEquals("+20 XP · +10 gold · Level 1 → 2 (+1) · HP maks 120 → 140 · ATK 14 → 18 · INT 4 → 5 · HP/MP penuh",
                    exactMsg);
            assertEquals(2, exactCtrl.getState().getUser().getCharacter().getLevel());
            assertEquals(0, exactCtrl.getState().getUser().getCharacter().getXp());

            clock.set(day0.plusDays(1).atTime(9, 0));
            fx(() -> {
                exactRouter.showQuestDetail(lateWeekly.getId());
                root.applyCss();
                root.layout();
                return null;
            });
            String lateMsg = clickAndCaptureSingleAlert(root, "#quest-detail-complete");
            assertEquals("+25 XP · +13 gold", lateMsg);
            assertFalse(lateMsg.contains("Level"));

            BossQuest extremeBoss = exactCtrl.createBossQuest("Boss Akademik Extreme", "",
                    day0.plusDays(2), Difficulty.EXTREME, MonsterType.SLIME, List.of("Sub 1"));
            exactCtrl.toggleSubTask(extremeBoss.getId(), 0);
            fx(() -> {
                exactRouter.showQuestDetail(extremeBoss.getId());
                root.applyCss();
                root.layout();
                return null;
            });
            String bossAcadMsg = clickAndCaptureSingleAlert(root, "#quest-detail-complete");
            assertEquals("+400 XP · +200 gold · Level 2 → 4 (+2) · HP maks 140 → 180 · ATK 18 → 26 · INT 5 → 7 · HP/MP penuh",
                    bossAcadMsg);
            assertEquals(4, exactCtrl.getState().getUser().getCharacter().getLevel());
            assertEquals(75, exactCtrl.getState().getUser().getCharacter().getXp());
            assertFalse(((BossQuest) exactCtrl.getQuestById(extremeBoss.getId())).isBossDefeated());
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void slimeClaimFrom90XpShowsLevelSummaryOnceAcrossS06AndS10WithFailureAndFullBagRetries() throws Exception {
        LocalDate day0 = LocalDate.of(2026, 12, 10);
        MutableClock clock = new MutableClock(day0.atTime(10, 0));
        CountingRepository repo = new CountingRepository(folder);

        GameController s06Ctrl = new GameController(repo, clock);
        s06Ctrl.register("claims06", "secret123");
        s06Ctrl.createCharacter("Warrior", "S06Hero");
        Character s06Hero = s06Ctrl.getState().getUser().getCharacter();
        s06Hero.gainXP(90);
        Inventory inv = s06Hero.getInventory();
        for (int i = 0; i < Inventory.INITIAL_CAPACITY; i++) {
            inv.addItem(new Consumable("fill_" + i, "Filler " + i, 1, EffectType.HEAL_HP, 5));
        }
        s06Ctrl.saveNow();
        BossQuest s06Boss = s06Ctrl.createBossQuest("Boss S06", "", day0.plusDays(5),
                Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));
        BattleEngine s06Battle = s06Ctrl.startBossBattle(s06Boss.getId());
        while (s06Battle.getState() == BattleState.PLAYER_TURN) {
            s06Ctrl.battleAction(BattleAction.ATTACK, 0);
        }

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router s06Router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                stage.setScene(scene);
                stage.show();
                Router r = new Router(s06Ctrl, stage, root);
                r.showQuestDetail(s06Boss.getId());
                root.applyCss();
                root.layout();
                return r;
            });

            fx(() -> {
                ((Button) root.lookup("#quest-detail-claim")).fire();
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals(1, s06Ctrl.getState().getUser().getCharacter().getLevel());
            assertTrue(fx(() -> ((Label) root.lookup("#quest-detail-status")).getText()).contains("slot tas"));

            s06Ctrl.sellItem(s06Ctrl.getState().getUser().getCharacter().getInventory().getItems().getFirst());
            repo.failNextSave = true;
            fx(() -> {
                ((Button) root.lookup("#quest-detail-claim")).fire();
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals(1, s06Ctrl.getState().getUser().getCharacter().getLevel());
            assertTrue(((BossQuest) s06Ctrl.getQuestById(s06Boss.getId())).hasPendingBattleReward());

            int writesBeforeClaim = repo.successfulSaves;
            String s06ClaimMsg = clickAndCaptureSingleAlert(root, "#quest-detail-claim");
            assertEquals(writesBeforeClaim + 1, repo.successfulSaves);
            assertTrue(s06ClaimMsg.contains("+30 XP"), s06ClaimMsg);
            assertTrue(s06ClaimMsg.contains("+15 gold"), s06ClaimMsg);
            assertTrue(s06ClaimMsg.contains("Item: Gel Slime"), s06ClaimMsg);
            assertTrue(s06ClaimMsg.contains("Level 1 → 2 (+1)"), s06ClaimMsg);
            assertTrue(s06ClaimMsg.contains("HP maks 120 → 140"), s06ClaimMsg);
            assertTrue(s06ClaimMsg.contains("HP/MP penuh"), s06ClaimMsg);
            assertEquals(2, s06Ctrl.getState().getUser().getCharacter().getLevel());
            assertEquals(Inventory.INITIAL_CAPACITY, s06Ctrl.getState().getUser().getCharacter().getInventory().getItems().size());
            assertThrows(IllegalStateException.class, () -> s06Ctrl.claimBossReward(s06Boss.getId()));

            GameController s10Ctrl = new GameController(repo, clock);
            s10Ctrl.register("claims10", "secret123");
            s10Ctrl.createCharacter("Warrior", "S10Hero");
            s10Ctrl.getState().getUser().getCharacter().gainXP(90);
            s10Ctrl.saveNow();
            BossQuest s10Boss = s10Ctrl.createBossQuest("Boss S10", "", day0.plusDays(5),
                    Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));

            Router s10Router = fx(() -> {
                Router r = new Router(s10Ctrl, stage, root);
                r.showBossBattle(s10Boss.getId());
                root.applyCss();
                root.layout();
                return r;
            });
            BattleEngine s10Battle = s10Ctrl.getActiveBattle();
            fx(() -> {
                while (s10Battle.getState() == BattleState.PLAYER_TURN) {
                    ((Button) root.lookup("#battle-attack")).fire();
                    Node battlePanel = root.lookup("#battle-panel");
                    if (battlePanel != null) {
                        Event.fireEvent(battlePanel, new KeyEvent(
                                KeyEvent.KEY_PRESSED, " ", " ", KeyCode.SPACE, false, false, false, false));
                    }
                    root.applyCss();
                    root.layout();
                }
                return null;
            });
            assertEquals(1, s10Ctrl.getState().getUser().getCharacter().getLevel());
            assertFalse(fx(() -> ((Label) root.lookup("#battle-status")).getText()).contains("Level 1 → 2"));

            int writesBeforeS10Claim = repo.successfulSaves;
            fx(() -> {
                ((Button) root.lookup("#battle-claim")).fire();
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals(writesBeforeS10Claim + 1, repo.successfulSaves);
            String s10Status = fx(() -> ((Label) root.lookup("#battle-status")).getText());
            assertTrue(s10Status.contains("+30 XP"), s10Status);
            assertTrue(s10Status.contains("+15 gold"), s10Status);
            assertTrue(s10Status.contains("Item: Gel Slime"), s10Status);
            assertTrue(s10Status.contains("Level 1 → 2 (+1)"), s10Status);
            assertTrue(s10Status.contains("HP maks 120 → 140"), s10Status);
            assertTrue(s10Status.contains("ATK 14 → 18"), s10Status);
            assertTrue(s10Status.contains("INT 4 → 5"), s10Status);
            assertTrue(s10Status.contains("HP/MP penuh"), s10Status);
            assertEquals(2, s10Ctrl.getState().getUser().getCharacter().getLevel());

            fx(() -> {
                s10Router.show("S10");
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals("", fx(() -> ((Label) root.lookup("#battle-status")).getText()));
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void s10GateSwitchingBossClearsPriorRewardSummaryWithoutExtraTransactions() throws Exception {
        LocalDate day0 = LocalDate.of(2026, 12, 10);
        MutableClock clock = new MutableClock(day0.atTime(10, 0));
        CountingRepository repo = new CountingRepository(folder);
        GameController controller = new GameController(repo, clock);
        controller.register("gateboss2", "secret123");
        controller.createCharacter("Warrior", "GateHero");
        controller.getState().getUser().getCharacter().gainXP(90);
        controller.saveNow();

        BossQuest bossA = controller.createBossQuest("Boss A", "", day0.plusDays(5),
                Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));
        BossQuest bossB = controller.createBossQuest("Boss B", "", day0.plusDays(5),
                Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                stage.setScene(scene);
                stage.show();
                Router r = new Router(controller, stage, root);
                r.show("S10");
                root.applyCss();
                root.layout();
                return r;
            });

            fx(() -> {
                ((Button) root.lookup("#battle-start-quest-" + bossA.getId())).fire();
                root.applyCss();
                root.layout();
                BattleEngine battleA = controller.getActiveBattle();
                while (battleA.getState() == BattleState.PLAYER_TURN) {
                    ((Button) root.lookup("#battle-attack")).fire();
                    Node battlePanel = root.lookup("#battle-panel");
                    if (battlePanel != null) {
                        Event.fireEvent(battlePanel, new KeyEvent(
                                KeyEvent.KEY_PRESSED, " ", " ", KeyCode.SPACE, false, false, false, false));
                    }
                    root.applyCss();
                    root.layout();
                }
                return null;
            });
            repo.failNextSave = true;
            fx(() -> {
                ((Button) root.lookup("#battle-claim")).fire();
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals(1, controller.getState().getUser().getCharacter().getLevel());

            fx(() -> {
                ((Button) root.lookup("#battle-claim")).fire();
                root.applyCss();
                root.layout();
                return null;
            });
            String statusA = fx(() -> ((Label) root.lookup("#battle-status")).getText());
            assertTrue(statusA.contains("Reward diterima:") && statusA.contains("Level 1 → 2 (+1)"), statusA);
            assertEquals(2, controller.getState().getUser().getCharacter().getLevel());
            assertEquals(20, controller.getState().getUser().getCharacter().getXp());
            assertEquals(15, controller.getState().getUser().getCharacter().getInventory().getGold());
            assertEquals(1, controller.getState().getUser().getCharacter().getInventory().getItems().size());

            int writesBeforeSwitch = repo.successfulSaves;
            fx(() -> {
                ((Button) root.lookup("#battle-again")).fire();
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals(writesBeforeSwitch, repo.successfulSaves);
            assertEquals("", fx(() -> ((Label) root.lookup("#battle-status")).getText()));

            fx(() -> {
                ((Button) root.lookup("#battle-start-quest-" + bossB.getId())).fire();
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals("", fx(() -> ((Label) root.lookup("#battle-status")).getText()));
            fx(() -> {
                BattleEngine battleB = controller.getActiveBattle();
                while (battleB.getState() == BattleState.PLAYER_TURN) {
                    ((Button) root.lookup("#battle-attack")).fire();
                    Node battlePanel = root.lookup("#battle-panel");
                    if (battlePanel != null) {
                        Event.fireEvent(battlePanel, new KeyEvent(
                                KeyEvent.KEY_PRESSED, " ", " ", KeyCode.SPACE, false, false, false, false));
                    }
                    root.applyCss();
                    root.layout();
                }
                return null;
            });
            assertEquals("", fx(() -> ((Label) root.lookup("#battle-status")).getText()));
            assertFalse(fx(() -> ((Button) root.lookup("#battle-claim")).isDisabled()));
            assertEquals(20, controller.getState().getUser().getCharacter().getXp());

            fx(() -> {
                ((Button) root.lookup("#battle-claim")).fire();
                root.applyCss();
                root.layout();
                return null;
            });
            String statusB = fx(() -> ((Label) root.lookup("#battle-status")).getText());
            assertTrue(statusB.contains("+33 XP") && statusB.contains("+17 gold"), statusB);
            assertFalse(statusB.contains("Level 1 → 2"), statusB);
            Character hero = controller.getState().getUser().getCharacter();
            assertEquals(2, hero.getLevel());
            assertEquals(53, hero.getXp());
            assertEquals(32, hero.getInventory().getGold());
            assertEquals(2, hero.getInventory().getItems().size());
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    private static String clickAndCaptureSingleAlert(StackPane root, String buttonSelector) throws Exception {
        AtomicInteger dialogCount = new AtomicInteger();
        String[] captured = new String[1];
        FutureTask<Void> clickTask = new FutureTask<>(() -> {
            ((Button) root.lookup(buttonSelector)).fire();
            return null;
        });
        Platform.runLater(clickTask);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < deadline) {
            boolean found = fx(() -> {
                boolean any = false;
                for (Window w : new ArrayList<>(Window.getWindows())) {
                    if (w.isShowing() && w.getScene() != null && w.getScene().getRoot() instanceof DialogPane pane) {
                        dialogCount.incrementAndGet();
                        captured[0] = pane.getContentText();
                        w.hide();
                        any = true;
                    }
                }
                return any;
            });
            if (found) {
                break;
            }
            Thread.sleep(25);
        }
        clickTask.get(10, TimeUnit.SECONDS);
        assertEquals(1, dialogCount.get(), "Harus tampil tepat satu dialog ringkasan");
        assertNotNull(captured[0]);
        return captured[0];
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(15, TimeUnit.SECONDS);
    }

    private static final class CountingRepository implements DataRepository {
        private final FileDataRepository delegate;
        int successfulSaves;
        boolean failNextSave;

        CountingRepository(Path folder) {
            this.delegate = new FileDataRepository(folder);
        }

        @Override
        public void save(GameState state) throws IOException {
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Simulasi gagal tulis reward");
            }
            delegate.save(state);
            successfulSaves++;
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
}
