package com.studyquest.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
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
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Panel S10: Gerbang Battle, arena pertarungan bergiliran, dan klaim reward boss. */
public final class BattlePanel implements Panel {
    private static final int MAX_WEAKENING_PERCENT = 40;

    private final GameController controller;
    private final Router router;
    private final VBox root = new VBox(14);
    private final StackPane view = new StackPane(root);
    private final Label status = new Label();
    private GameState boundState;
    private BattleEngine battle;
    private int questId = -1;
    private boolean claimed;
    private Integer pendingLaunchQuestId;
    private boolean returnToQuestDetail;
    private boolean surrenderSavePending;
    private Runnable surrenderRetryAction;
    private boolean retrySaveInProgress;

    private BattleAppearance appearance;
    private BattleEngine appearanceBattle;
    private BattleArena arena;
    private boolean arenaFailed;
    private boolean rendering;
    private boolean busy;
    private int sessionId;
    private int playbackToken;
    private String lastActionButtonId;
    private boolean enterHeld;
    private Function<Runnable, BattleArena> arenaFactory = BattleArena::new;

    private Button activeAttackButton;
    private Button activeSkillButton;
    private Button activeDefendButton;
    private Button activeUseItemButton;
    private ComboBox<Item> activeItemPicker;
    private Button activeSurrenderButton;
    private Button activeRetrySaveButton;

