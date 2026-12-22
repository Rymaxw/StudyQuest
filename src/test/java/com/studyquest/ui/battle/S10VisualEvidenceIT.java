package com.studyquest.ui.battle;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import com.studyquest.MainApp;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.MonsterType;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Router;

class S10VisualEvidenceIT {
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
    void battleScreenAppliesThemeRules() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("visual", "secret123");
        controller.createCharacter("Warrior", "Deo");
        BossQuest boss = controller.createBossQuest("Boss Dragon Visual", "", LocalDate.now().plusDays(5),
                Difficulty.EXTREME, MonsterType.DRAGON, List.of("Sub 1", "Sub 2", "Sub 3"));
        controller.toggleSubTask(boss.getId(), 0);

        FutureTask<Void> task = new FutureTask<>(() -> {
            StackPane root = new StackPane();
            Scene scene = new Scene(root, 1280, 720);
            scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
            Stage stage = new Stage();
            stage.setScene(scene);

            ProgressBar refMonsterBar = new ProgressBar(0.5);
            refMonsterBar.setStyle("-fx-accent: #a04b17;");
            ProgressBar refPlayerBar = new ProgressBar(0.5);
            refPlayerBar.setStyle("-fx-accent: #245a50;");
            VBox refRoot = new VBox(refMonsterBar, refPlayerBar);
            Scene refScene = new Scene(refRoot, 300, 120);
            Stage refStage = new Stage();
            refStage.setScene(refScene);

            try {
                refRoot.applyCss();
                refRoot.layout();
                Paint expectedMonsterBarFill = barFill(refMonsterBar);
                Paint expectedTealBarFill = barFill(refPlayerBar);
                assertNotEquals(expectedMonsterBarFill, expectedTealBarFill,
                        "Referensi aksen monster (#a04b17) dan pemain (#245a50) harus berbeda");

                Router router = new Router(controller, stage, root);
                router.show("S10");
                root.applyCss();
                root.layout();

                ((javafx.scene.control.Button) root.lookup("#battle-start-quest-" + boss.getId())).fire();
                root.applyCss();
                root.layout();

                Region battlePanel = (Region) root.lookup("#battle-panel");
                assertNotNull(battlePanel);
                assertTrue(battlePanel.getStyleClass().contains("battle-panel"),
                        "Root S10 harus memakai style class battle-panel");
                assertEquals(new Insets(20, 32, 20, 32), battlePanel.getPadding(),
                        "Padding root S10 harus berasal dari aturan .battle-panel");

                ListView<?> log = (ListView<?>) root.lookup("#battle-log");
                assertNotNull(log);
                Color logBg = (Color) log.getBackground().getFills().get(0).getFill();
                assertEquals(Color.web("#fff8e8"), logBg, "Latar log harus kertas #fff8e8");

                ProgressBar monsterHp = (ProgressBar) root.lookup("#battle-monster-hp");
                ProgressBar playerHp = (ProgressBar) root.lookup("#battle-player-hp");
                ProgressBar playerMp = (ProgressBar) root.lookup("#battle-player-mp");
                assertNotNull(monsterHp);
                assertNotNull(playerHp);
                assertNotNull(playerMp);
                assertNotNull(monsterHp.getBackground(), "ProgressBar harus mendapat latar dari CSS");
                assertTrue(monsterHp.getBackground().getFills().stream()
                        .anyMatch(fill -> Color.web("#eee2cb").equals(fill.getFill())),
                        "Latar kontrol ProgressBar HP monster harus berisi #eee2cb");

                Paint monsterFill = barFill(monsterHp);
                Paint playerHpFill = barFill(playerHp);
                Paint playerMpFill = barFill(playerMp);
                assertEquals(expectedTealBarFill, playerHpFill,
                        "Bar HP pemain harus memakai aksen -theme-teal (#245a50)");
                assertEquals(playerHpFill, playerMpFill,
                        "Bar MP pemain harus memakai aksen -theme-teal yang sama dengan HP pemain");
                assertEquals(expectedMonsterBarFill, monsterFill,
                        "Bar HP monster harus memakai aksen #a04b17 dari override CSS");
                assertNotEquals(playerHpFill, monsterFill,
                        "Aksen bar HP monster harus berbeda dari aksen HP pemain");

                BattleEngine engine = controller.getActiveBattle();
                controller.battleAction(BattleAction.ATTACK, 0);
                controller.battleAction(BattleAction.SKILL, 0);
                router.show("S10");
                root.applyCss();
                root.layout();

                while (engine.getState() == BattleState.PLAYER_TURN) {
                    controller.battleAction(BattleAction.ATTACK, 0);
                }
                router.show("S10");
                root.applyCss();
                root.layout();
                assertNotNull(root.lookup("#battle-result"), "Hasil battle harus tampil setelah selesai");
            } finally {
                refStage.close();
                stage.close();
            }
            return null;
        });
        Platform.runLater(task);
        task.get(30, TimeUnit.SECONDS);
    }

    private static Paint barFill(ProgressBar progressBar) {
        Region bar = (Region) progressBar.lookup(".bar");
        assertNotNull(bar, "Node .bar ProgressBar harus ter-render sesudah applyCss/layout");
        assertNotNull(bar.getBackground(), "Node .bar ProgressBar harus memiliki background");
        assertFalse(bar.getBackground().getFills().isEmpty(), "Node .bar harus memiliki BackgroundFill");
        return bar.getBackground().getFills().get(0).getFill();
    }
}
