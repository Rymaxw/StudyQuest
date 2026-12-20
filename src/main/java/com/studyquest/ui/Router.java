package com.studyquest.ui;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import com.studyquest.system.GameController;
import javafx.animation.PauseTransition;
import javafx.scene.control.Alert;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;

public final class Router {
    private final GameController controller;
    private final Stage stage;
    private final StackPane root;
    private final Map<String, Panel> panels = new HashMap<>();
    private String currentScreen;
    private final HubView hub;
    private final QuestDetailPanel questDetailPanel;
    private final BattlePanel battlePanel;
    private PauseTransition midnightRolloverTimer;
    private LocalDate lastQuestScreenDate;

    public Router(GameController controller, Stage stage, StackPane root) {
        this.controller = Objects.requireNonNull(controller);
        this.stage = Objects.requireNonNull(stage);
        this.root = Objects.requireNonNull(root);
        panels.put("S01", new LoginPanel(controller, this));
        panels.put("S02", new RegisterPanel(controller, this));
        panels.put("S03", new CharacterCreatePanel(controller, this));
        hub = new HubView(controller, this, stage);
        panels.put("S04", hub);
        panels.put("PROFILE", new ProfilePanel(controller, this));
        questDetailPanel = new QuestDetailPanel(controller, this);
        panels.put("S05", new QuestBoardPanel(controller, this, questDetailPanel));
        panels.put("S06", questDetailPanel);
        panels.put("S08", new InventoryPanel(controller, this));
        panels.put("S09", new ShopPanel(controller, this));
        battlePanel = new BattlePanel(controller, this);
        panels.put("S10", battlePanel);
        panels.put("S11", new AchievementPanel(controller, this));
        panels.put("S12", new StatsPanel(controller, this));
        stage.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (Boolean.TRUE.equals(isFocused)) {
                handleWindowFocusRecovered();
            }
        });
        stage.showingProperty().addListener((obs, wasShowing, isShowing) -> {
            if (Boolean.FALSE.equals(isShowing)) {
                cancelMidnightRolloverTimer();
            }
        });
    }

    public void registerPanel(String screenId, Panel panel) {
        panels.put(screenId, Objects.requireNonNull(panel));
    }

    /** Membuka detail quest S06 untuk ID quest tertentu dengan pemeriksaan sesi yang sama. */
    public void showQuestDetail(int questId) {
        String targetScreen = resolveAccessibleScreen("S06");
        if (!"S06".equals(targetScreen)) {
            show(targetScreen);
            return;
        }
        questDetailPanel.setQuestId(questId);
        show("S06");
    }

    /** Membuka battle S10 untuk ID BossQuest tertentu satu kali lalu kembali ke S06 bila selesai. */
    public void showBossBattle(int questId) {
        String targetScreen = resolveAccessibleScreen("S10");
        if (!"S10".equals(targetScreen)) {
            show(targetScreen);
            return;
        }
        battlePanel.prepareBossLaunch(questId, true);
        show("S10");
    }

    /** Menjaga sesi dan karakter; layar belum diintegrasikan menampilkan pemberitahuan jujur. */
    public void show(String screenId) {
        String targetScreen = resolveAccessibleScreen(screenId);
        Panel panel = panels.get(targetScreen);
        if (panel == null) {
            inform("Panel belum tersedia", screenId + " belum diintegrasikan oleh pemilik modul.");
            return;
        }
        if ("S10".equals(currentScreen) && !"S10".equals(targetScreen)) {
            battlePanel.clearTransientSelection();
        }
        cancelMidnightRolloverTimer();
        hub.setActive(false);
        root.getChildren().setAll(panel.getView());
        currentScreen = targetScreen;
        panel.refresh();
        hub.setActive(targetScreen.equals("S04"));
        if (isQuestScreen(targetScreen) && controller.getState() != null) {
            lastQuestScreenDate = controller.currentDate();
            scheduleNextMidnightRollover();
        }
    }

    private static boolean isQuestScreen(String screenId) {
        return "S05".equals(screenId) || "S06".equals(screenId);
    }

    private void scheduleNextMidnightRollover() {
        cancelMidnightRolloverTimer();
        if (!isQuestScreen(currentScreen) || controller.getState() == null) {
            return;
        }
        Clock clock = controller.getClock();
        Instant now = clock.instant();
        Instant nextMidnight = LocalDate.now(clock).plusDays(1)
                .atStartOfDay(clock.getZone())
                .toInstant();
        long delayMs = Math.max(50L, Duration.between(now, nextMidnight).toMillis() + 50L);
        PauseTransition timer = new PauseTransition(javafx.util.Duration.millis(delayMs));
        timer.setOnFinished(event -> {
            if (!isQuestScreen(currentScreen) || controller.getState() == null) {
                return;
            }
            if (!hasOpenOwnedDialog()) {
                refreshActiveQuestScreen();
            }
            scheduleNextMidnightRollover();
        });
        midnightRolloverTimer = timer;
        timer.play();
    }

    private void cancelMidnightRolloverTimer() {
        if (midnightRolloverTimer != null) {
            midnightRolloverTimer.stop();
            midnightRolloverTimer = null;
        }
    }

    private void handleWindowFocusRecovered() {
        if (!isQuestScreen(currentScreen) || controller.getState() == null || hasOpenOwnedDialog()) {
            return;
        }
        LocalDate nowDate = controller.currentDate();
        if (lastQuestScreenDate == null || !lastQuestScreenDate.equals(nowDate)) {
            refreshActiveQuestScreen();
            scheduleNextMidnightRollover();
        }
    }

    private void refreshActiveQuestScreen() {
        Panel panel = panels.get(currentScreen);
        if (panel != null) {
            lastQuestScreenDate = controller.currentDate();
            panel.refresh();
        }
    }

    private boolean hasOpenOwnedDialog() {
        for (Window window : Window.getWindows()) {
            if (window.isShowing() && window != stage && window instanceof Stage childStage
                    && childStage.getOwner() == stage) {
                return true;
            }
        }
        return false;
    }

    private String resolveAccessibleScreen(String screenId) {
        if (screenId.equals("S01") || screenId.equals("S02")) {
            return screenId;
        }
        if (controller.getState() == null) {
            return "S01";
        }
        if (controller.getState().getUser().getCharacter() == null) {
            return "S03";
        }
        return screenId;
    }

    /** Kembali mengaktifkan input markas setelah panel dilepas. */
    public void backToHub() {
        show("S04");
    }

    public void inform(String title, String message) {
        hub.setActive(false);
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(stage);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        try {
            alert.showAndWait();
        } finally {
            hub.setActive("S04".equals(currentScreen));
        }
    }

    public String getCurrentScreen() {
        return currentScreen;
    }
}
