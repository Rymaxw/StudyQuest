package com.studyquest.ui.progress;

import com.studyquest.system.Achievement;
import com.studyquest.system.GameController;
import com.studyquest.system.StudyStats;
import com.studyquest.ui.Router;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

/** S11, dibuka dari Rak Prestasi. */
public final class AchievementPanel extends ProgressPanel {
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("d MMM uuuu", Locale.forLanguageTag("id-ID"));
    private static final int COLUMNS = 2;
    private final GridPane cards = columns(COLUMNS);

    public AchievementPanel(GameController controller, Router router) {
        super(controller, router, "Rak Prestasi", "achievement");
        ScrollPane scroller = new ScrollPane(cards);
        scroller.setFitToWidth(true);
        scroller.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroller.setAccessibleText("Daftar pencapaian dan progres");
        VBox.setVgrow(scroller, Priority.ALWAYS);
        sheet.getChildren().add(scroller);
    }

    @Override
    public void refresh() {
        var achievements = controller.getAchievements();
        StudyStats stats = controller.getStats();
        long unlocked = achievements.stream().filter(Achievement::isUnlocked).count();
        summary.setText(unlocked + " dari " + achievements.size() + " terbuka");
        cards.getChildren().clear();
        for (int i = 0; i < achievements.size(); i++) {
            cards.add(card(achievements.get(i), stats), i % COLUMNS, i / COLUMNS);
        }
    }

    private HBox card(Achievement achievement, StudyStats stats) {
        boolean earned = achievement.isUnlocked();
        String status = earned ? "Terbuka · " + DATE.format(achievement.getUnlockedDate()) : "Terkunci";
        var title = label(achievement.getTitle(), "badge-title");
        title.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(title, Priority.ALWAYS);
        var heading = new HBox(8, title, label(status, "badge-status"));

        String count = achievement.getProgressCount(stats) + " / " + achievement.getTarget();
        ProgressBar bar = new ProgressBar(achievement.getProgress(stats));
        bar.setAccessibleText(achievement.getTitle() + ", " + count);
        bar.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(bar, Priority.ALWAYS);
        var progress = new HBox(12, bar, label(count, "badge-count"));
        progress.getStyleClass().add("badge-progress");
        var text = new VBox(6, heading, label(achievement.getDescription(), "badge-description"), progress);
        HBox.setHgrow(text, Priority.ALWAYS);

        var card = new HBox(16, icon(earned), text);
        card.setId("achievement-" + achievement.getId());
        card.getStyleClass().addAll("badge", earned ? "earned" : "locked");
        return card;
    }

    private StackPane icon(boolean earned) {
        // Medali dan gembok berpola piksel. Teks status tetap tersedia di samping ikon.
        SVGPath shape = new SVGPath();
        shape.setContent(earned
                ? "M2 0H10V4H14V8H18V4H22V0H30V6H26V10H22V12H26V16H30V28H26V32H6V28H2V16H6V12H10V10H6V6H2Z "
                  + "M14 14V18H8V22H12V28H16V24H20V28H22V22H26V18H18V14Z"
                : "M6 12V4H10V0H22V4H26V12H30V32H2V12Z M10 12H22V6H10Z M13 18V23H15V27H17V23H19V18Z");
        shape.setFillRule(javafx.scene.shape.FillRule.EVEN_ODD);
        return new StackPane(shape);
    }
}