    public BattlePanel(GameController controller, Router router) {
        this.controller = controller;
        this.router = router;
        root.setId("battle-panel");
        root.getStyleClass().add("battle-panel");
        root.setSpacing(14);
        status.setId("battle-status");
        status.setWrapText(true);
        status.getStyleClass().add("status");
        view.setAlignment(Pos.CENTER);
        view.getStyleClass().add("scene-battle");
        SceneBackdrop.install(view, SceneBackdrop.Art.ACADEMY);

        installKeyboardGuards();
        view.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                stopAndInvalidateArena();
            }
        });
    }

    private void installKeyboardGuards() {
        root.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (busy) {
                if (event.getCode() == KeyCode.SPACE || event.getCode() == KeyCode.ESCAPE) {
                    event.consume();
                    finishPlaybackNowForTest();
                    return;
                }
                if (event.getCode() == KeyCode.ENTER) {
                    enterHeld = true;
                    event.consume();
                    return;
                }
            }
            if (event.getCode() == KeyCode.ENTER) {
                if (enterHeld) {
                    event.consume();
                    return;
                }
                enterHeld = true;
            }
        });
        root.addEventFilter(KeyEvent.KEY_RELEASED, event -> {
            if (event.getCode() == KeyCode.ENTER) {
                enterHeld = false;
            }
        });
    }

    private void setSceneMode(String modeClass) {
        view.getStyleClass().removeAll("battle-select", "battle-live", "battle-outcome");
        view.getStyleClass().add(modeClass);
        if ("battle-select".equals(modeClass)) {
            root.setSpacing(14);
            root.setMaxWidth(840);
            root.setMaxHeight(Region.USE_PREF_SIZE);
        } else if ("battle-outcome".equals(modeClass)) {
            root.setSpacing(14);
            root.setMaxWidth(760);
            root.setMaxHeight(Region.USE_PREF_SIZE);
        } else {
            root.setSpacing(5);
            root.setMaxWidth(1248);
            root.setMaxHeight(700);
        }
    }

    void prepareBossLaunch(int questId, boolean returnToDetail) {
        this.pendingLaunchQuestId = questId;
        this.returnToQuestDetail = returnToDetail;
    }

    private boolean isLossOrSurrenderSavePending() {
        return surrenderSavePending || controller.isBattleLossSavePending();
    }

    private boolean isAnySavePending() {
        return controller.isBattleVictorySavePending() || isLossOrSurrenderSavePending();
    }

    void clearTransientSelection() {
        stopAndInvalidateArena();
        this.pendingLaunchQuestId = null;
        if (isAnySavePending()) {
            return;
        }
        if (battle == null || battle.getState().isFinished()) {
            battle = null;
            questId = -1;
            claimed = false;
            returnToQuestDetail = false;
            appearance = null;
            appearanceBattle = null;
            status.setText("");
        }
    }

    boolean isSurrenderSavePending() {
        return isLossOrSurrenderSavePending();
    }

    void markSurrenderSavePending(Runnable retryAction) {
        stopAndInvalidateArena();
        this.surrenderSavePending = true;
        this.surrenderRetryAction = retryAction;
        this.pendingLaunchQuestId = null;
        if (controller.getActiveBattle() != null) {
            this.battle = controller.getActiveBattle();
            this.questId = controller.getActiveQuestId();
        }
        this.boundState = controller.getState();
        this.status.setText("Hasil menyerah belum tersimpan. Klik Coba simpan lagi atau tutup jendela kembali.");
        render();
    }

    void clearSurrenderSavePending() {
        this.surrenderSavePending = false;
        this.surrenderRetryAction = null;
        this.status.setText("Hasil battle berhasil disimpan.");
        render();
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        stopAndInvalidateArena();
        syncSession();
        status.setText("");
        if (isAnySavePending()) {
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
            surrenderSavePending = false;
            surrenderRetryAction = null;
            appearance = null;
            appearanceBattle = null;
            sessionId++;
            return;
        }
        boolean switchedUser = boundState != null
                && !boundState.getUser().getUsername().equals(current.getUser().getUsername());
        boolean battleDetached = battle != null && controller.getActiveBattle() != battle;
        if (switchedUser || battleDetached) {
            battle = null;
            questId = -1;
            claimed = false;
            appearance = null;
            appearanceBattle = null;
            sessionId++;
            if (switchedUser) {
                surrenderSavePending = false;
                surrenderRetryAction = null;
            } else if (!surrenderSavePending) {
                surrenderRetryAction = null;
            }
            if (pendingLaunchQuestId == null) {
                returnToQuestDetail = false;
            }
        }
        if (isAnySavePending() && controller.getActiveBattle() != null) {
            battle = controller.getActiveBattle();
            questId = controller.getActiveQuestId();
            claimed = false;
        }
        boundState = current;
    }

    private void render() {
        rendering = true;
        try {
            clearActiveControlRefs();
            root.getChildren().clear();
            if (battle == null) {
                root.getChildren().add(UiSupport.title("Gerbang Battle"));
                stopAndInvalidateArena();
                renderBossSelection();
            } else if (battle.getState().isFinished()) {
                root.getChildren().add(UiSupport.title("Gerbang Battle"));
                stopAndInvalidateArena();
                renderResult();
            } else {
                renderBattle();
            }
            root.getChildren().add(status);
        } finally {
            rendering = false;
        }
    }

    private void renderBossSelection() {
        setSceneMode("battle-select");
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
            Button choiceBtn = UiSupport.button(
                    label, "battle-start-quest-" + boss.getId(), () -> startBattle(boss.getId(), false));
            ImageView bossBanner = JournalArt.createCompactBannerView(JournalArt.bannerFor(boss.getBossType()), 96, 28);
            if (bossBanner != null) {
                choiceBtn.setGraphic(bossBanner);
                choiceBtn.setGraphicTextGap(10);
                choiceBtn.setContentDisplay(ContentDisplay.LEFT);
                choiceBtn.setAlignment(Pos.CENTER_LEFT);
            }
            choiceBtn.setMaxWidth(Double.MAX_VALUE);
            choiceBtn.setWrapText(true);
            choices.getChildren().add(choiceBtn);
        }
        ScrollPane scroll = new ScrollPane(choices);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(Math.min(340, Math.max(76, availableBosses.size() * 64.0)));
        scroll.setMaxHeight(360);
        VBox.setVgrow(scroll, Priority.SOMETIMES);

        root.getChildren().addAll(intro, scroll,
                UiSupport.button("Kembali ke markas", "battle-back", router::backToHub));
    }

    private void startBattle(int targetQuestId, boolean fromDetail) {
        if (isAnySavePending()) {
            pendingLaunchQuestId = null;
            status.setText("Simpan hasil battle terlebih dahulu.");
            render();
            return;
        }
        stopAndInvalidateArena();
        status.setText("");
        try {
            boundState = controller.getState();
            battle = controller.startBossBattle(targetQuestId);
            questId = targetQuestId;
            claimed = false;
            returnToQuestDetail = fromDetail;
            surrenderRetryAction = null;
            sessionId++;
            appearance = BattleAppearance.capture(battle.getPlayer());
            appearanceBattle = battle;
            arenaFailed = false;
            lastActionButtonId = "battle-attack";
        } catch (RuntimeException exception) {
            battle = null;
            questId = -1;
            returnToQuestDetail = false;
            appearance = null;
            appearanceBattle = null;
            status.setText(exception.getMessage());
        }
        render();
    }

    private void renderBattle() {
        setSceneMode("battle-live");
        Character player = battle.getPlayer();
        Monster monster = battle.getMonster();
        if (appearance == null || appearanceBattle != battle) {
            appearance = BattleAppearance.capture(player);
            appearanceBattle = battle;
        }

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

        Label monsterTitle = new Label(monster.getName() + " (Lv. " + monster.getLevel() + ")");
        monsterTitle.setId("battle-monster-title");
        if (questId > 0 && controller.getState() != null
                && controller.getQuestById(questId) instanceof BossQuest boss) {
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

        HBox combatants = new HBox(12, playerCard, monsterCard);

        Label values = new Label("HP karakter " + player.getHp() + " / " + player.getMaxHp()
                + "   •   MP " + player.getMp() + " / " + player.getMaxMp()
                + "   •   HP " + monster.getName() + " " + monster.getHp() + " / " + monster.getMaxHp());
        values.setId("battle-values");
        values.setStyle("-fx-font-size: 12px;");

        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);
        HBox topHeader = new HBox(12, UiSupport.title("Gerbang Battle"), topSpacer, values);
        topHeader.setAlignment(Pos.BOTTOM_LEFT);

        BattleArena liveArena = ensureArena(monster.getName());
        if (liveArena != null) {
            VBox.setVgrow(liveArena, Priority.SOMETIMES);
        }

        ListView<String> logView = new ListView<>();
        logView.setId("battle-log");
        logView.getItems().setAll(battle.getLog().getEntries());
        if (liveArena != null) {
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

        HBox actions = buildActionCards(player);

        if (liveArena != null) {
            root.getChildren().addAll(topHeader, combatants, liveArena, logView, actions);
        } else {
            root.getChildren().addAll(topHeader, combatants, logView, actions);
        }
    }

    private BattleArena ensureArena(String monsterName) {
        if (arenaFailed) {
            return null;
        }
        try {
            if (arena == null || arena.hasFailed()) {
                arena = arenaFactory.apply(this::handleArenaFailure);
                arena.setOnMouseClicked(event -> {
                    if (busy) {
                        finishPlaybackNowForTest();
                    }
                });
            }
            arena.bindScene(appearance, monsterName, sessionId);
            if (arena.hasFailed()) {
                arenaFailed = true;
                arena = null;
                return null;
            }
            return arena;
        } catch (Throwable error) {
            handleArenaFailure();
            return null;
        }
    }

    private void handleArenaFailure() {
        arenaFailed = true;
        if (arena != null) {
            arena.invalidateAndStop();
            arena = null;
        }
        boolean wasBusy = busy;
        busy = false;
        playbackToken++;
        if (battle != null && !rendering) {
            render();
            if (wasBusy) {
                restoreFocusAfterTurn();
            }
        }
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

    private HBox buildActionCards(Character player) {
        HBox actions = new HBox(10);
        actions.setId("battle-actions");
        actions.setAlignment(Pos.CENTER_LEFT);

        Button attackBtn = actionCardButton("Serang", "battle-attack",
                () -> act(BattleAction.ATTACK, 0, "battle-attack"));
        Skill skill = player.getSkills().getFirst();
        Button skillBtn = actionCardButton(
                "Skill: " + skill.getName() + " (" + skill.getMpCost() + " MP)",
                "battle-skill",
                () -> act(BattleAction.SKILL, 0, "battle-skill"));
        skillBtn.setDisable(busy || player.getMp() < skill.getMpCost());

        HBox itemBox = itemPicker(player);

        Button defendBtn = actionCardButton("Bertahan", "battle-defend",
                () -> act(BattleAction.DEFEND, 0, "battle-defend"));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button surrenderBtn = button("Menyerah", "battle-surrender", this::surrender);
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

    private static Button actionCardButton(String text, String id, Runnable action) {
        Button btn = button(text, id, action);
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

    private HBox itemPicker(Character player) {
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
            if (busy) {
                return;
            }
            Item selected = items.getValue();
            if (selected == null) {
                status.setText("Pilih item terlebih dahulu.");
                return;
            }
            act(BattleAction.USE_ITEM, inventoryIndex(player, selected), "battle-use-item");
        });
        use.getStyleClass().add("battle-action-card");
        use.setDisable(busy || items.getItems().isEmpty());
        activeItemPicker = items;
        activeUseItemButton = use;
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

    private void act(BattleAction action, int param, String sourceButtonId) {
        if (busy || battle == null || battle.getState().isFinished()) {
            return;
        }
        BattleEngine turnEngine = battle;
        TurnPlayback.Snapshot before = TurnPlayback.Snapshot.capture(turnEngine);
        Item usedItem = null;
        if (action == BattleAction.USE_ITEM) {
            List<Item> invItems = turnEngine.getPlayer().getInventory().getItems();
            if (param >= 0 && param < invItems.size()) {
                usedItem = invItems.get(param);
            }
        }
        String actionLabel = action == BattleAction.SKILL
                ? turnEngine.getPlayer().getSkills().getFirst().getName()
                : action.name();

        busy = true;
        lastActionButtonId = sourceButtonId;
        setControlsDisabledForPlayback(true);
        status.setText("");

        try {
            controller.battleAction(action, param);
        } catch (RuntimeException exception) {
            boolean lostSavePending = controller.isBattleLossSavePending()
                    && controller.getActiveBattle() == turnEngine
                    && turnEngine.getState() == BattleState.LOST;
            status.setText(exception.getMessage());
            if (!lostSavePending) {
                busy = false;
                render();
                restoreFocusAfterTurn();
                return;
            }
        }

        TurnPlayback.Snapshot after = TurnPlayback.Snapshot.capture(turnEngine);
        TurnPlayback playback = TurnPlayback.create(turnEngine, action, actionLabel, usedItem, before, after);

        if (arenaFailed || arena == null) {
            busy = false;
            render();
            restoreFocusAfterTurn();
            return;
        }

        int expectedSession = sessionId;
        int expectedToken = ++playbackToken;
        arena.startPlayback(playback, expectedSession,
                () -> onPlaybackFinished(expectedSession, expectedToken, turnEngine));
    }

    private void onPlaybackFinished(int expectedSession, int expectedToken, BattleEngine expectedEngine) {
        if (expectedSession != sessionId || expectedToken != playbackToken || battle != expectedEngine) {
            return;
        }
        busy = false;
        render();
        restoreFocusAfterTurn();
    }

    private void setControlsDisabledForPlayback(boolean disabled) {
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

    private void clearActiveControlRefs() {
        activeAttackButton = null;
        activeSkillButton = null;
        activeDefendButton = null;
        activeItemPicker = null;
        activeUseItemButton = null;
        activeSurrenderButton = null;
        activeRetrySaveButton = null;
    }

    private void restoreFocusAfterTurn() {
        if (battle == null) {
            return;
        }
        if (battle.getState().isFinished()) {
            Node fallback = root.lookup("#battle-retry-save");
            if (fallback == null || fallback.isDisabled()) {
                fallback = root.lookup("#battle-claim");
            }
            if (fallback == null || fallback.isDisabled()) {
                fallback = root.lookup("#battle-again");
            }
            if (fallback == null || fallback.isDisabled()) {
                fallback = root.lookup("#battle-back");
            }
            if (fallback != null && !fallback.isDisabled()) {
                fallback.requestFocus();
            }
            return;
        }
        Node target = lastActionButtonId != null ? root.lookup("#" + lastActionButtonId) : null;
        if (target == null || target.isDisabled()) {
            target = root.lookup("#battle-attack");
        }
        if (target != null && !target.isDisabled()) {
            target.requestFocus();
        }
    }

    private void stopAndInvalidateArena() {
        busy = false;
        enterHeld = false;
        playbackToken++;
        if (arena != null) {
            arena.invalidateAndStop();
        }
    }

    private void surrender() {
        if (busy || battle == null || battle.getState().isFinished()) {
            return;
        }
        BattleEngine targetEngine = battle;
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
        if (busy || battle != targetEngine
                || controller.getActiveBattle() != targetEngine
                || targetEngine.getState().isFinished()) {
            return;
        }
        stopAndInvalidateArena();
        int targetQuestId = questId;
        try {
            controller.surrenderBattle();
        } catch (RuntimeException exception) {
            status.setText(exception.getMessage());
            render();
            restoreFocusAfterTurn();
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
        setSceneMode("battle-outcome");
        Reward reward = battle.getResult().getReward();
        Label outcome = new Label(battle.getResult().getMessage());
        outcome.setId("battle-result");
        outcome.setWrapText(true);

        boolean victorySavePending = controller.isBattleVictorySavePending();
        boolean lossSavePending = isLossOrSurrenderSavePending();
        boolean savePending = victorySavePending || lossSavePending;
        VBox details = new VBox(4);
        if (battle.getState() == BattleState.WON) {
            BossQuest boss = controller.getState() != null && questId > 0
                    && controller.getQuestById(questId) instanceof BossQuest b ? b : null;
            Reward displayReward = boss != null && boss.getPendingBattleReward() != null
                    ? boss.getPendingBattleReward()
                    : reward;
            Label rewardLabel = new Label("Reward: " + displayReward.getXp() + " XP, "
                    + displayReward.getGold() + " gold, item "
                    + (displayReward.getBonusItem() != null ? displayReward.getBonusItem().getName() : "tidak ada"));
            rewardLabel.setId("battle-reward-label");
            rewardLabel.setWrapText(true);
            if (displayReward.getBonusItem() != null) {
                ImageView dropIcon = JournalArt.createItemView(displayReward.getBonusItem(), 24);
                if (dropIcon != null) {
                    rewardLabel.setGraphic(dropIcon);
                    rewardLabel.setGraphicTextGap(8);
                    rewardLabel.setContentDisplay(ContentDisplay.LEFT);
                }
            }
            details.getChildren().add(rewardLabel);
            if (victorySavePending) {
                Label unsaved = new Label("Hasil kemenangan belum tersimpan. Simpan ulang sebelum meninggalkan layar atau klaim reward.");
                unsaved.setId("battle-unsaved-warning");
                unsaved.setWrapText(true);
                details.getChildren().addAll(unsaved,
                        UiSupport.button("Coba Simpan Ulang", "battle-retry-save", this::retrySaveVictory));
            }
            boolean alreadyClaimed = claimed || (boss != null && boss.isBattleRewardClaimed());
            Button claim = UiSupport.button("Klaim Reward", "battle-claim", this::claim);
            claim.setDisable(alreadyClaimed || savePending
                    || (boss != null && !boss.hasPendingBattleReward()));
            details.getChildren().add(claim);
            if (alreadyClaimed) {
                details.getChildren().add(new Label("Reward sudah diklaim."));
            }
        } else {
            details.getChildren().add(new Label("HP karakter menjadi 1. Item yang sudah dipakai tetap hilang."));
            if (lossSavePending) {
                String warningText = battle.getResult().isSurrendered()
                        ? "Hasil menyerah belum tersimpan. Simpan ulang sebelum meninggalkan layar atau melawan lagi."
                        : "Hasil kekalahan belum tersimpan. Simpan ulang sebelum meninggalkan layar atau melawan lagi.";
                Label unsaved = new Label(warningText);
                unsaved.setId("battle-unsaved-warning");
                unsaved.setWrapText(true);
                Button retryBtn = UiSupport.button("Coba simpan lagi", "battle-retry-save", null);
                retryBtn.setOnAction(event -> retrySaveSurrender(retryBtn));
                activeRetrySaveButton = retryBtn;
                details.getChildren().addAll(unsaved, retryBtn);
            }
        }

        HBox navigation = new HBox(10);
        boolean showBackToDetail = questId > 0 && (battle.getState() == BattleState.LOST || returnToQuestDetail);
        if (showBackToDetail) {
            int targetQuestId = questId;
            Button backDetailBtn = UiSupport.button("Kembali ke Detail Quest", "battle-back-detail", () -> {
                if (isAnySavePending()) {
                    status.setText("Simpan hasil battle terlebih dahulu.");
                    return;
                }
                clearTransientSelection();
                router.showQuestDetail(targetQuestId);
            });
            backDetailBtn.setDisable(savePending);
            navigation.getChildren().add(backDetailBtn);
        }
        if (battle.getState() == BattleState.LOST) {
            int retryQuestId = questId;
            boolean fromDetail = returnToQuestDetail;
            Button againBtn = UiSupport.button("Lawan lagi", "battle-again", () -> {
                if (isAnySavePending()) {
                    status.setText("Simpan hasil battle terlebih dahulu.");
                    return;
                }
                if (retryQuestId > 0) {
                    startBattle(retryQuestId, fromDetail);
                } else {
                    clearTransientSelection();
                    render();
                }
            });
            againBtn.setDisable(savePending);
            navigation.getChildren().add(againBtn);
        } else if (!returnToQuestDetail) {
            Button anotherBtn = UiSupport.button("Pilih Boss Lain", "battle-again", () -> {
                if (isAnySavePending()) {
                    status.setText("Simpan hasil battle terlebih dahulu.");
                    return;
                }
                clearTransientSelection();
                render();
            });
            anotherBtn.setDisable(savePending);
            navigation.getChildren().add(anotherBtn);
        }
        Button backHubBtn = UiSupport.button("Kembali ke markas", "battle-back", () -> {
            if (isAnySavePending()) {
                status.setText("Simpan hasil battle terlebih dahulu.");
                return;
            }
            clearTransientSelection();
            router.backToHub();
        });
        backHubBtn.setDisable(savePending);
        navigation.getChildren().add(backHubBtn);

        root.getChildren().addAll(outcome, details, navigation);
    }

    private void retrySaveSurrender(Button sourceButton) {
        if (retrySaveInProgress || sourceButton != activeRetrySaveButton) {
            return;
        }
        retrySaveInProgress = true;
        try {
            if (surrenderRetryAction != null) {
                try {
                    surrenderRetryAction.run();
                } catch (RuntimeException exception) {
                    status.setText(exception.getMessage());
                    render();
                    restoreFocusAfterTurn();
                }
                return;
            }
            if (!controller.isBattleLossSavePending()
                    || battle == null
                    || controller.getActiveBattle() != battle
                    || battle.getState() != BattleState.LOST) {
                return;
            }
            try {
                controller.retrySaveBattleResult();
                status.setText("Hasil battle berhasil disimpan.");
            } catch (RuntimeException exception) {
                status.setText(exception.getMessage());
            }
            render();
            restoreFocusAfterTurn();
        } finally {
            retrySaveInProgress = false;
        }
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
            RewardSummary.Snapshot before = RewardSummary.Snapshot.capture(
                    controller.getState().getUser().getCharacter());
            Reward reward = controller.claimBossReward(questId);
            String summary = RewardSummary.format(before, controller.getState().getUser().getCharacter(), reward);
            claimed = true;
            status.setText("Reward diterima: " + summary);
        } catch (InventoryFullException exception) {
            status.setText("Tas penuh. Kosongkan satu slot lalu klaim lagi.");
        } catch (RuntimeException exception) {
            status.setText(exception.getMessage());
        }
        render();
    }

    BattleArena getArenaForTest() {
        return arena;
    }

    BattleAppearance getAppearanceForTest() {
        return appearance;
    }

    boolean isBusyForTest() {
        return busy;
    }

    void setArenaFactoryForTest(Function<Runnable, BattleArena> factory) {
        this.arenaFactory = factory != null ? factory : BattleArena::new;
        this.arena = null;
        this.arenaFailed = false;
    }

    boolean finishPlaybackNowForTest() {
        return arena != null && arena.finishPlaybackNow();
    }

    void advancePlaybackForTest(double deltaMs) {
        if (arena != null) {
            arena.advanceClockForTest(deltaMs);
        }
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

    private static Button button(String text, String id, Runnable action) {
        return UiSupport.button(text, id, action);
    }
}
