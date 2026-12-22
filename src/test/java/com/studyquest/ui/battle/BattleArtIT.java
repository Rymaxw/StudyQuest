package com.studyquest.ui.battle;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import com.studyquest.MainApp;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.MonsterType;
import com.studyquest.item.Item;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Router;
import com.studyquest.ui.common.JournalArt;

class BattleArtIT {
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
    void battleSelectLiveAndOutcomeRenderBannersAndItemIcons() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("battleart", "secret123");
        controller.createCharacter("Warrior", "ArtKnight");
        controller.getState().getUser().getCharacter().gainXP(150);
        controller.getState().getUser().getCharacter().getInventory().addGold(500);
        controller.buyItem("POT_HP");
        controller.buyItem("XP_BOOST");

        LocalDate due = controller.currentDate().plusDays(5);
        BossQuest slime = controller.createBossQuest("Boss Slime", "Deskripsi", due,
                Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));
        BossQuest goblin = controller.createBossQuest("Boss Goblin", "Deskripsi", due,
                Difficulty.MEDIUM, MonsterType.GOBLIN, List.of("Sub 1"));
        BossQuest dragon = controller.createBossQuest("Boss Dragon", "Deskripsi", due,
                Difficulty.HARD, MonsterType.DRAGON, List.of("Sub 1"));
        controller.toggleSubTask(slime.getId(), 0);

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.show("S10");
                stage.setX(-2000);
                stage.setY(-2000);
                stage.show();
                root.applyCss();
                root.layout();
                return r;
            });

            fx(() -> {
                assertButtonBanner(root, "#battle-start-quest-" + slime.getId(), JournalArt.Banner.SLIME);
                assertButtonBanner(root, "#battle-start-quest-" + goblin.getId(), JournalArt.Banner.GOBLIN);
                assertButtonBanner(root, "#battle-start-quest-" + dragon.getId(), JournalArt.Banner.DRAGON);

                Button slimeBtn = (Button) root.lookup("#battle-start-quest-" + slime.getId());
                slimeBtn.fire();
                root.applyCss();
                root.layout();

                Label monsterTitle = (Label) root.lookup("#battle-monster-title");
                assertNotNull(monsterTitle);
                assertInstanceOf(ImageView.class, monsterTitle.getGraphic());
                ImageView mv = (ImageView) monsterTitle.getGraphic();
                assertSame(JournalArt.bannerCompactImage(JournalArt.Banner.SLIME), mv.getImage());
                assertEquals(96.0, mv.getFitWidth(), 0.01);
                assertEquals(28.0, mv.getFitHeight(), 0.01);

                @SuppressWarnings("unchecked")
                ComboBox<Item> picker = (ComboBox<Item>) root.lookup("#battle-items");
                assertNotNull(picker);
                assertFalse(picker.getItems().isEmpty());
                assertNotNull(picker.getButtonCell());
                assertInstanceOf(ImageView.class, picker.getButtonCell().getGraphic());
                ImageView itemIv = (ImageView) picker.getButtonCell().getGraphic();
                assertEquals(24.0, itemIv.getFitWidth(), 0.01);
                assertEquals(24.0, itemIv.getFitHeight(), 0.01);
                assertNotNull(itemIv.getImage());
                return null;
            });

            int guard = 0;
            while (guard++ < 40) {
                boolean fired = fx(() -> {
                    if (controller.getActiveBattle() == null
                            || controller.getActiveBattle().getState() != BattleState.PLAYER_TURN) {
                        return false;
                    }
                    Button attack = (Button) root.lookup("#battle-attack");
                    if (attack == null || attack.isDisabled()) {
                        return false;
                    }
                    attack.fire();
                    root.applyCss();
                    root.layout();
                    return true;
                });
                if (!fired) {
                    break;
                }
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                while (System.nanoTime() < deadline) {
                    boolean ready = fx(() -> {
                        if (controller.getActiveBattle() == null
                                || controller.getActiveBattle().getState().isFinished()) {
                            return root.lookup("#battle-result") != null;
                        }
                        Button attack = (Button) root.lookup("#battle-attack");
                        return attack != null && !attack.isDisabled();
                    });
                    if (ready) {
                        break;
                    }
                    Thread.sleep(25);
                }
            }
            fx(() -> {
                assertNotNull(controller.getActiveBattle());
                assertEquals(BattleState.WON, controller.getActiveBattle().getState());

                Label rewardLabel = (Label) root.lookup("#battle-reward-label");
                assertNotNull(rewardLabel);
                BossQuest updatedSlime = (BossQuest) controller.getQuestById(slime.getId());
                Item bonus = updatedSlime.getPendingBattleReward() != null
                        ? updatedSlime.getPendingBattleReward().getBonusItem()
                        : controller.getActiveBattle().getResult().getReward().getBonusItem();
                if (bonus != null) {
                    assertInstanceOf(ImageView.class, rewardLabel.getGraphic());
                    ImageView dropIv = (ImageView) rewardLabel.getGraphic();
                    assertSame(JournalArt.itemImage(bonus), dropIv.getImage());
                    assertEquals(24.0, dropIv.getFitWidth(), 0.01);
                } else {
                    assertNull(rewardLabel.getGraphic());
                }
                return null;
            });
        } finally {
            fx(() -> {
                stage.close();
                return null;
            });
        }
    }

    private static void assertButtonBanner(StackPane root, String selector, JournalArt.Banner expected) {
        Button button = (Button) root.lookup(selector);
        assertNotNull(button, "Expected button " + selector);
        assertInstanceOf(ImageView.class, button.getGraphic(), "Expected ImageView on " + selector);
        ImageView iv = (ImageView) button.getGraphic();
        assertSame(JournalArt.bannerCompactImage(expected), iv.getImage());
        assertEquals(96.0, iv.getFitWidth(), 0.01);
        assertEquals(28.0, iv.getFitHeight(), 0.01);
        assertTrue(iv.isPreserveRatio());
        assertFalse(iv.isSmooth());
    }

    private static <T> T fx(Callable<T> call) throws Exception {
        FutureTask<T> task = new FutureTask<>(call);
        Platform.runLater(task);
        return task.get(20, TimeUnit.SECONDS);
    }
}
