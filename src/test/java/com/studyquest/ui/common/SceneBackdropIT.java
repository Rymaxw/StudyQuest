package com.studyquest.ui.common;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import com.studyquest.MainApp;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Router;

class SceneBackdropIT {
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
    void backdropSharesImageUsesDistinctViewsPreservesBoundsAndDoesNotDuplicate() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("backdrop_u", "secret123");
        controller.createCharacter("Warrior", "Arka");
        controller.logout();

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);

                StackPane hostA = new StackPane(new VBox(new Label("A")));
                StackPane hostB = new StackPane(new VBox(new Label("B")));
                double prefWBefore = hostA.prefWidth(-1);
                double prefHBefore = hostA.prefHeight(-1);

                SceneBackdrop.install(hostA, SceneBackdrop.Art.ACADEMY);
                SceneBackdrop.install(hostB, SceneBackdrop.Art.ACADEMY);

                assertEquals(prefWBefore, hostA.prefWidth(-1), 0.1, "Unmanaged backdrop must not alter prefWidth");
                assertEquals(prefHBefore, hostA.prefHeight(-1), 0.1, "Unmanaged backdrop must not alter prefHeight");

                ImageView viewA = (ImageView) hostA.getChildren().getFirst();
                ImageView viewB = (ImageView) hostB.getChildren().getFirst();
                assertNotSame(viewA, viewB, "Two panels must not share the same ImageView Node");
                assertSame(viewA.getImage(), viewB.getImage(), "Two panels must share the cached Image");
                assertEquals(1280.0, viewA.getFitWidth(), 0.1);
                assertEquals(720.0, viewA.getFitHeight(), 0.1);
                assertEquals(0.0, viewA.getLayoutX(), 0.1);
                assertEquals(0.0, viewA.getLayoutY(), 0.1);
                assertFalse(viewA.isManaged());
                assertTrue(viewA.isMouseTransparent());
                assertFalse(viewA.isFocusTraversable());
                assertFalse(viewA.isSmooth());
                assertFalse(hostA.getStyleClass().contains(SceneBackdrop.MISSING_CLASS));

                for (int i = 0; i < 20; i++) {
                    SceneBackdrop.install(hostA, SceneBackdrop.Art.ACADEMY);
                }
                long backdropCount = hostA.getChildren().stream()
                        .filter(n -> SceneBackdrop.BACKDROP_NODE_ID.equals(n.getId()))
                        .count();
                assertEquals(1, backdropCount, "Repeated install must never stack duplicate ImageViews");

                StackPane missingHost = new StackPane(new Label("Missing"));
                SceneBackdrop.install(missingHost, "/assets/scenes/does-not-exist.png", false);
                assertTrue(missingHost.getStyleClass().contains(SceneBackdrop.MISSING_CLASS));
                assertNull(missingHost.lookup("#" + SceneBackdrop.BACKDROP_NODE_ID));

                StackPane invalidHost = new StackPane(new Label("Invalid"));
                SceneBackdrop.install(invalidHost, "/styles/theme.css", false);
                assertTrue(invalidHost.getStyleClass().contains(SceneBackdrop.MISSING_CLASS));

                StackPane studyHost = new StackPane(new Label("Study"));
                SceneBackdrop.install(studyHost, SceneBackdrop.Art.STUDY, true);
                assertFalse(studyHost.getStyleClass().contains(SceneBackdrop.MISSING_CLASS));
                assertNotNull(studyHost.lookup("#" + SceneBackdrop.BACKDROP_NODE_ID));
                assertNotNull(studyHost.lookup("#" + SceneBackdrop.SCRIM_NODE_ID));

                Router router = new Router(controller, stage, root);
                router.show("S01");
                stage.setX(-2000);
                stage.setY(-2000);
                stage.show();
                root.applyCss();
                root.layout();

                Node s01Backdrop = root.lookup("#" + SceneBackdrop.BACKDROP_NODE_ID);
                assertNotNull(s01Backdrop, "S01 must render academy backdrop");
                assertTrue(s01Backdrop.isMouseTransparent());
                ((TextField) root.lookup("#login-username")).setText("backdrop_u");
                ((Button) root.lookup("#login-register")).fire();
                assertEquals("S02", router.getCurrentScreen());
                assertNotNull(root.lookup("#" + SceneBackdrop.BACKDROP_NODE_ID), "S02 must render academy backdrop");

                controller.login("backdrop_u", "secret123");
                router.show("S04");
                assertNull(root.lookup("#" + SceneBackdrop.BACKDROP_NODE_ID), "S04 Hub must remain untouched");
                return null;
            });
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(15, TimeUnit.SECONDS);
    }
}
