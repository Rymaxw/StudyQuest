package com.studyquest.ui;

import java.util.List;
import java.util.Optional;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.Monster;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Character;
import com.studyquest.character.Skill;
import com.studyquest.item.Consumable;
import com.studyquest.item.InventoryFullException;
import com.studyquest.item.Item;
import com.studyquest.quest.Reward;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Panel S10: Gerbang Battle, pertarungan bergiliran, dan klaim reward boss. */
public final class BattlePanel implements Panel {
    private final GameController controller;
    private final Router router;
    private final VBox root = new VBox(14);
    private final Label status = new Label();
    private GameState boundState;
    private BattleEngine battle;
    private int questId = -1;
    private boolean claimed;

    public BattlePanel(GameController controller, Router router) {
        this.controller = controller;
        this.router = router;
        root.setId("battle-panel");
        root.setPadding(new Insets(24));
        root.setSpacing(14);
        status.getStyleClass().add("status");
    }

    @Override
    public Parent getView() {
        return root;
    }

    @Override
    public void refresh() {
        syncSession();
        status.setText("");
        render();
    }

    private void syncSession() {
        GameState current = controller.getState();
        if (current != boundState || current == null) {
            boundState = current;
            battle = null;
            questId = -1;
            claimed = false;
        }
    }

    private void render() {
        root.getChildren().clear();
        root.getChildren().add(UiSupport.title("Gerbang Battle"));
        if (battle == null) {
            renderBossSelection();
        } else if (battle.getState().isFinished()) {
            renderResult();
        } else {
            renderBattle();
        }
        root.getChildren().add(status);
    }

    private void renderBossSelection() {
        Label intro = new Label("Pilih bos untuk memulai pertarungan. "
                + "Sub-tugas yang sudah dicentang akan melemahkan bos hingga 40%.");
        HBox choices = new HBox(12);
        for (MonsterType type : MonsterType.values()) {
            choices.getChildren().add(UiSupport.button(
                    type.getDisplayName(), "battle-start-" + type.name().toLowerCase(), () -> startBattle(type)));
        }
        Label note = new Label("Integrasi quest Modul 2 belum tersedia di branch ini: "
                + "pilihan bos memakai id uji 0 sampai 2 dengan pelemahan 0.");
        root.getChildren().addAll(intro, choices, note,
                UiSupport.button("Kembali ke markas", "battle-back", router::backToHub));
    }

    private void startBattle(MonsterType type) {
        try {
            boundState = controller.getState();
            battle = controller.startBossBattle(type.ordinal());
            questId = type.ordinal();
            claimed = false;
        } catch (RuntimeException exception) {
            status.setText(exception.getMessage());
        }
        render();
    }

    private void renderBattle() {
        Character player = battle.getPlayer();
        Monster monster = battle.getMonster();

        VBox playerCard = new VBox(6,
                new Label(player.getName() + " (Lv. " + player.getLevel() + ") — " + player.getClassName()),
                labeledBar("HP " + player.getHp() + " / " + player.getMaxHp(),
                        statBar(player.getHp(), player.getMaxHp(), "battle-player-hp")),
                labeledBar("MP " + player.getMp() + " / " + player.getMaxMp(),
                        statBar(player.getMp(), player.getMaxMp(), "battle-player-mp")));
        playerCard.getStyleClass().add("paper");
        playerCard.setPadding(new Insets(12));
        HBox.setHgrow(playerCard, Priority.ALWAYS);

        VBox monsterCard = new VBox(6,
                new Label(monster.getName() + " (Lv. " + monster.getLevel() + ")"),
                labeledBar("HP " + monster.getHp() + " / " + monster.getMaxHp(),
                        statBar(monster.getHp(), monster.getMaxHp(), "battle-monster-hp")));
        monsterCard.getStyleClass().add("paper");
        monsterCard.setPadding(new Insets(12));
        HBox.setHgrow(monsterCard, Priority.ALWAYS);

        HBox combatants = new HBox(16, playerCard, monsterCard);

        Label values = new Label("HP karakter " + player.getHp() + " / " + player.getMaxHp()
                + "   •   MP " + player.getMp() + " / " + player.getMaxMp()
                + "   •   HP " + monster.getName() + " " + monster.getHp() + " / " + monster.getMaxHp());
        values.setId("battle-values");

        ListView<String> logView = new ListView<>();
        logView.setId("battle-log");
        logView.getItems().setAll(battle.getLog().getEntries());
        logView.setPrefHeight(220);
        VBox.setVgrow(logView, Priority.ALWAYS);
        if (!logView.getItems().isEmpty()) {
            logView.scrollTo(logView.getItems().size() - 1);
        }

        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER_LEFT);
        actions.getChildren().add(button("Serang", "battle-attack", () -> act(BattleAction.ATTACK, 0)));
        Skill skill = player.getSkills().getFirst();
        Button skillButton = button("Skill: " + skill.getName() + " (" + skill.getMpCost() + " MP)",
                "battle-skill", () -> act(BattleAction.SKILL, 0));
        skillButton.setDisable(player.getMp() < skill.getMpCost());
        actions.getChildren().add(skillButton);
        actions.getChildren().add(itemPicker(player));
        actions.getChildren().add(button("Bertahan", "battle-defend", () -> act(BattleAction.DEFEND, 0)));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button surrenderButton = button("Menyerah", "battle-surrender", this::surrender);
        surrenderButton.setStyle("-fx-font-size: 11px; -fx-padding: 4 10;");
        actions.getChildren().addAll(spacer, surrenderButton);

