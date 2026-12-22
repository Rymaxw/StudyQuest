package com.studyquest.ui.common;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

public final class SceneBackdrop {
    static final double SCENE_WIDTH = 1280.0;
    static final double SCENE_HEIGHT = 720.0;
    static final String BACKDROP_NODE_ID = "scene-backdrop";
    static final String SCRIM_NODE_ID = "scene-backdrop-scrim";
    static final String HOST_CLASS = "scene-backdrop-host";
    static final String MISSING_CLASS = "scene-art-missing";

    public enum Art {
        ACADEMY("/assets/scenes/academy-dusk.png"),
        STUDY("/assets/scenes/study-room.png");

        private final String resourcePath;

        Art(String resourcePath) {
            this.resourcePath = resourcePath;
        }

        String resourcePath() {
            return resourcePath;
        }
    }

    private static final Object MISSING_SENTINEL = new Object();
    private static final Map<String, Object> CACHE = new ConcurrentHashMap<>();

    private SceneBackdrop() {}

    public static void install(StackPane view, Art art) {
        install(view, art, false);
    }

    public static void install(StackPane view, Art art, boolean dimScrim) {
        Objects.requireNonNull(art, "Backdrop art must not be null.");
        install(view, art.resourcePath(), dimScrim);
    }

    static void install(StackPane view, String resourcePath, boolean dimScrim) {
        Objects.requireNonNull(view, "Backdrop host view must not be null.");
        if (!view.getStyleClass().contains(HOST_CLASS)) {
            view.getStyleClass().add(HOST_CLASS);
        }
        removeExistingLayers(view);

        Image image = loadImage(resourcePath);
        if (image == null) {
            if (!view.getStyleClass().contains(MISSING_CLASS)) {
                view.getStyleClass().add(MISSING_CLASS);
            }
            return;
        }
        view.getStyleClass().remove(MISSING_CLASS);

        ImageView imageView = new ImageView(image);
        imageView.setId(BACKDROP_NODE_ID);
        imageView.setManaged(false);
        imageView.setMouseTransparent(true);
        imageView.setFocusTraversable(false);
        imageView.setSmooth(false);
        imageView.setPreserveRatio(false);
        imageView.setFitWidth(SCENE_WIDTH);
        imageView.setFitHeight(SCENE_HEIGHT);
        imageView.setLayoutX(0);
        imageView.setLayoutY(0);

        if (dimScrim) {
            Region scrim = new Region();
            scrim.setId(SCRIM_NODE_ID);
            scrim.getStyleClass().add("scene-backdrop-scrim");
            scrim.setManaged(false);
            scrim.setMouseTransparent(true);
            scrim.setFocusTraversable(false);
            scrim.resizeRelocate(0, 0, SCENE_WIDTH, SCENE_HEIGHT);
            view.getChildren().add(0, scrim);
        }
        view.getChildren().add(0, imageView);
    }

    static Image loadImage(String resourcePath) {
        if (resourcePath == null || resourcePath.isBlank()) {
            return null;
        }
        Object cached = CACHE.computeIfAbsent(resourcePath, SceneBackdrop::decodeResource);
        return cached instanceof Image img ? img : null;
    }

    private static Object decodeResource(String resourcePath) {
        try (InputStream in = SceneBackdrop.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                return MISSING_SENTINEL;
            }
            Image image = new Image(in);
            if (image.isError()) {
                return MISSING_SENTINEL;
            }
            int w = (int) Math.round(image.getWidth());
            int h = (int) Math.round(image.getHeight());
            if (w != (int) SCENE_WIDTH || h != (int) SCENE_HEIGHT) {
                return MISSING_SENTINEL;
            }
            return image;
        } catch (IOException | RuntimeException exception) {
            return MISSING_SENTINEL;
        }
    }

    private static void removeExistingLayers(StackPane view) {
        view.getChildren().removeIf(SceneBackdrop::isBackdropNode);
    }

    private static boolean isBackdropNode(Node node) {
        String id = node.getId();
        return BACKDROP_NODE_ID.equals(id) || SCRIM_NODE_ID.equals(id);
    }
}
