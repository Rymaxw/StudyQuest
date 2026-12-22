package com.studyquest.ui;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import com.studyquest.system.GameController;
import com.studyquest.ui.auth.CharacterCreatePanel;
import com.studyquest.ui.auth.LoginPanel;
import com.studyquest.ui.auth.ProfilePanel;
import com.studyquest.ui.auth.RegisterPanel;
import com.studyquest.ui.battle.BattlePanel;
import com.studyquest.ui.common.SceneBackdrop;
import com.studyquest.ui.common.UiSupport;
import com.studyquest.ui.hub.HubView;
import com.studyquest.ui.inventory.InventoryPanel;
import com.studyquest.ui.progress.AchievementPanel;
import com.studyquest.ui.progress.StatsPanel;
import com.studyquest.ui.quest.QuestBoardPanel;
import com.studyquest.ui.quest.QuestDetailPanel;
import com.studyquest.ui.shop.ShopPanel;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

public final class Router {
    private static final String HUB_RECOVERY_SCREEN = "S04_RECOVERY";
    private final GameController controller;
    private final Stage stage;
    private final StackPane root;
    private final Map<String, Panel> panels = new HashMap<>();
    private String currentScreen;
    private final HubView hub;
    private final QuestDetailPanel questDetailPanel;
    private final BattlePanel battlePanel;
    private PauseTransition midnightRolloverTimer;
    private LocalDate lastDatedScreenDate;
    private boolean transitioning;

    public Router(GameController controller, Stage stage, StackPane root) {
        this.controller = Objects.requireNonNull(controller);
        this.stage = Objects.requireNonNull(stage);
        this.root = Objects.requireNonNull(root);
        panels.put("S01", new LoginPanel(controller, this));
        panels.put("S02", new RegisterPanel(controller, this));
        panels.put("S03", new CharacterCreatePanel(controller, this));
        hub = new HubView(controller, this, stage);
        panels.put("S04", hub);
        panels.put("PROFILE", new ProfilePanel(controller, this,
                () -> hub.createPortraitView(96)));
        questDetailPanel = new QuestDetailPanel(controller, this);
        panels.put("S05", new QuestBoardPanel(controller, this));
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
        if (hasUnfinishedOrPendingBattle()) {
            show("S10");
            return;
        }
        battlePanel.prepareBossLaunch(questId, true);
        show("S10");
    }

