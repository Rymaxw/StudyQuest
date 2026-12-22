package com.studyquest.ui.battle;

import java.util.Objects;
import com.studyquest.battle.BattleAction;
import com.studyquest.ui.common.JournalArt;
import javafx.animation.AnimationTimer;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

final class BattleArena extends StackPane {
    static final int LOGICAL_WIDTH = 384;
    static final int LOGICAL_HEIGHT = 96;
    static final int MAX_SCALE = 3;

    @FunctionalInterface
    interface Renderer {
        void draw(
                GraphicsContext g,
                String hero,
                String weaponId,
                String armorId,
                String boss,
                String action,
                String response,
                double seconds,
                double progress);
    }

    private final Canvas canvas = new Canvas(LOGICAL_WIDTH * 2.0, LOGICAL_HEIGHT * 2.0);
    private final Renderer renderer;
    private final Runnable onFailure;
    private final AnimationTimer timer;
    private final javafx.beans.value.ChangeListener<Boolean> windowShowingListener =
            (obs, wasShowing, isShowing) -> {
                if (Boolean.TRUE.equals(isShowing)) {
                    syncLoopState();
                } else {
                    stopLoop();
                }
            };
    private final javafx.beans.value.ChangeListener<javafx.stage.Window> sceneWindowListener =
            (obs, oldWin, newWin) -> attachWindowListener(oldWin, newWin);
    private javafx.scene.Scene attachedScene;
    private javafx.stage.Window attachedWindow;

    private BattleAppearance appearance;
    private String bossName = "Slime";
    private int scale = 2;
    private boolean failed;
    private boolean timerRunning;
    private long lastPulseNanos = -1L;
    private double idleSeconds;

    private int sessionId;
    private int playbackSeq;
    private TurnPlayback activePlayback;
    private double playbackElapsedMs;
    private Runnable playbackOnComplete;
    private boolean testClockOverride;

    BattleArena(Runnable onFailure) {
        this(createDefaultRenderer(), onFailure);
    }