        root.getChildren().addAll(combatants, values, logView, actions);
    }

    private static HBox labeledBar(String text, ProgressBar bar) {
        Label label = new Label(text);
        label.setMinWidth(110);
        HBox row = new HBox(10, label, bar);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private HBox itemPicker(Character player) {
        ComboBox<Item> items = new ComboBox<>();
        items.setId("battle-items");
        for (Item item : player.getInventory().getItems()) {
            if (item instanceof Consumable) {
                items.getItems().add(item);
            }
        }
        items.setPromptText("Pilih item");
        if (!items.getItems().isEmpty()) {
            items.getSelectionModel().selectFirst();
        }
        Button use = UiSupport.button("Pakai Item", "battle-use-item", () -> {
            Item selected = items.getValue();
            if (selected == null) {
                status.setText("Pilih item terlebih dahulu.");
                return;
            }
            act(BattleAction.USE_ITEM, inventoryIndex(player, selected));
        });
        use.setDisable(items.getItems().isEmpty());
        return new HBox(8, items, use);
    }

    private int inventoryIndex(Character player, Item selected) {
        List<Item> all = player.getInventory().getItems();
        for (int index = 0; index < all.size(); index++) {
            if (all.get(index) == selected) {
                return index;
            }
        }
        return -1;
    }

    private void act(BattleAction action, int param) {
        try {
            controller.battleAction(action, param);
        } catch (RuntimeException exception) {
            status.setText(exception.getMessage());
        }
        render();
    }

    private void surrender() {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Yakin ingin menyerah? HP karakter akan menjadi 1 dan item yang sudah dipakai tetap hilang.",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setTitle("Konfirmasi Menyerah");
        confirm.setHeaderText(null);
        Optional<ButtonType> choice = confirm.showAndWait();
        if (choice.isEmpty() || choice.get() != ButtonType.OK) {
            return;
        }
        try {
            controller.surrenderBattle();
        } catch (RuntimeException exception) {
            status.setText(exception.getMessage());
        }
        render();
    }

    private void renderResult() {
        Reward reward = battle.getResult().getReward();
        Label outcome = new Label(battle.getResult().getMessage());
        outcome.setId("battle-result");

        VBox details = new VBox(4);
        if (battle.getState() == BattleState.WON) {
            details.getChildren().add(new Label("Reward: " + reward.getXp() + " XP, "
                    + reward.getGold() + " gold, item "
                    + (reward.getBonusItem() != null ? reward.getBonusItem().getName() : "tidak ada")));
            Button claim = UiSupport.button("Klaim Reward", "battle-claim", this::claim);
            claim.setDisable(claimed);
            details.getChildren().add(claim);
            if (claimed) {
                details.getChildren().add(new Label("Reward sudah diklaim."));
            }
        } else {
            details.getChildren().add(new Label("HP karakter menjadi 1. Item yang sudah dipakai tetap hilang."));
        }

        HBox navigation = new HBox(10,
                UiSupport.button("Lawan lagi", "battle-again", () -> {
                    battle = null;
                    questId = -1;
                    claimed = false;
                    render();
                }),
                UiSupport.button("Kembali ke markas", "battle-back", router::backToHub));

        root.getChildren().addAll(outcome, details, navigation);
    }

    private void claim() {
        try {
            Reward reward = controller.claimBossReward(questId);
            claimed = true;
            status.setText("Reward diterima: " + reward.getXp() + " XP, " + reward.getGold() + " gold.");
        } catch (InventoryFullException exception) {
            status.setText("Tas penuh. Kosongkan satu slot lalu klaim lagi.");
        } catch (RuntimeException exception) {
            status.setText(exception.getMessage());
        }
        render();
    }

    private static ProgressBar statBar(int value, int max, String id) {
        ProgressBar bar = new ProgressBar(max > 0 ? (double) value / max : 0);
        bar.setId(id);
        bar.setPrefWidth(220);
        return bar;
    }

    private static Button button(String text, String id, Runnable action) {
        return UiSupport.button(text, id, action);
    }
}
