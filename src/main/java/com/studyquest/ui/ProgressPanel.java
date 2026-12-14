package com.studyquest.ui;

import com.studyquest.system.GameController;
import java.util.Objects;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Bingkai S11 dan S12. Data akun dibaca saat refresh karena panel dipakai ulang. */
abstract class ProgressPanel implements Panel {
    protected final GameController controller;
    protected final VBox sheet = new VBox(18);
    protected final Label summary = label("", "summary");
    private final StackPane view = new StackPane(sheet);

    ProgressPanel(GameController controller, Router router, String title, String id) {
        this.controller = Objects.requireNonNull(controller);
        view.getStyleClass().add("study-progress");
        view.getStylesheets().add(Objects.requireNonNull(
                getClass().getResource("/styles/study-progress.css")).toExternalForm());
        sheet.getStyleClass().add("paper");

        var back = UiSupport.button("Kembali ke markas", id + "-back", router::backToHub);
        back.setDefaultButton(true);
        back.setCancelButton(true);
        summary.setId(id + "-summary");
        summary.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(summary, Priority.ALWAYS);
        HBox header = new HBox(20, UiSupport.title(title), summary, back);
        header.getStyleClass().add("panel-heading");
        sheet.getChildren().add(header);
    }

    protected static Label label(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        label.setWrapText(true);
        return label;
    }

    protected static GridPane columns(int count) {
        GridPane grid = new GridPane(16, 12);
        for (int i = 0; i < count; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(100.0 / count);
            grid.getColumnConstraints().add(column);
        }
        return grid;
    }

    @Override
    public final Parent getView() {
        return view;
    }
}