    /** Menjaga sesi dan karakter; layar belum diintegrasikan menampilkan pemberitahuan jujur. */
    public void show(String screenId) {
        if (transitioning) {
            return;
        }
        transitioning = true;
        try {
            String targetScreen = resolveAccessibleScreen(screenId);
            Panel panel = panels.get(targetScreen);
            if (panel == null) {
                inform("Panel belum tersedia", screenId + " belum diintegrasikan oleh pemilik modul.");
                return;
            }
            if (!"S10".equals(targetScreen)
                    && hasAuthenticatedCharacter()
                    && hasUnfinishedOrPendingBattle()) {
                cancelMidnightRolloverTimer();
                hub.setActive(false);
                if (!"S10".equals(currentScreen)) {
                    root.getChildren().setAll(battlePanel.getView());
                    currentScreen = "S10";
                    battlePanel.refresh();
                }
                return;
            }
            if (requiresOverdueBeforeRead(targetScreen) && !processOverdueOrRecover()) {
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
            if (isDatedScreen(targetScreen) && controller.getState() != null) {
                lastDatedScreenDate = controller.currentDate();
                scheduleNextMidnightRollover();
            }
        } finally {
            transitioning = false;
        }
    }

    /** Sinkronkan tampilan S10 segera setelah surrender saat tutup jendela gagal disimpan. */
    public void syncBattleSurrenderSavePending(Runnable retryAction) {
        cancelMidnightRolloverTimer();
        hub.setActive(false);
        battlePanel.markSurrenderSavePending(retryAction);
        if (!"S10".equals(currentScreen)) {
            root.getChildren().setAll(battlePanel.getView());
            currentScreen = "S10";
        }
    }

    /** Lepaskan status simpan tertunda surrender setelah penyimpanan berhasil. */
    public void clearBattleSurrenderSavePending() {
        battlePanel.clearSurrenderSavePending();
    }

    private boolean hasAuthenticatedCharacter() {
        return controller.getState() != null && controller.getState().getUser().getCharacter() != null;
    }

    private boolean hasUnfinishedOrPendingBattle() {
        if (controller.isBattleVictorySavePending() || battlePanel.isSurrenderSavePending()) {
            return true;
        }
        var activeBattle = controller.getActiveBattle();
        return activeBattle != null && !activeBattle.getState().isFinished();
    }

    private Parent buildHubRecoveryView(String errorMessage) {
        VBox box = UiSupport.accountForm(480);
        box.setId("hub-recovery");
        box.setMinWidth(0);

        Label title = UiSupport.title("Gagal Memperbarui Status Quest");
        title.setMinWidth(0);
        title.setMaxWidth(Double.MAX_VALUE);
        title.setMinHeight(Region.USE_PREF_SIZE);

        Label message = new Label(errorMessage == null || errorMessage.isBlank()
                ? "Pembaruan status quest belum tersimpan. Coba lagi untuk masuk ke markas."
                : errorMessage);
        message.setId("hub-recovery-message");
        message.setWrapText(true);
        message.setMinWidth(0);
        message.setMaxWidth(Double.MAX_VALUE);
        message.setMinHeight(Region.USE_PREF_SIZE);

        Button retryButton = UiSupport.button("Coba lagi", "hub-recovery-retry", () -> show("S04"));
        box.getChildren().addAll(title, message, retryButton);

        StackPane wrapper = new StackPane(box);
        wrapper.setAlignment(Pos.CENTER);
        wrapper.getStyleClass().add("scene-account");
        StackPane.setMargin(box, new Insets(20));

        SceneBackdrop.install(wrapper, SceneBackdrop.Art.STUDY);
        if (wrapper.lookup("#scene-backdrop") instanceof ImageView backdropView) {
            backdropView.fitWidthProperty().bind(wrapper.widthProperty());
            backdropView.fitHeightProperty().bind(wrapper.heightProperty());
        }

        Platform.runLater(() -> {
            if (HUB_RECOVERY_SCREEN.equals(currentScreen)
                    && root.getChildren().contains(wrapper)
                    && retryButton.getScene() != null
                    && retryButton.getScene() == root.getScene()) {
                retryButton.requestFocus();
            }
        });
        return wrapper;
    }

    private boolean processOverdueOrRecover() {
        try {
            controller.processOverdue();
            return true;
        } catch (RuntimeException exception) {
            if ("S10".equals(currentScreen)) {
                battlePanel.clearTransientSelection();
            }
            cancelMidnightRolloverTimer();
            hub.setActive(false);
            currentScreen = HUB_RECOVERY_SCREEN;
            root.getChildren().setAll(buildHubRecoveryView(exception.getMessage()));
            return false;
        }
    }

    private static boolean requiresOverdueBeforeRead(String screenId) {
        return "S04".equals(screenId)
                || "PROFILE".equals(screenId)
                || "S11".equals(screenId)
                || "S12".equals(screenId);
    }

    private static boolean isDatedScreen(String screenId) {
        return "S04".equals(screenId)
                || "S05".equals(screenId)
                || "S06".equals(screenId)
                || "S11".equals(screenId)
                || "S12".equals(screenId)
                || "PROFILE".equals(screenId);
    }

    private void scheduleNextMidnightRollover() {
        cancelMidnightRolloverTimer();
        if (!isDatedScreen(currentScreen) || controller.getState() == null) {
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
            if (!isDatedScreen(currentScreen) || controller.getState() == null) {
                return;
            }
            if (!hasOpenOwnedDialog()) {
                refreshActiveDatedScreen();
            }
            if (isDatedScreen(currentScreen) && controller.getState() != null) {
                scheduleNextMidnightRollover();
            }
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

    void handleWindowFocusRecovered() {
        if (!isDatedScreen(currentScreen) || controller.getState() == null || hasOpenOwnedDialog()) {
            return;
        }
        LocalDate nowDate = controller.currentDate();
        if (lastDatedScreenDate == null || !lastDatedScreenDate.equals(nowDate)) {
            refreshActiveDatedScreen();
            if (isDatedScreen(currentScreen) && controller.getState() != null) {
                scheduleNextMidnightRollover();
            }
        }
    }

    private void refreshActiveDatedScreen() {
        Panel panel = panels.get(currentScreen);
        if (panel == null) {
            return;
        }
        if (requiresOverdueBeforeRead(currentScreen)) {
            if (hasUnfinishedOrPendingBattle()) {
                return;
            }
            if (!processOverdueOrRecover()) {
                return;
            }
        }
        lastDatedScreenDate = controller.currentDate();
        panel.refresh();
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
            hub.setActive("S04".equals(currentScreen)
                    && !root.getChildren().isEmpty()
                    && root.getChildren().getFirst() == hub.getView());
        }
    }

    public String getCurrentScreen() {
        return currentScreen;
    }
}
