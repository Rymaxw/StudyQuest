package com.studyquest.ui.common;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public final class UiSupport {
    static final String ACCOUNT_FORM_CLASS = "account-form";
    static final String ACCOUNT_ERROR_CLASS = "account-error";

    private UiSupport() {}

    public static Label title(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("title");
        label.setWrapText(true);
        return label;
    }

    public static Label subtitle(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("account-subtitle");
        label.setWrapText(true);
        return label;
    }

    static Label fieldHint(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("account-hint");
        label.setWrapText(true);
        return label;
    }

    public static VBox field(String text, TextField input) {
        Label label = new Label(text);
        label.getStyleClass().add("field-label");
        label.setLabelFor(input);
        input.setAccessibleText(text);
        input.setMaxWidth(Double.MAX_VALUE);
        return new VBox(6, label, input);
    }

    public static VBox fieldWithHint(String text, TextField input, String hint) {
        VBox box = field(text, input);
        box.getChildren().add(fieldHint(hint));
        return box;
    }

    public static VBox form() {
        VBox form = new VBox(14);
        form.setMaxWidth(480);
        form.getStyleClass().add("paper");
        return form;
    }

    public static VBox accountForm(double maxWidth) {
        VBox form = form();
        form.setMaxWidth(maxWidth);
        form.setMaxHeight(Region.USE_PREF_SIZE);
        form.getStyleClass().add(ACCOUNT_FORM_CLASS);
        return form;
    }

    public static Button button(String text, String id, Runnable action) {
        Button button = new Button(text);
        button.setId(id);
        button.setOnAction(event -> action.run());
        return button;
    }

    public static Button secondaryButton(String text, String id, Runnable action) {
        Button button = button(text, id, action);
        button.getStyleClass().add("secondary-button");
        return button;
    }

    public static void placeStatus(Label status, VBox targetSlot) {
        if (status.getParent() instanceof VBox previousParent && previousParent != targetSlot) {
            previousParent.getChildren().remove(status);
        }
        if (!targetSlot.getChildren().contains(status)) {
            targetSlot.getChildren().add(status);
        }
    }

    public static void installSingleFireEnter(Node target, VBox form, Button submitButton, AtomicBoolean enterHeld) {
        target.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (isPlainEnter(event)) {
                event.consume();
                if (!enterHeld.get() && !form.isDisable() && !submitButton.isDisabled()) {
                    enterHeld.set(true);
                    submitButton.fire();
                }
            }
        });
        target.addEventFilter(KeyEvent.KEY_RELEASED, event -> {
            if (event.getCode() == KeyCode.ENTER) {
                enterHeld.set(false);
                if (isPlainEnter(event)) {
                    event.consume();
                }
            }
        });
        target.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (!isFocused && !form.isDisable()) {
                enterHeld.set(false);
            }
        });
    }

    public static boolean isPlainEnter(KeyEvent event) {
        return event.getCode() == KeyCode.ENTER
                && !event.isShiftDown()
                && !event.isControlDown()
                && !event.isAltDown()
                && !event.isMetaDown()
                && !event.isShortcutDown();
    }

    public static void showError(Label status, String message) {
        if (!status.getStyleClass().contains(ACCOUNT_ERROR_CLASS)) {
            status.getStyleClass().add(ACCOUNT_ERROR_CLASS);
        }
        status.setGraphic(null);
        status.setText(message == null ? "" : message);
    }

    public static void clearStatus(Label status) {
        status.getStyleClass().remove(ACCOUNT_ERROR_CLASS);
        status.setGraphic(null);
        status.setText("");
    }

    public static void clearErrorIfPresent(Label status) {
        if (status.getStyleClass().contains(ACCOUNT_ERROR_CLASS)) {
            clearStatus(status);
        }
    }

    public static void run(VBox form, Label status, Runnable operation, Runnable success) {
        run(form, status, operation, success, error -> error == null ? "" : error.getMessage());
    }

    public static void run(VBox form, Label status, Runnable operation, Runnable success,
            Function<Throwable, String> errorFormatter) {
        form.setDisable(true);
        status.getStyleClass().remove(ACCOUNT_ERROR_CLASS);
        status.setGraphic(null);
        status.setText("Memproses...");
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                operation.run();
                return null;
            }
        };
        task.setOnSucceeded(event -> {
            form.setDisable(false);
            clearStatus(status);
            success.run();
        });
        task.setOnFailed(event -> {
            form.setDisable(false);
            showError(status, errorFormatter.apply(task.getException()));
        });
        Thread thread = new Thread(task, "studyquest-account");
        thread.setDaemon(true);
        thread.start();
    }

    public static void clearPasswords(VBox form) {
        form.lookupAll(".password-field").forEach(node -> ((PasswordField) node).clear());
    }

    public static void focus(TextField field) {
        Platform.runLater(field::requestFocus);
    }
}
