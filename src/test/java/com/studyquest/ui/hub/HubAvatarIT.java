package com.studyquest.ui.hub;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import com.studyquest.MainApp;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.ui.hub.HubAvatar.Facing;
import com.studyquest.ui.hub.HubAvatar.Pose;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Router;

class HubAvatarIT {
    private static final List<String> DESTINATIONS = List.of("S05", "S08", "S09", "S10", "S11", "S12");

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
    void twelveSheetSpritesAreUniqueWithStableLogicalBoundsAndFallbacksWork() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("avatarart", "secret123");
        controller.createCharacter("Warrior", "ArtHero");

        Stage stage = fx(Stage::new);
        try {
            fx(() -> {
                StackPane root = new StackPane();
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router router = new Router(controller, stage, root);
                HubView hub = new HubView(controller, router, stage);
                root.getChildren().setAll(hub.getView());
                hub.refresh();
                stage.show();
                root.applyCss();
                root.layout();

                Label player = (Label) root.lookup("#hub-player");
                Pane room = (Pane) root.lookup("#hub-room");
                assertNotNull(player);
                assertEquals("P", player.getText());
                assertEquals("Karakter pemain", player.getAccessibleText());
                assertEquals(ContentDisplay.GRAPHIC_ONLY, player.getContentDisplay());
                assertTrue(player.getStyleClass().contains("hub-avatar-ready"));
                assertTrue(player.isMouseTransparent());
                assertEquals(580.0, player.getLayoutX(), 0.01);
                assertEquals(220.0, player.getLayoutY(), 0.01);

                HubAvatarArt art = hub.getAvatarArt();
                assertNotNull(art);
                assertTrue(art.isSheetBacked(), "Aset default 2F harus memakai sprite sheet player.png");
                Node artNode = art.getNode();
                assertInstanceOf(ImageView.class, artNode);
                ImageView imageView = (ImageView) artNode;
                assertFalse(imageView.isSmooth());
                assertTrue(imageView.isMouseTransparent());
                assertFalse(imageView.isFocusTraversable());
                assertEquals(96.0, imageView.getFitWidth(), 0.01);
                assertEquals(96.0, imageView.getFitHeight(), 0.01);

                Set<String> signatures = new HashSet<>();
                for (Facing facing : Facing.values()) {
                    for (Pose pose : Pose.values()) {
                        Image frame = art.getFrame(facing, pose);
                        assertNotNull(frame);
                        assertEquals(48, (int) frame.getWidth());
                        assertEquals(48, (int) frame.getHeight());
                        PixelReader pr = frame.getPixelReader();
                        assertNotNull(pr);

                        assertEquals(0, pr.getArgb(0, 0) >>> 24, "Top-left corner " + facing + "/" + pose);
                        assertEquals(0, pr.getArgb(47, 0) >>> 24, "Top-right corner " + facing + "/" + pose);
                        assertEquals(0, pr.getArgb(0, 47) >>> 24, "Bottom-left corner " + facing + "/" + pose);
                        assertEquals(0, pr.getArgb(47, 47) >>> 24, "Bottom-right corner " + facing + "/" + pose);

                        int[] raw = new int[48 * 48];
                        int opaque = 0;
                        for (int y = 0; y < 48; y++) {
                            for (int x = 0; x < 48; x++) {
                                int argb = pr.getArgb(x, y);
                                raw[y * 48 + x] = argb;
                                if ((argb >>> 24) != 0) {
                                    opaque++;
                                }
                            }
                        }
                        assertTrue(opaque > 200, "Sel avatar terlalu kosong: " + facing + "/" + pose);
                        assertTrue(signatures.add(Arrays.toString(raw)),
                                "Sel avatar duplikat ditemukan pada " + facing + "/" + pose);

                        art.render(facing, pose);
                        root.applyCss();
                        root.layout();
                        assertEquals(art.getViewport(facing, pose), imageView.getViewport());
                        Bounds bounds = player.getBoundsInParent();
                        assertEquals(32.0, bounds.getWidth(), 0.01);
                        assertEquals(32.0, bounds.getHeight(), 0.01);
                    }
                }
                assertEquals(12, signatures.size());

                art.render(Facing.DOWN, Pose.IDLE);
                var idleVp = imageView.getViewport();
                hub.clearInput();
                assertEquals(idleVp, imageView.getViewport());

                assertThrows(IllegalArgumentException.class, () -> HubAvatarArt.fromFrames(null));
                Image[][] broken = new Image[4][3];
                broken[0][0] = new WritableImage(16, 16);
                assertThrows(IllegalArgumentException.class, () -> HubAvatarArt.fromFrames(broken));
                assertThrows(IllegalArgumentException.class,
                        () -> HubAvatarArt.fromSpriteSheet(new WritableImage(16, 16), 48, 48, 2, 24, 45));

                HubAvatarArt fallback2e = HubAvatarArt.createDefault();
                hub.installAvatarArt(fallback2e);
                assertSame(fallback2e.getNode(), player.getGraphic());
                assertEquals(ContentDisplay.GRAPHIC_ONLY, player.getContentDisplay());

                hub.installAvatarArt(null);
                root.applyCss();
                root.layout();
                assertNull(player.getGraphic());
                assertEquals(ContentDisplay.TEXT_ONLY, player.getContentDisplay());
                assertFalse(player.getStyleClass().contains("hub-avatar-ready"));
                assertEquals(32.0, player.getBoundsInParent().getWidth(), 0.01);
                assertEquals(32.0, player.getBoundsInParent().getHeight(), 0.01);
                double xBeforeFallbackWalk = player.getLayoutX();
                hub.advanceMovement(Set.of(KeyCode.D), 0.05);
                assertEquals(xBeforeFallbackWalk + 9.5, player.getLayoutX(), 0.01);
                assertEquals(Facing.RIGHT, hub.getAvatar().getFacing());

                List<String> expectedOrder = List.of(
                        "hub-profile", "hub-save", "hub-logout", "hub-room",
                        "object-S05", "object-S08", "object-S09", "object-S10", "object-S11", "object-S12");
                root.lookup("#hub-profile").requestFocus();
                for (int i = 0; i < expectedOrder.size(); i++) {
                    Node focused = scene.getFocusOwner();
                    assertNotNull(focused);
                    assertEquals(expectedOrder.get(i), focused.getId());
                    if (i < expectedOrder.size() - 1) {
                        Event.fireEvent(focused,
                                new KeyEvent(KeyEvent.KEY_PRESSED, "\t", "\t", KeyCode.TAB, false, false, false, false));
                    }
                }
                assertEquals(8, room.getChildren().size(), "Room harus tetap berisi backdrop + 6 Button + player");
                return null;
            });
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void deterministicMovementAliasesClampsCollisionsAndLifecycleWorkWithoutDrift() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("avatarmove", "secret123");
        controller.createCharacter("Mage", "MoveHero");

        Stage stage = fx(Stage::new);
        try {
            fx(() -> {
                StackPane root = new StackPane();
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router router = new Router(controller, stage, root);
                HubView hub = new HubView(controller, router, stage);
                root.getChildren().setAll(hub.getView());
                hub.refresh();
                stage.show();
                root.applyCss();
                root.layout();

                Label player = (Label) root.lookup("#hub-player");
                Pane room = (Pane) root.lookup("#hub-room");
                ImageView iv = (ImageView) hub.getAvatarArt().getNode();
                int initialChildCount = room.getChildren().size();

                player.relocate(350, 220);
                hub.clearInput();
                hub.advanceMovement(Set.of(KeyCode.D), 0.05);
                assertEquals(359.5, player.getLayoutX(), 0.001);
                assertEquals(Facing.RIGHT, hub.getAvatar().getFacing());
                assertEquals(Pose.STEP_A, hub.getAvatar().getPose());
                assertEquals(hub.getAvatarArt().getViewport(Facing.RIGHT, Pose.STEP_A), iv.getViewport());

                for (int i = 1; i < 20; i++) {
                    hub.advanceMovement(Set.of(KeyCode.D), 0.05);
                }
                assertEquals(540.0, player.getLayoutX(), 0.001);
                assertEquals(initialChildCount, room.getChildren().size());

                player.relocate(360, 220);
                hub.clearInput();
                hub.advanceMovement(Set.of(KeyCode.W, KeyCode.UP), 0.05);
                assertEquals(210.5, player.getLayoutY(), 0.001);
                assertEquals(Facing.UP, hub.getAvatar().getFacing());
                hub.advanceMovement(Set.of(KeyCode.UP), 0.05);
                assertEquals(201.0, player.getLayoutY(), 0.001);

                hub.advanceMovement(Set.of(KeyCode.A, KeyCode.D), 0.05);
                assertEquals(Pose.IDLE, hub.getAvatar().getPose());
                hub.advanceMovement(Set.of(KeyCode.W, KeyCode.S), 0.05);
                assertEquals(Pose.IDLE, hub.getAvatar().getPose());

                double xStart = player.getLayoutX();
                double yStart = player.getLayoutY();
                hub.advanceMovement(Set.of(KeyCode.D, KeyCode.W), 0.05);
                assertEquals(xStart + 9.5, player.getLayoutX(), 0.001);
                assertEquals(yStart, player.getLayoutY(), 0.001);
                assertEquals(Facing.RIGHT, hub.getAvatar().getFacing());

                hub.advanceMovement(Set.of(KeyCode.A, KeyCode.D, KeyCode.W), 0.05);
                assertEquals(xStart + 9.5, player.getLayoutX(), 0.001);
                assertEquals(yStart - 9.5, player.getLayoutY(), 0.001);
                assertEquals(Facing.UP, hub.getAvatar().getFacing());

                hub.advanceMovement(Set.of(), 0.05);
                assertEquals(Pose.IDLE, hub.getAvatar().getPose());
                assertEquals(Facing.UP, hub.getAvatar().getFacing());

                player.relocate(1166, 220);
                hub.clearInput();
                hub.advanceMovement(Set.of(KeyCode.D), 0.05);
                assertEquals(1168.0, player.getLayoutX(), 0.001);
                assertEquals(Pose.STEP_A, hub.getAvatar().getPose());
                assertEquals(Facing.RIGHT, hub.getAvatar().getFacing());
                hub.advanceMovement(Set.of(KeyCode.D), 0.05);
                assertEquals(1168.0, player.getLayoutX(), 0.001);
                assertEquals(Pose.IDLE, hub.getAvatar().getPose());
                assertEquals(Facing.RIGHT, hub.getAvatar().getFacing());

                player.relocate(2, 220);
                hub.clearInput();
                hub.advanceMovement(Set.of(KeyCode.A), 0.05);
                assertEquals(0.0, player.getLayoutX(), 0.001);
                hub.advanceMovement(Set.of(KeyCode.A), 0.05);
                assertEquals(Pose.IDLE, hub.getAvatar().getPose());
                assertEquals(Facing.LEFT, hub.getAvatar().getFacing());

                player.relocate(360, 2);
                hub.clearInput();
                hub.advanceMovement(Set.of(KeyCode.W), 0.05);
                assertEquals(0.0, player.getLayoutY(), 0.001);
                hub.advanceMovement(Set.of(KeyCode.W), 0.05);
                assertEquals(Pose.IDLE, hub.getAvatar().getPose());

                player.relocate(360, 446);
                hub.clearInput();
                hub.advanceMovement(Set.of(KeyCode.S), 0.05);
                assertEquals(448.0, player.getLayoutY(), 0.001);
                hub.advanceMovement(Set.of(KeyCode.S), 0.05);
                assertEquals(Pose.IDLE, hub.getAvatar().getPose());

                for (String dest : DESTINATIONS) {
                    Button obj = (Button) root.lookup("#object-" + dest);
                    Bounds b = obj.getBoundsInParent();
                    double testX = b.getMinX() - 32 - 1;
                    double testY = b.getCenterY() - 16;
                    player.relocate(testX, testY);
                    hub.advanceMovement(Set.of(KeyCode.W), 0.05);
                    player.relocate(testX, testY);
                    hub.clearInput();
                    assertEquals(Facing.UP, hub.getAvatar().getFacing());

                    hub.advanceMovement(Set.of(KeyCode.D), 0.05);
                    assertEquals(testX, player.getLayoutX(), 0.001, "Rollback gagal pada " + dest);
                    assertEquals(testY, player.getLayoutY(), 0.001, "Y berubah pada " + dest);
                    assertEquals(Pose.IDLE, hub.getAvatar().getPose());
                    assertEquals(Facing.UP, hub.getAvatar().getFacing());

                    hub.advanceMovement(Set.of(KeyCode.D, KeyCode.W), 0.05);
                    assertEquals(testX, player.getLayoutX(), 0.001);
                    assertEquals(testY, player.getLayoutY(), 0.001);
                    assertEquals(Pose.IDLE, hub.getAvatar().getPose());

                    hub.advanceMovement(Set.of(KeyCode.A), 0.05);
                    assertEquals(testX - 9.5, player.getLayoutX(), 0.001);
                    assertEquals(Facing.LEFT, hub.getAvatar().getFacing());
                    assertEquals(Pose.STEP_A, hub.getAvatar().getPose());
                }

                player.relocate(420, 220);
                hub.advanceMovement(Set.of(KeyCode.D), 0.05);
                double savedX = player.getLayoutX();
                double savedY = player.getLayoutY();
                hub.setActive(false);
                assertEquals(Pose.IDLE, hub.getAvatar().getPose());
                assertEquals(Facing.RIGHT, hub.getAvatar().getFacing());
                hub.refresh();
                assertEquals(savedX, player.getLayoutX(), 0.001);
                assertEquals(savedY, player.getLayoutY(), 0.001);
                assertEquals(Facing.RIGHT, hub.getAvatar().getFacing());
                assertEquals(Pose.IDLE, hub.getAvatar().getPose());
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
