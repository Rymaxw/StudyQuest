package com.studyquest.ui.auth;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import com.studyquest.character.Character;
import com.studyquest.character.Skill;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Inventory;
import com.studyquest.system.GameController;
import com.studyquest.ui.Panel;
import com.studyquest.ui.Router;
import com.studyquest.ui.common.SceneBackdrop;
import com.studyquest.ui.common.UiSupport;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public final class ProfilePanel implements Panel {
    private static final double PORTRAIT_SIZE = 96;

    private final GameController controller;
    private final StackPane portraitFrame = new StackPane();
    private final Label portraitFallbackInitial = new Label();
    private final Label portraitFallbackClass = new Label();
    private final VBox portraitFallbackBox = new VBox(2, portraitFallbackInitial, portraitFallbackClass);
    private final boolean hasPortraitArt;

    private final Label heroName = new Label();
    private final Label heroClassLevel = new Label();
    private final Label goldLabel = new Label();

    private final Label hpValue = new Label();
    private final ProgressBar hpBar = new ProgressBar(0);
    private final Label mpValue = new Label();
    private final ProgressBar mpBar = new ProgressBar(0);
    private final Label xpValue = new Label();
    private final ProgressBar xpBar = new ProgressBar(0);

    private final Label atkValue = new Label();
    private final Label intValue = new Label();
    private final Label skillHeader = new Label();
    private final Label detail = new Label();
    private final Label skillMpNote = new Label();

    private final Map<EquipSlot, Label> equipNameLabels = new EnumMap<>(EquipSlot.class);
    private final Map<EquipSlot, Label> equipBonusLabels = new EnumMap<>(EquipSlot.class);

    private final VBox card = new VBox(16);
    private final StackPane view = new StackPane(card);

    public ProfilePanel(GameController controller, Router router) {
        this(controller, router, () -> null);
    }

    public ProfilePanel(GameController controller, Router router, Supplier<ImageView> portraitSupplier) {
        this.controller = controller;

        card.getStyleClass().addAll("paper", "profile-panel");
        card.setMaxWidth(940);
        card.setMaxHeight(640);

        HBox header = buildHeader(router);
        this.hasPortraitArt = buildPortrait(portraitSupplier);
        VBox leftColumn = buildLeftColumn();

        Region divider = new Region();
        divider.getStyleClass().add("profile-divider");
        divider.setMinWidth(1);
        divider.setMaxWidth(1);

        VBox rightColumn = new VBox(14,
                sectionHeading("Statistik utama"), buildStatsGrid(),
                sectionHeading("Skill & progres"), buildSkillBox(),
                sectionHeading("Perlengkapan terpasang"), buildEquipGrid());
        rightColumn.getStyleClass().add("profile-right");
        HBox.setHgrow(rightColumn, Priority.ALWAYS);

        HBox body = new HBox(24, leftColumn, divider, rightColumn);
        body.getStyleClass().add("profile-body");
        body.setAlignment(Pos.TOP_LEFT);
        VBox.setVgrow(body, Priority.ALWAYS);

        card.setMaxHeight(Region.USE_PREF_SIZE);
        card.getChildren().addAll(header, body);
        view.setAlignment(Pos.CENTER);
        view.getStyleClass().add("scene-profile");
        SceneBackdrop.install(view, SceneBackdrop.Art.STUDY);
    }

    private HBox buildHeader(Router router) {
        Button backButton = UiSupport.secondaryButton("Kembali ke markas", "profile-back", router::backToHub);
        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        HBox header = new HBox(12, UiSupport.title("Profil & skill"), headerSpacer, backButton);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("profile-header");
        return header;
    }

    private boolean buildPortrait(Supplier<ImageView> portraitSupplier) {
        portraitFrame.setId("profile-portrait");
        portraitFrame.getStyleClass().add("profile-portrait");
        portraitFrame.setMinSize(PORTRAIT_SIZE + 8, PORTRAIT_SIZE + 8);
        portraitFrame.setPrefSize(PORTRAIT_SIZE + 8, PORTRAIT_SIZE + 8);
        portraitFrame.setMaxSize(PORTRAIT_SIZE + 8, PORTRAIT_SIZE + 8);
        portraitFrame.setMouseTransparent(true);
        portraitFrame.setFocusTraversable(false);

        ImageView portraitView = portraitSupplier == null ? null : portraitSupplier.get();
        if (portraitView != null) {
            portraitView.setId("profile-portrait-image");
            portraitFrame.getChildren().setAll(portraitView);
            return true;
        }
        portraitFallbackBox.setId("profile-portrait-fallback");
        portraitFallbackBox.setAlignment(Pos.CENTER);
        portraitFallbackInitial.getStyleClass().add("profile-portrait-initial");
        portraitFallbackClass.getStyleClass().add("profile-portrait-class");
        portraitFrame.getChildren().setAll(portraitFallbackBox);
        return false;
    }

    private VBox buildLeftColumn() {
        heroName.setId("profile-name");
        heroName.getStyleClass().add("profile-name");
        heroName.setWrapText(true);
        heroClassLevel.setId("profile-class-level");
        heroClassLevel.getStyleClass().add("profile-meta");
        heroClassLevel.setWrapText(true);
        goldLabel.setId("profile-gold");
        goldLabel.getStyleClass().add("profile-gold");

        VBox identityText = new VBox(4, heroName, heroClassLevel, goldLabel);
        identityText.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(identityText, Priority.ALWAYS);
        HBox identityRow = new HBox(16, portraitFrame, identityText);
        identityRow.setAlignment(Pos.CENTER_LEFT);

        VBox vitalsBox = new VBox(12,
                meterBlock("HP", "profile-hp", hpValue, hpBar, "profile-bar-hp"),
                meterBlock("MP", "profile-mp", mpValue, mpBar, "profile-bar-mp"),
                meterBlock("XP", "profile-xp", xpValue, xpBar, "profile-bar-xp"));
        vitalsBox.getStyleClass().add("profile-vitals");

        VBox leftColumn = new VBox(18, identityRow, vitalsBox);
        leftColumn.getStyleClass().add("profile-left");
        leftColumn.setPrefWidth(360);
        leftColumn.setMinWidth(320);
        return leftColumn;
    }

    private GridPane buildStatsGrid() {
        GridPane statsGrid = new GridPane();
        statsGrid.getStyleClass().add("profile-stats-grid");
        statsGrid.setHgap(16);
        statsGrid.setVgap(8);
        ColumnConstraints colLabel = new ColumnConstraints();
        colLabel.setMinWidth(64);
        ColumnConstraints colVal = new ColumnConstraints();
        colVal.setHgrow(Priority.ALWAYS);
        statsGrid.getColumnConstraints().addAll(colLabel, colVal);

        Label atkTitle = new Label("ATK");
        atkTitle.getStyleClass().add("profile-stat-label");
        atkValue.setId("profile-atk");
        atkValue.getStyleClass().add("profile-stat-value");
        Label intTitle = new Label("INT");
        intTitle.getStyleClass().add("profile-stat-label");
        intValue.setId("profile-int");
        intValue.getStyleClass().add("profile-stat-value");
        statsGrid.addRow(0, atkTitle, atkValue);
        statsGrid.addRow(1, intTitle, intValue);
        return statsGrid;
    }

    private VBox buildSkillBox() {
        skillHeader.setId("profile-skill-name");
        skillHeader.getStyleClass().add("profile-skill-name");
        skillHeader.setWrapText(true);
        detail.setId("profile-detail");
        detail.getStyleClass().add("profile-detail");
        detail.setWrapText(true);
        skillMpNote.setId("profile-skill-mp-note");
        skillMpNote.getStyleClass().add("profile-mp-warning");
        skillMpNote.setWrapText(true);
        skillMpNote.setManaged(false);
        skillMpNote.setVisible(false);
        VBox skillBox = new VBox(4, skillHeader, detail, skillMpNote);
        skillBox.getStyleClass().add("profile-card-box");
        return skillBox;
    }

    private GridPane buildEquipGrid() {
        GridPane equipGrid = new GridPane();
        equipGrid.setId("profile-equipment-grid");
        equipGrid.getStyleClass().add("profile-equip-grid");
        equipGrid.setHgap(12);
        equipGrid.setVgap(8);
        ColumnConstraints slotCol = new ColumnConstraints();
        slotCol.setMinWidth(96);
        ColumnConstraints itemCol = new ColumnConstraints();
        itemCol.setHgrow(Priority.ALWAYS);
        equipGrid.getColumnConstraints().addAll(slotCol, itemCol);

        int rowIdx = 0;
        for (EquipSlot slot : EquipSlot.values()) {
            Label slotLabel = new Label(slot.getLabel());
            slotLabel.getStyleClass().add("profile-slot-label");

            String slotKey = slot.name().toLowerCase(Locale.ROOT);
            Label itemName = new Label("Kosong");
            itemName.setId("profile-equip-" + slotKey);
            itemName.getStyleClass().add("profile-equip-name");
            itemName.setWrapText(true);

            Label itemBonus = new Label();
            itemBonus.setId("profile-equip-bonus-" + slotKey);
            itemBonus.getStyleClass().add("profile-equip-bonus");
            itemBonus.setWrapText(true);
            itemBonus.setManaged(false);
            itemBonus.setVisible(false);

            equipGrid.addRow(rowIdx++, slotLabel, new VBox(2, itemName, itemBonus));
            equipNameLabels.put(slot, itemName);
            equipBonusLabels.put(slot, itemBonus);
        }
        return equipGrid;
    }

    private static Label sectionHeading(String text) {
        Label heading = new Label(text);
        heading.getStyleClass().add("profile-section-title");
        return heading;
    }

    private static VBox meterBlock(String labelText, String idPrefix, Label valueLabel, ProgressBar bar, String barClass) {
        Label title = new Label(labelText);
        title.getStyleClass().add("profile-meter-label");
        valueLabel.setId(idPrefix + "-value");
        valueLabel.getStyleClass().add("profile-meter-value");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox top = new HBox(8, title, spacer, valueLabel);
        top.setAlignment(Pos.CENTER_LEFT);

        bar.setId(idPrefix + "-bar");
        bar.getStyleClass().addAll("profile-meter-bar", barClass);
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.setPrefHeight(12);
        bar.setMinHeight(12);
        return new VBox(4, top, bar);
    }

    private static double ratio(int current, int max) {
        if (max <= 0) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, (double) current / max));
    }

    private static String formatBonuses(Equipment equipment) {
        List<String> parts = new ArrayList<>();
        if (equipment.getBonusHp() != 0) {
            parts.add("+" + equipment.getBonusHp() + " HP");
        }
        if (equipment.getBonusAtk() != 0) {
            parts.add("+" + equipment.getBonusAtk() + " ATK");
        }
        if (equipment.getBonusInt() != 0) {
            parts.add("+" + equipment.getBonusInt() + " INT");
        }
        return String.join(" • ", parts);
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        Character character = controller.getState().getUser().getCharacter();
        refreshIdentity(character);
        refreshVitals(character);
        refreshSkill(character);
        refreshEquipment(character.getInventory());
    }

    private void refreshIdentity(Character character) {
        String name = character.getName();
        String className = character.getClassName();
        if (!hasPortraitArt) {
            String initial = (name != null && !name.isBlank())
                    ? name.substring(0, 1).toUpperCase(Locale.ROOT)
                    : "?";
            portraitFallbackInitial.setText(initial);
            portraitFallbackClass.setText(className);
        }
        heroName.setText(name);
        heroClassLevel.setText(className + " • Level " + character.getLevel());
        goldLabel.setText("Gold " + character.getInventory().getGold());
    }

    private void refreshVitals(Character character) {
        int hp = character.getHp();
        int maxHp = character.getMaxHp();
        hpValue.setText(hp + "/" + maxHp);
        hpBar.setProgress(ratio(hp, maxHp));

        int mp = character.getMp();
        int maxMp = character.getMaxMp();
        mpValue.setText(mp + "/" + maxMp);
        mpBar.setProgress(ratio(mp, maxMp));

        int xp = character.getXp();
        int nextXp = character.xpToNextLevel();
        xpValue.setText(xp + "/" + nextXp);
        xpBar.setProgress(ratio(xp, nextXp));

        atkValue.setText(String.valueOf(character.getAttack()));
        intValue.setText(String.valueOf(character.getIntelligence()));
    }

    private void refreshSkill(Character character) {
        Skill skill = character.getSkills().getFirst();
        int baseSkillDamage = skill.damage(character);
        skillHeader.setText(skill.getName());
        detail.setText("XP " + character.getXp() + "/" + character.xpToNextLevel()
                + " • " + skill.getName() + " (" + skill.getMpCost() + " MP, pengali " + skill.getMultiplier()
                + ", estimasi dasar " + baseSkillDamage + ")");

        boolean insufficientMp = character.getMp() < skill.getMpCost();
        skillMpNote.setText(insufficientMp
                ? "MP kurang untuk " + skill.getName() + " (butuh " + skill.getMpCost() + " MP)."
                : "");
        skillMpNote.setVisible(insufficientMp);
        skillMpNote.setManaged(insufficientMp);
    }

    private void refreshEquipment(Inventory inventory) {
        for (EquipSlot slot : EquipSlot.values()) {
            Equipment equipped = inventory.getEquipped(slot);
            Label nameLabel = equipNameLabels.get(slot);
            Label bonusLabel = equipBonusLabels.get(slot);
            if (equipped == null) {
                nameLabel.setText("Kosong");
                nameLabel.getStyleClass().remove("profile-equip-filled");
                bonusLabel.setText("");
                bonusLabel.setVisible(false);
                bonusLabel.setManaged(false);
            } else {
                String upgradeSuffix = equipped.getUpgradeLevel() > 0
                        ? " +" + equipped.getUpgradeLevel()
                        : "";
                nameLabel.setText(equipped.getName() + upgradeSuffix);
                if (!nameLabel.getStyleClass().contains("profile-equip-filled")) {
                    nameLabel.getStyleClass().add("profile-equip-filled");
                }
                String bonusText = formatBonuses(equipped);
                bonusLabel.setText(bonusText);
                boolean hasBonus = !bonusText.isEmpty();
                bonusLabel.setVisible(hasBonus);
                bonusLabel.setManaged(hasBonus);
            }
        }
    }
}
