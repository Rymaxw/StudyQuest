package com.studyquest.ui.progress;

import com.studyquest.system.GameController;
import com.studyquest.system.StudyStats;
import com.studyquest.ui.Router;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** S12, dibuka dari Meja Belajar. */
public final class StatsPanel extends ProgressPanel {
    private static final Locale INDONESIAN = Locale.forLanguageTag("id-ID");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", INDONESIAN);
    private final NumberFormat quantity = NumberFormat.getIntegerInstance(INDONESIAN);
    private final Label completed = metric("completed");
    private final Label failed = label("", "metric-detail");
    private final Label rate = metric("rate");
    private final Label streak = metric("streak");
    private final Label record = label("", "metric-detail");
    private final Label xp = metric("xp");
    private final Label today = label("", "metric-detail");
    private final Label weekTotal = label("", "week-total");
    private final NumberAxis xpAxis = new NumberAxis();
    private final BarChart<String, Number> chart = new BarChart<>(new CategoryAxis(), xpAxis);

    public StatsPanel(GameController controller, Router router) {
        super(controller, router, "Statistik Belajar", "stats");
        var metrics = columns(4);
        metrics.add(tile("Quest selesai", completed, failed), 0, 0);
        metrics.add(tile("Persentase selesai", rate, label("Dari quest selesai dan gagal", "metric-detail")), 1, 0);
        metrics.add(tile("Streak saat ini", streak, record), 2, 0);
        metrics.add(tile("Total XP diperoleh", xp, today), 3, 0);

        var title = label("XP dari quest dan klaim boss selama 7 hari terakhir", "badge-title");
        title.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(title, Priority.ALWAYS);
        chart.setId("weekly-xp");
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setVerticalGridLinesVisible(false);
        chart.setCategoryGap(48);
        xpAxis.setAutoRanging(false);
        xpAxis.setLowerBound(0);
        xpAxis.setMinorTickVisible(false);
        VBox.setVgrow(chart, Priority.ALWAYS);
        sheet.getChildren().addAll(metrics, new HBox(16, title, weekTotal), chart);
    }

    private static Label metric(String id) {
        var value = label("", "metric-value");
        value.setId("stats-" + id);
        return value;
    }

    private static VBox tile(String title, Label value, Label detail) {
        var box = new VBox(6, label(title, "metric-title"), value, detail);
        box.getStyleClass().add("metric");
        return box;
    }

    @Override
    public void refresh() {
        StudyStats stats = controller.getStats();
        summary.setText(quantity.format(stats.getBossesDefeated()) + " boss dikalahkan");
        completed.setText(quantity.format(stats.getTotalCompleted()));
        failed.setText(quantity.format(stats.getTotalFailed()) + " quest gagal");
        boolean hasResults = stats.getTotalCompleted() > 0 || stats.getTotalFailed() > 0;
        var percent = NumberFormat.getPercentInstance(INDONESIAN);
        percent.setMaximumFractionDigits(1);
        rate.setText(hasResults ? percent.format(stats.getCompletionRate()) : "Belum ada");
        streak.setText(quantity.format(stats.getCurrentStreak()) + " tugas");
        record.setText("Rekor " + quantity.format(stats.getLongestStreak()) + " tugas tepat waktu");
        xp.setText(quantity.format(stats.getTotalXpEarned()));
        updateChart(stats);
    }

    private void updateChart(StudyStats stats) {
        var series = new XYChart.Series<String, Number>();
        int total = 0;
        int max = 0;
        for (var entry : stats.getWeeklySummary(controller.currentDate()).entrySet()) {
            int earned = entry.getValue();
            total += earned;
            max = Math.max(max, earned);
            String caption = DAY.format(entry.getKey()) + "\n" + quantity.format(earned) + " XP";
            series.getData().add(new XYChart.Data<>(caption, earned));
        }
        int last = series.getData().getLast().getYValue().intValue();
        today.setText("Hari ini " + quantity.format(last) + " XP");
        weekTotal.setText(total == 0 ? "Belum ada XP dalam 7 hari ini" : "Total " + quantity.format(total) + " XP");
        chart.setAccessibleText("XP dari quest dan klaim boss per hari, " + weekTotal.getText());
        double tick = Math.max(1, Math.ceil(max / 5.0));
        xpAxis.setTickUnit(tick);
        xpAxis.setUpperBound(tick * 5);
        chart.getData().clear();
        chart.getData().add(series);
    }
}
