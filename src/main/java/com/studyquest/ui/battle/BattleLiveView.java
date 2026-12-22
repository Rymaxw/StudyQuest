package com.studyquest.ui.battle;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.Monster;
import com.studyquest.character.Character;
import com.studyquest.character.Skill;
import com.studyquest.item.Consumable;
import com.studyquest.item.Item;
import com.studyquest.quest.BossQuest;
import com.studyquest.ui.common.JournalArt;
import com.studyquest.ui.common.UiSupport;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Penyusun tampilan HUD, log, dan kartu aksi live battle pada BattlePanel (S10). */
final class BattleLiveView {
    record LiveCallbacks(
            Consumer<String> onAttack,
            Consumer<String> onSkill,
            BiConsumer<Item, String> onUseItem,
            Consumer<String> onDefend,
            Runnable onSurrender,
            Consumer<String> onValidationError
    ) {}

    private Button activeAttackButton;
    private Button activeSkillButton;
    private Button activeDefendButton;
    private Button activeUseItemButton;
    private ComboBox<Item> activeItemPicker;
    private Button activeSurrenderButton;

    List<Node> build(
            BattleEngine battle,
            BattleAppearance appearance,
            BossQuest boss,
            BattleArena liveArena,
            boolean busy,
            LiveCallbacks callbacks
    ) {
        Character player = battle.getPlayer();
        Monster monster = battle.getMonster();

        HBox topHeader = buildTopHeader(player, monster);
        HBox combatants = new HBox(12,
                buildPlayerCard(player, appearance),
                buildMonsterCard(monster, boss));
        ListView<String> logView = buildLogView(battle, liveArena != null);
        HBox actions = buildActionCards(player, busy, callbacks);

        List<Node> nodes = new ArrayList<>(5);
        nodes.add(topHeader);
        nodes.add(combatants);
        if (liveArena != null) {
            VBox.setVgrow(liveArena, Priority.SOMETIMES);
            nodes.add(liveArena);
        }
        nodes.add(logView);
        nodes.add(actions);
        return nodes;
    }

    void setControlsDisabled(boolean disabled, BattleEngine battle) {
        if (activeAttackButton != null) {
            activeAttackButton.setDisable(disabled);
        }
        if (activeSkillButton != null) {
            if (disabled) {
                activeSkillButton.setDisable(true);
            } else if (battle != null) {
                Skill skill = battle.getPlayer().getSkills().getFirst();
                activeSkillButton.setDisable(battle.getPlayer().getMp() < skill.getMpCost());
            }
        }
        if (activeDefendButton != null) {
            activeDefendButton.setDisable(disabled);
        }
        if (activeItemPicker != null) {
            activeItemPicker.setDisable(disabled);
        }
        if (activeUseItemButton != null) {
            activeUseItemButton.setDisable(disabled
                    || activeItemPicker == null
                    || activeItemPicker.getItems().isEmpty());
        }
        if (activeSurrenderButton != null) {
            activeSurrenderButton.setDisable(disabled);
        }
    }

    void clearControlRefs() {
        activeAttackButton = null;
        activeSkillButton = null;
        activeDefendButton = null;
        activeItemPicker = null;
        activeUseItemButton = null;
        activeSurrenderButton = null;
    }

