package com.studyquest.ui.hub;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import com.studyquest.system.GameController;
import com.studyquest.ui.Panel;
import com.studyquest.ui.Router;
import com.studyquest.ui.common.UiSupport;
import javafx.beans.value.ChangeListener;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Ellipse;
import javafx.stage.Stage;

public final class HubView implements Panel {
    private static final double SCENE_WIDTH = 1280;
    private static final double HEADER_HEIGHT = 90;
    private static final double STAGE_HEIGHT = 584;
    private static final double FOOTER_HEIGHT = 46;
    private static final double ROOM_WIDTH = 1200;
    private static final double ROOM_HEIGHT = 480;
    private static final double ROOM_OFFSET_X = 40;
    private static final double ROOM_OFFSET_Y = 58;
    private static final double PLAYER_SIZE = 32;
    private static final double AVATAR_FOOT_OFFSET_Y = 26;
    private static final String DEFAULT_HINT = "Dekati objek lalu tekan E, atau klik objek langsung.";
    private static final String NEARBY_CLASS = "room-object-nearby";
    private static final String AVATAR_READY_CLASS = "hub-avatar-ready";
    private static final String ART_READY_CLASS = "hub-art-ready";

    private final GameController controller;
    private final Router router;
    private final HubAssets assets;
    private final boolean artReady;

    private final VBox view = new VBox(0);
    private final Pane stagePane = new Pane();
    private final Pane room = new Pane();
    private final Pane spriteLayer = new Pane();
    private final Pane avatarOverlayLayer = new Pane();
    private final Ellipse avatarShadow = new Ellipse(26, 8);
    private final Map<String, Button> objectButtons = new LinkedHashMap<>();

    private final HubHudBar hudBar;
    private final HubInputController inputController;
    private final Label player = new Label("P");
    private final HubAvatar avatar = new HubAvatar();
    private HubAvatarArt avatarArt;

    private final HBox promptBadge = new HBox(8);
    private final Label promptKeycap = new Label("E");
    private final Label promptTitle = new Label();

    private final ChangeListener<Node> focusOwnerListener =
            (obs, prevOwner, nextOwner) -> updateInteractionHint();
    private Button nearbyObject;

    public HubView(GameController controller, Router router, Stage stage) {
        this(controller, router, stage, HubAssets.loadDefault());
    }

