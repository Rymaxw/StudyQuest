package com.studyquest.ui.auth;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import com.studyquest.MainApp;
import com.studyquest.system.DataRepository;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Router;

class AccountFormValidationIT {
    private static final Color EXPECTED_ERROR_RED = Color.web("#9b1c1c");

    @TempDir Path folder;

    @BeforeAll
    static void startFx() {
        Platform.startup(() -> Platform.setImplicitExit(false));
    }

    @AfterAll
    static void stopFx() throws Exception {
        fx(() -> {
            new ArrayList<>(Window.getWindows()).forEach(Window::hide);
            return null;
        });
        Platform.exit();
    }

    @Test
    void s01ClickAndEnterFromUsernamePasswordAndFocusedButtonSubmitOnceWithExactRedError() throws Exception {
        CountingRepository repo = new CountingRepository(folder);
        GameController setup = new GameController(repo);
        setup.register("validuser", "secret123");
        setup.createCharacter("Warrior", "MaxHero");
        setup.logout();

        GameController controller = new GameController(repo);
        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.show("S01");
                stage.show();
                root.applyCss();
                root.layout();
                return r;
            });

            int existsBefore = repo.existsCalls.get();
            fx(() -> {
                ((TextField) root.lookup("#login-username")).setText("tidakada");
                ((PasswordField) root.lookup("#login-password")).setText("secret123");
                ((Button) root.lookup("#login-submit")).fire();
                return null;
            });
            awaitErrorStatus(root, "#login-status");
            assertEquals(existsBefore + 1, repo.existsCalls.get());
            assertExactPlainRedLoginError(root);

            fx(() -> {
                ((TextField) root.lookup("#login-username")).setText("validuser");
                return null;
            });
            assertStatusCleared(root, "#login-status");

            int loadsBeforeUsernameEnter = repo.loadCalls.get();
            fx(() -> {
                ((PasswordField) root.lookup("#login-password")).setText("salah123");
                Event.fireEvent(root.lookup("#login-username"), new ActionEvent());
                return null;
            });
            awaitErrorStatus(root, "#login-status");
            assertEquals(loadsBeforeUsernameEnter + 1, repo.loadCalls.get());
            assertExactPlainRedLoginError(root);

            fx(() -> {
                ((PasswordField) root.lookup("#login-password")).setText("salah456");
                return null;
            });
            assertStatusCleared(root, "#login-status");

            int loadsBeforePasswordEnter = repo.loadCalls.get();
            fx(() -> {
                Event.fireEvent(root.lookup("#login-password"), new ActionEvent());
                return null;
            });
            awaitErrorStatus(root, "#login-status");
            assertEquals(loadsBeforePasswordEnter + 1, repo.loadCalls.get());
            assertExactPlainRedLoginError(root);

            int loadsBeforeButtonEnter = repo.loadCalls.get();
            fx(() -> {
                Button submit = (Button) root.lookup("#login-submit");
                submit.requestFocus();
                Event.fireEvent(submit, new KeyEvent(KeyEvent.KEY_PRESSED, "\r", "\r", KeyCode.ENTER,
                        false, false, false, false));
                Event.fireEvent(submit, new KeyEvent(KeyEvent.KEY_PRESSED, "\r", "\r", KeyCode.ENTER,
                        false, false, false, false));
                Event.fireEvent(submit, new KeyEvent(KeyEvent.KEY_PRESSED, "\r", "\r", KeyCode.ENTER,
                        false, false, false, false));
                Event.fireEvent(submit, new KeyEvent(KeyEvent.KEY_RELEASED, "\r", "\r", KeyCode.ENTER,
                        false, false, false, false));
                return null;
            });
            awaitErrorStatus(root, "#login-status");
            assertEquals(loadsBeforeButtonEnter + 1, repo.loadCalls.get(),
                    "Tahan Enter pada tombol Masuk terfokus harus mengirim tepat 1 kali");
            assertExactPlainRedLoginError(root);

            repo.failNextLoad = true;
            fx(() -> {
                ((PasswordField) root.lookup("#login-password")).setText("secret123");
                ((Button) root.lookup("#login-submit")).fire();
                return null;
            });
            awaitErrorStatus(root, "#login-status");
            fx(() -> {
                Label status = (Label) root.lookup("#login-status");
                root.applyCss();
                root.layout();
                assertEquals("Data akun gagal dimuat. Data lama tidak diubah.", status.getText());
                assertTrue(status.getStyleClass().contains("account-error"));
                assertEquals(EXPECTED_ERROR_RED, status.getTextFill());
                return null;
            });

            fx(() -> {
                ((Button) root.lookup("#login-register")).fire();
                return null;
            });
            assertEquals("S02", fx(router::getCurrentScreen));
            fx(() -> {
                ((Button) root.lookup("#register-back")).fire();
                return null;
            });
            assertEquals("S01", fx(router::getCurrentScreen));
            assertStatusCleared(root, "#login-status");

            fx(() -> {
                ((TextField) root.lookup("#login-username")).setText("validuser");
                ((PasswordField) root.lookup("#login-password")).setText("secret123");
                Button submit = (Button) root.lookup("#login-submit");
                submit.requestFocus();
                Event.fireEvent(submit, new KeyEvent(KeyEvent.KEY_PRESSED, "\r", "\r", KeyCode.ENTER,
                        false, false, false, false));
                Event.fireEvent(submit, new KeyEvent(KeyEvent.KEY_RELEASED, "\r", "\r", KeyCode.ENTER,
                        false, false, false, false));
                return null;
            });
            await(() -> "S04".equals(router.getCurrentScreen()));
            assertNotNull(controller.getState());
            assertTrue(fx(() -> ((Label) root.lookup("#hub-hud")).getText()).contains("MaxHero"));
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void s02AndS03ShowConsistentRedValidationErrorsAndClearOnCorrectionThenSucceed() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.show("S02");
                stage.show();
                root.applyCss();
                root.layout();
                return r;
            });

            fx(() -> {
                ((TextField) root.lookup("#register-username")).setText("baru01");
                ((PasswordField) root.lookup("#register-password")).setText("secret123");
                ((PasswordField) root.lookup("#register-confirm")).setText("beda123");
                ((Button) root.lookup("#register-submit")).fire();
                root.applyCss();
                root.layout();
                Label status = (Label) root.lookup("#register-status");
                assertEquals("Konfirmasi password belum sama.", status.getText());
                assertTrue(status.getStyleClass().contains("account-error"));
                assertEquals(EXPECTED_ERROR_RED, status.getTextFill());
                return null;
            });
            fx(() -> {
                ((PasswordField) root.lookup("#register-confirm")).setText("secret123");
                return null;
            });
            assertStatusCleared(root, "#register-status");

            fx(() -> {
                ((PasswordField) root.lookup("#register-password")).setText("123");
                ((PasswordField) root.lookup("#register-confirm")).setText("123");
                ((Button) root.lookup("#register-submit")).fire();
                return null;
            });
            awaitErrorStatus(root, "#register-status");
            fx(() -> {
                root.applyCss();
                root.layout();
                Label status = (Label) root.lookup("#register-status");
                assertEquals("Password minimal 6 karakter.", status.getText());
                assertEquals(EXPECTED_ERROR_RED, status.getTextFill());
                return null;
            });
            fx(() -> {
                ((PasswordField) root.lookup("#register-password")).setText("secret123");
                return null;
            });
            assertStatusCleared(root, "#register-status");

            fx(() -> {
                ((PasswordField) root.lookup("#register-confirm")).setText("secret123");
                ((Button) root.lookup("#register-submit")).fire();
                return null;
            });
            await(() -> "S03".equals(router.getCurrentScreen()));

            fx(() -> {
                ((TextField) root.lookup("#character-name")).setText("x");
                ((Button) root.lookup("#character-submit")).fire();
                return null;
            });
            awaitErrorStatus(root, "#character-status");
            fx(() -> {
                root.applyCss();
                root.layout();
                Label status = (Label) root.lookup("#character-status");
                assertFalse(status.getText().isBlank());
                assertTrue(status.getStyleClass().contains("account-error"));
                assertEquals(EXPECTED_ERROR_RED, status.getTextFill());
                return null;
            });
            fx(() -> {
                ((TextField) root.lookup("#character-name")).setText("Arka");
                return null;
            });
            assertStatusCleared(root, "#character-status");

            fx(() -> {
                ((Button) root.lookup("#character-submit")).fire();
                return null;
            });
            await(() -> "S04".equals(router.getCurrentScreen()));
            assertTrue(fx(() -> ((Label) root.lookup("#hub-hud")).getText()).contains("Arka"));
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void s02ConfirmAndS03NameSupportSingleFireEnterWithAutoRepeatGuardValidationClickAndNavigation() throws Exception {
        CountingRepository repo = new CountingRepository(folder);
        GameController controller = new GameController(repo);
        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.show("S02");
                stage.show();
                root.applyCss();
                root.layout();
                return r;
            });

            fx(() -> {
                ((TextField) root.lookup("#register-username")).setText("enterreg");
                ((PasswordField) root.lookup("#register-password")).setText("secret123");
                PasswordField confirm = (PasswordField) root.lookup("#register-confirm");
                confirm.setText("beda123");
                pressEnterRepeatedly(confirm, 3);
                root.applyCss();
                root.layout();
                Label status = (Label) root.lookup("#register-status");
                assertEquals("Konfirmasi password belum sama.", status.getText());
                assertEquals(EXPECTED_ERROR_RED, status.getTextFill());
                return null;
            });
            assertEquals("S02", fx(router::getCurrentScreen));
            assertEquals(0, repo.saveCalls.get());

            fx(() -> {
                ((Button) root.lookup("#register-back")).fire();
                return null;
            });
            assertEquals("S01", fx(router::getCurrentScreen));
            fx(() -> {
                ((Button) root.lookup("#login-register")).fire();
                return null;
            });
            assertEquals("S02", fx(router::getCurrentScreen));

            int savesBeforeReg = repo.saveCalls.get();
            fx(() -> {
                ((TextField) root.lookup("#register-username")).setText("enterreg");
                ((PasswordField) root.lookup("#register-password")).setText("secret123");
                PasswordField confirm = (PasswordField) root.lookup("#register-confirm");
                confirm.setText("secret123");
                pressEnterRepeatedly(confirm, 3);
                return null;
            });
            await(() -> "S03".equals(router.getCurrentScreen()));
            assertEquals(savesBeforeReg + 1, repo.saveCalls.get(),
                    "Enter + auto-repeat pada konfirmasi S02 harus mendaftar tepat 1 kali");

            int savesBeforeInvalidChar = repo.saveCalls.get();
            fx(() -> {
                TextField nameField = (TextField) root.lookup("#character-name");
                nameField.setText("x");
                pressEnterRepeatedly(nameField, 3);
                return null;
            });
            awaitErrorStatus(root, "#character-status");
            assertEquals("S03", fx(router::getCurrentScreen));
            assertEquals(savesBeforeInvalidChar, repo.saveCalls.get());

            int savesBeforeValidChar = repo.saveCalls.get();
            fx(() -> {
                TextField nameField = (TextField) root.lookup("#character-name");
                nameField.setText("Nara");
                pressEnterRepeatedly(nameField, 3);
                return null;
            });
            await(() -> "S04".equals(router.getCurrentScreen()));
            assertEquals(savesBeforeValidChar + 1, repo.saveCalls.get(),
                    "Enter + auto-repeat pada nama karakter S03 harus menyimpan tepat 1 kali");
            assertTrue(fx(() -> ((Label) root.lookup("#hub-hud")).getText()).contains("Nara"));

            fx(() -> {
                controller.logout();
                controller.register("logout03", "secret123");
                router.show("S03");
                ((Button) root.lookup("#character-logout")).fire();
                return null;
            });
            await(() -> "S01".equals(router.getCurrentScreen()));
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void s02BoundariesSlotPlacementCaseInsensitiveDuplicateGenericErrorAndSaveFailureRetry() throws Exception {
        CountingRepository repo = new CountingRepository(folder);
        GameController setup = new GameController(repo);
        setup.register("existing_user", "secret123");
        setup.logout();

        GameController controller = new GameController(repo);
        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.show("S02");
                stage.show();
                root.applyCss();
                root.layout();
                return r;
            });

            int initialSaves = repo.saveCalls.get();

            for (String badUser : new String[]{"ab", "a".repeat(21), "ab cd", "user-name!"}) {
                fx(() -> {
                    TextField userField = (TextField) root.lookup("#register-username");
                    userField.setText(badUser);
                    ((PasswordField) root.lookup("#register-password")).setText("secret123");
                    ((PasswordField) root.lookup("#register-confirm")).setText("secret123");
                    ((Button) root.lookup("#register-submit")).fire();
                    root.applyCss();
                    root.layout();
                    Label status = (Label) root.lookup("#register-status");
                    assertSame(userField.getParent(), status.getParent(),
                            "Error username harus berada di slot field username untuk: " + badUser);
                    assertEquals(EXPECTED_ERROR_RED, status.getTextFill());
                    assertNull(status.getGraphic());
                    return null;
                });
            }
            assertEquals(initialSaves, repo.saveCalls.get());

            fx(() -> {
                ((TextField) root.lookup("#register-username")).setText("abc");
                PasswordField passField = (PasswordField) root.lookup("#register-password");
                passField.setText("12345");
                ((PasswordField) root.lookup("#register-confirm")).setText("12345");
                ((Button) root.lookup("#register-submit")).fire();
                root.applyCss();
                root.layout();
                Label status = (Label) root.lookup("#register-status");
                assertSame(passField.getParent(), status.getParent(),
                        "Error password < 6 harus berada di slot field password");
                assertEquals("Password minimal 6 karakter.", status.getText());
                assertEquals(EXPECTED_ERROR_RED, status.getTextFill());
                return null;
            });
            assertEquals(initialSaves, repo.saveCalls.get());

            fx(() -> {
                ((TextField) root.lookup("#register-username")).setText("EXISTING_USER");
                ((PasswordField) root.lookup("#register-password")).setText("secret123");
                ((PasswordField) root.lookup("#register-confirm")).setText("secret123");
                ((Button) root.lookup("#register-submit")).fire();
                return null;
            });
            awaitErrorStatus(root, "#register-status");
            fx(() -> {
                root.applyCss();
                root.layout();
                Label status = (Label) root.lookup("#register-status");
                TextField userField = (TextField) root.lookup("#register-username");
                assertNotSame(userField.getParent(), status.getParent(),
                        "Error duplikat generik harus berada di slot umum di bawah kelompok input");
                assertEquals(RegisterPanel.GENERIC_REGISTER_ERROR, status.getText());
                assertFalse(status.getText().toLowerCase(java.util.Locale.ROOT).contains("sudah dipakai"),
                        "Pesan registrasi duplikat tidak boleh mengungkap kepemilikan akun");
                assertEquals(EXPECTED_ERROR_RED, status.getTextFill());
                return null;
            });

            repo.failNextSave = true;
            String maxLenUser = "user_1234567890_abcd";
            fx(() -> {
                ((TextField) root.lookup("#register-username")).setText(maxLenUser);
                ((PasswordField) root.lookup("#register-password")).setText("123456");
                ((PasswordField) root.lookup("#register-confirm")).setText("123456");
                ((Button) root.lookup("#register-submit")).fire();
                return null;
            });
            awaitErrorStatus(root, "#register-status");
            fx(() -> {
                root.applyCss();
                root.layout();
                Label status = (Label) root.lookup("#register-status");
                assertEquals("Akun belum tersimpan. Coba lagi.", status.getText());
                assertEquals(EXPECTED_ERROR_RED, status.getTextFill());
                ((Button) root.lookup("#register-submit")).fire();
                return null;
            });
            await(() -> "S03".equals(router.getCurrentScreen()));
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void s03PreviewParityBoundariesMissingClassAndEnterHoldLongerThanTask() throws Exception {
        CountingRepository repo = new CountingRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("hero_tester", "secret123");

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.show("S03");
                stage.show();
                root.applyCss();
                root.layout();
                return r;
            });

            int savesBeforePreview = repo.saveCalls.get();
            fx(() -> {
                javafx.scene.control.RadioButton warrior = (javafx.scene.control.RadioButton) root.lookup("#class-Warrior");
                javafx.scene.control.RadioButton mage = (javafx.scene.control.RadioButton) root.lookup("#class-Mage");
                javafx.scene.control.RadioButton archer = (javafx.scene.control.RadioButton) root.lookup("#class-Archer");
                Label preview = (Label) root.lookup("#character-preview");

                assertTrue(preview.getText().contains("PowerStrike") && preview.getText().contains("HP 120"));
                mage.setSelected(true);
                assertTrue(preview.getText().contains("Fireball") && preview.getText().contains("HP 80"));
                archer.setSelected(true);
                assertTrue(preview.getText().contains("PiercingShot") && preview.getText().contains("HP 100"));

                warrior.getToggleGroup().selectToggle(null);
                ((TextField) root.lookup("#character-name")).setText("Arka");
                ((Button) root.lookup("#character-submit")).fire();
                root.applyCss();
                root.layout();
                Label status = (Label) root.lookup("#character-status");
                assertEquals("Pilih class karakter.", status.getText());
                assertEquals(EXPECTED_ERROR_RED, status.getTextFill());

                warrior.setSelected(true);
                assertEquals("", status.getText());

                TextField nameField = (TextField) root.lookup("#character-name");
                for (String badName : new String[]{"", "   a   ", "A".repeat(21)}) {
                    nameField.setText(badName);
                    ((Button) root.lookup("#character-submit")).fire();
                    root.applyCss();
                    root.layout();
                    assertSame(nameField.getParent(), status.getParent(),
                            "Error nama karakter harus berada di slot field nama untuk: " + badName);
                    assertEquals(EXPECTED_ERROR_RED, status.getTextFill());
                }

                nameField.setText("  Ka  ");
                Event.fireEvent(nameField, new KeyEvent(KeyEvent.KEY_PRESSED, "\r", "\r", KeyCode.ENTER,
                        true, false, false, false));
                Event.fireEvent(nameField, new KeyEvent(KeyEvent.KEY_RELEASED, "\r", "\r", KeyCode.ENTER,
                        true, false, false, false));
                return null;
            });
            assertEquals(savesBeforePreview, repo.saveCalls.get(), "Preview, error lokal, dan Shift+Enter tidak boleh menyimpan");

            repo.failNextSave = true;
            int savesBeforeHold = repo.saveCalls.get();
            fx(() -> {
                TextField nameField = (TextField) root.lookup("#character-name");
                nameField.requestFocus();
                Event.fireEvent(nameField, new KeyEvent(KeyEvent.KEY_PRESSED, "\r", "\r", KeyCode.ENTER,
                        false, false, false, false));
                return null;
            });
            awaitErrorStatus(root, "#character-status");
            assertEquals(savesBeforeHold + 1, repo.saveCalls.get());

            fx(() -> {
                TextField nameField = (TextField) root.lookup("#character-name");
                Event.fireEvent(nameField, new KeyEvent(KeyEvent.KEY_PRESSED, "\r", "\r", KeyCode.ENTER,
                        false, false, false, false));
                return null;
            });
            Thread.sleep(100);
            assertEquals(savesBeforeHold + 1, repo.saveCalls.get(),
                    "Tahan Enter lebih lama dari selesainya Task tidak boleh memicu submit kedua sebelum release");

            fx(() -> {
                TextField nameField = (TextField) root.lookup("#character-name");
                Event.fireEvent(nameField, new KeyEvent(KeyEvent.KEY_RELEASED, "\r", "\r", KeyCode.ENTER,
                        false, false, false, false));
                Event.fireEvent(nameField, new KeyEvent(KeyEvent.KEY_PRESSED, "\r", "\r", KeyCode.ENTER,
                        false, false, false, false));
                Event.fireEvent(nameField, new KeyEvent(KeyEvent.KEY_RELEASED, "\r", "\r", KeyCode.ENTER,
                        false, false, false, false));
                return null;
            });
            await(() -> "S04".equals(router.getCurrentScreen()));
            assertEquals(savesBeforeHold + 2, repo.saveCalls.get());
            assertEquals("Ka", controller.getState().getUser().getCharacter().getName());
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    private static void pressEnterRepeatedly(javafx.scene.Node target, int presses) {
        target.requestFocus();
        for (int i = 0; i < presses; i++) {
            Event.fireEvent(target, new KeyEvent(KeyEvent.KEY_PRESSED, "\r", "\r", KeyCode.ENTER,
                    false, false, false, false));
        }
        Event.fireEvent(target, new KeyEvent(KeyEvent.KEY_RELEASED, "\r", "\r", KeyCode.ENTER,
                false, false, false, false));
    }

    private static void assertExactPlainRedLoginError(StackPane root) throws Exception {
        fx(() -> {
            root.applyCss();
            root.layout();
            Label status = (Label) root.lookup("#login-status");
            assertEquals("Username atau password salah", status.getText());
            assertNull(status.getGraphic(), "Pesan error login tidak boleh memakai ikon");
            assertTrue(status.getStyleClass().contains("account-error"));
            assertEquals(EXPECTED_ERROR_RED, status.getTextFill());
            boolean hasPopup = Window.getWindows().stream()
                    .anyMatch(w -> w.isShowing() && w.getScene() != null
                            && w.getScene().getRoot() instanceof DialogPane);
            assertFalse(hasPopup, "Pesan error login tidak boleh membuka popup");
            return null;
        });
    }

    private static void assertStatusCleared(StackPane root, String selector) throws Exception {
        fx(() -> {
            Label status = (Label) root.lookup(selector);
            assertEquals("", status.getText());
            assertFalse(status.getStyleClass().contains("account-error"));
            return null;
        });
    }

    private static void awaitErrorStatus(StackPane root, String selector) throws Exception {
        await(() -> {
            Label status = (Label) root.lookup(selector);
            return status != null
                    && status.getStyleClass().contains("account-error")
                    && !status.getText().isEmpty()
                    && !"Memproses...".equals(status.getText());
        });
    }

    private static void await(BooleanSupplier condition) throws Exception {
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < until) {
            if (fx(condition::getAsBoolean)) {
                return;
            }
            Thread.sleep(25);
        }
        fail("UI condition timeout");
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(15, TimeUnit.SECONDS);
    }

    private static final class CountingRepository implements DataRepository {
        private final FileDataRepository delegate;
        final AtomicInteger existsCalls = new AtomicInteger();
        final AtomicInteger loadCalls = new AtomicInteger();
        final AtomicInteger saveCalls = new AtomicInteger();
        volatile boolean failNextLoad;
        volatile boolean failNextSave;

        CountingRepository(Path folder) {
            this.delegate = new FileDataRepository(folder);
        }

        @Override
        public void save(GameState state) throws IOException {
            saveCalls.incrementAndGet();
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Simulasi gagal simpan disk");
            }
            delegate.save(state);
        }

        @Override
        public GameState load(String username) throws IOException {
            loadCalls.incrementAndGet();
            if (failNextLoad) {
                failNextLoad = false;
                throw new IOException("Simulasi gagal baca disk");
            }
            return delegate.load(username);
        }

        @Override
        public boolean exists(String username) {
            existsCalls.incrementAndGet();
            return delegate.exists(username);
        }
    }
}
