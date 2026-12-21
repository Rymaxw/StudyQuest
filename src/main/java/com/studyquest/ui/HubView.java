package com.studyquest.ui;

import java.io.IOException;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import com.studyquest.system.GameController;
import javafx.animation.AnimationTimer;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextInputControl;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Rectangle;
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
    private static final double SPEED = 190;
    private static final double PLAYER_SIZE = 32;
    private static final double AVATAR_FOOT_OFFSET_Y = 26;
    private static final double INTERACTION_RADIUS = 140;
    private static final String DEFAULT_HINT = "Dekati objek lalu tekan E, atau klik objek langsung.";
    private static final String NEARBY_CLASS = "room-object-nearby";
    private static final String AVATAR_READY_CLASS = "hub-avatar-ready";
    private static final String ART_READY_CLASS = "hub-art-ready";

    private final GameController controller;
    private final Router router;
    private final Stage stage;
    private final HubAssets assets;
    private final boolean artReady;

    private final VBox view = new VBox(0);
    private final Pane stagePane = new Pane();
    private final Pane room = new Pane();
    private final Pane spriteLayer = new Pane();
    private final Pane avatarOverlayLayer = new Pane();
    private final Ellipse avatarShadow = new Ellipse(26, 8);
    private final Map<String, Button> objectButtons = new LinkedHashMap<>();

    private final StackPane portraitFrame = new StackPane();
    private final Label hud = new Label();
    private final ProgressBar hpMeter = createMeter("hub-meter-hp", "hub-meter-bar-hp");
    private final ProgressBar mpMeter = createMeter("hub-meter-mp", "hub-meter-bar-mp");
    private final ProgressBar xpMeter = createMeter("hub-meter-xp", "hub-meter-bar-xp");
    private final Label player = new Label("P");
    private final HubAvatar avatar = new HubAvatar();
    private HubAvatarArt avatarArt;
    private final Label interaction = new Label(DEFAULT_HINT);

    private final HBox promptBadge = new HBox(8);
    private final Label promptKeycap = new Label("E");
    private final Label promptTitle = new Label();

    private final Set<KeyCode> keys = new HashSet<>();
    private final ChangeListener<Node> focusOwnerListener =
            (obs, prevOwner, nextOwner) -> updateInteractionHint();
    private Button nearbyObject;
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

    public HubView(GameController controller, Router router, Stage stage) {
        this(controller, router, stage, HubAssets.loadDefault());
    }

    HubView(GameController controller, Router router, Stage stage, HubAssets assets) {
        this.controller = controller;
        this.router = router;
        this.stage = stage;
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

        HBox header = buildHeader();

        buildStage();

        HBox footer = buildFooter();

        view.getChildren().addAll(header, stagePane, footer);
        view.addEventFilter(KeyEvent.KEY_PRESSED, this::handleKeyPressed);
        view.addEventFilter(KeyEvent.KEY_RELEASED, this::handleKeyReleased);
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
                clearPendingEnter();
            }
        });
    }

    private HBox buildHeader() {
        portraitFrame.setId("hub-portrait");
        portraitFrame.getStyleClass().add("hub-portrait");
        portraitFrame.setMinSize(54, 54);
        portraitFrame.setPrefSize(54, 54);
        portraitFrame.setMaxSize(54, 54);
        portraitFrame.setMouseTransparent(true);
        portraitFrame.setFocusTraversable(false);

        hud.setId("hub-hud");
        hud.getStyleClass().add("hub-hud-text");
        hud.setMaxWidth(Double.MAX_VALUE);

        HBox hudTopRow = new HBox(8, hud);
        hudTopRow.setAlignment(Pos.CENTER_LEFT);
        if (assets.getCoinImage() != null) {
            ImageView coinView = new ImageView(assets.getCoinImage());
            coinView.setId("hub-coin-icon");
            coinView.setFitWidth(18);
            coinView.setFitHeight(18);
            coinView.setSmooth(false);
            coinView.setMouseTransparent(true);
            coinView.setFocusTraversable(false);
            hudTopRow.getChildren().add(coinView);
        }

        HBox metersRow = new HBox(18,
                meterGroup("HP", hpMeter),
                meterGroup("MP", mpMeter),
                meterGroup("XP", xpMeter));
        metersRow.setId("hub-meters");
        metersRow.setAlignment(Pos.CENTER_LEFT);

        VBox hudMiddle = new VBox(6, hudTopRow, metersRow);
        hudMiddle.setId("hub-hud-card");
        hudMiddle.getStyleClass().add("hub-hud-card");
        hudMiddle.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(hudMiddle, Priority.ALWAYS);

        Button profile = UiSupport.button("Profil & skill", "hub-profile", () -> router.show("PROFILE"));
        profile.getStyleClass().add("hub-action-primary");
        Button save = UiSupport.button("Simpan", "hub-save", this::saveProgress);
        save.getStyleClass().add("hub-action-secondary");
        Button logout = UiSupport.button("Keluar akun", "hub-logout", this::logout);
        logout.getStyleClass().add("hub-action-secondary");
        HBox actionGroup = new HBox(8, profile, save, logout);
        actionGroup.setAlignment(Pos.CENTER_RIGHT);

        HBox header = new HBox(14, portraitFrame, hudMiddle, actionGroup);
        header.setId("hub-header");
        header.getStyleClass().add("hub-header");
        header.setAlignment(Pos.CENTER_LEFT);
        header.setMinSize(SCENE_WIDTH, HEADER_HEIGHT);
        header.setPrefSize(SCENE_WIDTH, HEADER_HEIGHT);
        header.setMaxSize(SCENE_WIDTH, HEADER_HEIGHT);
        return header;
    }

    private void buildStage() {
        stagePane.setId("hub-stage");
        stagePane.getStyleClass().add("hub-stage");
        stagePane.setMinSize(SCENE_WIDTH, STAGE_HEIGHT);
        stagePane.setPrefSize(SCENE_WIDTH, STAGE_HEIGHT);
        stagePane.setMaxSize(SCENE_WIDTH, STAGE_HEIGHT);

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
                if (!tryTriggerSpriteHit(event.getX() + ROOM_OFFSET_X, event.getY() + ROOM_OFFSET_Y, event)) {
                    room.requestFocus();
                }
            }
        });
        room.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (isFocused) {
                updateInteractionHint();
            }
        });
        room.getChildren().add(createRoomBackdrop(artReady));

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

        stagePane.setOnMousePressed(event -> {
            if (event.getTarget() == stagePane) {
                if (!tryTriggerSpriteHit(event.getX(), event.getY(), event)) {
                    room.requestFocus();
                }
            }
        });

        installDefaultAvatarArt();
    }

    private HBox buildFooter() {
        interaction.setId("hub-interaction");
        interaction.getStyleClass().add("hub-interaction");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label controlsHint = new Label("WASD / panah: berjalan • E: interaksi • Tab lalu Enter: pilih objek");
        controlsHint.setId("hub-controls-hint");
        controlsHint.getStyleClass().add("hub-controls-hint");

        HBox footer = new HBox(16, interaction, spacer, controlsHint);
        footer.setId("hub-footer");
        footer.getStyleClass().add("hub-footer");
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.setMinSize(SCENE_WIDTH, FOOTER_HEIGHT);
        footer.setPrefSize(SCENE_WIDTH, FOOTER_HEIGHT);
        footer.setMaxSize(SCENE_WIDTH, FOOTER_HEIGHT);
        return footer;
    }

    private boolean tryTriggerSpriteHit(double stageX, double stageY, MouseEvent event) {
        if (!artReady || !active || event.getButton() != MouseButton.PRIMARY || event.isConsumed()) {
            return false;
        }
        double roomX = stageX - ROOM_OFFSET_X;
        double roomY = stageY - ROOM_OFFSET_Y;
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

    private static ProgressBar createMeter(String id, String styleClass) {
        ProgressBar bar = new ProgressBar(0);
        bar.setId(id);
        bar.setFocusTraversable(false);
        bar.setPrefSize(148, 10);
        bar.setMinHeight(10);
        bar.setMaxHeight(10);
        bar.getStyleClass().addAll("hub-meter-bar", styleClass);
        return bar;
    }

    private static HBox meterGroup(String labelText, ProgressBar bar) {
        Label label = new Label(labelText);
        label.getStyleClass().add("hub-meter-label");
        HBox group = new HBox(6, label, bar);
        group.setAlignment(Pos.CENTER_LEFT);
        return group;
    }

    private static double clampRatio(int current, int max) {
        if (max <= 0) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, (double) current / max));
    }

    private static Pane createRoomBackdrop(boolean artReady) {
        Pane floor = new Pane();
        floor.setId("hub-room-backdrop");
        floor.setMouseTransparent(true);
        floor.setFocusTraversable(false);
        floor.setManaged(false);
        if (artReady) {
            floor.resizeRelocate(0, 0, ROOM_WIDTH, ROOM_HEIGHT);
            return floor;
        }

        double border = 8;
        double innerW = ROOM_WIDTH - border * 2;
        double innerH = ROOM_HEIGHT - border * 2;
        floor.resizeRelocate(border, border, innerW, innerH);

        Color plankLight = Color.web("#d4b483");
        Color plankBase = Color.web("#cca874");
        Color seam = Color.web("#b9925e");
        Color runnerBorder = Color.web("#b38a58");
        Color runnerFill = Color.web("#d8bd91");

        double plankHeight = 32;
        int rows = (int) Math.ceil(innerH / plankHeight);
        for (int row = 0; row < rows; row++) {
            double y = row * plankHeight;
            double h = Math.min(plankHeight, innerH - y);
            Rectangle plank = new Rectangle(0, y, innerW, h);
            plank.setFill((row % 2 == 0) ? plankLight : plankBase);
            floor.getChildren().add(plank);

            Rectangle hSeam = new Rectangle(0, y, innerW, 1);
            hSeam.setFill(seam);
            floor.getChildren().add(hSeam);

            double offset = (row % 2 == 0) ? 0 : 72;
            for (double x = offset; x < innerW; x += 144) {
                Rectangle vSeam = new Rectangle(x, y, 1, h);
                vSeam.setFill(seam);
                floor.getChildren().add(vSeam);
            }
        }

        floor.getChildren().addAll(
                pixel(0, 0, innerW, 10, "#9c7850"),
                pixel(0, innerH - 10, innerW, 10, "#9c7850"));

        Rectangle runnerOuter = new Rectangle(56, 170, innerW - 112, 124);
        runnerOuter.setFill(runnerBorder);
        Rectangle runnerInner = new Rectangle(62, 176, innerW - 124, 112);
        runnerInner.setFill(runnerFill);
        floor.getChildren().addAll(runnerOuter, runnerInner);

        return floor;
    }

    private static Node createObjectIcon(String destination) {
        Pane icon = new Pane();
        icon.setMinSize(26, 26);
        icon.setPrefSize(26, 26);
        icon.setMaxSize(26, 26);
        icon.setMouseTransparent(true);
        icon.setFocusTraversable(false);
        icon.getStyleClass().add("room-object-icon");

        switch (destination) {
            case "S05" -> icon.getChildren().addAll(
                    pixel(2, 4, 22, 18, "#6c5037"),
                    pixel(4, 6, 18, 14, "#e6cfa8"),
                    pixel(6, 8, 6, 7, "#fff8e8"),
                    pixel(14, 9, 6, 8, "#fff8e8"),
                    pixel(8, 7, 2, 2, "#a04b17"),
                    pixel(16, 8, 2, 2, "#245a50"));
            case "S08" -> icon.getChildren().addAll(
                    pixel(2, 6, 22, 16, "#6c5037"),
                    pixel(2, 12, 22, 2, "#30251c"),
                    pixel(4, 8, 18, 4, "#8a6747"),
                    pixel(11, 11, 4, 5, "#c99738"),
                    pixel(12, 13, 2, 2, "#30251c"));
            case "S09" -> icon.getChildren().addAll(
                    pixel(2, 4, 22, 6, "#245a50"),
                    pixel(6, 4, 4, 6, "#fff8e8"),
                    pixel(16, 4, 4, 6, "#fff8e8"),
                    pixel(4, 10, 2, 12, "#6c5037"),
                    pixel(20, 10, 2, 12, "#6c5037"),
                    pixel(4, 16, 18, 6, "#8a6747"));
            case "S10" -> icon.getChildren().addAll(
                    pixel(3, 4, 20, 20, "#5e5750"),
                    pixel(6, 7, 14, 17, "#30251c"),
                    pixel(8, 5, 10, 4, "#5e5750"),
                    pixel(9, 10, 8, 14, "#a04b17"),
                    pixel(11, 12, 4, 12, "#d9822b"));
            case "S11" -> icon.getChildren().addAll(
                    pixel(3, 18, 20, 4, "#6c5037"),
                    pixel(8, 5, 10, 7, "#c99738"),
                    pixel(6, 6, 2, 4, "#c99738"),
                    pixel(18, 6, 2, 4, "#c99738"),
                    pixel(11, 12, 4, 4, "#b38128"),
                    pixel(9, 16, 8, 2, "#8a6747"));
            case "S12" -> icon.getChildren().addAll(
                    pixel(2, 14, 22, 4, "#6c5037"),
                    pixel(4, 18, 3, 6, "#6c5037"),
                    pixel(19, 18, 3, 6, "#6c5037"),
                    pixel(5, 7, 7, 7, "#fff8e8"),
                    pixel(14, 7, 7, 7, "#fff8e8"),
                    pixel(12, 8, 2, 6, "#245a50"),
                    pixel(6, 9, 5, 1, "#6c5037"),
                    pixel(15, 9, 5, 1, "#6c5037"));
            default -> icon.getChildren().add(pixel(5, 5, 16, 16, "#6c5037"));
        }
        return icon;
    }

    private static Rectangle pixel(double x, double y, double w, double h, String hex) {
        Rectangle r = new Rectangle(x, y, w, h);
        r.setFill(Color.web(hex));
        return r;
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

    private void handleKeyPressed(KeyEvent event) {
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
                openObject(nearestObject);
            }
            event.consume();
        } else if (isMovement(event.getCode())) {
            keys.add(event.getCode());
            event.consume();
        }
    }

    private void handleKeyReleased(KeyEvent event) {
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
        Button target = focusedRoomObject();
        if (target == null) {
            if (!enterCycleHeld) {
                enterCycleHeld = true;
            }
            pendingEnterObject = null;
            return;
        }
        if (!enterCycleHeld) {
            enterCycleHeld = true;
            if (isPlainEnter(event)) {
                pendingEnterObject = target;
                event.consume();
            } else {
                pendingEnterObject = null;
            }
            return;
        }
        if (isPlainEnter(event)) {
            event.consume();
        }
    }

    private void handleEnterReleased(KeyEvent event) {
        Button target = focusedRoomObject();
        Button pressed = pendingEnterObject;
        boolean wasHeld = enterCycleHeld;
        enterCycleHeld = false;
        pendingEnterObject = null;
        if (target != null && isPlainEnter(event)) {
            event.consume();
            if (wasHeld && pressed == target) {
                target.fire();
            }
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
            button.setGraphic(createObjectIcon(destination));
            button.setGraphicTextGap(10);
        }
        button.getStyleClass().add("room-object");
        button.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (!isFocused && pendingEnterObject == button) {
                pendingEnterObject = null;
            }
            updateInteractionHint();
        });
        button.disabledProperty().addListener((obs, wasDisabled, isDisabled) -> {
            if (isDisabled && pendingEnterObject == button) {
                pendingEnterObject = null;
            }
            updateInteractionHint();
        });
        objectButtons.put(destination, button);
        room.getChildren().add(button);
    }

    private static boolean isPlainEnter(KeyEvent event) {
        return event.getCode() == KeyCode.ENTER
                && !event.isShiftDown()
                && !event.isControlDown()
                && !event.isAltDown()
                && !event.isMetaDown()
                && !event.isShortcutDown();
    }

    private Button focusedRoomObject() {
        if (!active || !stage.isFocused() || view.getScene() == null) {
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

    private Button focusedRoomObjectInScene() {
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

    private void clearPendingEnter() {
        enterCycleHeld = false;
        pendingEnterObject = null;
    }

    private void openObject(Button button) {
        clearInput();
        router.show(button.getUserData().toString());
    }

    private Button findNearestObject() {
        Button nearestObject = null;
        double shortestDistance = INTERACTION_RADIUS;
        for (Node node : room.getChildren()) {
            if (!(node instanceof Button button)) {
                continue;
            }
            Bounds bounds = node.getBoundsInParent();
            double distance = Math.hypot(player.getLayoutX() + PLAYER_SIZE / 2 - bounds.getCenterX(),
                    player.getLayoutY() + PLAYER_SIZE / 2 - bounds.getCenterY());
            if (distance < shortestDistance) {
                shortestDistance = distance;
                nearestObject = button;
            }
        }
        return nearestObject;
    }

    private void updateInteractionHint() {
        Button nearest = findNearestObject();
        if (nearbyObject != nearest) {
            if (nearbyObject != null) {
                nearbyObject.getStyleClass().remove(NEARBY_CLASS);
            }
            nearbyObject = nearest;
            if (nearbyObject != null && !nearbyObject.getStyleClass().contains(NEARBY_CLASS)) {
                nearbyObject.getStyleClass().add(NEARBY_CLASS);
            }
        }
        Button focused = focusedRoomObjectInScene();
        if (focused != null) {
            interaction.setText("Enter: buka " + focused.getText()
                    + " • Tab: pindah objek • Klik lantai: kembali berjalan");
            positionContextualPrompt(focused, "Enter");
        } else if (nearest != null) {
            interaction.setText("E: buka " + nearest.getText());
            positionContextualPrompt(nearest, "E");
        } else {
            interaction.setText(DEFAULT_HINT);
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

        double desiredY;
        if (btnBounds.getMinY() < ROOM_HEIGHT / 2.0) {
            desiredY = btnStageBottom + 10;
        } else {
            desiredY = btnStageTop - badgeH - 22;
        }
        double clampedX = Math.max(16, Math.min(SCENE_WIDTH - badgeW - 16, centerX - badgeW / 2.0));
        double clampedY = Math.max(10, Math.min(STAGE_HEIGHT - badgeH - 10, desiredY));
        promptBadge.relocate(clampedX, clampedY);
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
            updatePortrait(null);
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
            updatePortrait(art.createPortraitView(46));
        } else {
            player.setGraphic(art.getNode());
            player.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            updatePortrait(null);
        }
        if (!player.getStyleClass().contains(AVATAR_READY_CLASS)) {
            player.getStyleClass().add(AVATAR_READY_CLASS);
        }
        renderAvatar();
    }

    private void updatePortrait(ImageView portrait) {
        portraitFrame.getChildren().clear();
        if (portrait != null) {
            portraitFrame.getChildren().add(portrait);
        } else {
            Label fallback = new Label("P");
            fallback.getStyleClass().add("hub-portrait-fallback");
            portraitFrame.getChildren().add(fallback);
        }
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
        renderAvatar();
        updateInteractionHint();
    }

    private void move(double horizontalDistance, double verticalDistance) {
        double previousX = player.getLayoutX();
        double previousY = player.getLayoutY();
        double nextX = Math.max(0, Math.min(room.getWidth() - PLAYER_SIZE, previousX + horizontalDistance));
        double nextY = Math.max(0, Math.min(room.getHeight() - PLAYER_SIZE, previousY + verticalDistance));
        player.relocate(nextX, nextY);
        for (Node node : room.getChildren()) {
            if (node instanceof Button && node.getBoundsInParent().intersects(player.getBoundsInParent())) {
                player.relocate(previousX, previousY);
                break;
            }
        }
    }

    public void clearInput() {
        keys.clear();
        previousFrame = 0;
        avatar.idle();
        renderAvatar();
    }

    public void setActive(boolean active) {
        this.active = active;
        clearInput();
        if (active) {
            updateInteractionHint();
            timer.start();
            javafx.application.Platform.runLater(room::requestFocus);
        } else {
            clearPendingEnter();
            timer.stop();
        }
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        var character = controller.getState().getUser().getCharacter();
        int xpNeeded = character.xpToNextLevel();
        hud.setText(character.getName() + " (" + character.getClassName() + ") • Lv " + character.getLevel()
                + "   |   HP " + character.getHp() + "/" + character.getMaxHp()
                + "   MP " + character.getMp() + "/" + character.getMaxMp()
                + "   XP " + character.getXp() + "/" + xpNeeded
                + "   Gold " + character.getInventory().getGold());
        hpMeter.setProgress(clampRatio(character.getHp(), character.getMaxHp()));
        mpMeter.setProgress(clampRatio(character.getMp(), character.getMaxMp()));
        xpMeter.setProgress(clampRatio(character.getXp(), xpNeeded));
        syncAvatarOverlayPosition();
        updateInteractionHint();
    }
}
