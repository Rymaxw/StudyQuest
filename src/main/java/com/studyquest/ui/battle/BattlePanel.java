package com.studyquest.ui.battle;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.character.Character;
import com.studyquest.item.Item;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Quest;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import com.studyquest.ui.Panel;
import com.studyquest.ui.Router;
import com.studyquest.ui.common.SceneBackdrop;
import com.studyquest.ui.common.UiSupport;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Panel S10: Gerbang Battle, arena pertarungan bergiliran, dan klaim reward boss. */
public final class BattlePanel implements Panel {
    private final GameController controller;
    private final Router router;
    private final BattleLiveView liveView = new BattleLiveView();
    private final BattleSaveRetryHandler saveRetryHandler;
    private final VBox root = new VBox(14);
    private final StackPane view = new StackPane(root);
    private final Label status = new Label();
    private GameState boundState;
    private BattleEngine battle;
    private int questId = -1;
    private boolean claimed;
    private Integer pendingLaunchQuestId;
    private boolean returnToQuestDetail;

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

    public BattlePanel(GameController controller, Router router) {
        this.controller = controller;
        this.router = router;
        this.saveRetryHandler = new BattleSaveRetryHandler(controller);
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
                    skipActivePlayback();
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

    public void prepareBossLaunch(int questId, boolean returnToDetail) {
        this.pendingLaunchQuestId = questId;
        this.returnToQuestDetail = returnToDetail;
    }

    public void clearTransientSelection() {
        stopAndInvalidateArena();
        this.pendingLaunchQuestId = null;
        if (saveRetryHandler.isAnySavePending()) {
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

    public boolean isSurrenderSavePending() {
        return saveRetryHandler.isLossOrSurrenderSavePending();
    }

    public void markSurrenderSavePending(Runnable retryAction) {
        stopAndInvalidateArena();
        saveRetryHandler.markSurrenderSavePending(retryAction);
        this.pendingLaunchQuestId = null;
        if (controller.getActiveBattle() != null) {
            this.battle = controller.getActiveBattle();
            this.questId = controller.getActiveQuestId();
        }
        this.boundState = controller.getState();
        this.status.setText("Hasil menyerah belum tersimpan. Klik Coba simpan lagi atau tutup jendela kembali.");
        render();
        restoreFocusAfterTurn();
    }

    public void clearSurrenderSavePending() {
        saveRetryHandler.clearSurrenderSavePending();
        this.status.setText("Hasil battle berhasil disimpan.");
        render();
        restoreFocusAfterTurn();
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
        if (saveRetryHandler.isAnySavePending()) {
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
            saveRetryHandler.clearOnSessionReset(true);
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
            saveRetryHandler.clearOnSessionReset(switchedUser);
            if (pendingLaunchQuestId == null) {
                returnToQuestDetail = false;
            }
        }
        if (saveRetryHandler.isAnySavePending() && controller.getActiveBattle() != null) {
            battle = controller.getActiveBattle();
            questId = controller.getActiveQuestId();
            claimed = false;
        }
        boundState = current;
    }

    private void render() {
        rendering = true;
        try {
            liveView.clearControlRefs();
            saveRetryHandler.clearActiveRetrySaveButton();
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
        List<BossQuest> availableBosses = new ArrayList<>();
        if (controller.getState() != null) {
            for (Quest quest : controller.getQuests()) {
                if (quest instanceof BossQuest boss && !boss.isBossDefeated()) {
                    availableBosses.add(boss);
                }
            }
        }
        root.getChildren().addAll(BattleGateSelectionView.build(
                availableBosses,
                id -> startBattle(id, false),
                router::backToHub
        ));
    }

    private void startBattle(int targetQuestId, boolean fromDetail) {
        if (saveRetryHandler.isAnySavePending()) {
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
            saveRetryHandler.clearRetryAction();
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
        if (appearance == null || appearanceBattle != battle) {
            appearance = BattleAppearance.capture(player);
            appearanceBattle = battle;
        }
        BossQuest boss = activeBossQuest();
        BattleArena liveArena = ensureArena(battle.getMonster().getName());
        List<Node> nodes = liveView.build(
                battle,
                appearance,
                boss,
                liveArena,
                busy,
                new BattleLiveView.LiveCallbacks(
                        buttonId -> act(BattleAction.ATTACK, 0, buttonId),
                        buttonId -> act(BattleAction.SKILL, 0, buttonId),
                        (item, buttonId) -> {
                            if (!busy) {
                                act(BattleAction.USE_ITEM, inventoryIndex(player, item), buttonId);
                            }
                        },
                        buttonId -> act(BattleAction.DEFEND, 0, buttonId),
                        this::surrender,
                        message -> {
                            if (!busy) {
                                status.setText(message);
                            }
                        }
                )
        );
        root.getChildren().addAll(nodes);
    }

    private BossQuest activeBossQuest() {
        if (questId > 0 && controller.getState() != null
                && controller.getQuestById(questId) instanceof BossQuest boss) {
            return boss;
        }
        return null;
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
                        skipActivePlayback();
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

    private static int inventoryIndex(Character player, Item selected) {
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
        liveView.setControlsDisabled(true, battle);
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
        BossQuest boss = activeBossQuest();
        int targetQuestId = questId;
        boolean fromDetail = returnToQuestDetail;

        BattleOutcomeView.BuiltOutcome built = BattleOutcomeView.build(
                battle,
                boss,
                questId,
                claimed,
                returnToQuestDetail,
                controller.isBattleVictorySavePending(),
                saveRetryHandler.isLossOrSurrenderSavePending(),
                new BattleOutcomeView.Callbacks(
                        () -> saveRetryHandler.retrySaveVictory(status::setText, () -> {
                            render();
                            restoreFocusAfterTurn();
                        }),
                        sourceBtn -> saveRetryHandler.retrySaveSurrender(
                                sourceBtn, battle, status::setText, () -> {
                                    render();
                                    restoreFocusAfterTurn();
                                }),
                        () -> saveRetryHandler.claimReward(
                                questId, status::setText, () -> claimed = true, this::render),
                        guardedNavigation(() -> {
                            clearTransientSelection();
                            router.showQuestDetail(targetQuestId);
                        }),
                        guardedNavigation(() -> {
                            if (targetQuestId > 0) {
                                startBattle(targetQuestId, fromDetail);
                            } else {
                                clearTransientSelection();
                                render();
                            }
                        }),
                        guardedNavigation(() -> {
                            clearTransientSelection();
                            render();
                        }),
                        guardedNavigation(() -> {
                            clearTransientSelection();
                            router.backToHub();
                        })
                )
        );
        saveRetryHandler.setActiveRetrySaveButton(built.retrySaveButton());
        root.getChildren().addAll(built.nodes());
    }

    private Runnable guardedNavigation(Runnable action) {
        return () -> {
            if (saveRetryHandler.isAnySavePending()) {
                status.setText("Simpan hasil battle terlebih dahulu.");
                return;
            }
            action.run();
        };
    }

    boolean skipActivePlayback() {
        return arena != null && arena.finishPlaybackNow();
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
        return skipActivePlayback();
    }

    void advancePlaybackForTest(double deltaMs) {
        if (arena != null) {
            arena.advanceClockForTest(deltaMs);
        }
    }
}