    private static HBox buildTopHeader(Character player, Monster monster) {
        Label values = new Label("HP karakter " + player.getHp() + " / " + player.getMaxHp()
                + "   •   MP " + player.getMp() + " / " + player.getMaxMp()
                + "   •   HP " + monster.getName() + " " + monster.getHp() + " / " + monster.getMaxHp());
        values.setId("battle-values");
        values.setStyle("-fx-font-size: 12px;");

        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);
        HBox topHeader = new HBox(12, UiSupport.title("Gerbang Battle"), topSpacer, values);
        topHeader.setAlignment(Pos.BOTTOM_LEFT);
        return topHeader;
    }

    private static VBox buildPlayerCard(Character player, BattleAppearance appearance) {
        Label playerTitle = new Label(player.getName() + " (Lv. " + player.getLevel() + ") — " + player.getClassName());
        playerTitle.setId("battle-player-title");
        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        Label accessoryBadge = buildAccessoryBadge(appearance);
        HBox playerHeader = new HBox(8, playerTitle, headerSpacer, accessoryBadge);
        playerHeader.setAlignment(Pos.CENTER_LEFT);

        Label gearLabel = new Label(appearance.hudSummaryText());
        gearLabel.setId("battle-gear-summary");
        gearLabel.setStyle("-fx-font-size: 11px; -fx-opacity: 0.88;");

        VBox playerCard = new VBox(2,
                playerHeader,
                labeledBar("HP " + player.getHp() + " / " + player.getMaxHp(),
                        statBar(player.getHp(), player.getMaxHp(), "battle-player-hp")),
                labeledBar("MP " + player.getMp() + " / " + player.getMaxMp(),
                        statBar(player.getMp(), player.getMaxMp(), "battle-player-mp")),
                gearLabel);
        playerCard.getStyleClass().add("paper");
        playerCard.setPadding(new Insets(6, 12, 6, 12));
        HBox.setHgrow(playerCard, Priority.ALWAYS);
        return playerCard;
    }

    private static VBox buildMonsterCard(Monster monster, BossQuest boss) {
        Label monsterTitle = new Label(monster.getName() + " (Lv. " + monster.getLevel() + ")");
        monsterTitle.setId("battle-monster-title");
        if (boss != null) {
            ImageView monsterBanner = JournalArt.createCompactBannerView(JournalArt.bannerFor(boss.getBossType()), 96, 28);
            if (monsterBanner != null) {
                monsterTitle.setGraphic(monsterBanner);
                monsterTitle.setGraphicTextGap(10);
                monsterTitle.setContentDisplay(ContentDisplay.LEFT);
            }
        }

        VBox monsterCard = new VBox(2,
                monsterTitle,
                labeledBar("HP " + monster.getHp() + " / " + monster.getMaxHp(),
                        statBar(monster.getHp(), monster.getMaxHp(), "battle-monster-hp")));
        monsterCard.getStyleClass().add("paper");
        monsterCard.setPadding(new Insets(6, 12, 6, 12));
        HBox.setHgrow(monsterCard, Priority.ALWAYS);
        return monsterCard;
    }

    private static ListView<String> buildLogView(BattleEngine battle, boolean hasLiveArena) {
        ListView<String> logView = new ListView<>();
        logView.setId("battle-log");
        logView.getItems().setAll(battle.getLog().getEntries());
        if (hasLiveArena) {
            logView.setMinHeight(64);
            logView.setPrefHeight(78);
            logView.setMaxHeight(104);
        } else {
            logView.setMinHeight(120);
            logView.setPrefHeight(220);
        }
        VBox.setVgrow(logView, Priority.SOMETIMES);
        if (!logView.getItems().isEmpty()) {
            logView.scrollTo(logView.getItems().size() - 1);
        }
        return logView;
    }

    private HBox buildActionCards(Character player, boolean busy, LiveCallbacks callbacks) {
        HBox actions = new HBox(10);
        actions.setId("battle-actions");
        actions.setAlignment(Pos.CENTER_LEFT);

        Button attackBtn = actionCardButton("Serang", "battle-attack",
                () -> callbacks.onAttack().accept("battle-attack"));
        Skill skill = player.getSkills().getFirst();
        Button skillBtn = actionCardButton(
                "Skill: " + skill.getName() + " (" + skill.getMpCost() + " MP)",
                "battle-skill",
                () -> callbacks.onSkill().accept("battle-skill"));
        skillBtn.setDisable(busy || player.getMp() < skill.getMpCost());

        HBox itemBox = itemPicker(player, busy, callbacks);

        Button defendBtn = actionCardButton("Bertahan", "battle-defend",
                () -> callbacks.onDefend().accept("battle-defend"));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button surrenderBtn = UiSupport.button("Menyerah", "battle-surrender", callbacks.onSurrender());
        surrenderBtn.setStyle("-fx-font-size: 11px; -fx-padding: 4 10;");
        surrenderBtn.setDisable(busy);

        activeAttackButton = attackBtn;
        activeSkillButton = skillBtn;
        activeDefendButton = defendBtn;
        activeSurrenderButton = surrenderBtn;

        attackBtn.setDisable(busy);
        defendBtn.setDisable(busy);

        actions.getChildren().addAll(attackBtn, skillBtn, itemBox, defendBtn, spacer, surrenderBtn);
        return actions;
    }

    private HBox itemPicker(Character player, boolean busy, LiveCallbacks callbacks) {
        ComboBox<Item> items = new ComboBox<>();
        items.setId("battle-items");
        for (Item item : player.getInventory().getItems()) {
            if (item instanceof Consumable) {
                items.getItems().add(item);
            }
        }
        items.setPromptText("Pilih item");
        items.setCellFactory(list -> createItemPickerCell());
        items.setButtonCell(createItemPickerCell());
        if (!items.getItems().isEmpty()) {
            items.getSelectionModel().selectFirst();
        }
        items.setDisable(busy);
        Button use = UiSupport.button("Pakai Item", "battle-use-item", () -> {
            Item selected = items.getValue();
            if (selected == null) {
                callbacks.onValidationError().accept("Pilih item terlebih dahulu.");
                return;
            }
            callbacks.onUseItem().accept(selected, "battle-use-item");
        });
        use.getStyleClass().add("battle-action-card");
        use.setDisable(busy || items.getItems().isEmpty());
        activeItemPicker = items;
        activeUseItemButton = use;
        return new HBox(8, items, use);
    }

    private static Label buildAccessoryBadge(BattleAppearance current) {
        Label badge = new Label(current.accessoryHudText());
        badge.setId("battle-accessory-hud");
        badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold;");
        if (current.hasAccessory() && current.accessoryItem() != null) {
            ImageView icon = JournalArt.createItemView(current.accessoryItem(), 18);
            if (icon != null) {
                badge.setGraphic(icon);
                badge.setGraphicTextGap(5);
                badge.setContentDisplay(ContentDisplay.LEFT);
            }
        }
        return badge;
    }

    private static Button actionCardButton(String text, String id, Runnable action) {
        Button btn = UiSupport.button(text, id, action);
        btn.getStyleClass().add("battle-action-card");
        btn.setMinHeight(40);
        return btn;
    }

    private static HBox labeledBar(String text, ProgressBar bar) {
        Label label = new Label(text);
        label.setMinWidth(110);
        HBox row = new HBox(10, label, bar);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static ProgressBar statBar(int value, int max, String id) {
        ProgressBar bar = new ProgressBar(max > 0 ? (double) value / max : 0);
        bar.setId(id);
        bar.setPrefWidth(220);
        return bar;
    }

    private static ListCell<Item> createItemPickerCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Item item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    setAccessibleText(null);
                    return;
                }
                setText(item.toString());
                setGraphic(JournalArt.createItemView(item, 24));
                setGraphicTextGap(8);
                setAccessibleText(item.getName());
            }
        };
    }
}
