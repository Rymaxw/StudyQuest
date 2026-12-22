package com.studyquest.ui.battle;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import com.studyquest.MainApp;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Character;
import com.studyquest.item.Consumable;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.QuestStatus;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.stage.WindowEvent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BattleCloseFailureIT {
    @TempDir Path tempHome;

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
    void failedCloseSyncsS10ImmediatelyAndButtonRetrySavesWhileKeepingWindowOpen() throws Exception {
        Path savesDir = tempHome.resolve(".studyquest/saves");
        int bossId = prepareAccountWithPotionAndBoss(savesDir, "closebtn");

        Stage stage = startMainAppInTempHome(tempHome);
        try {
            StackPane root = fx(() -> (StackPane) stage.getScene().getRoot());
            loginAndEnterSlimeBattleAndUsePotion(root, "closebtn", bossId);

            Path tmpBlocker = savesDir.resolve("closebtn.dat.tmp");
            Files.createDirectory(tmpBlocker);

            WindowEvent firstClose = fireCloseAndDismissAlert(stage);
            assertTrue(firstClose.isConsumed(), "Close yang gagal simpan harus dibatalkan");
            assertTrue(fx(stage::isShowing), "Stage harus tetap terbuka setelah gagal simpan");

            assertNotNull(fx(() -> root.lookup("#battle-result")));
            assertNull(fx(() -> root.lookup("#battle-attack")));
            assertNull(fx(() -> root.lookup("#battle-skill")));
            assertNull(fx(() -> root.lookup("#battle-use-item")));
            assertNull(fx(() -> root.lookup("#battle-defend")));
            assertNotNull(fx(() -> root.lookup("#battle-unsaved-warning")));
            assertNotNull(fx(() -> root.lookup("#battle-retry-save")));
            assertTrue(fx(() -> ((Button) root.lookup("#battle-back")).isDisabled()));
            assertTrue(fx(() -> ((Button) root.lookup("#battle-back-detail")).isDisabled()));
            assertTrue(fx(() -> ((Button) root.lookup("#battle-again")).isDisabled()));

            GameState onDiskBeforeRetry = new FileDataRepository(savesDir).load("closebtn");
            assertEquals(120, onDiskBeforeRetry.getUser().getCharacter().getHp());
            assertEquals(1, countConsumables(onDiskBeforeRetry.getUser().getCharacter()));

            Files.createDirectory(tmpBlocker);
            fx(() -> {
                ((Button) root.lookup("#battle-retry-save")).fire();
                root.applyCss();
                root.layout();
                return null;
            });
            assertTrue(fx(stage::isShowing));
            assertNotNull(fx(() -> root.lookup("#battle-retry-save")));
            assertTrue(fx(() -> ((Button) root.lookup("#battle-back")).isDisabled()));

            fx(() -> {
                ((Button) root.lookup("#battle-retry-save")).fire();
                root.applyCss();
                root.layout();
                return null;
            });
            assertTrue(fx(stage::isShowing), "Retry tombol tidak boleh menutup jendela");
            assertNotNull(fx(() -> root.lookup("#battle-result")));
            assertNull(fx(() -> root.lookup("#battle-unsaved-warning")));
            assertNull(fx(() -> root.lookup("#battle-retry-save")));
            assertFalse(fx(() -> ((Button) root.lookup("#battle-back")).isDisabled()));
            assertFalse(fx(() -> ((Button) root.lookup("#battle-back-detail")).isDisabled()));
            assertFalse(fx(() -> ((Button) root.lookup("#battle-again")).isDisabled()));
            assertTrue(fx(() -> ((Label) root.lookup("#battle-status")).getText()).contains("berhasil disimpan"));

            verifyPersistedSurrenderAndRebattle(savesDir, "closebtn", bossId);

            fx(() -> {
                ((Button) root.lookup("#battle-again")).fire();
                root.applyCss();
                root.layout();
                return null;
            });
            assertNotNull(fx(() -> root.lookup("#battle-attack")));
            assertEquals("", fx(() -> ((Label) root.lookup("#battle-status")).getText()));
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void windowCloseSurrenderRetryRestoresAttachedActionableFocusAcrossRepeatedFailureAndKeyboardFlow()
            throws Exception {
        Path homeDir = tempHome.resolve("res2kbd-home");
        Path savesDir = homeDir.resolve(".studyquest/saves");
        int bossId = prepareAccountWithPotionAndBoss(savesDir, "res2kbd");

        Stage stage = startMainAppInTempHome(homeDir);
        try {
            Scene scene = fx(stage::getScene);
            assertEquals(1280.0, fx(scene::getWidth), 0.5);
            assertEquals(720.0, fx(scene::getHeight), 0.5);

            StackPane root = fx(() -> (StackPane) scene.getRoot());
            loginAndEnterSlimeBattleAndUsePotion(root, "res2kbd", bossId);

            Path tmpBlocker = savesDir.resolve("res2kbd.dat.tmp");
            Files.createDirectory(tmpBlocker);

            WindowEvent firstClose = fireCloseAndDismissAlert(stage);
            assertTrue(firstClose.isConsumed());
            assertTrue(fx(stage::isShowing));

            Button retryBtn1 = fx(() -> {
                root.applyCss();
                root.layout();
                return (Button) root.lookup("#battle-retry-save");
            });
            assertNotNull(retryBtn1);
            assertSame(retryBtn1, fx(scene::getFocusOwner),
                    "Setelah gagal simpan saat tutup jendela, fokus harus berada pada tombol #battle-retry-save yang terpasang");
            assertSame(scene, fx(retryBtn1::getScene));
            assertFalse(fx(retryBtn1::isDisabled));

            // Repeated save failure triggered purely via keyboard SPACE on focused #battle-retry-save
            Files.createDirectory(tmpBlocker);
            fx(() -> {
                pressSpaceOnFocusOwner(scene);
                root.applyCss();
                root.layout();
                return null;
            });
            assertTrue(fx(stage::isShowing));
            Button retryBtn2 = fx(() -> (Button) root.lookup("#battle-retry-save"));
            assertNotNull(retryBtn2);
            assertNotSame(retryBtn1, retryBtn2);
            assertSame(retryBtn2, fx(scene::getFocusOwner),
                    "Setelah retry gagal berulang, fokus harus berpindah ke tombol #battle-retry-save baru yang terpasang");
            assertSame(scene, fx(retryBtn2::getScene));
            assertNotNull(fx(retryBtn2::getParent));
            assertFalse(fx(retryBtn2::isDisabled));
            assertTrue(fx(() -> ((Button) root.lookup("#battle-again")).isDisabled()));

            // Successful retry triggered purely via keyboard SPACE on focused #battle-retry-save
            fx(() -> {
                pressSpaceOnFocusOwner(scene);
                root.applyCss();
                root.layout();
                return null;
            });
            assertTrue(fx(stage::isShowing));
            assertNull(fx(() -> root.lookup("#battle-retry-save")));

            Node focusAfterSuccess = fx(scene::getFocusOwner);
            Button againBtn = fx(() -> (Button) root.lookup("#battle-again"));
            assertNotNull(againBtn);
            assertNotNull(focusAfterSuccess, "Fokus tidak boleh null setelah retry surrender sukses");
            assertNotSame(retryBtn2, focusAfterSuccess,
                    "Fokus tidak boleh tertinggal pada tombol #battle-retry-save yang sudah terlepas");
            assertSame(againBtn, focusAfterSuccess,
                    "Fokus harus dipulihkan ke kontrol actionable terpasang (#battle-again)");
            assertSame(scene, fx(focusAfterSuccess::getScene));
            assertNotNull(fx(focusAfterSuccess::getParent));
            assertTrue(fx(focusAfterSuccess::isVisible));
            assertFalse(fx(focusAfterSuccess::isDisabled));

            verifyPersistedSurrenderAndRebattle(savesDir, "res2kbd", bossId);

            // Continue via keyboard SPACE on the restored focus owner (#battle-again) to launch rebattle
            fx(() -> {
                pressSpaceOnFocusOwner(scene);
                root.applyCss();
                root.layout();
                return null;
            });
            Button attackBtn = fx(() -> (Button) root.lookup("#battle-attack"));
            assertNotNull(attackBtn, "Aktivasi keyboard SPACE pada kontrol fokus harus memulai battle ulang");
            assertSame(scene, fx(attackBtn::getScene));
            assertFalse(fx(attackBtn::isDisabled));
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    private static void pressSpaceOnFocusOwner(Scene scene) {
        Node target = scene.getFocusOwner();
        assertNotNull(target, "Harus ada node terfokus sebelum menekan SPACE");
        Event.fireEvent(target, new KeyEvent(KeyEvent.KEY_PRESSED, " ", " ", KeyCode.SPACE,
                false, false, false, false));
        Event.fireEvent(target, new KeyEvent(KeyEvent.KEY_RELEASED, " ", " ", KeyCode.SPACE,
                false, false, false, false));
    }

    @Test
    void secondCloseRequestRetriesSaveOnceAndAllowsWindowToClose() throws Exception {
        Path savesDir = tempHome.resolve(".studyquest/saves");
        int bossId = prepareAccountWithPotionAndBoss(savesDir, "closewin");

        Stage stage = startMainAppInTempHome(tempHome);
        try {
            StackPane root = fx(() -> (StackPane) stage.getScene().getRoot());
            loginAndEnterSlimeBattleAndUsePotion(root, "closewin", bossId);

            Path tmpBlocker = savesDir.resolve("closewin.dat.tmp");
            Files.createDirectory(tmpBlocker);
            WindowEvent firstClose = fireCloseAndDismissAlert(stage);
            assertTrue(firstClose.isConsumed());
            assertNotNull(fx(() -> root.lookup("#battle-retry-save")));
            assertNull(fx(() -> root.lookup("#battle-attack")));

            Files.createDirectory(tmpBlocker);
            WindowEvent secondClose = fireCloseAndDismissAlert(stage);
            assertTrue(secondClose.isConsumed());
            assertNotNull(fx(() -> root.lookup("#battle-retry-save")));

            assertTrue(fx(stage::isShowing), "Stage harus masih tampil sebelum close ketiga");
            fx(() -> {
                Event.fireEvent(stage, new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST));
                return null;
            });
            assertFalse(fx(stage::isShowing), "Stage harus tertutup otomatis setelah retry simpan berhasil");

            verifyPersistedSurrenderAndRebattle(savesDir, "closewin", bossId);
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void naturalDefeatSaveFailureRecoversViaButtonAndViaSubsequentClose() throws Exception {
        verifyLossCloseFlow("natbtn", false, false, false);
        verifyLossCloseFlow("natcls", false, true, false);
    }

    @Test
    void explicitSurrenderSaveFailureRecoversViaButtonAndViaSubsequentClose() throws Exception {
        verifyLossCloseFlow("surbtn", true, false, false);
        verifyLossCloseFlow("surcls", true, true, false);
    }

    @Test
    void closeDuringTerminalAndNonTerminalPlaybackHandlesSaveFailureCleanly() throws Exception {
        verifyLossCloseFlow("termplay", false, true, true);

        Path homeDir = tempHome.resolve("nonterm-home");
        Path savesDir = homeDir.resolve(".studyquest/saves");
        int bossId = prepareAccountWithPotionAndBoss(savesDir, "nonterm", "Warrior", MonsterType.SLIME);
        Stage stage = startMainAppInTempHome(homeDir);
        try {
            StackPane root = fx(() -> (StackPane) stage.getScene().getRoot());
            loginAndEnterBattle(root, "nonterm", bossId);
            fx(() -> {
                ((Button) root.lookup("#battle-attack")).fire();
                if (root.lookup("#battle-arena") instanceof BattleArena arena) {
                    arena.finishPlaybackNow();
                }
                root.applyCss();
                root.layout();
                ((Button) root.lookup("#battle-use-item")).fire();
                return null;
            });

            Path tmpBlocker = savesDir.resolve("nonterm.dat.tmp");
            Files.createDirectory(tmpBlocker);
            WindowEvent firstClose = fireCloseAndDismissAlert(stage);
            assertTrue(firstClose.isConsumed());
            assertTrue(fx(stage::isShowing));
            assertNotNull(fx(() -> root.lookup("#battle-retry-save")));
            assertNull(fx(() -> root.lookup("#battle-attack")));

            fx(() -> {
                Event.fireEvent(stage, new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST));
                return null;
            });
            assertFalse(fx(stage::isShowing));
            verifyPersistedLossAndBackup(savesDir, "nonterm", bossId, 120);
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void pendingVictorySaveRecoversOnSubsequentNativeClose() throws Exception {
        Path homeDir = tempHome.resolve("wonclose-home");
        Path savesDir = homeDir.resolve(".studyquest/saves");
        int bossId = prepareAccountWithPotionAndBoss(savesDir, "woncls", "Warrior", MonsterType.SLIME);
        Stage stage = startMainAppInTempHome(homeDir);
        try {
            StackPane root = fx(() -> (StackPane) stage.getScene().getRoot());
            loginAndEnterBattle(root, "woncls", bossId);
            Path tmpBlocker = savesDir.resolve("woncls.dat.tmp");
            fx(() -> {
                int guard = 0;
                while (root.lookup("#battle-attack") != null && guard++ < 40) {
                    if (root.lookup("#battle-values") instanceof Label lbl && lbl.getText().contains("/ 60")) {
                        String txt = lbl.getText();
                        int lastSlash = txt.lastIndexOf('/');
                        int beforeSlash = txt.lastIndexOf(' ', lastSlash - 2);
                        int monsterHp = Integer.parseInt(txt.substring(beforeSlash + 1, lastSlash).trim());
                        if (monsterHp <= 20 && !Files.exists(tmpBlocker)) {
                            try {
                                Files.createDirectory(tmpBlocker);
                            } catch (Exception ignored) {
                            }
                        }
                    }
                    ((Button) root.lookup("#battle-attack")).fire();
                    if (root.lookup("#battle-arena") instanceof BattleArena arena) {
                        arena.finishPlaybackNow();
                    }
                    root.applyCss();
                    root.layout();
                }
                return null;
            });
            assertNotNull(fx(() -> root.lookup("#battle-retry-save")));
            assertTrue(fx(() -> ((Button) root.lookup("#battle-claim")).isDisabled()));

            Files.createDirectory(tmpBlocker);
            WindowEvent failedClose = fireCloseAndDismissAlert(stage);
            assertTrue(failedClose.isConsumed());
            assertTrue(fx(stage::isShowing));

            fx(() -> {
                Event.fireEvent(stage, new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST));
                return null;
            });
            assertFalse(fx(stage::isShowing));

            GameController reopened = new GameController(new FileDataRepository(savesDir));
            reopened.login("woncls", "secret123");
            BossQuest reloadedBoss = (BossQuest) reopened.getQuestById(bossId);
            assertTrue(reloadedBoss.isBossDefeated());
            assertTrue(reloadedBoss.hasPendingBattleReward());
            assertNotNull(reopened.claimBossReward(bossId));
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    private void verifyLossCloseFlow(String username, boolean explicitSurrender, boolean recoverViaClose,
            boolean closeDuringTerminalPlayback) throws Exception {
        Path homeDir = tempHome.resolve(username + "-home");
        Path savesDir = homeDir.resolve(".studyquest/saves");
        int bossId = prepareAccountWithPotionAndBoss(savesDir, username, "Mage", MonsterType.DRAGON);
        int expectedBaselineHp = 80;

        Stage stage = startMainAppInTempHome(homeDir);
        try {
            StackPane root = fx(() -> (StackPane) stage.getScene().getRoot());
            loginAndEnterBattle(root, username, bossId);
            Path tmpBlocker = savesDir.resolve(username + ".dat.tmp");

            if (explicitSurrender) {
                fx(() -> {
                    ((Button) root.lookup("#battle-attack")).fire();
                    if (root.lookup("#battle-arena") instanceof BattleArena arena) {
                        arena.finishPlaybackNow();
                    }
                    root.applyCss();
                    root.layout();
                    ((Button) root.lookup("#battle-use-item")).fire();
                    if (root.lookup("#battle-arena") instanceof BattleArena arena) {
                        arena.finishPlaybackNow();
                    }
                    root.applyCss();
                    root.layout();
                    return null;
                });
                Files.createDirectory(tmpBlocker);
                fireButtonAndRespondDialog(stage, "#battle-surrender", ButtonType.OK);
                await(() -> root.lookup("#battle-retry-save") != null);
            } else {
                fx(() -> {
                    ((Button) root.lookup("#battle-attack")).fire();
                    if (root.lookup("#battle-arena") instanceof BattleArena arena) {
                        arena.finishPlaybackNow();
                    }
                    root.applyCss();
                    root.layout();
                    ((Button) root.lookup("#battle-use-item")).fire();
                    if (root.lookup("#battle-arena") instanceof BattleArena arena) {
                        arena.finishPlaybackNow();
                    }
                    root.applyCss();
                    root.layout();
                    return null;
                });
                Files.createDirectory(tmpBlocker);
                fx(() -> {
                    int guard = 0;
                    while (root.lookup("#battle-attack") != null && guard++ < 200) {
                        ((Button) root.lookup("#battle-attack")).fire();
                        if (closeDuringTerminalPlayback && !Files.exists(tmpBlocker)) {
                            break;
                        }
                        if (root.lookup("#battle-arena") instanceof BattleArena arena) {
                            arena.finishPlaybackNow();
                        }
                        root.applyCss();
                        root.layout();
                    }
                    return null;
                });
            }

            Files.createDirectory(tmpBlocker);
            WindowEvent failedClose = fireCloseAndDismissAlert(stage);
            assertTrue(failedClose.isConsumed());
            assertTrue(fx(stage::isShowing));

            if (closeDuringTerminalPlayback) {
                fx(() -> {
                    if (root.lookup("#battle-arena") instanceof BattleArena arena) {
                        arena.finishPlaybackNow();
                    }
                    root.applyCss();
                    root.layout();
                    return null;
                });
            }

            assertNotNull(fx(() -> root.lookup("#battle-result")));
            assertNotNull(fx(() -> root.lookup("#battle-unsaved-warning")));
            assertNotNull(fx(() -> root.lookup("#battle-retry-save")));
            assertTrue(fx(() -> ((Button) root.lookup("#battle-back")).isDisabled()));
            assertTrue(fx(() -> ((Button) root.lookup("#battle-back-detail")).isDisabled()));
            assertTrue(fx(() -> ((Button) root.lookup("#battle-again")).isDisabled()));

            if (recoverViaClose) {
                fx(() -> {
                    Event.fireEvent(stage, new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST));
                    return null;
                });
                assertFalse(fx(stage::isShowing));
            } else {
                Files.createDirectory(tmpBlocker);
                fx(() -> {
                    ((Button) root.lookup("#battle-retry-save")).fire();
                    root.applyCss();
                    root.layout();
                    return null;
                });
                assertTrue(fx(stage::isShowing));
                assertNotNull(fx(() -> root.lookup("#battle-retry-save")));
                assertTrue(fx(() -> ((Button) root.lookup("#battle-back")).isDisabled()));

                fx(() -> {
                    ((Button) root.lookup("#battle-retry-save")).fire();
                    root.applyCss();
                    root.layout();
                    return null;
                });
                assertTrue(fx(stage::isShowing));
                assertNull(fx(() -> root.lookup("#battle-unsaved-warning")));
                assertNull(fx(() -> root.lookup("#battle-retry-save")));
                assertFalse(fx(() -> ((Button) root.lookup("#battle-back")).isDisabled()));
                assertFalse(fx(() -> ((Button) root.lookup("#battle-back-detail")).isDisabled()));
                assertFalse(fx(() -> ((Button) root.lookup("#battle-again")).isDisabled()));
            }

            verifyPersistedLossAndBackup(savesDir, username, bossId, expectedBaselineHp);
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    private static int prepareAccountWithPotionAndBoss(Path savesDir, String username) {
        return prepareAccountWithPotionAndBoss(savesDir, username, "Warrior", MonsterType.SLIME);
    }

    private static int prepareAccountWithPotionAndBoss(Path savesDir, String username, String jobClass,
            MonsterType monsterType) {
        GameController setup = new GameController(new FileDataRepository(savesDir));
        setup.register(username, "secret123");
        setup.createCharacter(jobClass, "Hero");
        setup.getState().getUser().getCharacter().getInventory().addGold(100);
        setup.buyItem("POT_HP");
        BossQuest boss = setup.createBossQuest("Boss Tutup", "Boss uji tutup",
                LocalDate.now().plusDays(5), Difficulty.MEDIUM, monsterType, List.of("Sub 1"));
        setup.logout();
        return boss.getId();
    }

    private static void loginAndEnterBattle(StackPane root, String username, int bossId) throws Exception {
        fx(() -> {
            ((TextField) root.lookup("#login-username")).setText(username);
            ((TextField) root.lookup("#login-password")).setText("secret123");
            ((Button) root.lookup("#login-submit")).fire();
            return null;
        });
        await(() -> root.lookup("#hub-hud") != null);
        fx(() -> {
            ((Button) root.lookup("#object-S10")).fire();
            root.applyCss();
            root.layout();
            ((Button) root.lookup("#battle-start-quest-" + bossId)).fire();
            root.applyCss();
            root.layout();
            return null;
        });
        assertNotNull(fx(() -> root.lookup("#battle-attack")));
    }

    private static void fireButtonAndRespondDialog(Stage stage, String buttonSelector, ButtonType response)
            throws Exception {
        Platform.runLater(() -> {
            StackPane root = (StackPane) stage.getScene().getRoot();
            ((Button) root.lookup(buttonSelector)).fire();
        });
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < deadline) {
            FutureTask<Boolean> responded = new FutureTask<>(() -> {
                for (Window w : new ArrayList<>(Window.getWindows())) {
                    if (w.isShowing() && w.getScene() != null && w.getScene().getRoot() instanceof DialogPane pane) {
                        Button btn = (Button) pane.lookupButton(response);
                        if (btn != null) {
                            btn.fire();
                            return true;
                        }
                    }
                }
                return false;
            });
            Platform.runLater(responded);
            if (responded.get(5, TimeUnit.SECONDS)) {
                return;
            }
            Thread.sleep(25);
        }
        fail("Dialog konfirmasi tidak muncul tepat waktu");
    }

    private static void verifyPersistedLossAndBackup(Path savesDir, String username, int bossId, int expectedBackupHp)
            throws Exception {
        GameController reopened = new GameController(new FileDataRepository(savesDir));
        reopened.login(username, "secret123");
        Character hero = reopened.getState().getUser().getCharacter();
        assertEquals(1, hero.getHp());
        assertEquals(0, countConsumables(hero));
        assertEquals(70, hero.getInventory().getGold());
        assertEquals(0, hero.getXp());
        assertEquals(1, hero.getLevel());

        Path backupPath = savesDir.resolve(username + ".dat.bak");
        assertTrue(Files.exists(backupPath));
        Path bakCheckDir = Files.createTempDirectory(savesDir, "bakcheck-");
        try {
            Files.copy(backupPath, bakCheckDir.resolve(username + ".dat"));
            GameState backupState = new FileDataRepository(bakCheckDir).load(username);
            Character backupHero = backupState.getUser().getCharacter();
            assertEquals(expectedBackupHp, backupHero.getHp());
            assertEquals(1, countConsumables(backupHero));
            assertEquals(70, backupHero.getInventory().getGold());
        } finally {
            Files.deleteIfExists(bakCheckDir.resolve(username + ".dat"));
            Files.deleteIfExists(bakCheckDir);
        }

        BossQuest boss = (BossQuest) reopened.getQuestById(bossId);
        assertEquals(QuestStatus.ACTIVE, boss.getStatus());
        assertFalse(boss.isBossDefeated());
        assertFalse(boss.hasPendingBattleReward());
        assertNotNull(reopened.startBossBattle(bossId));
    }

    private static Stage startMainAppInTempHome(Path home) throws Exception {
        String oldHome = System.getProperty("user.home");
        try {
            System.setProperty("user.home", home.toString());
            return fx(() -> {
                Stage stage = new Stage();
                new MainApp().start(stage);
                return stage;
            });
        } finally {
            System.setProperty("user.home", oldHome);
        }
    }

    private static void loginAndEnterSlimeBattleAndUsePotion(StackPane root, String username, int bossId)
            throws Exception {
        fx(() -> {
            ((TextField) root.lookup("#login-username")).setText(username);
            ((TextField) root.lookup("#login-password")).setText("secret123");
            ((Button) root.lookup("#login-submit")).fire();
            return null;
        });
        await(() -> root.lookup("#hub-hud") != null);
        fx(() -> {
            ((Button) root.lookup("#object-S10")).fire();
            root.applyCss();
            root.layout();
            ((Button) root.lookup("#battle-start-quest-" + bossId)).fire();
            root.applyCss();
            root.layout();
            ((Button) root.lookup("#battle-attack")).fire();
            if (root.lookup("#battle-arena") instanceof BattleArena arena) {
                arena.finishPlaybackNow();
            }
            root.applyCss();
            root.layout();
            ((Button) root.lookup("#battle-use-item")).fire();
            if (root.lookup("#battle-arena") instanceof BattleArena arena) {
                arena.finishPlaybackNow();
            }
            root.applyCss();
            root.layout();
            return null;
        });
        assertNotNull(fx(() -> root.lookup("#battle-attack")), "Battle harus masih berjalan sebelum close");
    }

    private static WindowEvent fireCloseAndDismissAlert(Stage stage) throws Exception {
        FutureTask<WindowEvent> task = new FutureTask<>(() -> {
            WindowEvent event = new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST);
            Event.fireEvent(stage, event);
            return event;
        });
        Platform.runLater(task);
        await(() -> Window.getWindows().stream().anyMatch(w -> w.isShowing()
                && w.getScene() != null && w.getScene().getRoot() instanceof DialogPane));
        fx(() -> {
            new ArrayList<>(Window.getWindows()).stream()
                    .filter(w -> w.getScene() != null && w.getScene().getRoot() instanceof DialogPane)
                    .forEach(Window::hide);
            return null;
        });
        return task.get(10, TimeUnit.SECONDS);
    }

    private static void verifyPersistedSurrenderAndRebattle(Path savesDir, String username, int bossId)
            throws Exception {
        GameController reopened = new GameController(new FileDataRepository(savesDir));
        reopened.login(username, "secret123");
        Character hero = reopened.getState().getUser().getCharacter();
        assertEquals(1, hero.getHp());
        assertEquals(0, countConsumables(hero));
        assertEquals(70, hero.getInventory().getGold());
        assertEquals(0, hero.getXp());
        assertEquals(1, hero.getLevel());

        Path backupPath = savesDir.resolve(username + ".dat.bak");
        assertTrue(Files.exists(backupPath), "Cadangan .dat.bak harus tersimpan");
        Path bakCheckDir = Files.createTempDirectory(savesDir, "bakcheck-");
        try {
            Files.copy(backupPath, bakCheckDir.resolve(username + ".dat"));
            GameState backupState = new FileDataRepository(bakCheckDir).load(username);
            Character backupHero = backupState.getUser().getCharacter();
            assertEquals(120, backupHero.getHp());
            assertEquals(1, countConsumables(backupHero));
            assertEquals(70, backupHero.getInventory().getGold());
        } finally {
            Files.deleteIfExists(bakCheckDir.resolve(username + ".dat"));
            Files.deleteIfExists(bakCheckDir);
        }

        BossQuest boss = (BossQuest) reopened.getQuestById(bossId);
        assertEquals(QuestStatus.ACTIVE, boss.getStatus());
        assertFalse(boss.isBossDefeated());
        assertFalse(boss.hasPendingBattleReward());
        assertNotNull(reopened.startBossBattle(bossId));
    }

    private static long countConsumables(Character character) {
        return character.getInventory().getItems().stream().filter(Consumable.class::isInstance).count();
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
}
