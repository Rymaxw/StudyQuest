package com.studyquest.ui.battle;

import java.util.List;
import java.util.function.Consumer;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Reward;
import com.studyquest.ui.common.JournalArt;
import com.studyquest.ui.common.UiSupport;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Penyusun tampilan hasil menang atau kalah pada Gerbang Battle (S10). */
final class BattleOutcomeView {
    record BuiltOutcome(List<Node> nodes, Button retrySaveButton) {}

    record Callbacks(
            Runnable onRetrySaveVictory,
            Consumer<Button> onRetrySaveLoss,
            Runnable onClaim,
            Runnable onBackToDetail,
            Runnable onFightAgain,
            Runnable onPickAnotherBoss,
            Runnable onBackToHub
    ) {}

    private BattleOutcomeView() {
    }

    static BuiltOutcome build(
            BattleEngine battle,
            BossQuest boss,
            int questId,
            boolean claimed,
            boolean returnToQuestDetail,
            boolean victorySavePending,
            boolean lossSavePending,
            Callbacks callbacks
    ) {
        Label outcome = new Label(battle.getResult().getMessage());
        outcome.setId("battle-result");
        outcome.setWrapText(true);

        boolean savePending = victorySavePending || lossSavePending;
        VBox details = new VBox(4);
        Button retrySaveButton = null;

        if (battle.getState() == BattleState.WON) {
            buildWonDetails(details, battle.getResult().getReward(), boss, claimed,
                    victorySavePending, savePending, callbacks);
        } else {
            retrySaveButton = buildLostDetails(details, battle, lossSavePending, callbacks);
        }

        HBox navigation = buildNavigation(battle, questId, returnToQuestDetail, savePending, callbacks);
        return new BuiltOutcome(List.of(outcome, details, navigation), retrySaveButton);
    }

    private static void buildWonDetails(
            VBox details,
            Reward fallbackReward,
            BossQuest boss,
            boolean claimed,
            boolean victorySavePending,
            boolean savePending,
            Callbacks callbacks
    ) {
        Reward displayReward = boss != null && boss.getPendingBattleReward() != null
                ? boss.getPendingBattleReward()
                : fallbackReward;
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
            Label unsaved = new Label(
                    "Hasil kemenangan belum tersimpan. Simpan ulang sebelum meninggalkan layar atau klaim reward.");
            unsaved.setId("battle-unsaved-warning");
            unsaved.setWrapText(true);
            details.getChildren().addAll(unsaved,
                    UiSupport.button("Coba Simpan Ulang", "battle-retry-save", callbacks.onRetrySaveVictory()));
        }
        boolean alreadyClaimed = claimed || (boss != null && boss.isBattleRewardClaimed());
        Button claim = UiSupport.button("Klaim Reward", "battle-claim", callbacks.onClaim());
        claim.setDisable(alreadyClaimed || savePending
                || (boss != null && !boss.hasPendingBattleReward()));
        details.getChildren().add(claim);
        if (alreadyClaimed) {
            details.getChildren().add(new Label("Reward sudah diklaim."));
        }
    }

    private static Button buildLostDetails(
            VBox details,
            BattleEngine battle,
            boolean lossSavePending,
            Callbacks callbacks
    ) {
        details.getChildren().add(new Label("HP karakter menjadi 1. Item yang sudah dipakai tetap hilang."));
        if (!lossSavePending) {
            return null;
        }
        String warningText = battle.getResult().isSurrendered()
                ? "Hasil menyerah belum tersimpan. Simpan ulang sebelum meninggalkan layar atau melawan lagi."
                : "Hasil kekalahan belum tersimpan. Simpan ulang sebelum meninggalkan layar atau melawan lagi.";
        Label unsaved = new Label(warningText);
        unsaved.setId("battle-unsaved-warning");
        unsaved.setWrapText(true);
        Button retryBtn = new Button("Coba simpan lagi");
        retryBtn.setId("battle-retry-save");
        retryBtn.setOnAction(event -> callbacks.onRetrySaveLoss().accept(retryBtn));
        details.getChildren().addAll(unsaved, retryBtn);
        return retryBtn;
    }

    private static HBox buildNavigation(
            BattleEngine battle,
            int questId,
            boolean returnToQuestDetail,
            boolean savePending,
            Callbacks callbacks
    ) {
        HBox navigation = new HBox(10);
        boolean showBackToDetail = questId > 0 && (battle.getState() == BattleState.LOST || returnToQuestDetail);
        if (showBackToDetail) {
            Button backDetailBtn = UiSupport.button(
                    "Kembali ke Detail Quest", "battle-back-detail", callbacks.onBackToDetail());
            backDetailBtn.setDisable(savePending);
            navigation.getChildren().add(backDetailBtn);
        }
        if (battle.getState() == BattleState.LOST) {
            Button againBtn = UiSupport.button("Lawan lagi", "battle-again", callbacks.onFightAgain());
            againBtn.setDisable(savePending);
            navigation.getChildren().add(againBtn);
        } else if (!returnToQuestDetail) {
            Button anotherBtn = UiSupport.button("Pilih Boss Lain", "battle-again", callbacks.onPickAnotherBoss());
            anotherBtn.setDisable(savePending);
            navigation.getChildren().add(anotherBtn);
        }
        Button backHubBtn = UiSupport.button("Kembali ke markas", "battle-back", callbacks.onBackToHub());
        backHubBtn.setDisable(savePending);
        navigation.getChildren().add(backHubBtn);
        return navigation;
    }
}
