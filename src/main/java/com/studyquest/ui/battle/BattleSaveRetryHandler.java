package com.studyquest.ui.battle;

import java.util.function.Consumer;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.item.InventoryFullException;
import com.studyquest.quest.Reward;
import com.studyquest.system.GameController;
import com.studyquest.ui.common.RewardSummary;
import javafx.scene.control.Button;

/** Pengelola status simpan tertunda, retry-save, dan klaim reward pada BattlePanel (S10). */
final class BattleSaveRetryHandler {
    private final GameController controller;
    private Runnable surrenderRetryAction;
    private boolean retrySaveInProgress;
    private Button activeRetrySaveButton;

    BattleSaveRetryHandler(GameController controller) {
        this.controller = controller;
    }

    boolean isLossOrSurrenderSavePending() {
        return controller.isBattleLossSavePending();
    }

    boolean isAnySavePending() {
        return controller.isBattleVictorySavePending() || isLossOrSurrenderSavePending();
    }

    void markSurrenderSavePending(Runnable retryAction) {
        this.surrenderRetryAction = retryAction;
    }

    void clearSurrenderSavePending() {
        this.surrenderRetryAction = null;
    }

    void clearRetryAction() {
        this.surrenderRetryAction = null;
    }

    void clearOnSessionReset(boolean clearPendingFlag) {
        if (clearPendingFlag || !controller.isBattleLossSavePending()) {
            this.surrenderRetryAction = null;
        }
    }

    void setActiveRetrySaveButton(Button button) {
        this.activeRetrySaveButton = button;
    }

    void clearActiveRetrySaveButton() {
        this.activeRetrySaveButton = null;
    }

    void retrySaveSurrender(
            Button sourceButton,
            BattleEngine battle,
            Consumer<String> statusConsumer,
            Runnable renderAndRestoreFocus
    ) {
        if (retrySaveInProgress || sourceButton != activeRetrySaveButton) {
            return;
        }
        retrySaveInProgress = true;
        try {
            if (surrenderRetryAction != null) {
                try {
                    surrenderRetryAction.run();
                } catch (RuntimeException exception) {
                    statusConsumer.accept(exception.getMessage());
                    renderAndRestoreFocus.run();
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
                statusConsumer.accept("Hasil battle berhasil disimpan.");
            } catch (RuntimeException exception) {
                statusConsumer.accept(exception.getMessage());
            }
            renderAndRestoreFocus.run();
        } finally {
            retrySaveInProgress = false;
        }
    }

    void retrySaveVictory(Consumer<String> statusConsumer, Runnable renderAndRestoreFocus) {
        try {
            controller.retrySaveBattleResult();
            statusConsumer.accept("Hasil kemenangan battle berhasil disimpan.");
        } catch (RuntimeException exception) {
            statusConsumer.accept(exception.getMessage());
        }
        renderAndRestoreFocus.run();
    }

    boolean claimReward(int questId, Consumer<String> statusConsumer, Runnable onClaimed, Runnable render) {
        boolean claimedNow = false;
        try {
            RewardSummary.Snapshot before = RewardSummary.Snapshot.capture(
                    controller.getState().getUser().getCharacter());
            Reward reward = controller.claimBossReward(questId);
            String summary = RewardSummary.format(before, controller.getState().getUser().getCharacter(), reward);
            claimedNow = true;
            if (onClaimed != null) {
                onClaimed.run();
            }
            statusConsumer.accept("Reward diterima: " + summary);
        } catch (InventoryFullException exception) {
            statusConsumer.accept("Tas penuh. Kosongkan satu slot lalu klaim lagi.");
        } catch (RuntimeException exception) {
            statusConsumer.accept(exception.getMessage());
        }
        render.run();
        return claimedNow;
    }
}
