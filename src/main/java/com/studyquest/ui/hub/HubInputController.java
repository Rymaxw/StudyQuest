package com.studyquest.ui.hub;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import com.studyquest.ui.common.UiSupport;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/** Pengendali input keyboard, anti-repeat Enter, gerak 4-arah, kedekatan objek, dan klik sprite untuk HubView. */
final class HubInputController {
    private static final double SPEED = 190;
    private static final double INTERACTION_RADIUS = 140;

    private final Stage stage;
    private final VBox view;
    private final Pane room;
    private final Label player;
    private final HubAvatar avatar;
    private final HubAssets assets;
    private final boolean artReady;
    private final double roomOffsetX;
    private final double roomOffsetY;
    private final double playerSize;
    private final Map<String, Button> objectButtons;
    private final Runnable onRenderAvatar;
    private final Runnable onUpdateInteractionHint;
    private final Consumer<Button> onOpenObject;

    private final Set<KeyCode> keys = new HashSet<>();
    private boolean enterCycleHeld;
    private Button pendingEnterObject;
    private boolean active;
    private long previousFrame;
    private final AnimationTimer timer = new AnimationTimer() {
        @Override
        public void handle(long now) {
            if (previousFrame != 0) {
                double elapsedSeconds = (now - previousFrame) / 1_000_000_000.0;
                step(Math.min(elapsedSeconds, 0.05));
            }
            previousFrame = now;
        }
    };

    HubInputController(
            Stage stage,
            VBox view,
            Pane room,
            Label player,
            HubAvatar avatar,
            HubAssets assets,
            boolean artReady,
            double roomOffsetX,
            double roomOffsetY,
            double playerSize,
            Map<String, Button> objectButtons,
            Runnable onRenderAvatar,
            Runnable onUpdateInteractionHint,
            Consumer<Button> onOpenObject
    ) {
        this.stage = stage;
        this.view = view;
        this.room = room;
        this.player = player;
        this.avatar = avatar;
        this.assets = assets;
        this.artReady = artReady;
        this.roomOffsetX = roomOffsetX;
        this.roomOffsetY = roomOffsetY;
        this.playerSize = playerSize;
        this.objectButtons = objectButtons;
        this.onRenderAvatar = onRenderAvatar;
        this.onUpdateInteractionHint = onUpdateInteractionHint;
        this.onOpenObject = onOpenObject;
    }

    boolean tryTriggerSpriteHit(double stageX, double stageY, MouseEvent event) {
        if (!artReady || !active || event.getButton() != MouseButton.PRIMARY || event.isConsumed()) {
            return false;
        }
        double roomX = stageX - roomOffsetX;
        double roomY = stageY - roomOffsetY;
        int topOffset = assets.getRoomTopOffsetY();
        for (String dest : HubAssets.DESTINATIONS) {
            HubAssets.ObjectAsset oa = assets.getObjectAsset(dest);
            Button btn = objectButtons.get(dest);
            if (oa != null && btn != null && !btn.isDisabled()
                    && !btn.getBoundsInParent().contains(roomX, roomY)
                    && oa.isOpaqueAtStagePoint(stageX, stageY, topOffset)) {
                event.consume();
                btn.fire();
                return true;
            }
        }
        return false;
    }

    void handleKeyPressed(KeyEvent event) {
        if (event.getCode() == KeyCode.ENTER) {
            handleEnterPressed(event);
            return;
        }
        if (!canMove()) {
            clearInput();
            return;
        }
        if (event.getCode() == KeyCode.E) {
            clearInput();
            Button nearestObject = findNearestObject();
            if (nearestObject != null) {
                onOpenObject.accept(nearestObject);
            }
            event.consume();
        } else if (isMovement(event.getCode())) {
            keys.add(event.getCode());
            event.consume();
        }
    }

    void handleKeyReleased(KeyEvent event) {
        keys.remove(event.getCode());
        if (event.getCode() == KeyCode.ENTER) {
            handleEnterReleased(event);
        }
    }

    private void handleEnterPressed(KeyEvent event) {
        if (!active || !stage.isFocused() || view.getScene() == null) {
            clearPendingEnter();
            return;
        }
        Button target = focusedRoomObject(true);
        if (target == null) {
            if (!enterCycleHeld) {
                enterCycleHeld = true;
            }
            pendingEnterObject = null;
            return;
        }
        if (!enterCycleHeld) {
            enterCycleHeld = true;
            if (UiSupport.isPlainEnter(event)) {
                pendingEnterObject = target;
                event.consume();
            } else {
                pendingEnterObject = null;
            }
            return;
        }
        if (UiSupport.isPlainEnter(event)) {
            event.consume();
        }
    }

