package com.studyquest.ui.battle;

import java.util.List;
import java.util.function.IntConsumer;
import com.studyquest.battle.Monster;
import com.studyquest.quest.BossQuest;
import com.studyquest.ui.common.JournalArt;
import com.studyquest.ui.common.UiSupport;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Penyusun tampilan pemilihan Boss Quest pada Gerbang Battle (S10). */
final class BattleGateSelectionView {
    private static final int MAX_WEAKENING_PERCENT = (int) Math.round(Monster.MAX_WEAKENING * 100);

    private BattleGateSelectionView() {
    }

    static List<Node> build(List<BossQuest> availableBosses, IntConsumer onStartBoss, Runnable onBackToHub) {
        Label intro = new Label("Pilih Boss Quest yang belum dikalahkan untuk memulai pertarungan. "
                + "Sub-tugas yang sudah dicentang melemahkan HP bos hingga " + MAX_WEAKENING_PERCENT + "%.");
        intro.setWrapText(true);

        Button backBtn = UiSupport.button("Kembali ke markas", "battle-back", onBackToHub);
        if (availableBosses.isEmpty()) {
            Label empty = new Label("Belum ada Boss Quest yang siap dilawan. "
                    + "Buat Boss Quest baru di Papan Quest terlebih dahulu.");
            empty.setId("battle-empty");
            empty.setWrapText(true);
            return List.of(intro, empty, backBtn);
        }

        VBox choices = new VBox(10);
        for (BossQuest boss : availableBosses) {
            int weakenPercent = (int) Math.round(boss.getSubTaskProgress() * MAX_WEAKENING_PERCENT);
            String label = "#" + boss.getId() + " — " + boss.getTitle()
                    + " (" + boss.getBossType().getDisplayName()
                    + ", melemah " + weakenPercent + "%)";
            Button choiceBtn = UiSupport.button(
                    label, "battle-start-quest-" + boss.getId(), () -> onStartBoss.accept(boss.getId()));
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

        return List.of(intro, scroll, backBtn);
    }
}