    HubView(GameController controller, Router router, Stage stage, HubAssets assets) {
        this.controller = controller;
        this.router = router;
        this.assets = assets != null ? assets : HubAssets.empty();
        this.artReady = this.assets.hasRoomAndAllObjects();

        view.setId("hub-root");
        view.setMinSize(SCENE_WIDTH, HEADER_HEIGHT + STAGE_HEIGHT + FOOTER_HEIGHT);
        view.setPrefSize(SCENE_WIDTH, HEADER_HEIGHT + STAGE_HEIGHT + FOOTER_HEIGHT);
        view.setMaxSize(SCENE_WIDTH, HEADER_HEIGHT + STAGE_HEIGHT + FOOTER_HEIGHT);
        view.getStyleClass().add("hub");
        if (artReady) {
            view.getStyleClass().add(ART_READY_CLASS);
        }

        this.hudBar = new HubHudBar(
                this.assets, SCENE_WIDTH, HEADER_HEIGHT, FOOTER_HEIGHT, DEFAULT_HINT,
                () -> router.show("PROFILE"), this::saveProgress, this::logout);
        this.inputController = new HubInputController(
                stage, view, room, player, avatar, this.assets, artReady,
                ROOM_OFFSET_X, ROOM_OFFSET_Y, PLAYER_SIZE, objectButtons,
                this::renderAvatar, this::updateInteractionHint, this::openObject);

        buildStage();

        view.getChildren().addAll(hudBar.getHeader(), stagePane, hudBar.getFooter());
        view.addEventFilter(KeyEvent.KEY_PRESSED, inputController::handleKeyPressed);
        view.addEventFilter(KeyEvent.KEY_RELEASED, inputController::handleKeyReleased);
        view.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (oldScene != null) {
                oldScene.focusOwnerProperty().removeListener(focusOwnerListener);
            }
            if (newScene != null) {
                newScene.focusOwnerProperty().addListener(focusOwnerListener);
            }
        });
        stage.focusedProperty().addListener((observable, wasFocused, focused) -> {
            if (!focused) {
                clearInput();
                inputController.clearPendingEnter();
            }
        });
    }

    private void buildStage() {
        stagePane.setId("hub-stage");
        stagePane.getStyleClass().add("hub-stage");
        stagePane.setMinSize(SCENE_WIDTH, STAGE_HEIGHT);
        stagePane.setPrefSize(SCENE_WIDTH, STAGE_HEIGHT);
        stagePane.setMaxSize(SCENE_WIDTH, STAGE_HEIGHT);

        buildRoomArtLayers();
        buildRoomPane();
        buildOverlayLayers();

        stagePane.setOnMousePressed(event -> {
            if (event.getTarget() == stagePane) {
                if (!inputController.tryTriggerSpriteHit(event.getX(), event.getY(), event)) {
                    room.requestFocus();
                }
            }
        });

        installDefaultAvatarArt();
    }

    private void buildRoomArtLayers() {
        if (artReady) {
            ImageView roomView = new ImageView(assets.getRoomImage());
            roomView.setId("hub-room-image");
            roomView.setFitWidth(SCENE_WIDTH);
            roomView.setFitHeight(STAGE_HEIGHT);
            roomView.setPreserveRatio(false);
            roomView.setSmooth(false);
            roomView.setMouseTransparent(true);
            roomView.setFocusTraversable(false);
            roomView.setManaged(false);
            roomView.relocate(0, 0);
            stagePane.getChildren().add(roomView);
        }

        spriteLayer.setId("hub-sprite-layer");
        spriteLayer.setMouseTransparent(true);
        spriteLayer.setFocusTraversable(false);
        spriteLayer.setManaged(false);
        spriteLayer.resizeRelocate(0, 0, SCENE_WIDTH, STAGE_HEIGHT);
        if (artReady) {
            for (String dest : HubAssets.DESTINATIONS) {
                HubAssets.ObjectAsset oa = assets.getObjectAsset(dest);
                if (oa != null) {
                    ImageView iv = new ImageView(oa.image());
                    iv.setId("sprite-" + dest);
                    iv.setFitWidth(oa.stageWidth());
                    iv.setFitHeight(oa.stageHeight());
                    iv.setPreserveRatio(false);
                    iv.setSmooth(false);
                    iv.setMouseTransparent(true);
                    iv.setFocusTraversable(false);
                    iv.setManaged(false);
                    iv.relocate(oa.stageX(), oa.stageY(assets.getRoomTopOffsetY()));
                    spriteLayer.getChildren().add(iv);
                }
            }
        }
        stagePane.getChildren().add(spriteLayer);
    }

    private void buildRoomPane() {
        room.setId("hub-room");
        room.getStyleClass().add("room");
        room.setMinSize(ROOM_WIDTH, ROOM_HEIGHT);
        room.setPrefSize(ROOM_WIDTH, ROOM_HEIGHT);
        room.setMaxSize(ROOM_WIDTH, ROOM_HEIGHT);
        room.setManaged(false);
        room.resizeRelocate(ROOM_OFFSET_X, ROOM_OFFSET_Y, ROOM_WIDTH, ROOM_HEIGHT);
        room.setFocusTraversable(true);
        room.setAccessibleText("Markas. WASD atau panah untuk bergerak, E untuk interaksi.");
        room.setOnMousePressed(event -> {
            if (event.getTarget() == room) {
                if (!inputController.tryTriggerSpriteHit(
                        event.getX() + ROOM_OFFSET_X, event.getY() + ROOM_OFFSET_Y, event)) {
                    room.requestFocus();
                }
            }
        });
        room.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (isFocused) {
                updateInteractionHint();
            }
        });
        room.getChildren().add(HubFallbackArt.createRoomBackdrop(artReady, ROOM_WIDTH, ROOM_HEIGHT));

        addRoomObject("Papan Quest", "S05", 100, 65);
        addRoomObject("Peti", "S08", 500, 65);
        addRoomObject("Pedagang", "S09", 900, 65);
        addRoomObject("Gerbang Battle", "S10", 100, 330);
        addRoomObject("Rak Prestasi", "S11", 500, 330);
        addRoomObject("Meja Belajar", "S12", 900, 330);

        player.setId("hub-player");
        player.getStyleClass().add("player");
        player.setMinSize(PLAYER_SIZE, PLAYER_SIZE);
        player.setPrefSize(PLAYER_SIZE, PLAYER_SIZE);
        player.setMaxSize(PLAYER_SIZE, PLAYER_SIZE);
        player.setMouseTransparent(true);
        player.setAccessibleText("Karakter pemain");
        player.relocate(580, 220);
        player.layoutXProperty().addListener((o, oldV, newV) -> syncAvatarOverlayPosition());
        player.layoutYProperty().addListener((o, oldV, newV) -> syncAvatarOverlayPosition());
        room.getChildren().add(player);

        stagePane.getChildren().add(room);
    }

    private void buildOverlayLayers() {
        avatarOverlayLayer.setId("hub-avatar-layer");
        avatarOverlayLayer.setMouseTransparent(true);
        avatarOverlayLayer.setFocusTraversable(false);
        avatarOverlayLayer.setManaged(false);
        avatarOverlayLayer.resizeRelocate(0, 0, SCENE_WIDTH, STAGE_HEIGHT);
        avatarShadow.setFill(Color.web("#26182a", 0.36));
        avatarShadow.setMouseTransparent(true);
        avatarShadow.setManaged(false);
        stagePane.getChildren().add(avatarOverlayLayer);

        promptKeycap.setId("hub-prompt-key");
        promptKeycap.getStyleClass().add("hub-prompt-key");
        promptTitle.setId("hub-prompt-title");
        promptTitle.getStyleClass().add("hub-prompt-title");
        promptBadge.setId("hub-prompt");
        promptBadge.getStyleClass().add("hub-prompt");
        promptBadge.setAlignment(Pos.CENTER);
        promptBadge.setMouseTransparent(true);
        promptBadge.setFocusTraversable(false);
        promptBadge.setManaged(false);
        promptBadge.setVisible(false);
        promptBadge.getChildren().addAll(promptKeycap, promptTitle);
        stagePane.getChildren().add(promptBadge);
    }

    private void saveProgress() {
        clearInput();
        try {
            controller.saveNow();
            router.inform("Tersimpan", "Progres berhasil disimpan.");
        } catch (IOException exception) {
            router.inform("Gagal menyimpan", "Progres belum tersimpan. Coba lagi.");
        }
    }

    private void logout() {
        clearInput();
        try {
            controller.logout();
            router.show("S01");
        } catch (RuntimeException exception) {
            router.inform("Gagal keluar", exception.getMessage());
        }
    }

    private void addRoomObject(String name, String destination, double x, double y) {
        Button button = UiSupport.button(name, "object-" + destination, () -> router.show(destination));
        button.setUserData(destination);
        button.setAccessibleText(name);
        button.relocate(x, y);
        button.setMinSize(190, 70);
        button.setPrefSize(190, 70);
        button.setMaxSize(190, 70);
        button.setAlignment(Pos.CENTER_LEFT);
        if (!artReady) {
            button.setGraphic(HubFallbackArt.createObjectIcon(destination));
            button.setGraphicTextGap(10);
        }
        button.getStyleClass().add("room-object");
        button.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (!isFocused) {
                inputController.clearPendingEnterIfTarget(button);
            }
            updateInteractionHint();
        });
        button.disabledProperty().addListener((obs, wasDisabled, isDisabled) -> {
            if (isDisabled) {
                inputController.clearPendingEnterIfTarget(button);
            }
            updateInteractionHint();
        });
        objectButtons.put(destination, button);
        room.getChildren().add(button);
    }

    private void openObject(Button button) {
        clearInput();
        router.show(button.getUserData().toString());
    }

    private void updateInteractionHint() {
        Button nearest = inputController.findNearestObject();
        if (nearbyObject != nearest) {
            if (nearbyObject != null) {
                nearbyObject.getStyleClass().remove(NEARBY_CLASS);
            }
            nearbyObject = nearest;
            if (nearbyObject != null && !nearbyObject.getStyleClass().contains(NEARBY_CLASS)) {
                nearbyObject.getStyleClass().add(NEARBY_CLASS);
            }
        }
        Button focused = inputController.focusedRoomObject(false);
        if (focused != null) {
            hudBar.setInteractionText("Enter: buka " + focused.getText()
                    + " • Tab: pindah objek • Klik lantai: kembali berjalan");
            positionContextualPrompt(focused, "Enter");
        } else if (nearest != null) {
            hudBar.setInteractionText("E: buka " + nearest.getText());
            positionContextualPrompt(nearest, "E");
        } else {
            hudBar.setInteractionText(DEFAULT_HINT);
            promptBadge.setVisible(false);
        }
    }

    private void positionContextualPrompt(Button target, String keyText) {
        promptKeycap.setText(keyText);
        promptTitle.setText(target.getText());
        promptBadge.setVisible(true);
        promptBadge.applyCss();
        promptBadge.autosize();

        double badgeW = Math.max(150, promptBadge.prefWidth(-1));
        double badgeH = Math.max(36, promptBadge.prefHeight(-1));
        promptBadge.resize(badgeW, badgeH);

        Bounds btnBounds = target.getBoundsInParent();
        double centerX = ROOM_OFFSET_X + btnBounds.getCenterX();
        double btnStageTop = ROOM_OFFSET_Y + btnBounds.getMinY();
        double btnStageBottom = ROOM_OFFSET_Y + btnBounds.getMaxY();

        boolean topRow = btnBounds.getMinY() < ROOM_HEIGHT / 2.0;
        double desiredY = topRow
                ? btnStageBottom + 10
                : btnStageTop - badgeH - 22;
        double clampedX = Math.max(16, Math.min(SCENE_WIDTH - badgeW - 16, centerX - badgeW / 2.0));
        double clampedY = Math.max(10, Math.min(STAGE_HEIGHT - badgeH - 10, desiredY));
        if (overlapsAvatar(clampedX, clampedY, badgeW, badgeH)) {
            double altY = topRow
                    ? btnStageTop - badgeH - 12
                    : btnStageBottom + 10;
            double clampedAltY = Math.max(10, Math.min(STAGE_HEIGHT - badgeH - 10, altY));
            if (!overlapsAvatar(clampedX, clampedAltY, badgeW, badgeH)) {
                clampedY = clampedAltY;
            }
        }
        promptBadge.relocate(clampedX, clampedY);
    }

    private boolean overlapsAvatar(double x, double y, double width, double height) {
        Bounds avatarBounds = avatarStageBounds();
        double margin = 4.0;
        return x < avatarBounds.getMaxX() + margin
                && x + width > avatarBounds.getMinX() - margin
                && y < avatarBounds.getMaxY() + margin
                && y + height > avatarBounds.getMinY() - margin;
    }

    private Bounds avatarStageBounds() {
        if (avatarArt != null && avatarArt.isSheetBacked()) {
            return avatarArt.getNode().getBoundsInParent();
        }
        return new BoundingBox(
                ROOM_OFFSET_X + player.getLayoutX(),
                ROOM_OFFSET_Y + player.getLayoutY(),
                PLAYER_SIZE,
                PLAYER_SIZE);
    }

    private void installDefaultAvatarArt() {
        if (assets.getPlayerSheet() != null) {
            try {
                installAvatarArt(HubAvatarArt.fromSpriteSheet(
                        assets.getPlayerSheet(),
                        assets.getPlayerCellWidth(),
                        assets.getPlayerCellHeight(),
                        HubAssets.PIXEL_SCALE,
                        assets.getPlayerFootAnchorX(),
                        assets.getPlayerFootAnchorY()));
                return;
            } catch (IllegalArgumentException | IllegalStateException ignored) {
            }
        }
        try {
            installAvatarArt(HubAvatarArt.createDefault());
        } catch (IllegalArgumentException | IllegalStateException exception) {
            installAvatarArt(null);
        }
    }

    void installAvatarArt(HubAvatarArt art) {
        avatarOverlayLayer.getChildren().clear();
        if (art == null) {
            this.avatarArt = null;
            player.setGraphic(null);
            player.setContentDisplay(ContentDisplay.TEXT_ONLY);
            player.getStyleClass().remove(AVATAR_READY_CLASS);
            hudBar.updatePortrait(null);
            return;
        }
        this.avatarArt = art;
        if (art.isSheetBacked()) {
            player.setGraphic(null);
            player.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            Node spriteNode = art.getNode();
            spriteNode.setManaged(false);
            avatarOverlayLayer.getChildren().addAll(avatarShadow, spriteNode);
            syncAvatarOverlayPosition();
            hudBar.updatePortrait(art.createPortraitView(46));
        } else {
            player.setGraphic(art.getNode());
            player.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            hudBar.updatePortrait(null);
        }
        if (!player.getStyleClass().contains(AVATAR_READY_CLASS)) {
            player.getStyleClass().add(AVATAR_READY_CLASS);
        }
        renderAvatar();
    }

    private void syncAvatarOverlayPosition() {
        if (avatarArt == null || !avatarArt.isSheetBacked()) {
            return;
        }
        double footX = ROOM_OFFSET_X + player.getLayoutX() + PLAYER_SIZE / 2.0;
        double footY = ROOM_OFFSET_Y + player.getLayoutY() + PLAYER_SIZE / 2.0 + AVATAR_FOOT_OFFSET_Y;

        double spriteX = footX - avatarArt.getFootAnchorX();
        double spriteY = footY - avatarArt.getFootAnchorY();

        spriteX = Math.max(4, Math.min(SCENE_WIDTH - avatarArt.getDisplayWidth() - 4, spriteX));
        spriteY = Math.max(4, Math.min(STAGE_HEIGHT - avatarArt.getDisplayHeight() - 4, spriteY));

        avatarArt.getNode().relocate(spriteX, spriteY);
        avatarShadow.setCenterX(spriteX + avatarArt.getFootAnchorX());
        avatarShadow.setCenterY(spriteY + avatarArt.getFootAnchorY() - 2);
    }

    HubAvatar getAvatar() {
        return avatar;
    }

    HubAvatarArt getAvatarArt() {
        return avatarArt;
    }

    public ImageView createPortraitView(double size) {
        return avatarArt == null ? null : avatarArt.createPortraitView(size);
    }

    HubAssets getAssets() {
        return assets;
    }

    boolean isArtReady() {
        return artReady;
    }

    private void renderAvatar() {
        if (avatarArt != null) {
            avatarArt.render(avatar.getFacing(), avatar.getPose());
        }
    }

    void advanceMovement(Set<KeyCode> held, double seconds) {
        inputController.advanceMovement(held, seconds);
    }

    public void clearInput() {
        inputController.clearInput();
    }

    public void setActive(boolean active) {
        inputController.setActive(active);
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        var character = controller.getState().getUser().getCharacter();
        hudBar.refreshCharacter(character);
        syncAvatarOverlayPosition();
        updateInteractionHint();
    }
}
