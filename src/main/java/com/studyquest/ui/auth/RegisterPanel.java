package com.studyquest.ui.auth;

import java.util.concurrent.atomic.AtomicBoolean;
import com.studyquest.character.User;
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

public final class RegisterPanel implements Panel {
    static final String GENERIC_REGISTER_ERROR = "Pendaftaran tidak dapat diproses. Periksa kembali data akun.";
    private final GameController controller;
    private final Router router;
    private final TextField username = new TextField();
    private final PasswordField password = new PasswordField();
    private final PasswordField confirm = new PasswordField();
    private final Label status = new Label();
    private final VBox usernameField;
    private final VBox passwordField;
    private final VBox confirmField;
    private final VBox generalStatusSlot = new VBox();
    private final VBox form = UiSupport.accountForm(460);
    private final StackPane view = new StackPane(form);
    private final AtomicBoolean submitEnterHeld = new AtomicBoolean();

    public RegisterPanel(GameController controller, Router router) {
        this.controller = controller;
        this.router = router;
        username.setId("register-username");
        password.setId("register-password");
        confirm.setId("register-confirm");
        status.setId("register-status");
        status.getStyleClass().add("account-status");
        status.setWrapText(true);

        username.textProperty().addListener((obs, oldVal, newVal) -> UiSupport.clearErrorIfPresent(status));
        password.textProperty().addListener((obs, oldVal, newVal) -> UiSupport.clearErrorIfPresent(status));
        confirm.textProperty().addListener((obs, oldVal, newVal) -> UiSupport.clearErrorIfPresent(status));

        Button submitButton = UiSupport.button("Buat akun", "register-submit", this::submit);
        Button backButton = UiSupport.secondaryButton("Kembali ke login", "register-back", () -> router.show("S01"));
        submitButton.setMaxWidth(Double.MAX_VALUE);
        backButton.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(submitButton, Priority.ALWAYS);
        HBox.setHgrow(backButton, Priority.ALWAYS);

        UiSupport.installSingleFireEnter(confirm, form, submitButton, submitEnterHeld);
        UiSupport.installSingleFireEnter(submitButton, form, submitButton, submitEnterHeld);

        VBox header = new VBox(4, UiSupport.title("Daftar akun"),
                UiSupport.subtitle("Buat catatan akun lokal baru untuk memulai."));
        header.getStyleClass().add("account-header");

        usernameField = UiSupport.fieldWithHint("Username", username,
                "3–20 huruf, angka, atau garis bawah (_).");
        passwordField = UiSupport.fieldWithHint("Password", password,
                "Minimal 6 karakter.");
        confirmField = UiSupport.field("Konfirmasi password", confirm);
        UiSupport.placeStatus(status, generalStatusSlot);

        HBox actions = new HBox(12, submitButton, backButton);
        actions.getStyleClass().add("account-actions");

        form.getChildren().addAll(
                header,
                usernameField,
                passwordField,
                confirmField,
                generalStatusSlot,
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
        String enteredConfirm = confirm.getText();

        try {
            User.normalizeUsername(enteredUsername);
        } catch (IllegalArgumentException exception) {
            UiSupport.placeStatus(status, usernameField);
            UiSupport.showError(status, exception.getMessage());
            return;
        }
        if (enteredPassword == null || enteredPassword.length() < 6) {
            UiSupport.placeStatus(status, passwordField);
            UiSupport.showError(status, "Password minimal 6 karakter.");
            return;
        }
        if (!enteredPassword.equals(enteredConfirm)) {
            UiSupport.placeStatus(status, confirmField);
            UiSupport.showError(status, "Konfirmasi password belum sama.");
            return;
        }

        UiSupport.placeStatus(status, generalStatusSlot);
        UiSupport.run(form, status, () -> controller.register(enteredUsername, enteredPassword), () -> {
            UiSupport.clearPasswords(form);
            router.show("S03");
        }, RegisterPanel::formatRegisterError);
    }

    private static String formatRegisterError(Throwable error) {
        if (error instanceof IllegalArgumentException) {
            return GENERIC_REGISTER_ERROR;
        }
        String message = error == null ? null : error.getMessage();
        return message == null ? "" : message;
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        submitEnterHeld.set(false);
        UiSupport.clearPasswords(form);
        UiSupport.placeStatus(status, generalStatusSlot);
        UiSupport.clearStatus(status);
        UiSupport.focus(username);
    }
}
