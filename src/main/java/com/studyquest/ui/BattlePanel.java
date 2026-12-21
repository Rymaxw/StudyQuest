package com.studyquest.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.Monster;
import com.studyquest.character.Character;
import com.studyquest.character.Skill;
import com.studyquest.item.Consumable;
import com.studyquest.item.InventoryFullException;
import com.studyquest.item.Item;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Quest;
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
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Panel S10: Gerbang Battle, pertarungan bergiliran, dan klaim reward boss. */
public final class BattlePanel implements Panel {
    private static final int MAX_WEAKENING_PERCENT = 40;

    private final GameController controller;
    private final Router router;
    private final VBox root = new VBox(14);
    private final Label status = new Label();
    private GameState boundState;
    private BattleEngine battle;
    private int questId = -1;
    private boolean claimed;
    private Integer pendingLaunchQuestId;
    private boolean returnToQuestDetail;

    public BattlePanel(GameController controller, Router router) {
        this.controller = controller;
        this.router = router;
        root.setId("battle-panel");
        root.getStyleClass().add("battle-panel");
        root.setPadding(new Insets(24));
        root.setSpacing(14);
        status.getStyleClass().add("status");
    }

    /** Menyiapkan peluncuran satu kali untuk ID BossQuest tertentu dari S06. */
    void prepareBossLaunch(int questId, boolean returnToDetail) {
        this.pendingLaunchQuestId = questId;
        this.returnToQuestDetail = returnToDetail;
    }

    /** Membuang pilihan sementara dan hasil battle selesai saat meninggalkan S10, kecuali kemenangan belum tersimpan. */
    void clearTransientSelection() {
        this.pendingLaunchQuestId = null;
        if (controller.isBattleVictorySavePending()) {
            return;
        }
        if (battle == null || battle.getState().isFinished()) {
            battle = null;
            questId = -1;
            claimed = false;
            returnToQuestDetail = false;
        }
    }

    @Override
    public Parent getView() {
        return root;
    }

    @Override
    public void refresh() {
        syncSession();
        status.setText("");
        if (controller.isBattleVictorySavePending()) {
            pendingLaunchQuestId = null;
            render();
            return;
        }
        if (pendingLaunchQuestId != null) {
            int targetQuestId = pendingLaunchQuestId;
            pendingLaunchQuestId = null;
            startBattle(targetQuestId, returnToQuestDetail);
            return;
        }
        render();
    }

    private void syncSession() {
        GameState current = controller.getState();
        if (current == null) {
            boundState = null;
            battle = null;
            questId = -1;
            claimed = false;
            pendingLaunchQuestId = null;
            returnToQuestDetail = false;
            return;
        }
        boolean switchedUser = boundState != null
                && !boundState.getUser().getUsername().equals(current.getUser().getUsername());
        boolean battleDetached = battle != null && controller.getActiveBattle() != battle;
        if (switchedUser || battleDetached) {
            battle = null;
            questId = -1;
            claimed = false;
            if (pendingLaunchQuestId == null) {
                returnToQuestDetail = false;
            }
        }
        if (controller.isBattleVictorySavePending() && controller.getActiveBattle() != null) {
            battle = controller.getActiveBattle();
            questId = controller.getActiveQuestId();
            claimed = false;
        }
        boundState = current;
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
        Label intro = new Label("Pilih Boss Quest yang belum dikalahkan untuk memulai pertarungan. "
                + "Sub-tugas yang sudah dicentang melemahkan HP bos hingga 40%.");
        intro.setWrapText(true);

        List<BossQuest> availableBosses = new ArrayList<>();
        if (controller.getState() != null) {
            for (Quest quest : controller.getQuests()) {
                if (quest instanceof BossQuest boss && !boss.isBossDefeated()) {
                    availableBosses.add(boss);
                }
            }
        }

        if (availableBosses.isEmpty()) {
            Label empty = new Label("Belum ada Boss Quest yang siap dilawan. "
                    + "Buat Boss Quest baru di Papan Quest terlebih dahulu.");
            empty.setId("battle-empty");
            empty.setWrapText(true);
            root.getChildren().addAll(intro, empty,
                    UiSupport.button("Kembali ke markas", "battle-back", router::backToHub));
            return;
        }

        VBox choices = new VBox(10);
        for (BossQuest boss : availableBosses) {
            int weakenPercent = (int) Math.round(boss.getSubTaskProgress() * MAX_WEAKENING_PERCENT);
            String label = "#" + boss.getId() + " — " + boss.getTitle()
                    + " (" + boss.getBossType().getDisplayName()
                    + ", melemah " + weakenPercent + "%)";
            choices.getChildren().add(UiSupport.button(
                    label, "battle-start-quest-" + boss.getId(), () -> startBattle(boss.getId(), false)));
        }
        ScrollPane scroll = new ScrollPane(choices);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        root.getChildren().addAll(intro, scroll,
                UiSupport.button("Kembali ke markas", "battle-back", router::backToHub));
    }

