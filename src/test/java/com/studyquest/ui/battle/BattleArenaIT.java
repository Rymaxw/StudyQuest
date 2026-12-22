package com.studyquest.ui.battle;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;
import com.studyquest.MainApp;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Character;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.system.DataRepository;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Panel;
import com.studyquest.ui.Router;

class BattleArenaIT {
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
    void realPulseDoubleActionGuardFocusAndPanelLifecycle() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("arenapulse", "secret123");
        controller.createCharacter("Archer", "Legolas");
        Character hero = controller.getState().getUser().getCharacter();
        hero.gainXP(150);
        hero.getInventory().addGold(500);
        controller.buyItem("POT_HP");

        BossQuest dragon = controller.createBossQuest("Boss Naga", "", LocalDate.now().plusDays(5),
                Difficulty.EXTREME, MonsterType.DRAGON, List.of("Sub 1"));

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            BattlePanel panel = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router router = new Router(controller, stage, root);
                BattlePanel bp = new BattlePanel(controller, router);
                router.registerPanel("S10", bp);
                bp.prepareBossLaunch(dragon.getId(), false);
                router.show("S10");
                stage.setX(-2000);
                stage.setY(-2000);
                stage.show();
                root.applyCss();
                root.layout();
                return bp;
            });

            fx(() -> {
                BattleArena arena = panel.getArenaForTest();
                assertNotNull(arena, "BattleArena harus terpasang");
                assertTrue(arena.isTimerRunning(), "AnimationTimer harus aktif saat arena terlihat");
                assertEquals(3, arena.getIntegerScale(),
                        "Skala bulat di 1280x720 harus tepat 3x, aktual: " + arena.getIntegerScale());
                assertEquals(1152.0, arena.getCanvas().getWidth(), 0.5,
                        "Lebar canvas di 1280x720 harus 1152");
                assertEquals(288.0, arena.getCanvas().getHeight(), 0.5,
                        "Tinggi canvas di 1280x720 harus 288");
                assertVisibleInScene(root, "#battle-attack");
                assertVisibleInScene(root, "#battle-skill");
                assertVisibleInScene(root, "#battle-use-item");
                assertVisibleInScene(root, "#battle-defend");
                assertVisibleInScene(root, "#battle-surrender");
                assertVisibleInScene(root, "#battle-log");

                GameController smallCtrl = new GameController(
                        new FileDataRepository(folder.resolve("small-viewport")));
                smallCtrl.register("smallvp", "secret123");
                smallCtrl.createCharacter("Archer", "SmallArcher");
                BossQuest smallBoss = smallCtrl.createBossQuest("Boss Kecil", "",
                        LocalDate.now().plusDays(5), Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));
                StackPane smallRoot = new StackPane();
                Scene smallScene = new Scene(smallRoot, 960, 600);
                smallScene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                Stage smallStage = new Stage();
                smallStage.setScene(smallScene);
                try {
                    Router smallRouter = new Router(smallCtrl, smallStage, smallRoot);
                    BattlePanel smallPanel = new BattlePanel(smallCtrl, smallRouter);
                    smallRouter.registerPanel("S10", smallPanel);
                    smallPanel.prepareBossLaunch(smallBoss.getId(), false);
                    smallRouter.show("S10");
                    smallRoot.resize(960, 600);
                    smallRoot.applyCss();
                    smallRoot.layout();
                    BattleArena smallArena = smallPanel.getArenaForTest();
                    assertNotNull(smallArena, "Arena harus tetap tampil pada viewport 960x600");
                    assertEquals(2, smallArena.getIntegerScale(),
                            "Viewport 960x600 harus fallback ke skala 2x, aktual: " + smallArena.getIntegerScale());
                    assertEquals(768.0, smallArena.getCanvas().getWidth(), 0.5);
                    assertEquals(192.0, smallArena.getCanvas().getHeight(), 0.5);
                    smallArena.invalidateAndStop();
                } finally {
                    smallStage.close();
                }
                return null;
            });

            BattleEngine engine = controller.getActiveBattle();
            int turnsBefore = engine.getMonster().getTurnCount();
            fx(() -> {
                Button attackBtn = (Button) root.lookup("#battle-attack");
                Button surrenderBtn = (Button) root.lookup("#battle-surrender");
                attackBtn.fire();
                assertTrue(panel.isBusyForTest(), "Panel harus busy segera setelah aksi");
                assertTrue(attackBtn.isDisabled(), "Tombol aksi harus nonaktif selama playback");
                assertTrue(surrenderBtn.isDisabled(), "Tombol menyerah harus nonaktif selama playback");

                attackBtn.fire();
                Event.fireEvent(root.lookup("#battle-panel"),
                        new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false));
                surrenderBtn.fire();
                return null;
            });

            assertEquals(turnsBefore + 1, engine.getMonster().getTurnCount(),
                    "Aksi dobel, Enter ditahan, dan surrender saat playback tidak boleh menambah giliran");

            await(() -> !panel.isBusyForTest());

            fx(() -> {
                assertEquals(turnsBefore + 1, engine.getMonster().getTurnCount());
                Button attackAfter = (Button) root.lookup("#battle-attack");
                assertNotNull(attackAfter);
                assertFalse(attackAfter.isDisabled());
                assertSame(attackAfter, root.getScene().getFocusOwner(),
                        "Fokus harus kembali ke aksi yang tersedia sesudah playback");
                return null;
            });

            int turnsBeforeItem = engine.getMonster().getTurnCount();
            fx(() -> {
                ((Button) root.lookup("#battle-use-item")).fire();
                assertTrue(panel.isBusyForTest());
                assertNotNull(panel.getArenaForTest().getActivePlayback().usedItem());
                assertEquals("POT_HP", panel.getArenaForTest().getActivePlayback().usedItem().getId());
                panel.advancePlaybackForTest(250);
                WritableImage img = snapshotCanvas(panel.getArenaForTest().getCanvas());
                assertTrue(hasNonUniformPixels(img), "Canvas arena harus menggambar piksel nyata");
                panel.finishPlaybackNowForTest();
                return null;
            });
            assertEquals(turnsBeforeItem + 1, engine.getMonster().getTurnCount());
            assertFalse(fx(panel::isBusyForTest));

            fx(() -> {
                ((Button) root.lookup("#battle-defend")).fire();
                assertTrue(panel.isBusyForTest());
                stage.hide();
                return null;
            });
            assertFalse(fx(() -> panel.getArenaForTest().isTimerRunning()),
                    "AnimationTimer harus berhenti saat jendela ditutup/disembunyikan");

            fx(() -> {
                panel.refresh();
                assertFalse(panel.isBusyForTest());
                return null;
            });
        } finally {
            fx(() -> {
                stage.close();
                return null;
            });
        }
    }

    @Test
    void gearChangesAlterRenderedPixelsWhileBagItemsDoNotAndReloadPersistsGear() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("arenagear", "secret123");
        controller.createCharacter("Archer", "Robin");
        Character archer = controller.getState().getUser().getCharacter();
        archer.gainXP(200_000);
        archer.getInventory().addGold(500_000);

        controller.buyItem("COSMIC_BOW");
        controller.buyItem("SUN_ARMOR");
        controller.buyItem("IRON_SWORD");
        controller.buyItem("WOOD_STAFF");
        archer = controller.getState().getUser().getCharacter();

        Equipment cosmicBow = findById(archer, "COSMIC_BOW");
        Equipment sunArmor = findById(archer, "SUN_ARMOR");
        Equipment ironSword = findById(archer, "IRON_SWORD");
        Equipment slimeGel = new Equipment("slime_gel", "Gel Slime", 10, EquipSlot.ACCESSORY, 10, 0, 0);
        archer.getInventory().addItem(slimeGel);
        archer.getInventory().equip(cosmicBow, archer);
        archer.getInventory().equip(sunArmor, archer);
        archer.getInventory().equip(slimeGel, archer);
        controller.saveNow();

        BossQuest dragon = controller.createBossQuest("Boss Gear Visual", "", LocalDate.now().plusDays(5),
                Difficulty.EXTREME, MonsterType.DRAGON, List.of("Sub 1"));

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            BattlePanel panel = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                stage.setScene(scene);
                Router router = new Router(controller, stage, root);
                BattlePanel bp = new BattlePanel(controller, router);
                router.registerPanel("S10", bp);
                bp.prepareBossLaunch(dragon.getId(), false);
                router.show("S10");
                root.applyCss();
                root.layout();
                return bp;
            });

            int[] pixelsCosmicSun = fx(() -> {
                assertEquals("COSMIC_BOW", panel.getAppearanceForTest().weaponId());
                assertEquals("SUN_ARMOR", panel.getAppearanceForTest().armorId());
                Label accHud = (Label) root.lookup("#battle-accessory-hud");
                assertNotNull(accHud);
                assertTrue(accHud.getText().contains("Gel Slime"));
                return capturePixels(panel.getArenaForTest().getCanvas());
            });

            controller.surrenderBattle();
            controller.getState().getUser().getCharacter().heal(999);
            controller.buyItem("GOLD_SWORD");
            int[] pixelsAfterBagAdd = fx(() -> {
                panel.prepareBossLaunch(dragon.getId(), false);
                panel.refresh();
                root.applyCss();
                root.layout();
                return capturePixels(panel.getArenaForTest().getCanvas());
            });
            assertArrayEquals(pixelsCosmicSun, pixelsAfterBagAdd,
                    "Item di tas tidak boleh memengaruhi tampilan arena");

            controller.surrenderBattle();
            archer = controller.getState().getUser().getCharacter();
            archer.heal(999);
            archer.getInventory().equip(findById(archer, "IRON_SWORD"), archer);
            int[] pixelsIronSwordSun = fx(() -> {
                panel.prepareBossLaunch(dragon.getId(), false);
                panel.refresh();
                root.applyCss();
                root.layout();
                assertEquals("IRON_SWORD", panel.getAppearanceForTest().weaponId());
                assertEquals("SUN_ARMOR", panel.getAppearanceForTest().armorId());
                return capturePixels(panel.getArenaForTest().getCanvas());
            });
            assertFalse(Arrays.equals(pixelsCosmicSun, pixelsIronSwordSun),
                    "Mengganti Cosmic Bow ke Iron Sword harus mengubah piksel render");

            controller.surrenderBattle();
            controller.getState().getUser().getCharacter().heal(999);
            archer.getInventory().unequip(EquipSlot.WEAPON, archer);
            int[] pixelsNoWeapon = fx(() -> {
                panel.prepareBossLaunch(dragon.getId(), false);
                panel.refresh();
                root.applyCss();
                root.layout();
                assertEquals("", panel.getAppearanceForTest().weaponId());
                return capturePixels(panel.getArenaForTest().getCanvas());
            });
            assertFalse(Arrays.equals(pixelsIronSwordSun, pixelsNoWeapon),
                    "Melepas senjata harus mengubah piksel render");

            controller.surrenderBattle();
            controller.getState().getUser().getCharacter().heal(999);
            archer.getInventory().unequip(EquipSlot.ARMOR, archer);
            int[] pixelsNoGear = fx(() -> {
                panel.prepareBossLaunch(dragon.getId(), false);
                panel.refresh();
                root.applyCss();
                root.layout();
                assertEquals("", panel.getAppearanceForTest().armorId());
                return capturePixels(panel.getArenaForTest().getCanvas());
            });
            assertFalse(Arrays.equals(pixelsNoWeapon, pixelsNoGear),
                    "Melepas armor harus mengubah piksel render");

            controller.surrenderBattle();
            archer = controller.getState().getUser().getCharacter();
            archer.heal(999);
            archer.getInventory().equip(findById(archer, "IRON_SWORD"), archer);
            archer.getInventory().equip(findById(archer, "SUN_ARMOR"), archer);
            controller.saveNow();
            controller.logout();

            GameController reloaded = new GameController(new FileDataRepository(folder));
            reloaded.login("arenagear", "secret123");
            int[] pixelsReloaded = fx(() -> {
                Router router2 = new Router(reloaded, stage, root);
                BattlePanel bp2 = new BattlePanel(reloaded, router2);
                router2.registerPanel("S10", bp2);
                bp2.prepareBossLaunch(dragon.getId(), false);
                router2.show("S10");
                root.applyCss();
                root.layout();
                assertEquals("IRON_SWORD", bp2.getAppearanceForTest().weaponId());
                assertEquals("SUN_ARMOR", bp2.getAppearanceForTest().armorId());
                return capturePixels(bp2.getArenaForTest().getCanvas());
            });
            assertArrayEquals(pixelsIronSwordSun, pixelsReloaded,
                    "Setelah muat ulang save, tampilan battle harus konsisten dengan equipment tersimpan");
        } finally {
            fx(() -> {
                stage.close();
                return null;
            });
        }
    }

    @Test
    void rendererFailureFallsBackToV7PanelAndDomainErrorDoesNotReplay() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("arenafallback", "secret123");
        controller.createCharacter("Warrior", "FallbackHero");
        BossQuest slime = controller.createBossQuest("Boss Fallback", "", LocalDate.now().plusDays(5),
                Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            AtomicInteger drawCalls = new AtomicInteger();
            BattlePanel panel = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                stage.setScene(scene);
                Router router = new Router(controller, stage, root);
                BattlePanel bp = new BattlePanel(controller, router);
                bp.setArenaFactoryForTest(onFailure -> new BattleArena((g, h, w, a, b, act, resp, sec, prog) -> {
                    drawCalls.incrementAndGet();
                    throw new IllegalStateException("Simulasi gagal render canvas");
                }, onFailure));
                router.registerPanel("S10", bp);
                bp.prepareBossLaunch(slime.getId(), false);
                router.show("S10");
                root.applyCss();
                root.layout();
                return bp;
            });

            fx(() -> {
                assertTrue(drawCalls.get() >= 1);
                assertNull(root.lookup("#battle-arena"), "Arena gagal harus fallback ke panel V7 tanpa arena");
                assertNotNull(root.lookup("#battle-attack"), "Tombol aksi V7 harus tetap bisa dimainkan");
                assertNotNull(root.lookup("#battle-log"));

                BattleEngine active = controller.getActiveBattle();
                while (active.getState() == BattleState.PLAYER_TURN) {
                    ((Button) root.lookup("#battle-attack")).fire();
                    root.applyCss();
                    root.layout();
                }
                assertEquals(BattleState.WON, active.getState());
                assertNotNull(root.lookup("#battle-result"));
                return null;
            });
        } finally {
            fx(() -> {
                stage.close();
                return null;
            });
        }
    }

    @Test
    void rendersAllNineClassBossCombinationsAndOptionalQaEvidenceWithoutAwt() throws Exception {
        String qaProp = System.getProperty("studyquest.qa.dir");
        Path qaDir = (qaProp != null && !qaProp.isBlank()) ? Path.of(qaProp) : null;
        if (qaDir != null) {
            Files.createDirectories(qaDir);
        }

        String[] classes = {"Warrior", "Archer", "Mage"};
        MonsterType[] bosses = {MonsterType.SLIME, MonsterType.GOBLIN, MonsterType.DRAGON};

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                stage.setX(-2000);
                stage.setY(-2000);
                stage.show();
                return null;
            });

            for (String heroClass : classes) {
                for (MonsterType bossType : bosses) {
                    Path subDir = folder.resolve("combo-" + heroClass + "-" + bossType.name());
                    GameController ctrl = new GameController(new FileDataRepository(subDir));
                    ctrl.register("u" + heroClass.toLowerCase() + bossType.name().toLowerCase(), "secret123");
                    ctrl.createCharacter(heroClass, heroClass + "Hero");
                    Character hero = ctrl.getState().getUser().getCharacter();
                    hero.gainXP(200_000);
                    hero.getInventory().addGold(500_000);
                    if ("Archer".equals(heroClass)) {
                        ctrl.buyItem("COSMIC_BOW");
                        ctrl.buyItem("SUN_ARMOR");
                        hero = ctrl.getState().getUser().getCharacter();
                        hero.getInventory().equip(findById(hero, "COSMIC_BOW"), hero);
                        hero.getInventory().equip(findById(hero, "SUN_ARMOR"), hero);
                    } else if ("Mage".equals(heroClass)) {
                        ctrl.buyItem("STAR_STAFF");
                        ctrl.buyItem("OBSIDIAN_ARMOR");
                        hero = ctrl.getState().getUser().getCharacter();
                        hero.getInventory().equip(findById(hero, "STAR_STAFF"), hero);
                        hero.getInventory().equip(findById(hero, "OBSIDIAN_ARMOR"), hero);
                    } else {
                        ctrl.buyItem("DIAMOND_SWORD");
                        ctrl.buyItem("GOLD_ARMOR");
                        hero = ctrl.getState().getUser().getCharacter();
                        hero.getInventory().equip(findById(hero, "DIAMOND_SWORD"), hero);
                        hero.getInventory().equip(findById(hero, "GOLD_ARMOR"), hero);
                    }
                    ctrl.buyItem("POT_HP");
                    BossQuest quest = ctrl.createBossQuest("Boss " + bossType.getDisplayName(), "",
                            LocalDate.now().plusDays(5), Difficulty.EASY, bossType, List.of("Sub 1"));
                    if ("Archer".equals(heroClass) && bossType == MonsterType.DRAGON) {
                        ctrl.toggleSubTask(quest.getId(), 0);
                    }

                    WritableImage snap = fx(() -> {
                        Router router = new Router(ctrl, stage, root);
                        BattlePanel bp = new BattlePanel(ctrl, router);
                        router.registerPanel("S10", bp);
                        bp.prepareBossLaunch(quest.getId(), false);
                        router.show("S10");
                        root.applyCss();
                        root.layout();
                        BattleArena arena = bp.getArenaForTest();
                        assertNotNull(arena);
                        assertEquals(3, arena.getIntegerScale(),
                                "Kombinasi " + heroClass + " vs " + bossType + " harus tampil pada skala 3x");
                        assertEquals(1152.0, arena.getCanvas().getWidth(), 0.5);
                        assertEquals(288.0, arena.getCanvas().getHeight(), 0.5);
                        assertVisibleInScene(root, "#battle-attack");
                        assertVisibleInScene(root, "#battle-surrender");
                        return root.snapshot(new SnapshotParameters(), null);
                    });
                    assertTrue(hasNonUniformPixels(snap));
                    if (qaDir != null) {
                        writePngNoAwt(snap, qaDir.resolve("s10-" + heroClass.toLowerCase() + "-" + bossType.name().toLowerCase() + ".png"));
                    }

                    if ("Archer".equals(heroClass) && bossType == MonsterType.DRAGON) {
                        WritableImage[] turnFrames = fx(() -> {
                            BattleArena arena = (BattleArena) root.lookup("#battle-arena");
                            ((Button) root.lookup("#battle-attack")).fire();
                            arena.advanceClockForTest(240);
                            WritableImage strikeFrame = root.snapshot(new SnapshotParameters(), null);
                            arena.advanceClockForTest(140);
                            WritableImage hitFrame = root.snapshot(new SnapshotParameters(), null);
                            arena.advanceClockForTest(420);
                            WritableImage responseFrame = root.snapshot(new SnapshotParameters(), null);
                            arena.finishPlaybackNow();
                            root.applyCss();
                            root.layout();

                            ((Button) root.lookup("#battle-use-item")).fire();
                            arena.advanceClockForTest(220);
                            WritableImage itemFrame = root.snapshot(new SnapshotParameters(), null);
                            arena.finishPlaybackNow();
                            root.applyCss();
                            root.layout();

                            BattleEngine eng = ctrl.getActiveBattle();
                            int guard = 0;
                            while (eng.getState() == BattleState.PLAYER_TURN && guard++ < 40) {
                                Button skillBtn = (Button) root.lookup("#battle-skill");
                                Button actionBtn = (skillBtn != null && !skillBtn.isDisabled())
                                        ? skillBtn
                                        : (Button) root.lookup("#battle-attack");
                                actionBtn.fire();
                                if (root.lookup("#battle-arena") instanceof BattleArena live) {
                                    live.finishPlaybackNow();
                                }
                                root.applyCss();
                                root.layout();
                            }
                            assertEquals(BattleState.WON, eng.getState());
                            WritableImage winFrame = root.snapshot(new SnapshotParameters(), null);
                            return new WritableImage[]{strikeFrame, hitFrame, responseFrame, itemFrame, winFrame};
                        });
                        if (qaDir != null) {
                            writePngNoAwt(turnFrames[0], qaDir.resolve("s10-archer-dragon-turn-strike.png"));
                            writePngNoAwt(turnFrames[1], qaDir.resolve("s10-archer-dragon-turn-hit.png"));
                            writePngNoAwt(turnFrames[2], qaDir.resolve("s10-archer-dragon-turn-response.png"));
                            writePngNoAwt(turnFrames[3], qaDir.resolve("s10-archer-dragon-use-item.png"));
                            writePngNoAwt(turnFrames[4], qaDir.resolve("s10-archer-dragon-victory.png"));
                        }
                    }
                }
            }
        } finally {
            fx(() -> {
                stage.close();
                return null;
            });
        }
    }

    @Test
    void naturalDefeatSaveFailurePlaybackSkipFallbackRefreshAndStaleCallback() throws Exception {
        verifyTerminalLossPlayback(false, false, false);
        verifyTerminalLossPlayback(true, false, false);
        verifyTerminalLossPlayback(false, true, false);
        verifyTerminalLossPlayback(false, false, true);
    }

    private void verifyTerminalLossPlayback(boolean useSkip, boolean failingArena, boolean refreshWhileBusy)
            throws Exception {
        String tag = "lossplay" + (useSkip ? "skip" : "norm")
                + (failingArena ? "fail" : "ok")
                + (refreshWhileBusy ? "ref" : "no");
        CountingFailRepo repo = new CountingFailRepo(folder.resolve(tag));
        GameController controller = new GameController(repo);
        controller.register(tag, "secret123");
        controller.createCharacter("Mage", "ArenaMage");
        BossQuest dragon = controller.createBossQuest("Boss Naga Arena", "", LocalDate.now().plusDays(5),
                Difficulty.EXTREME, MonsterType.DRAGON, List.of("Sub 1"));

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            BattlePanel panel = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router router = new Router(controller, stage, root);
                BattlePanel bp = new BattlePanel(controller, router);
                if (failingArena) {
                    bp.setArenaFactoryForTest(onFailure -> new BattleArena(
                            (g, h, w, a, b, act, resp, sec, prog) -> {
                                throw new IllegalStateException("Gagal render arena");
                            }, onFailure));
                }
                router.registerPanel("S10", bp);
                bp.prepareBossLaunch(dragon.getId(), false);
                router.show("S10");
                stage.setX(-2000);
                stage.setY(-2000);
                stage.show();
                root.applyCss();
                root.layout();
                return bp;
            });

            BattleEngine engine = controller.getActiveBattle();
            int savesBeforeBattle = repo.attempts.get();
            repo.failNextSave = true;

            fx(() -> {
                int guard = 0;
                while (engine.getState() == BattleState.PLAYER_TURN && guard++ < 200) {
                    int turnsBefore = engine.getMonster().getTurnCount();
                    Button attackBtn = (Button) root.lookup("#battle-attack");
                    Button surrenderBtn = (Button) root.lookup("#battle-surrender");
                    attackBtn.fire();
                    if (engine.getState() == BattleState.LOST) {
                        assertEquals(turnsBefore + 1, engine.getMonster().getTurnCount());
                        assertEquals(savesBeforeBattle + 1, repo.attempts.get());
                        assertEquals(0, repo.successes.get() - savesBeforeBattle);
                        if (!failingArena) {
                            assertTrue(panel.isBusyForTest());
                            attackBtn.fire();
                            surrenderBtn.fire();
                            assertEquals(turnsBefore + 1, engine.getMonster().getTurnCount());
                            assertEquals(savesBeforeBattle + 1, repo.attempts.get());
                            if (refreshWhileBusy) {
                                panel.refresh();
                                assertFalse(panel.isBusyForTest());
                                panel.advancePlaybackForTest(1200);
                                assertFalse(panel.finishPlaybackNowForTest());
                            } else if (useSkip) {
                                assertTrue(panel.finishPlaybackNowForTest());
                            } else {
                                panel.advancePlaybackForTest(1000);
                            }
                        }
                        root.applyCss();
                        root.layout();
                        break;
                    }
                    if (!failingArena && panel.isBusyForTest()) {
                        panel.finishPlaybackNowForTest();
                    }
                    root.applyCss();
                    root.layout();
                }

                assertEquals(BattleState.LOST, engine.getState());
                assertFalse(panel.isBusyForTest());
                assertEquals(savesBeforeBattle + 1, repo.attempts.get());
                assertNotNull(root.lookup("#battle-result"));
                assertNotNull(root.lookup("#battle-unsaved-warning"));
                Button retryBtn = (Button) root.lookup("#battle-retry-save");
                assertNotNull(retryBtn);
                if (!refreshWhileBusy) {
                    assertSame(retryBtn, root.getScene().getFocusOwner());
                }

                retryBtn.fire();
                root.applyCss();
                root.layout();
                assertFalse(panel.isBusyForTest());
                assertEquals(savesBeforeBattle + 2, repo.attempts.get());
                assertNull(root.lookup("#battle-unsaved-warning"));
                assertNull(root.lookup("#battle-retry-save"));
                assertFalse(((Button) root.lookup("#battle-again")).isDisabled());
                return null;
            });
        } finally {
            fx(() -> {
                stage.close();
                return null;
            });
        }
    }

    private static final class CountingFailRepo implements DataRepository {
        private final FileDataRepository delegate;
        final AtomicInteger attempts = new AtomicInteger();
        final AtomicInteger successes = new AtomicInteger();
        boolean failNextSave;

        CountingFailRepo(Path dir) {
            this.delegate = new FileDataRepository(dir);
        }

        @Override
        public void save(GameState state) throws IOException {
            attempts.incrementAndGet();
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Simulasi gagal simpan arena.");
            }
            delegate.save(state);
            successes.incrementAndGet();
        }

        @Override
        public GameState load(String username) throws IOException {
            return delegate.load(username);
        }

        @Override
        public boolean exists(String username) {
            return delegate.exists(username);
        }
    }

    private static void writePngNoAwt(WritableImage img, Path out) throws IOException {
        int w = (int) img.getWidth();
        int h = (int) img.getHeight();
        PixelReader pr = img.getPixelReader();
        ByteArrayOutputStream raw = new ByteArrayOutputStream(h * (1 + w * 4));
        for (int y = 0; y < h; y++) {
            raw.write(0);
            for (int x = 0; x < w; x++) {
                int argb = pr.getArgb(x, y);
                raw.write((argb >> 16) & 0xff);
                raw.write((argb >> 8) & 0xff);
                raw.write(argb & 0xff);
                raw.write((argb >> 24) & 0xff);
            }
        }
        ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        try (DeflaterOutputStream dos = new DeflaterOutputStream(compressed)) {
            dos.write(raw.toByteArray());
        }
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        png.write(new byte[]{(byte) 137, 80, 78, 71, 13, 10, 26, 10});
        ByteArrayOutputStream ihdr = new ByteArrayOutputStream(13);
        try (DataOutputStream d = new DataOutputStream(ihdr)) {
            d.writeInt(w);
            d.writeInt(h);
            d.writeByte(8);
            d.writeByte(6);
            d.writeByte(0);
            d.writeByte(0);
            d.writeByte(0);
        }
        writeChunk(png, "IHDR", ihdr.toByteArray());
        writeChunk(png, "IDAT", compressed.toByteArray());
        writeChunk(png, "IEND", new byte[0]);
        Files.write(out, png.toByteArray());
    }

    private static void writeChunk(ByteArrayOutputStream out, String type, byte[] data) throws IOException {
        DataOutputStream d = new DataOutputStream(out);
        d.writeInt(data.length);
        byte[] typeBytes = type.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        out.write(typeBytes);
        out.write(data);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(data);
        d.writeInt((int) crc.getValue());
    }

    private static void assertVisibleInScene(StackPane root, String selector) {
        Node node = root.lookup(selector);
        assertNotNull(node, "Node " + selector + " harus ada");
        Bounds bounds = node.localToScene(node.getBoundsInLocal());
        assertTrue(bounds.getWidth() > 0 && bounds.getHeight() > 0, selector + " harus punya ukuran positif");
        assertTrue(bounds.getMinX() >= 0 && bounds.getMaxX() <= 1280.5,
                selector + " keluar batas X 1280: " + bounds);
        assertTrue(bounds.getMinY() >= 0 && bounds.getMaxY() <= 720.5,
                selector + " keluar batas Y 720: " + bounds);
    }

    private static WritableImage snapshotCanvas(Canvas canvas) {
        return canvas.snapshot(new SnapshotParameters(), null);
    }

    private static int[] capturePixels(Canvas canvas) {
        WritableImage img = snapshotCanvas(canvas);
        int w = (int) img.getWidth();
        int h = (int) img.getHeight();
        int[] argb = new int[w * h];
        PixelReader reader = img.getPixelReader();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                argb[y * w + x] = reader.getArgb(x, y);
            }
        }
        return argb;
    }

    private static boolean hasNonUniformPixels(WritableImage img) {
        PixelReader reader = img.getPixelReader();
        int first = reader.getArgb(0, 0);
        int w = (int) img.getWidth();
        int h = (int) img.getHeight();
        for (int y = 0; y < h; y += 3) {
            for (int x = 0; x < w; x += 3) {
                if (reader.getArgb(x, y) != first) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Equipment findById(Character hero, String id) {
        for (var item : hero.getInventory().getItems()) {
            if (item instanceof Equipment eq && id.equals(eq.getId())) {
                return eq;
            }
        }
        throw new AssertionError("Missing equipment " + id);
    }

    private static void await(BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < deadline) {
            if (fx(condition::getAsBoolean)) {
                return;
            }
            Thread.sleep(25);
        }
        fail("Timeout menunggu kondisi FX");
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(20, TimeUnit.SECONDS);
    }
}
