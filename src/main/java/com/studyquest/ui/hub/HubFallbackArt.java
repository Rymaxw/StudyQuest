package com.studyquest.ui.hub;

import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

/** Renderer fallback pixel art prosedural untuk lantai ruangan dan ikon objek Markas 2D saat aset belum tersedia. */
final class HubFallbackArt {
    private HubFallbackArt() {
    }

    static Pane createRoomBackdrop(boolean artReady, double roomWidth, double roomHeight) {
        Pane floor = new Pane();
        floor.setId("hub-room-backdrop");
        floor.setMouseTransparent(true);
        floor.setFocusTraversable(false);
        floor.setManaged(false);
        if (artReady) {
            floor.resizeRelocate(0, 0, roomWidth, roomHeight);
            return floor;
        }

        double border = 8;
        double innerW = roomWidth - border * 2;
        double innerH = roomHeight - border * 2;
        floor.resizeRelocate(border, border, innerW, innerH);

        Color plankLight = Color.web("#d4b483");
        Color plankBase = Color.web("#cca874");
        Color seam = Color.web("#b9925e");
        Color runnerBorder = Color.web("#b38a58");
        Color runnerFill = Color.web("#d8bd91");

        double plankHeight = 32;
        int rows = (int) Math.ceil(innerH / plankHeight);
        for (int row = 0; row < rows; row++) {
            double y = row * plankHeight;
            double h = Math.min(plankHeight, innerH - y);
            Rectangle plank = new Rectangle(0, y, innerW, h);
            plank.setFill((row % 2 == 0) ? plankLight : plankBase);
            floor.getChildren().add(plank);

            Rectangle hSeam = new Rectangle(0, y, innerW, 1);
            hSeam.setFill(seam);
            floor.getChildren().add(hSeam);

            double offset = (row % 2 == 0) ? 0 : 72;
            for (double x = offset; x < innerW; x += 144) {
                Rectangle vSeam = new Rectangle(x, y, 1, h);
                vSeam.setFill(seam);
                floor.getChildren().add(vSeam);
            }
        }

        floor.getChildren().addAll(
                pixel(0, 0, innerW, 10, "#9c7850"),
                pixel(0, innerH - 10, innerW, 10, "#9c7850"));

        Rectangle runnerOuter = new Rectangle(56, 170, innerW - 112, 124);
        runnerOuter.setFill(runnerBorder);
        Rectangle runnerInner = new Rectangle(62, 176, innerW - 124, 112);
        runnerInner.setFill(runnerFill);
        floor.getChildren().addAll(runnerOuter, runnerInner);

        return floor;
    }

    static Node createObjectIcon(String destination) {
        Pane icon = new Pane();
        icon.setMinSize(26, 26);
        icon.setPrefSize(26, 26);
        icon.setMaxSize(26, 26);
        icon.setMouseTransparent(true);
        icon.setFocusTraversable(false);
        icon.getStyleClass().add("room-object-icon");

        switch (destination) {
            case "S05" -> icon.getChildren().addAll(
                    pixel(2, 4, 22, 18, "#6c5037"),
                    pixel(4, 6, 18, 14, "#e6cfa8"),
                    pixel(6, 8, 6, 7, "#fff8e8"),
                    pixel(14, 9, 6, 8, "#fff8e8"),
                    pixel(8, 7, 2, 2, "#a04b17"),
                    pixel(16, 8, 2, 2, "#245a50"));
            case "S08" -> icon.getChildren().addAll(
                    pixel(2, 6, 22, 16, "#6c5037"),
                    pixel(2, 12, 22, 2, "#30251c"),
                    pixel(4, 8, 18, 4, "#8a6747"),
                    pixel(11, 11, 4, 5, "#c99738"),
                    pixel(12, 13, 2, 2, "#30251c"));
            case "S09" -> icon.getChildren().addAll(
                    pixel(2, 4, 22, 6, "#245a50"),
                    pixel(6, 4, 4, 6, "#fff8e8"),
                    pixel(16, 4, 4, 6, "#fff8e8"),
                    pixel(4, 10, 2, 12, "#6c5037"),
                    pixel(20, 10, 2, 12, "#6c5037"),
                    pixel(4, 16, 18, 6, "#8a6747"));
            case "S10" -> icon.getChildren().addAll(
                    pixel(3, 4, 20, 20, "#5e5750"),
                    pixel(6, 7, 14, 17, "#30251c"),
                    pixel(8, 5, 10, 4, "#5e5750"),
                    pixel(9, 10, 8, 14, "#a04b17"),
                    pixel(11, 12, 4, 12, "#d9822b"));
            case "S11" -> icon.getChildren().addAll(
                    pixel(3, 18, 20, 4, "#6c5037"),
                    pixel(8, 5, 10, 7, "#c99738"),
                    pixel(6, 6, 2, 4, "#c99738"),
                    pixel(18, 6, 2, 4, "#c99738"),
                    pixel(11, 12, 4, 4, "#b38128"),
                    pixel(9, 16, 8, 2, "#8a6747"));
            case "S12" -> icon.getChildren().addAll(
                    pixel(2, 14, 22, 4, "#6c5037"),
                    pixel(4, 18, 3, 6, "#6c5037"),
                    pixel(19, 18, 3, 6, "#6c5037"),
                    pixel(5, 7, 7, 7, "#fff8e8"),
                    pixel(14, 7, 7, 7, "#fff8e8"),
                    pixel(12, 8, 2, 6, "#245a50"),
                    pixel(6, 9, 5, 1, "#6c5037"),
                    pixel(15, 9, 5, 1, "#6c5037"));
            default -> icon.getChildren().add(pixel(5, 5, 16, 16, "#6c5037"));
        }
        return icon;
    }

    private static Rectangle pixel(double x, double y, double w, double h, String hex) {
        Rectangle r = new Rectangle(x, y, w, h);
        r.setFill(Color.web(hex));
        return r;
    }
}