    BattleArena(Renderer renderer, Runnable onFailure) {
        this.renderer = Objects.requireNonNull(renderer, "Renderer wajib diisi.");
        this.onFailure = onFailure;
        setId("battle-arena");
        setAlignment(Pos.CENTER);
        setStyle("-fx-background-color: #1f172a; -fx-border-color: #6c5037; -fx-border-width: 2; "
                + "-fx-background-radius: 4; -fx-border-radius: 4;");
        canvas.setId("battle-arena-canvas");
        canvas.setFocusTraversable(false);
        getChildren().add(canvas);
        setMinSize(LOGICAL_WIDTH, LOGICAL_HEIGHT);
        setPrefSize(LOGICAL_WIDTH * MAX_SCALE + 6, LOGICAL_HEIGHT * MAX_SCALE + 6);
        setMaxHeight(LOGICAL_HEIGHT * MAX_SCALE + 6);

        this.timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                onPulse(now);
            }
        };

        widthProperty().addListener((obs, oldW, newW) -> updateCanvasScale());
        heightProperty().addListener((obs, oldH, newH) -> updateCanvasScale());
        sceneProperty().addListener((obs, oldScene, newScene) -> attachSceneListener(oldScene, newScene));
        visibleProperty().addListener((obs, wasVis, isVis) -> syncLoopState());
    }

    private void attachSceneListener(javafx.scene.Scene oldScene, javafx.scene.Scene newScene) {
        if (attachedScene != null) {
            attachedScene.windowProperty().removeListener(sceneWindowListener);
        }
        attachWindowListener(attachedWindow, null);
        attachedScene = newScene;
        if (newScene == null) {
            stopLoop();
            return;
        }
        newScene.windowProperty().addListener(sceneWindowListener);
        attachWindowListener(null, newScene.getWindow());
    }

    private void attachWindowListener(javafx.stage.Window oldWin, javafx.stage.Window newWin) {
        if (oldWin != null) {
            oldWin.showingProperty().removeListener(windowShowingListener);
        }
        attachedWindow = newWin;
        if (newWin != null) {
            newWin.showingProperty().addListener(windowShowingListener);
            syncLoopState();
        } else {
            stopLoop();
        }
    }

    private static Renderer createDefaultRenderer() {
        BattlePainter painter = new BattlePainter();
        return painter::draw;
    }

    void bindScene(BattleAppearance appearance, String bossName, int sessionId) {
        this.appearance = appearance != null ? appearance : BattleAppearance.capture(null);
        this.bossName = normalizeBossName(bossName);
        this.sessionId = sessionId;
        updateCanvasScale();
        renderFrame();
        syncLoopState();
    }

    int getIntegerScale() {
        return scale;
    }

    Canvas getCanvas() {
        return canvas;
    }

    boolean hasFailed() {
        return failed;
    }

    boolean isTimerRunning() {
        return timerRunning;
    }

    boolean isPlaying() {
        return activePlayback != null;
    }

    TurnPlayback getActivePlayback() {
        return activePlayback;
    }

    double getPlaybackElapsedMs() {
        return playbackElapsedMs;
    }

    int getPlaybackSequence() {
        return playbackSeq;
    }

    void startPlayback(TurnPlayback playback, int expectedSessionId, Runnable onComplete) {
        if (failed) {
            if (onComplete != null) {
                onComplete.run();
            }
            return;
        }
        this.sessionId = expectedSessionId;
        this.playbackSeq++;
        this.activePlayback = Objects.requireNonNull(playback, "TurnPlayback wajib diisi.");
        this.playbackElapsedMs = 0.0;
        this.playbackOnComplete = onComplete;
        this.lastPulseNanos = -1L;
        renderFrame();
        syncLoopState();
    }

    boolean finishPlaybackNow() {
        if (activePlayback == null) {
            return false;
        }
        int capturedSession = this.sessionId;
        int capturedSeq = this.playbackSeq;
        Runnable callback = this.playbackOnComplete;
        this.playbackElapsedMs = this.activePlayback.durationMs();
        renderFrame();
        clearPlaybackState();
        if (callback != null && this.sessionId == capturedSession && this.playbackSeq == capturedSeq) {
            callback.run();
        }
        return true;
    }

    void advanceClockForTest(double deltaMs) {
        if (failed || deltaMs < 0.0) {
            return;
        }
        testClockOverride = true;
        idleSeconds += deltaMs / 1000.0;
        if (activePlayback != null) {
            playbackElapsedMs += deltaMs;
            if (activePlayback.isComplete(playbackElapsedMs)) {
                finishPlaybackNow();
                return;
            }
        }
        renderFrame();
    }

    void invalidateAndStop() {
        this.playbackSeq++;
        clearPlaybackState();
        stopLoop();
    }

    void stopLoop() {
        if (timerRunning) {
            timer.stop();
            timerRunning = false;
        }
        lastPulseNanos = -1L;
    }

    void syncLoopState() {
        if (failed) {
            stopLoop();
            return;
        }
        boolean attached = getScene() != null
                && getScene().getWindow() != null
                && getScene().getWindow().isShowing()
                && isVisible();
        if (attached) {
            if (!timerRunning) {
                lastPulseNanos = -1L;
                timer.start();
                timerRunning = true;
            }
        } else {
            stopLoop();
        }
    }

    private void onPulse(long nowNanos) {
        if (failed) {
            stopLoop();
            return;
        }
        if (testClockOverride) {
            testClockOverride = false;
            lastPulseNanos = nowNanos;
            return;
        }
        if (lastPulseNanos < 0L) {
            lastPulseNanos = nowNanos;
            renderFrame();
            return;
        }
        double deltaSec = Math.min(0.1, Math.max(0.0, (nowNanos - lastPulseNanos) / 1_000_000_000.0));
        lastPulseNanos = nowNanos;
        idleSeconds += deltaSec;

        if (activePlayback != null) {
            playbackElapsedMs += deltaSec * 1000.0;
            if (activePlayback.isComplete(playbackElapsedMs)) {
                finishPlaybackNow();
                return;
            }
        }
        renderFrame();
    }

    private void clearPlaybackState() {
        this.activePlayback = null;
        this.playbackElapsedMs = 0.0;
        this.playbackOnComplete = null;
    }

    void updateCanvasScale() {
        double availW = getWidth() > 0 ? getWidth() - 6 : LOGICAL_WIDTH * MAX_SCALE;
        double availH = getHeight() > 0 ? getHeight() - 6 : LOGICAL_HEIGHT * MAX_SCALE;
        int fitW = (int) Math.floor(availW / LOGICAL_WIDTH);
        int fitH = (int) Math.floor(availH / LOGICAL_HEIGHT);
        int nextScale = Math.max(1, Math.min(MAX_SCALE, Math.min(fitW, fitH)));
        if (nextScale != scale
                || Math.abs(canvas.getWidth() - LOGICAL_WIDTH * nextScale) > 0.5
                || Math.abs(canvas.getHeight() - LOGICAL_HEIGHT * nextScale) > 0.5) {
            scale = nextScale;
            canvas.setWidth(LOGICAL_WIDTH * scale);
            canvas.setHeight(LOGICAL_HEIGHT * scale);
            renderFrame();
        }
    }

    void renderFrame() {
        if (failed) {
            return;
        }
        GraphicsContext g = canvas.getGraphicsContext2D();
        BattleAppearance current = appearance != null ? appearance : BattleAppearance.capture(null);
        String action = activePlayback != null ? activePlayback.actionName() : "IDLE";
        String response = activePlayback != null ? activePlayback.responseName() : "";
        double progress = activePlayback != null ? activePlayback.progressAt(playbackElapsedMs) : 0.0;

        try {
            g.save();
            g.setImageSmoothing(false);
            g.scale(scale, scale);
            renderer.draw(
                    g,
                    current.heroClass(),
                    current.painterWeaponId(),
                    current.painterArmorId(),
                    bossName,
                    action,
                    response,
                    idleSeconds,
                    progress);
            g.restore();

            drawNeonOverlay(g);
        } catch (Throwable error) {
            try {
                g.restore();
            } catch (RuntimeException ignored) {
            }
            failed = true;
            invalidateAndStop();
            if (onFailure != null) {
                onFailure.run();
            }
        }
    }

    private void drawNeonOverlay(GraphicsContext g) {
        if (activePlayback == null) {
            return;
        }
        double elapsed = playbackElapsedMs;
        double s = scale;
        g.save();
        try {
            g.setImageSmoothing(false);
            g.setTextAlign(TextAlignment.CENTER);

            if (activePlayback.action() == BattleAction.USE_ITEM
                    && activePlayback.usedItem() != null
                    && activePlayback.progressAt(elapsed) < 0.55) {
                Image itemImg = JournalArt.itemImage(activePlayback.usedItem());
                if (itemImg != null) {
                    double iconSize = Math.round(16 * s);
                    double ix = Math.round(78 * s);
                    double iy = Math.round((22 - activePlayback.progressAt(elapsed) * 10) * s);
                    g.drawImage(itemImg, ix, iy, iconSize, iconSize);
                }
            }

            if (activePlayback.showBossCalloutAt(elapsed)) {
                double rise = Math.min(10.0, (activePlayback.progressAt(elapsed) - TurnPlayback.BOSS_HIT_PROGRESS) * 32.0);
                double x = Math.round(296 * s);
                double y = Math.round((24 - Math.max(0, rise)) * s);
                Color fill = activePlayback.isBossCalloutNumeric()
                        ? Color.web("#ffd56b")
                        : Color.web("#fff3c4");
                drawFloatingLabel(g, activePlayback.bossCallout(), x, y, fill, s);
            }

            if (activePlayback.showBossRegenBadgeAt(elapsed)) {
                double x = Math.round(296 * s);
                double y = Math.round(16 * s);
                drawFloatingLabel(g, "+Regenerasi", x, y, Color.web("#7ef29d"), s);
            }

            if (activePlayback.showHeroCalloutAt(elapsed)) {
                double x = Math.round(84 * s);
                double y = Math.round(24 * s);
                Color fill;
                if (activePlayback.isLost()) {
                    fill = Color.web("#ff8a80");
                } else if (activePlayback.isHeroCalloutNumeric()) {
                    fill = Color.web("#ff9b71");
                } else if (activePlayback.action() == BattleAction.DEFEND) {
                    fill = Color.web("#8cd3ff");
                } else {
                    fill = Color.web("#b8f5c8");
                }
                drawFloatingLabel(g, activePlayback.heroCallout(), x, y, fill, s);
            }
        } finally {
            g.restore();
        }
    }

    private static void drawFloatingLabel(
            GraphicsContext g, String text, double x, double y, Color fill, double scale) {
        if (text == null || text.isBlank()) {
            return;
        }
        g.setFont(Font.font("System", FontWeight.BOLD, Math.max(12, Math.round(8.5 * scale))));
        g.setFill(Color.web("#140d1c"));
        g.fillText(text, Math.round(x + 1), Math.round(y + 1));
        g.setFill(fill);
        g.fillText(text, Math.round(x), Math.round(y));
    }

    static String normalizeBossName(String name) {
        if (name == null) {
            return "Slime";
        }
        String trimmed = name.trim();
        if ("Dragon".equalsIgnoreCase(trimmed)) {
            return "Dragon";
        }
        if ("Goblin".equalsIgnoreCase(trimmed)) {
            return "Goblin";
        }
        return "Slime";
    }
}
