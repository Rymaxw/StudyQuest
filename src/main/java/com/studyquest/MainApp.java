package com.studyquest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.ui.Router;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;

public final class MainApp extends Application {
    private boolean closeSaveInProgress;
    private boolean surrenderSavePending;

    @Override
    public void start(Stage stage) {
        closeSaveInProgress = false;
        surrenderSavePending = false;
        GameController controller = new GameController(new FileDataRepository(
                Path.of(System.getProperty("user.home"), ".studyquest", "saves")));
        StackPane root = new StackPane();
        Scene scene = new Scene(root, 1280, 720);
        scene.getStylesheets().add(java.util.Objects.requireNonNull(
                MainApp.class.getResource("/styles/theme.css")).toExternalForm());
        Router router = new Router(controller, stage, root);
        stage.setScene(scene);
        stage.setTitle("StudyQuest");
        stage.setResizable(false);
        stage.setOnCloseRequest(event -> handleWindowClose(event, root, controller, router));
        router.show("S01");
        stage.show();
    }

    private void handleWindowClose(WindowEvent event, StackPane root, GameController controller, Router router) {
        boolean accountOperationInProgress = root.lookupAll(".paper").stream()
                .anyMatch(javafx.scene.Node::isDisabled);
        if (accountOperationInProgress || closeSaveInProgress) {
            event.consume();
            return;
        }
        if (surrenderSavePending) {
            try {
                persistPendingSurrenderSave(controller, router);
            } catch (IOException | RuntimeException exception) {
                event.consume();
                router.inform("Gagal menyimpan", "Progres belum tersimpan. Jendela tetap terbuka; coba lagi.");
            }
            return;
        }
        BattleEngine beforeClose = controller.getActiveBattle();
        boolean hadActiveBattle = beforeClose != null && !beforeClose.getState().isFinished();
        closeSaveInProgress = true;
        try {
            if (hadActiveBattle) {
                controller.surrenderBattleIfActive();
            }
            controller.saveNow();
        } catch (IOException | RuntimeException exception) {
            event.consume();
            BattleEngine afterFailure = controller.getActiveBattle();
            if (hadActiveBattle && afterFailure != null && afterFailure.getState() == BattleState.LOST) {
                surrenderSavePending = true;
                router.syncBattleSurrenderSavePending(() -> {
                    try {
                        persistPendingSurrenderSave(controller, router);
                    } catch (IOException retryFailure) {
                        throw new UncheckedIOException("Progres belum tersimpan. Coba lagi.", retryFailure);
                    }
                });
            }
            router.inform("Gagal menyimpan", "Progres belum tersimpan. Jendela tetap terbuka; coba lagi.");
        } finally {
            closeSaveInProgress = false;
        }
    }

    private void persistPendingSurrenderSave(GameController controller, Router router) throws IOException {
        if (closeSaveInProgress || !surrenderSavePending) {
            return;
        }
        closeSaveInProgress = true;
        try {
            controller.saveNow();
            surrenderSavePending = false;
            router.clearBattleSurrenderSavePending();
        } finally {
            closeSaveInProgress = false;
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