    private void handleEnterReleased(KeyEvent event) {
        Button target = focusedRoomObject(true);
        Button pressed = pendingEnterObject;
        boolean wasHeld = enterCycleHeld;
        enterCycleHeld = false;
        pendingEnterObject = null;
        if (target != null && UiSupport.isPlainEnter(event)) {
            event.consume();
            if (wasHeld && pressed == target) {
                target.fire();
            }
        }
    }

    Button focusedRoomObject(boolean requireActiveAndStageFocused) {
        if (requireActiveAndStageFocused && (!active || !stage.isFocused())) {
            return null;
        }
        if (view.getScene() == null) {
            return null;
        }
        Node focusedNode = view.getScene().getFocusOwner();
        if (focusedNode instanceof Button button
                && button.getStyleClass().contains("room-object")
                && !button.isDisabled()
                && button.getScene() == view.getScene()) {
            return button;
        }
        return null;
    }

    void clearPendingEnter() {
        enterCycleHeld = false;
        pendingEnterObject = null;
    }

    void clearPendingEnterIfTarget(Button button) {
        if (pendingEnterObject == button) {
            pendingEnterObject = null;
        }
    }

    Button findNearestObject() {
        Button nearestObject = null;
        double shortestDistance = INTERACTION_RADIUS;
        for (Node node : room.getChildren()) {
            if (!(node instanceof Button button)) {
                continue;
            }
            Bounds bounds = node.getBoundsInParent();
            double distance = Math.hypot(player.getLayoutX() + playerSize / 2 - bounds.getCenterX(),
                    player.getLayoutY() + playerSize / 2 - bounds.getCenterY());
            if (distance < shortestDistance) {
                shortestDistance = distance;
                nearestObject = button;
            }
        }
        return nearestObject;
    }

    private boolean canMove() {
        if (!active || !stage.isFocused() || view.getScene() == null) {
            return false;
        }
        Node focusedNode = view.getScene().getFocusOwner();
        return !(focusedNode instanceof TextInputControl) && (focusedNode == room || focusedNode == null);
    }

    private static boolean isMovement(KeyCode key) {
        return switch (key) {
            case W, A, S, D, UP, LEFT, DOWN, RIGHT -> true;
            default -> false;
        };
    }

    private void step(double seconds) {
        if (!canMove()) {
            clearInput();
            return;
        }
        advanceMovement(keys, seconds);
    }

    void advanceMovement(Set<KeyCode> held, double seconds) {
        double horizontalDirection = (held.contains(KeyCode.D) || held.contains(KeyCode.RIGHT) ? 1 : 0)
                - (held.contains(KeyCode.A) || held.contains(KeyCode.LEFT) ? 1 : 0);
        double verticalDirection = (held.contains(KeyCode.S) || held.contains(KeyCode.DOWN) ? 1 : 0)
                - (held.contains(KeyCode.W) || held.contains(KeyCode.UP) ? 1 : 0);
        if (horizontalDirection != 0) {
            verticalDirection = 0;
        }
        double x0 = player.getLayoutX();
        double y0 = player.getLayoutY();
        move(horizontalDirection * SPEED * seconds, 0);
        move(0, verticalDirection * SPEED * seconds);
        avatar.advance(player.getLayoutX() - x0, player.getLayoutY() - y0, seconds);
        onRenderAvatar.run();
        onUpdateInteractionHint.run();
    }

    private void move(double horizontalDistance, double verticalDistance) {
        double previousX = player.getLayoutX();
        double previousY = player.getLayoutY();
        double nextX = Math.max(0, Math.min(room.getWidth() - playerSize, previousX + horizontalDistance));
        double nextY = Math.max(0, Math.min(room.getHeight() - playerSize, previousY + verticalDistance));
        player.relocate(nextX, nextY);
        for (Node node : room.getChildren()) {
            if (node instanceof Button && node.getBoundsInParent().intersects(player.getBoundsInParent())) {
                player.relocate(previousX, previousY);
                break;
            }
        }
    }

    void clearInput() {
        keys.clear();
        previousFrame = 0;
        avatar.idle();
        onRenderAvatar.run();
    }

    void setActive(boolean active) {
        this.active = active;
        clearInput();
        if (active) {
            onUpdateInteractionHint.run();
            timer.start();
            Platform.runLater(() -> {
                if (this.active) {
                    room.requestFocus();
                }
            });
        } else {
            clearPendingEnter();
            timer.stop();
        }
    }
}
