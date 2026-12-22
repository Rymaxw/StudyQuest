package com.studyquest.ui.auth;

import java.util.concurrent.atomic.AtomicBoolean;
import com.studyquest.system.GameController;
import com.studyquest.ui.Panel;
import com.studyquest.ui.Router;
import com.studyquest.ui.common.SceneBackdrop;
import com.studyquest.ui.common.UiSupport;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public final class LoginPanel implements Panel {
    private static final String LOGIN_ERROR_TEXT = "Username atau password salah";
    private final GameController controller;
    private final Router router;
    private final TextField username = new TextField();
    private final PasswordField password = new PasswordField();
    private final Label status = new Label();
    private final VBox form = UiSupport.accountForm(460);
    private final StackPane view = new StackPane(form);
    private final AtomicBoolean submitEnterHeld = new AtomicBoolean();

    public LoginPanel(GameController controller, Router router) {
        this.controller = controller;
        this.router = router;
        username.setId("login-username");
        password.setId("login-password");
        status.setId("login-status");
        status.getStyleClass().add("account-status");
        status.setWrapText(true);

        Button submitButton = UiSupport.button("Masuk", "login-submit", this::submit);
        Button registerButton = UiSupport.secondaryButton("Daftar akun", "login-register", () -> router.show("S02"));
        submitButton.setMaxWidth(Double.MAX_VALUE);
        registerButton.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(submitButton, Priority.ALWAYS);
        HBox.setHgrow(registerButton, Priority.ALWAYS);

        username.textProperty().addListener((obs, oldVal, newVal) -> UiSupport.clearErrorIfPresent(status));
        password.textProperty().addListener((obs, oldVal, newVal) -> UiSupport.clearErrorIfPresent(status));
        username.setOnAction(event -> submit());
        password.setOnAction(event -> submit());

        UiSupport.installSingleFireEnter(username, form, submitButton, submitEnterHeld);
        UiSupport.installSingleFireEnter(password, form, submitButton, submitEnterHeld);
        UiSupport.installSingleFireEnter(submitButton, form, submitButton, submitEnterHeld);

        VBox header = new VBox(4, UiSupport.title("StudyQuest"),
                UiSupport.subtitle("Masuk ke jurnal petualanganmu."));
        header.getStyleClass().add("account-header");

        HBox actions = new HBox(12, submitButton, registerButton);
        actions.getStyleClass().add("account-actions");

        form.getChildren().addAll(
                header,
                UiSupport.field("Username", username),
                UiSupport.field("Password", password),
                status,
                actions);
        view.setAlignment(Pos.CENTER);
        view.getStyleClass().add("scene-account");
        SceneBackdrop.install(view, SceneBackdrop.Art.ACADEMY);
    }

    private void submit() {
        if (form.isDisable()) {
            return;
        }
        String enteredUsername = username.getText();
        String enteredPassword = password.getText();
        UiSupport.run(form, status, () -> controller.login(enteredUsername, enteredPassword), () -> {
            password.clear();
            router.show(controller.getState().getUser().getCharacter() == null ? "S03" : "S04");
            if (controller.getState().isRecoveredFromBackup()) {
                router.inform("Data dipulihkan", "Data utama tidak dapat dibaca. Cadangan berhasil dimuat.");
            }
        }, LoginPanel::formatLoginError);
    }

    static String formatLoginError(Throwable error) {
        String message = error == null ? null : error.getMessage();
        if (error instanceof IllegalArgumentException
                && ("Username atau password salah.".equals(message)
                        || LOGIN_ERROR_TEXT.equals(message))) {
            return LOGIN_ERROR_TEXT;
        }
        return message == null ? "" : message;
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        submitEnterHeld.set(false);
        password.clear();
        UiSupport.clearStatus(status);
        UiSupport.focus(username);
    }
}
