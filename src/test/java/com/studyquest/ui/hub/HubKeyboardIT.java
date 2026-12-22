package com.studyquest.ui.hub;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import com.studyquest.MainApp;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.StackPane;
import javafx.scene.robot.Robot;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Panel;
import com.studyquest.ui.Router;

class HubKeyboardIT {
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
    void tabAndPlainEnterWithAutoRepeatActivateAllSixRealPanelsExactlyOnce() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("hubkey", "secret123");
        controller.createCharacter("Warrior", "KeyHero");

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                stage.centerOnScreen();
                stage.show();
                r.backToHub();
                root.applyCss();
                root.layout();
                return r;
            });

            activateStageAndRoom(stage, root);
            Assumptions.assumeTrue(fx(stage::isFocused),
                    "Desktop OS tidak memberi fokus JavaFX; verifikasi Enter keyboard fisik perlu uji manual.");

            Node room = fx(() -> root.lookup("#hub-room"));
            await(() -> stage.getScene().getFocusOwner() == room);

            for (String destination : DESTINATIONS) {
                fx(() -> {
                    router.backToHub();
                    root.applyCss();
                    root.layout();
                    return null;
                });
                await(() -> stage.getScene().getFocusOwner() == room);

                Button targetButton = tabUntilFocused(stage, root, "object-" + destination);
                AtomicInteger actionEvents = new AtomicInteger();
                javafx.event.EventHandler<ActionEvent> counter = e -> actionEvents.incrementAndGet();
                fx(() -> {
                    targetButton.addEventFilter(ActionEvent.ACTION, counter);
                    return null;
                });
                try {
                    fx(() -> {
                        fireKey(targetButton, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                        return null;
                    });
                    Thread.sleep(45);
                    fx(() -> {
                        fireKey(targetButton, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                        return null;
                    });
                    Thread.sleep(45);
                    fx(() -> {
                        fireKey(targetButton, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                        return null;
                    });
                    assertEquals("S04", fx(router::getCurrentScreen),
                            "Menahan Enter tidak boleh menavigasi sebelum dilepas");
                    assertEquals(0, actionEvents.get());

                    fx(() -> {
                        fireKey(targetButton, KeyEvent.KEY_RELEASED, KeyCode.ENTER);
                        return null;
                    });
                    assertEquals(destination, fx(router::getCurrentScreen),
                            "Enter harus membuka panel asli " + destination);
                    assertEquals(1, actionEvents.get(),
                            "Siklus Enter harus memicu tepat 1 ActionEvent untuk " + destination);
                } finally {
                    fx(() -> {
                        targetButton.removeEventFilter(ActionEvent.ACTION, counter);
                        return null;
                    });
                }
            }

            AtomicInteger refreshCount = new AtomicInteger();
            fx(() -> {
                router.registerPanel("S05", new Panel() {
                    private final StackPane view = new StackPane();
                    @Override public Parent getView() { return view; }
                    @Override public void refresh() { refreshCount.incrementAndGet(); }
                });
                router.backToHub();
                root.applyCss();
                root.layout();
                return null;
            });
            await(() -> stage.getScene().getFocusOwner() == room);
            Button s05Button = tabUntilFocused(stage, root, "object-S05");
            fx(() -> {
                fireKey(s05Button, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                fireKey(s05Button, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                fireKey(s05Button, KeyEvent.KEY_RELEASED, KeyCode.ENTER);
                return null;
            });
            assertEquals("S05", fx(router::getCurrentScreen));
            assertEquals(1, refreshCount.get());

            fx(() -> {
                router.backToHub();
                root.applyCss();
                root.layout();
                return null;
            });
            await(() -> stage.getScene().getFocusOwner() == room);
            Button btnS05 = tabUntilFocused(stage, root, "object-S05");
            double playerXBefore = fx(() -> root.lookup("#hub-player").getLayoutX());

            fx(() -> {
                fireKey(btnS05, KeyEvent.KEY_PRESSED, KeyCode.D);
                return null;
            });
            Thread.sleep(80);
            fx(() -> {
                fireKey(btnS05, KeyEvent.KEY_RELEASED, KeyCode.D);
                return null;
            });
            assertEquals(playerXBefore, fx(() -> root.lookup("#hub-player").getLayoutX()));

            fx(() -> {
                fireKey(btnS05, KeyEvent.KEY_RELEASED, KeyCode.ENTER);
                return null;
            });
            assertEquals("S04", fx(router::getCurrentScreen));

            Button btnS08 = fx(() -> (Button) root.lookup("#object-S08"));
            fx(() -> {
                fireKey(btnS05, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                Event.fireEvent(btnS05,
                        new KeyEvent(KeyEvent.KEY_PRESSED, "\t", "\t", KeyCode.TAB, false, false, false, false));
                return null;
            });
            await(btnS08::isFocused);
            fx(() -> {
                fireKey(btnS08, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                fireKey(btnS08, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                fireKey(btnS08, KeyEvent.KEY_RELEASED, KeyCode.ENTER);
                return null;
            });
            assertEquals("S04", fx(router::getCurrentScreen),
                    "Auto-repeat Enter sesudah Tab tidak boleh mengaktifkan objek baru");

            fx(() -> {
                fireKey(btnS08, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                fireKey(btnS08, KeyEvent.KEY_RELEASED, KeyCode.ENTER);
                return null;
            });
            assertEquals("S08", fx(router::getCurrentScreen));

            fx(() -> {
                router.backToHub();
                root.applyCss();
                root.layout();
                return null;
            });
            await(() -> stage.getScene().getFocusOwner() == room);
            Button btnS05Mod = tabUntilFocused(stage, root, "object-S05");
            fx(() -> {
                fireKey(btnS05Mod, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                fireKeyWithShift(btnS05Mod, KeyEvent.KEY_RELEASED, KeyCode.ENTER, true);
                fireKeyWithShift(btnS05Mod, KeyEvent.KEY_PRESSED, KeyCode.ENTER, true);
                fireKey(btnS05Mod, KeyEvent.KEY_RELEASED, KeyCode.ENTER);
                return null;
            });
            assertEquals("S04", fx(router::getCurrentScreen),
                    "Dua siklus Enter tidak lengkap dengan perubahan Shift tidak boleh membuka objek");

            fx(() -> {
                fireKey(btnS05Mod, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                return null;
            });
            Stage other = fx(() -> {
                Stage s = new Stage();
                s.initOwner(stage);
                s.setScene(new Scene(new StackPane(), 120, 120));
                s.show();
                Platform.runLater(() -> {
                    s.toFront();
                    s.requestFocus();
                });
                return s;
            });
            try {
                await(() -> other.isFocused() && !stage.isFocused());
            } finally {
                fx(() -> {
                    other.hide();
                    return null;
                });
                await(() -> !other.isShowing());
                fx(() -> {
                    Platform.runLater(() -> {
                        stage.toFront();
                        stage.requestFocus();
                    });
                    return null;
                });
                await(stage::isFocused);
            }
            fx(() -> {
                btnS05Mod.requestFocus();
                return null;
            });
            await(btnS05Mod::isFocused);
            fx(() -> {
                fireKey(btnS05Mod, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                fireKey(btnS05Mod, KeyEvent.KEY_RELEASED, KeyCode.ENTER);
                return null;
            });
            assertEquals("S05", fx(router::getCurrentScreen),
                    "Setelah fokus jendela pulih, siklus Enter baru harus kembali bekerja");

            fx(() -> {
                router.backToHub();
                root.applyCss();
                root.layout();
                return null;
            });
            await(() -> stage.getScene().getFocusOwner() == room);
            Button btnS05FromRoom = fx(() -> (Button) root.lookup("#object-S05"));
            fx(() -> {
                fireKey(room, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                Event.fireEvent(room,
                        new KeyEvent(KeyEvent.KEY_PRESSED, "\t", "\t", KeyCode.TAB, false, false, false, false));
                return null;
            });
            await(btnS05FromRoom::isFocused);
            Thread.sleep(45);
            fx(() -> {
                fireKey(btnS05FromRoom, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                return null;
            });
            Thread.sleep(45);
            fx(() -> {
                fireKey(btnS05FromRoom, KeyEvent.KEY_RELEASED, KeyCode.ENTER);
                return null;
            });
            assertEquals("S04", fx(router::getCurrentScreen),
                    "Enter yang dimulai di #hub-room lalu Tab + repeat tidak boleh membuka objek S05");

            AtomicInteger roomFreshCount = new AtomicInteger();
            javafx.event.EventHandler<ActionEvent> freshCounter = e -> roomFreshCount.incrementAndGet();
            fx(() -> {
                btnS05FromRoom.addEventFilter(ActionEvent.ACTION, freshCounter);
                return null;
            });
            try {
                fx(() -> {
                    fireKey(btnS05FromRoom, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                    fireKey(btnS05FromRoom, KeyEvent.KEY_RELEASED, KeyCode.ENTER);
                    return null;
                });
                assertEquals("S05", fx(router::getCurrentScreen));
                assertEquals(1, roomFreshCount.get());
            } finally {
                fx(() -> {
                    btnS05FromRoom.removeEventFilter(ActionEvent.ACTION, freshCounter);
                    return null;
                });
            }

            fx(() -> {
                router.backToHub();
                root.applyCss();
                root.layout();
                return null;
            });
            await(() -> stage.getScene().getFocusOwner() == room);
            Button btnS08Disabled = tabUntilFocused(stage, root, "object-S08");
            fx(() -> {
                btnS08Disabled.setDisable(true);
                fireKey(btnS08Disabled, KeyEvent.KEY_PRESSED, KeyCode.ENTER);
                fireKey(btnS08Disabled, KeyEvent.KEY_RELEASED, KeyCode.ENTER);
                btnS08Disabled.setDisable(false);
                return null;
            });
            assertEquals("S04", fx(router::getCurrentScreen));

            fx(() -> {
                router.show("PROFILE");
                router.backToHub();
                return null;
            });
            await(() -> stage.getScene().getFocusOwner() == room);
            double xBeforeMove = fx(() -> root.lookup("#hub-player").getLayoutX());
            fx(() -> {
                fireKey(room, KeyEvent.KEY_PRESSED, KeyCode.D);
                return null;
            });
            await(() -> root.lookup("#hub-player").getLayoutX() > xBeforeMove);
            fx(() -> {
                fireKey(room, KeyEvent.KEY_RELEASED, KeyCode.D);
                return null;
            });
            assertTrue(fx(() -> root.lookup("#hub-player").getLayoutX()) > xBeforeMove);
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void focusOwnerListenerDetachesAndStaysStableAcrossThirtyHubProfileCycles() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("hubfocus30", "secret123");
        controller.createCharacter("Warrior", "CycleHero");

        Stage stage = fx(Stage::new);
        StackPane root = fx(StackPane::new);
        Router router = fx(() -> {
            Scene scene = new Scene(root, 1280, 720);
            scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
            stage.setScene(scene);
            Router r = new Router(controller, stage, root);
            r.backToHub();
            root.applyCss();
            root.layout();
            return r;
        });

        Label interaction = fx(() -> (Label) root.lookup("#hub-interaction"));
        Node prompt = fx(() -> root.lookup("#hub-prompt"));
        Node player = fx(() -> root.lookup("#hub-player"));
        double initialX = fx(player::getLayoutX);
        double initialY = fx(player::getLayoutY);

        for (int cycle = 1; cycle <= 30; cycle++) {
            final int currentCycle = cycle;
            fx(() -> {
                router.show("PROFILE");
                root.applyCss();
                root.layout();
                interaction.setText("DETACHED_SENTINEL_" + currentCycle);
                Button profileBack = (Button) root.lookup("#profile-back");
                Node profileDetail = root.lookup("#profile-detail");
                profileDetail.setFocusTraversable(true);
                profileBack.requestFocus();
                profileDetail.requestFocus();
                return null;
            });
            assertEquals("DETACHED_SENTINEL_" + cycle, fx(interaction::getText),
                    "HubView detached on PROFILE must not handle Scene focusOwner changes on cycle " + cycle);

            fx(() -> {
                router.backToHub();
                root.applyCss();
                root.layout();
                return null;
            });
        }

        Button s05Button = fx(() -> (Button) root.lookup("#object-S05"));
        Node room = fx(() -> root.lookup("#hub-room"));
        fx(() -> {
            s05Button.requestFocus();
            return null;
        });
        assertTrue(fx(interaction::getText).contains("Enter: buka Papan Quest"),
                "Prompt interaksi harus menunjukkan Papan Quest saat #object-S05 fokus setelah 30 siklus");
        assertTrue(fx(prompt::isVisible),
                "Badge prompt harus terlihat saat objek markas fokus setelah 30 siklus");

        fx(() -> {
            room.requestFocus();
            return null;
        });
        assertEquals(initialX, fx(player::getLayoutX), 0.001, "Posisi X pemain tidak boleh drift");
        assertEquals(initialY, fx(player::getLayoutY), 0.001, "Posisi Y pemain tidak boleh drift");
        assertTrue(fx(prompt::isVisible),
                "Badge prompt harus terlihat untuk objek terdekat saat pemain berada di posisi spawn");
        assertEquals("E: buka Rak Prestasi", fx(interaction::getText),
                "Hint interaksi harus menunjukkan objek terdekat pada posisi spawn");

        fx(() -> {
            player.relocate(380, 220);
            s05Button.requestFocus();
            room.requestFocus();
            return null;
        });
        assertFalse(fx(prompt::isVisible),
                "Badge prompt harus tersembunyi saat pemain berada di area kosong jauh dari semua objek");
        assertEquals("Dekati objek lalu tekan E, atau klik objek langsung.", fx(interaction::getText),
                "Hint interaksi harus kembali ke teks default di area kosong");

        fx(() -> {
            player.relocate(initialX, initialY);
            return null;
        });

        AtomicInteger activations = new AtomicInteger();
        javafx.event.EventHandler<ActionEvent> counter = e -> activations.incrementAndGet();
        fx(() -> {
            s05Button.addEventFilter(ActionEvent.ACTION, counter);
            return null;
        });
        try {
            fx(() -> {
                s05Button.requestFocus();
                s05Button.fire();
                return null;
            });
            assertEquals("S05", fx(router::getCurrentScreen));
            assertEquals(1, activations.get(), "Aktivasi objek setelah 30 siklus harus terjadi tepat satu kali");
        } finally {
            fx(() -> {
                s05Button.removeEventFilter(ActionEvent.ACTION, counter);
                return null;
            });
        }

        fx(() -> {
            router.backToHub();
            Node hubNode = root.getChildren().getFirst();
            Scene sceneA = stage.getScene();
            Button a1 = new Button("A1");
            Button a2 = new Button("A2");
            root.getChildren().setAll(a1, a2);

            StackPane rootB = new StackPane(hubNode);
            Scene sceneB = new Scene(rootB, 1280, 720);
            interaction.setText("SCENE_SWITCH_SENTINEL");

            a1.requestFocus();
            a2.requestFocus();
            assertEquals("SCENE_SWITCH_SENTINEL", interaction.getText(),
                    "Perubahan fokus pada oldScene tidak boleh lagi memicu HubView");

            Button bObj = (Button) hubNode.lookup("#object-S05");
            bObj.requestFocus();
            assertTrue(interaction.getText().contains("Enter: buka Papan Quest"),
                    "Perubahan fokus pada newScene harus tetap memperbarui hint interaksi");
            assertNotSame(sceneA, sceneB);
            return null;
        });
    }

    private static Button tabUntilFocused(Stage stage, StackPane root, String targetId) throws Exception {
        for (int step = 0; step < 15; step++) {
            Node focused = fx(() -> stage.getScene().getFocusOwner());
            if (focused instanceof Button button && targetId.equals(button.getId())) {
                return button;
            }
            fx(() -> {
                Node current = stage.getScene().getFocusOwner();
                Event.fireEvent(current != null ? current : root,
                        new KeyEvent(KeyEvent.KEY_PRESSED, "\t", "\t", KeyCode.TAB, false, false, false, false));
                return null;
            });
        }
        Node finalFocus = fx(() -> stage.getScene().getFocusOwner());
        fail("Tidak berhasil mencapai fokus #" + targetId + " dengan Tab; fokus akhir: "
                + (finalFocus != null ? finalFocus.getId() : "null"));
        return null;
    }

    private static void activateStageAndRoom(Stage stage, StackPane root) throws Exception {
        fx(() -> {
            stage.toFront();
            stage.requestFocus();
            Node room = root.lookup("#hub-room");
            var bounds = room.localToScreen(room.getBoundsInLocal());
            if (bounds != null && bounds.getWidth() > 20 && bounds.getHeight() > 20) {
                Robot robot = new Robot();
                robot.mouseMove(bounds.getCenterX(), bounds.getCenterY());
                robot.mouseClick(MouseButton.PRIMARY);
            }
            room.requestFocus();
            return null;
        });
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (!fx(stage::isFocused) && System.nanoTime() < deadline) {
            Thread.sleep(25);
        }
    }

    private static void fireKey(Node node, javafx.event.EventType<KeyEvent> type, KeyCode code) {
        fireKeyWithShift(node, type, code, false);
    }

    private static void fireKeyWithShift(Node node, javafx.event.EventType<KeyEvent> type,
            KeyCode code, boolean shiftDown) {
        Event.fireEvent(node, new KeyEvent(type, "", "", code, shiftDown, false, false, false));
    }

    private static void await(BooleanSupplier condition) throws Exception {
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < until) {
            if (fx(condition::getAsBoolean)) {
                return;
            }
            Thread.sleep(25);
        }
        fail("UI condition timeout");
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(15, TimeUnit.SECONDS);
    }
}
