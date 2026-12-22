package com.studyquest.ui.hub;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import com.studyquest.MainApp;
import com.studyquest.character.Character;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Router;

class HubVisualIT {
    private static final List<String> DESTINATIONS = List.of("S05", "S08", "S09", "S10", "S11", "S12");
    private static final Map<String, double[]> EXPECTED_COORDS = Map.of(
            "S05", new double[] {100, 65},
            "S08", new double[] {500, 65},
            "S09", new double[] {900, 65},
            "S10", new double[] {100, 330},
            "S11", new double[] {500, 330},
            "S12", new double[] {900, 330});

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
    void frameGeometryLayerSeparationAndStateBoundsStayStableIn1280x720() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("visualgeo", "secret123");
        controller.createCharacter("Warrior", "WWWWWWWWWWWWWWWWWWWW");
        Character hero = controller.getState().getUser().getCharacter();
        hero.getInventory().addGold(540);
        controller.saveNow();

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                stage.setResizable(false);
                Router r = new Router(controller, stage, root);
                r.backToHub();
                stage.show();
                root.applyCss();
                root.layout();
                return r;
            });

            fx(() -> {
                Node header = root.lookup("#hub-header");
                Pane room = (Pane) root.lookup("#hub-room");
                Node footer = root.lookup("#hub-footer");
                Node player = root.lookup("#hub-player");
                Node backdrop = root.lookup("#hub-room-backdrop");
                Node roomImage = root.lookup("#hub-room-image");

                assertNotNull(header);
                assertNotNull(room);
                assertNotNull(footer);
                assertNotNull(player);
                assertNotNull(backdrop);
                assertNotNull(roomImage, "Latar 2F room.png harus terpasang");
                assertNull(root.lookup("#hub-draft-badge"), "Badge placeholder harus dilepas pada 2F");

                Bounds headerB = header.localToScene(header.getBoundsInLocal());
                Bounds roomB = room.localToScene(room.getBoundsInLocal());
                Bounds footerB = footer.localToScene(footer.getBoundsInLocal());

                assertTrue(headerB.getMinX() >= 0 && headerB.getMaxX() <= 1280, "Header harus dalam 1280");
                assertEquals(40.0, roomB.getMinX(), 0.01, "Room minX harus 40");
                assertEquals(148.0, roomB.getMinY(), 0.01, "Room minY harus 148");
                assertEquals(1200.0, roomB.getWidth(), 0.01, "Room width harus 1200");
                assertEquals(480.0, roomB.getHeight(), 0.01, "Room height harus 480");
                assertTrue(footerB.getMaxX() <= 1280 && footerB.getMaxY() <= 720,
                        "Footer harus masuk dalam 1280x720: " + footerB);
                assertTrue(headerB.getMaxY() <= roomB.getMinY(), "Header dan room tidak boleh tumpang tindih");
                assertTrue(roomB.getMaxY() <= footerB.getMinY(), "Room dan footer tidak boleh tumpang tindih");

                assertSame(backdrop, room.getChildren().getFirst());
                assertTrue(backdrop.isMouseTransparent());
                assertFalse(backdrop.isFocusTraversable());
                long directButtons = room.getChildren().stream().filter(Button.class::isInstance).count();
                assertEquals(6, directButtons, "Hanya 6 tombol objek langsung di #hub-room");

                for (String dest : DESTINATIONS) {
                    Node sprite = root.lookup("#sprite-" + dest);
                    assertInstanceOf(ImageView.class, sprite, "Sprite terpisah " + dest + " harus ada");
                    assertTrue(sprite.isMouseTransparent());
                    assertFalse(sprite.isFocusTraversable());
                    assertFalse(((ImageView) sprite).isSmooth());
                }

                assertEquals(580.0, player.getLayoutX(), 0.01);
                assertEquals(220.0, player.getLayoutY(), 0.01);
                assertEquals(32.0, player.getBoundsInParent().getWidth(), 0.01);
                assertEquals(32.0, player.getBoundsInParent().getHeight(), 0.01);
                assertTrue(player.isMouseTransparent());

                for (String dest : DESTINATIONS) {
                    Button btn = (Button) root.lookup("#object-" + dest);
                    assertNotNull(btn);
                    assertSame(room, btn.getParent());
                    assertEquals(dest, btn.getUserData());
                    assertNotNull(btn.getAccessibleText());

                    double[] xy = EXPECTED_COORDS.get(dest);
                    Bounds initial = btn.getBoundsInParent();
                    assertEquals(xy[0], initial.getMinX(), 0.01, "minX " + dest);
                    assertEquals(xy[1], initial.getMinY(), 0.01, "minY " + dest);
                    assertEquals(190.0, initial.getWidth(), 0.01, "width " + dest);
                    assertEquals(70.0, initial.getHeight(), 0.01, "height " + dest);

                    btn.pseudoClassStateChanged(PseudoClass.getPseudoClass("hover"), true);
                    root.applyCss();
                    root.layout();
                    assertEquals(initial, btn.getBoundsInParent(), "Hover mengubah bounds " + dest);
                    btn.pseudoClassStateChanged(PseudoClass.getPseudoClass("hover"), false);

                    btn.pseudoClassStateChanged(PseudoClass.getPseudoClass("pressed"), true);
                    root.applyCss();
                    root.layout();
                    assertEquals(initial, btn.getBoundsInParent(), "Pressed mengubah bounds " + dest);
                    btn.pseudoClassStateChanged(PseudoClass.getPseudoClass("pressed"), false);

                    btn.getStyleClass().add("room-object-nearby");
                    root.applyCss();
                    root.layout();
                    assertEquals(initial, btn.getBoundsInParent(), "Nearby mengubah bounds " + dest);

                    btn.requestFocus();
                    root.applyCss();
                    root.layout();
                    assertEquals(initial, btn.getBoundsInParent(), "Focused mengubah bounds " + dest);
                    btn.getStyleClass().remove("room-object-nearby");
                    root.applyCss();
                    root.layout();
                }

                Label hud = (Label) root.lookup("#hub-hud");
                assertTrue(hud.isVisible());
                assertTrue(hud.getText().contains("WWWWWWWWWWWWWWWWWWWW"));
                assertTrue(hud.getText().contains("Gold 540"));
                assertNoEllipsis(hud, "HUD 20 karakter");

                Button s05 = (Button) root.lookup("#object-S05");
                s05.requestFocus();
                assertSame(s05, stage.getScene().getFocusOwner());
                Event.fireEvent(room, new MouseEvent(MouseEvent.MOUSE_PRESSED, 600, 240, 600, 240,
                        MouseButton.PRIMARY, 1, false, false, false, false, true, false, false,
                        true, false, false, null));
                assertSame(room, stage.getScene().getFocusOwner());
                return null;
            });

            for (String dest : DESTINATIONS) {
                fx(() -> {
                    router.backToHub();
                    root.applyCss();
                    root.layout();
                    ((Button) root.lookup("#object-" + dest)).fire();
                    return null;
                });
                assertEquals(dest, fx(router::getCurrentScreen));
            }
            fx(() -> {
                router.backToHub();
                ((Button) root.lookup("#hub-profile")).fire();
                return null;
            });
            assertEquals("PROFILE", fx(router::getCurrentScreen));
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void hudMetersFocusHintsContextualPromptProximityAndTabOrderWorkAcrossClassesAndEdgeStats() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("visualhud", "secret123");
        controller.createCharacter("Mage", "Al");
        Character hero = controller.getState().getUser().getCharacter();
        hero.takeDamage(hero.getMaxHp() - 1);
        hero.gainXP(35);
        hero.getInventory().addGold(540);
        controller.saveNow();

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.backToHub();
                stage.show();
                root.applyCss();
                root.layout();
                return r;
            });

            fx(() -> {
                Label hud = (Label) root.lookup("#hub-hud");
                assertTrue(hud.getText().contains("Al"), hud.getText());
                assertTrue(hud.getText().contains("Mage"), hud.getText());
                assertTrue(hud.getText().contains("Lv 1"), hud.getText());
                assertTrue(hud.getText().contains("HP 1/" + hero.getMaxHp()), hud.getText());
                assertTrue(hud.getText().contains("XP 35/100"), hud.getText());
                assertTrue(hud.getText().contains("Gold 540"), hud.getText());

                ProgressBar hp = (ProgressBar) root.lookup("#hub-meter-hp");
                ProgressBar mp = (ProgressBar) root.lookup("#hub-meter-mp");
                ProgressBar xp = (ProgressBar) root.lookup("#hub-meter-xp");
                assertFalse(hp.isFocusTraversable());
                assertFalse(mp.isFocusTraversable());
                assertFalse(xp.isFocusTraversable());
                assertEquals(1.0 / hero.getMaxHp(), hp.getProgress(), 0.001);
                assertEquals(1.0, mp.getProgress(), 0.001);
                assertEquals(0.35, xp.getProgress(), 0.001);

                List<String> expectedOrder = List.of(
                        "hub-profile", "hub-save", "hub-logout", "hub-room",
                        "object-S05", "object-S08", "object-S09", "object-S10", "object-S11", "object-S12");
                root.lookup("#hub-profile").requestFocus();
                for (int i = 0; i < expectedOrder.size(); i++) {
                    Node focused = stage.getScene().getFocusOwner();
                    assertNotNull(focused);
                    assertEquals(expectedOrder.get(i), focused.getId(), "Urutan Tab pada langkah " + i);
                    if (i < expectedOrder.size() - 1) {
                        Event.fireEvent(focused,
                                new KeyEvent(KeyEvent.KEY_PRESSED, "\t", "\t", KeyCode.TAB, false, false, false, false));
                    }
                }

                Label interaction = (Label) root.lookup("#hub-interaction");
                Node prompt = root.lookup("#hub-prompt");
                Label promptKey = (Label) root.lookup("#hub-prompt-key");
                Label promptTitle = (Label) root.lookup("#hub-prompt-title");
                Button s05 = (Button) root.lookup("#object-S05");
                s05.requestFocus();
                assertTrue(interaction.getText().contains("Enter: buka Papan Quest"), interaction.getText());
                assertFalse(interaction.getText().startsWith("E: buka"), interaction.getText());
                assertTrue(prompt.isVisible());
                assertEquals("Enter", promptKey.getText());
                assertEquals("Papan Quest", promptTitle.getText());

                Node player = root.lookup("#hub-player");
                Node room = root.lookup("#hub-room");
                Bounds s05Bounds = s05.getBoundsInParent();
                player.relocate(s05Bounds.getCenterX() + 139 - 16, s05Bounds.getCenterY() - 16);
                router.backToHub();
                root.applyCss();
                root.layout();
                room.requestFocus();
                assertTrue(s05.getStyleClass().contains("room-object-nearby"));
                assertEquals("E: buka Papan Quest", interaction.getText());
                assertTrue(prompt.isVisible());
                assertEquals("E", promptKey.getText());
                assertEquals("Papan Quest", promptTitle.getText());

                player.relocate(s05Bounds.getCenterX() + 140 - 16, s05Bounds.getCenterY() - 16);
                router.backToHub();
                root.applyCss();
                root.layout();
                room.requestFocus();
                assertFalse(s05.getStyleClass().contains("room-object-nearby"));
                assertEquals("Dekati objek lalu tekan E, atau klik objek langsung.", interaction.getText());
                assertFalse(prompt.isVisible());

                player.relocate(s05Bounds.getCenterX() + 141 - 16, s05Bounds.getCenterY() - 16);
                router.backToHub();
                root.applyCss();
                root.layout();
                room.requestFocus();
                assertFalse(s05.getStyleClass().contains("room-object-nearby"));
                assertEquals("Dekati objek lalu tekan E, atau klik objek langsung.", interaction.getText());
                assertFalse(prompt.isVisible());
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
    void missingAssetsCleanlyFallBackToProceduralBackdropIconsAndDefaultAvatar() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("fallbackuser", "secret123");
        controller.createCharacter("Archer", "FallbackHero");

        Stage stage = fx(Stage::new);
        try {
            fx(() -> {
                HubAssets missing = HubAssets.loadFrom("/assets/hub-missing/");
                assertFalse(missing.hasRoomAndAllObjects());
                assertNull(missing.getRoomImage());
                assertNull(missing.getPlayerSheet());

                StackPane root = new StackPane();
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router router = new Router(controller, stage, root);
                HubView fallbackHub = new HubView(controller, router, stage, missing);
                root.getChildren().setAll(fallbackHub.getView());
                fallbackHub.refresh();
                stage.show();
                root.applyCss();
                root.layout();

                assertFalse(fallbackHub.isArtReady());
                assertNull(root.lookup("#hub-room-image"));
                Pane backdrop = (Pane) root.lookup("#hub-room-backdrop");
                assertNotNull(backdrop);
                assertFalse(backdrop.getChildren().isEmpty(), "Fallback harus merender lantai prosedural 2E");
                for (String dest : DESTINATIONS) {
                    Button btn = (Button) root.lookup("#object-" + dest);
                    assertNotNull(btn.getGraphic(), "Fallback harus memasang ikon prosedural 2E untuk " + dest);
                    assertNoEllipsis(btn, "Tombol fallback " + dest);
                }
                assertNotNull(fallbackHub.getAvatarArt());
                assertFalse(fallbackHub.getAvatarArt().isSheetBacked(),
                        "Fallback avatar harus memakai set prosedural 2E bila sheet tidak ada");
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
    void contextualPromptBadgeAvoidsOverlappingAvatarWhenStandingBelowTopObject() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("badgeclear", "secret123");
        controller.createCharacter("Warrior", "BadgeHero");

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router router = new Router(controller, stage, root);
                router.backToHub();
                stage.show();
                root.applyCss();
                root.layout();

                Button s05 = (Button) root.lookup("#object-S05");
                Node player = root.lookup("#hub-player");
                Node prompt = root.lookup("#hub-prompt");
                Pane avatarLayer = (Pane) root.lookup("#hub-avatar-layer");
                assertNotNull(s05);
                assertNotNull(player);
                assertNotNull(prompt);
                assertNotNull(avatarLayer);

                Bounds s05Bounds = s05.getBoundsInParent();
                player.relocate(s05Bounds.getCenterX() - 16, s05Bounds.getMaxY() + 6);
                s05.requestFocus();
                root.applyCss();
                root.layout();

                assertTrue(prompt.isVisible(), "Prompt badge harus tampil saat S05 terfokus");
                Bounds promptScene = prompt.localToScene(prompt.getBoundsInLocal());
                Node avatarNode = avatarLayer.getChildren().stream()
                        .filter(node -> node instanceof ImageView)
                        .findFirst()
                        .orElse(player);
                Bounds avatarScene = avatarNode.localToScene(avatarNode.getBoundsInLocal());
                assertFalse(promptScene.intersects(avatarScene),
                        "Prompt badge (" + promptScene + ") tidak boleh menimpa sprite avatar (" + avatarScene + ")");
                return null;
            });
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    private static void assertNoEllipsis(Node labeledNode, String context) {
        for (Node n : labeledNode.lookupAll(".text")) {
            if (n instanceof Text textNode) {
                assertFalse(textNode.getText().contains("\u2026") || textNode.getText().endsWith("..."),
                        context + " terpotong elipsis: " + textNode.getText());
            }
        }
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(15, TimeUnit.SECONDS);
    }
}
