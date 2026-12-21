package com.studyquest.ui;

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
import javafx.scene.Scene;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Bukti visual S10: aturan CSS battle-panel benar-benar terpasang pada node nyata. */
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
            Router router = new Router(controller, stage, root);
            router.show("S10");
            root.applyCss();
            root.layout();

            ((javafx.scene.control.Button) root.lookup("#battle-start-quest-" + boss.getId())).fire();
            root.applyCss();
            root.layout();

            // Root S10 memakai style class battle-panel, bukan hanya id.
            assertTrue(root.lookup("#battle-panel").getStyleClass().contains("battle-panel"),
                    "Root S10 harus memakai style class battle-panel");

            // Log memakai latar kertas dari aturan .battle-panel .list-view.
            ListView<?> log = (ListView<?>) root.lookup("#battle-log");
            assertNotNull(log);
            Color logBg = (Color) log.getBackground().getFills().get(0).getFill();
            assertEquals(Color.web("#fff8e8"), logBg, "Latar log harus kertas #fff8e8");

            // Progress HP monster memakai latar aturan battle-panel (bukan default JavaFX abu-abu).
            ProgressBar monsterHp = (ProgressBar) root.lookup("#battle-monster-hp");
            assertNotNull(monsterHp);
            assertNotNull(monsterHp.getBackground(), "ProgressBar harus mendapat latar dari CSS");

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
            stage.close();
            return null;
        });
        Platform.runLater(task);
        task.get(30, TimeUnit.SECONDS);
    }
}
