package com.studyquest.ui.hub;

import com.studyquest.character.Character;
import com.studyquest.ui.common.UiSupport;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Bilah header HUD dan footer petunjuk interaksi untuk HubView (S04). */
final class HubHudBar {
    private final StackPane portraitFrame = new StackPane();
    private final Label hud = new Label();
    private final ProgressBar hpMeter = createMeter("hub-meter-hp", "hub-meter-bar-hp");
    private final ProgressBar mpMeter = createMeter("hub-meter-mp", "hub-meter-bar-mp");
    private final ProgressBar xpMeter = createMeter("hub-meter-xp", "hub-meter-bar-xp");
    private final Label interaction;
    private final HBox header;
    private final HBox footer;

    HubHudBar(
            HubAssets assets,
            double sceneWidth,
            double headerHeight,
            double footerHeight,
            String defaultHint,
            Runnable onProfile,
            Runnable onSave,
            Runnable onLogout
    ) {
        this.interaction = new Label(defaultHint);
        this.header = buildHeader(assets, sceneWidth, headerHeight, onProfile, onSave, onLogout);
        this.footer = buildFooter(sceneWidth, footerHeight);
    }

    HBox getHeader() {
        return header;
    }

    HBox getFooter() {
        return footer;
    }

    void setInteractionText(String text) {
        interaction.setText(text);
    }

    void updatePortrait(ImageView portrait) {
        portraitFrame.getChildren().clear();
        if (portrait != null) {
            portraitFrame.getChildren().add(portrait);
        } else {
            Label fallback = new Label("P");
            fallback.getStyleClass().add("hub-portrait-fallback");
            portraitFrame.getChildren().add(fallback);
        }
    }

    void refreshCharacter(Character character) {
        int xpNeeded = character.xpToNextLevel();
        hud.setText(character.getName() + " (" + character.getClassName() + ") • Lv " + character.getLevel()
                + "   |   HP " + character.getHp() + "/" + character.getMaxHp()
                + "   MP " + character.getMp() + "/" + character.getMaxMp()
                + "   XP " + character.getXp() + "/" + xpNeeded
                + "   Gold " + character.getInventory().getGold());
        hpMeter.setProgress(clampRatio(character.getHp(), character.getMaxHp()));
        mpMeter.setProgress(clampRatio(character.getMp(), character.getMaxMp()));
        xpMeter.setProgress(clampRatio(character.getXp(), xpNeeded));
    }

    private HBox buildHeader(
            HubAssets assets,
            double sceneWidth,
            double headerHeight,
            Runnable onProfile,
            Runnable onSave,
            Runnable onLogout
    ) {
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

        Button profile = UiSupport.button("Profil & skill", "hub-profile", onProfile);
        profile.getStyleClass().add("hub-action-primary");
        Button save = UiSupport.button("Simpan", "hub-save", onSave);
        save.getStyleClass().add("hub-action-secondary");
        Button logout = UiSupport.button("Keluar akun", "hub-logout", onLogout);
        logout.getStyleClass().add("hub-action-secondary");
        HBox actionGroup = new HBox(8, profile, save, logout);
        actionGroup.setAlignment(Pos.CENTER_RIGHT);

        HBox headerBar = new HBox(14, portraitFrame, hudMiddle, actionGroup);
        headerBar.setId("hub-header");
        headerBar.getStyleClass().add("hub-header");
        headerBar.setAlignment(Pos.CENTER_LEFT);
        headerBar.setMinSize(sceneWidth, headerHeight);
        headerBar.setPrefSize(sceneWidth, headerHeight);
        headerBar.setMaxSize(sceneWidth, headerHeight);
        return headerBar;
    }

    private HBox buildFooter(double sceneWidth, double footerHeight) {
        interaction.setId("hub-interaction");
        interaction.getStyleClass().add("hub-interaction");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label controlsHint = new Label("WASD / panah: berjalan • E: interaksi • Tab lalu Enter: pilih objek");
        controlsHint.setId("hub-controls-hint");
        controlsHint.getStyleClass().add("hub-controls-hint");

        HBox footerBar = new HBox(16, interaction, spacer, controlsHint);
        footerBar.setId("hub-footer");
        footerBar.getStyleClass().add("hub-footer");
        footerBar.setAlignment(Pos.CENTER_LEFT);
        footerBar.setMinSize(sceneWidth, footerHeight);
        footerBar.setPrefSize(sceneWidth, footerHeight);
        footerBar.setMaxSize(sceneWidth, footerHeight);
        return footerBar;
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
}
