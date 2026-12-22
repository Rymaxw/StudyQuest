package com.studyquest.ui.quest;

import java.util.List;
import com.studyquest.quest.Quest;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Dialog;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Window;

/** Helper viewport, ukuran dialog, dan auto-scroll fokus untuk QuestFormDialog (S07). */
final class QuestDialogViewport {
    static final double MAX_DIALOG_HEIGHT_CAP = 640;
    private static final double SCREEN_HEIGHT_MARGIN = 80;
    private static final double DIALOG_CHROME_RESERVE = 170;
    private static final double MIN_VIEWPORT_HEIGHT = 240;

    private QuestDialogViewport() {
    }

    static double resolveMaxDialogHeight(Window owner) {
        Screen screen = Screen.getPrimary();
        if (owner != null && owner.isShowing()) {
            List<Screen> screens = Screen.getScreensForRectangle(
                    owner.getX(), owner.getY(),
                    Math.max(1, owner.getWidth()), Math.max(1, owner.getHeight()));
            if (!screens.isEmpty()) {
                screen = screens.getFirst();
            }
        }
        double visualHeight = screen != null ? screen.getVisualBounds().getHeight() : 720.0;
        return Math.min(MAX_DIALOG_HEIGHT_CAP, Math.max(460.0, visualHeight - SCREEN_HEIGHT_MARGIN));
    }

    static double clampMaxDialogHeight(double maxDialogHeight) {
        return Math.min(MAX_DIALOG_HEIGHT_CAP, Math.max(460.0, maxDialogHeight));
    }

    static double maxViewportHeight(double safeMaxDialogHeight) {
        return Math.max(MIN_VIEWPORT_HEIGHT, safeMaxDialogHeight - DIALOG_CHROME_RESERVE);
    }

    static ScrollPane buildScrollPane(VBox content, double contentWidth, double maxViewportHeight) {
        ScrollPane scrollPane = new ScrollPane(content);
        scrollPane.setId("quest-form-scroll");
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollPane.setFocusTraversable(false);
        scrollPane.setPrefWidth(contentWidth + 24);
        scrollPane.setMaxHeight(maxViewportHeight);
        return scrollPane;
    }

    static void resizeDialogToContent(
            Dialog<Quest> dialog,
            ScrollPane scrollPane,
            VBox content,
            double contentWidth,
            double safeMaxDialogHeight,
            double maxViewportHeight
    ) {
        content.applyCss();
        content.layout();
        double prefContentH = content.prefHeight(contentWidth);
        double viewportH = Math.min(maxViewportHeight, Math.max(MIN_VIEWPORT_HEIGHT, prefContentH + 8));
        scrollPane.setPrefViewportHeight(viewportH);
        scrollPane.setMaxHeight(maxViewportHeight);
        if (dialog.getDialogPane().getScene() != null
                && dialog.getDialogPane().getScene().getWindow() != null) {
            dialog.getDialogPane().applyCss();
            dialog.getDialogPane().layout();
            Window window = dialog.getDialogPane().getScene().getWindow();
            window.sizeToScene();
            if (window.getHeight() > safeMaxDialogHeight) {
                window.setHeight(safeMaxDialogHeight);
            }
        }
    }

    static void installFocusAutoScroll(Dialog<Quest> dialog, ScrollPane scrollPane, VBox content) {
        ChangeListener<Node> focusOwnerListener = (obs, prevOwner, nextOwner) -> {
            if (nextOwner != null && isDescendantOf(nextOwner, content)) {
                scrollNodeIntoView(scrollPane, content, nextOwner);
            }
        };
        Scene initialScene = dialog.getDialogPane().getScene();
        if (initialScene != null) {
            initialScene.focusOwnerProperty().addListener(focusOwnerListener);
        }
        dialog.getDialogPane().sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (oldScene != null) {
                oldScene.focusOwnerProperty().removeListener(focusOwnerListener);
            }
            if (newScene != null) {
                newScene.focusOwnerProperty().addListener(focusOwnerListener);
            }
        });
    }

    private static boolean isDescendantOf(Node node, Node ancestor) {
        Node current = node;
        while (current != null) {
            if (current == ancestor) {
                return true;
            }
            current = current.getParent();
        }
        return false;
    }

    private static void scrollNodeIntoView(ScrollPane scrollPane, VBox content, Node node) {
        scrollPane.applyCss();
        scrollPane.layout();
        double contentHeight = content.getBoundsInLocal().getHeight();
        double viewportHeight = scrollPane.getViewportBounds().getHeight();
        if (contentHeight <= viewportHeight || viewportHeight <= 0) {
            return;
        }
        Bounds nodeBounds = content.sceneToLocal(node.localToScene(node.getBoundsInLocal()));
        if (nodeBounds == null) {
            return;
        }
        double scrollableRange = contentHeight - viewportHeight;
        double currentTop = scrollPane.getVvalue() * scrollableRange;
        double currentBottom = currentTop + viewportHeight;
        if (nodeBounds.getMinY() < currentTop) {
            scrollPane.setVvalue(Math.max(0.0, (nodeBounds.getMinY() - 8) / scrollableRange));
        } else if (nodeBounds.getMaxY() > currentBottom) {
            scrollPane.setVvalue(Math.min(1.0, (nodeBounds.getMaxY() + 8 - viewportHeight) / scrollableRange));
        }
    }
}