    private void startBattle(int targetQuestId, boolean fromDetail) {
        try {
            boundState = controller.getState();
            battle = controller.startBossBattle(targetQuestId);
            questId = targetQuestId;
            claimed = false;
            returnToQuestDetail = fromDetail;
        } catch (RuntimeException exception) {
            battle = null;
            questId = -1;
            returnToQuestDetail = false;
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
        if (root.getScene() != null && root.getScene().getWindow() != null) {
            confirm.initOwner(root.getScene().getWindow());
        }
        confirm.setTitle("Konfirmasi Menyerah");
        confirm.setHeaderText(null);
        Optional<ButtonType> choice = confirm.showAndWait();
        if (choice.isEmpty() || choice.get() != ButtonType.OK) {
            return;
        }
        int targetQuestId = questId;
        try {
            controller.surrenderBattle();
        } catch (RuntimeException exception) {
            status.setText(exception.getMessage());
            render();
            return;
        }
        if (targetQuestId > 0) {
            clearTransientSelection();
            router.showQuestDetail(targetQuestId);
            return;
        }
        render();
    }

    private void renderResult() {
        Reward reward = battle.getResult().getReward();
        Label outcome = new Label(battle.getResult().getMessage());
        outcome.setId("battle-result");

        boolean victorySavePending = controller.isBattleVictorySavePending();
        VBox details = new VBox(4);
        if (battle.getState() == BattleState.WON) {
            BossQuest boss = controller.getState() != null && questId > 0
                    && controller.getQuestById(questId) instanceof BossQuest b ? b : null;
            Reward displayReward = boss != null && boss.getPendingBattleReward() != null
                    ? boss.getPendingBattleReward()
                    : reward;
            details.getChildren().add(new Label("Reward: " + displayReward.getXp() + " XP, "
                    + displayReward.getGold() + " gold, item "
                    + (displayReward.getBonusItem() != null ? displayReward.getBonusItem().getName() : "tidak ada")));
            if (victorySavePending) {
                Label unsaved = new Label("Hasil kemenangan belum tersimpan. Simpan ulang sebelum meninggalkan layar atau klaim reward.");
                unsaved.setId("battle-unsaved-warning");
                unsaved.setWrapText(true);
                details.getChildren().addAll(unsaved,
                        UiSupport.button("Coba Simpan Ulang", "battle-retry-save", this::retrySaveVictory));
            }
            boolean alreadyClaimed = claimed || (boss != null && boss.isBattleRewardClaimed());
            Button claim = UiSupport.button("Klaim Reward", "battle-claim", this::claim);
            claim.setDisable(alreadyClaimed || victorySavePending
                    || (boss != null && !boss.hasPendingBattleReward()));
            details.getChildren().add(claim);
            if (alreadyClaimed) {
                details.getChildren().add(new Label("Reward sudah diklaim."));
            }
        } else {
            details.getChildren().add(new Label("HP karakter menjadi 1. Item yang sudah dipakai tetap hilang."));
        }

        HBox navigation = new HBox(10);
        boolean showBackToDetail = questId > 0 && (battle.getState() == BattleState.LOST || returnToQuestDetail);
        if (showBackToDetail) {
            int targetQuestId = questId;
            Button backDetailBtn = UiSupport.button("Kembali ke Detail Quest", "battle-back-detail", () -> {
                if (controller.isBattleVictorySavePending()) {
                    status.setText("Simpan hasil kemenangan battle terlebih dahulu.");
                    return;
                }
                clearTransientSelection();
                router.showQuestDetail(targetQuestId);
            });
            backDetailBtn.setDisable(victorySavePending);
            navigation.getChildren().add(backDetailBtn);
        }
        if (battle.getState() == BattleState.LOST) {
            int retryQuestId = questId;
            boolean fromDetail = returnToQuestDetail;
            navigation.getChildren().add(UiSupport.button("Lawan lagi", "battle-again", () -> {
                if (retryQuestId > 0) {
                    startBattle(retryQuestId, fromDetail);
                } else {
                    clearTransientSelection();
                    render();
                }
            }));
        } else if (!returnToQuestDetail) {
            Button anotherBtn = UiSupport.button("Pilih Boss Lain", "battle-again", () -> {
                if (controller.isBattleVictorySavePending()) {
                    status.setText("Simpan hasil kemenangan battle terlebih dahulu.");
                    return;
                }
                clearTransientSelection();
                render();
            });
            anotherBtn.setDisable(victorySavePending);
            navigation.getChildren().add(anotherBtn);
        }
        Button backHubBtn = UiSupport.button("Kembali ke markas", "battle-back", () -> {
            if (controller.isBattleVictorySavePending()) {
                status.setText("Simpan hasil kemenangan battle terlebih dahulu.");
                return;
            }
            clearTransientSelection();
            router.backToHub();
        });
        backHubBtn.setDisable(victorySavePending);
        navigation.getChildren().add(backHubBtn);

        root.getChildren().addAll(outcome, details, navigation);
    }

    private void retrySaveVictory() {
        try {
            controller.retrySaveBattleResult();
            status.setText("Hasil kemenangan battle berhasil disimpan.");
        } catch (RuntimeException exception) {
            status.setText(exception.getMessage());
        }
        render();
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
