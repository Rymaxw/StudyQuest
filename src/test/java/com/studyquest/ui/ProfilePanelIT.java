package com.studyquest.ui;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;
import com.studyquest.MainApp;
import com.studyquest.battle.Slime;
import com.studyquest.character.Character;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Rarity;
import com.studyquest.system.DataRepository;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProfilePanelIT {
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
    void profileDisplaysAllJobsEquipmentUpgradesReloadSwitchAccountAndRemainsReadOnly() throws Exception {
        Path evidenceDir = resolveEvidenceDir();
        CountingRepository repo = new CountingRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("warrior_p", "secret123");
        controller.createCharacter("Warrior", "Arka");

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.show("S04");
                stage.setX(-2000);
                stage.setY(-2000);
                stage.show();
                root.applyCss();
                root.layout();
                return r;
            });

            int savesBeforeProfile = repo.saveCalls.get();
            List<Long> openLatenciesUs = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                long t0 = System.nanoTime();
                fx(() -> {
                    router.show("PROFILE");
                    root.applyCss();
                    root.layout();
                    return null;
                });
                openLatenciesUs.add(TimeUnit.NANOSECONDS.toMicros(System.nanoTime() - t0));
                fx(() -> {
                    ((Button) root.lookup("#profile-back")).fire();
                    return null;
                });
            }
            fx(() -> {
                router.show("PROFILE");
                root.applyCss();
                root.layout();
                return null;
            });
            assertEquals(savesBeforeProfile, repo.saveCalls.get(), "Membuka profil berulang tidak boleh memicu save");

            fx(() -> {
                assertEquals("Arka", ((Label) root.lookup("#profile-name")).getText());
                assertEquals("Warrior • Level 1", ((Label) root.lookup("#profile-class-level")).getText());
                assertEquals("120/120", ((Label) root.lookup("#profile-hp-value")).getText());
                assertEquals("30/30", ((Label) root.lookup("#profile-mp-value")).getText());
                assertEquals("0/100", ((Label) root.lookup("#profile-xp-value")).getText());
                assertEquals("14", ((Label) root.lookup("#profile-atk")).getText());
                assertEquals("4", ((Label) root.lookup("#profile-int")).getText());
                assertTrue(((Label) root.lookup("#profile-detail")).getText().contains("PowerStrike"));
                assertFalse(root.lookup("#profile-skill-mp-note").isVisible());
                assertEquals("Kosong", ((Label) root.lookup("#profile-equip-weapon")).getText());
                assertEquals("Kosong", ((Label) root.lookup("#profile-equip-armor")).getText());
                assertEquals("Kosong", ((Label) root.lookup("#profile-equip-accessory")).getText());

                ImageView portrait = (ImageView) root.lookup("#profile-portrait-image");
                assertNotNull(portrait, "Potret sprite sheet harus tampil dari HubView.getAvatarArt()");
                assertEquals(96.0, portrait.getFitWidth(), 0.1);
                assertEquals(96.0, portrait.getFitHeight(), 0.1);
                assertEquals(new Rectangle2D(8, 2, 32, 32), portrait.getViewport());
                assertFalse(portrait.isSmooth());
                assertFalse(portrait.isFocusTraversable());
                assertTrue(portrait.isMouseTransparent());
                return null;
            });

            Character c = controller.getState().getUser().getCharacter();
            c.getInventory().addGold(2000);
            Equipment swordA = new Equipment("EQ_SWORD", "Pedang Latihan", "Weapon", 50, Rarity.COMMON, 1,
                    EquipSlot.WEAPON, 0, 4, 0);
            Equipment swordB = new Equipment("EQ_SWORD", "Pedang Latihan", "Weapon", 50, Rarity.RARE, 1,
                    EquipSlot.WEAPON, 0, 7, 0);
            Equipment armor = new Equipment("EQ_ARMOR", "Zirah Kulit", "Armor", 60, Rarity.COMMON, 1,
                    EquipSlot.ARMOR, 25, 0, 0);
            Equipment ring = new Equipment("EQ_RING", "Cincin Fokus", "Accessory", 80, Rarity.EPIC, 1,
                    EquipSlot.ACCESSORY, 0, 0, 3);
            c.getInventory().addItem(swordA);
            c.getInventory().addItem(swordB);
            c.getInventory().addItem(armor);
            c.getInventory().addItem(ring);
            swordA.use(c);
            armor.use(c);
            ring.use(c);
            swordB.use(c);
            for (int u = 0; u < 5; u++) {
                swordB.upgrade();
                c.modifyStat(com.studyquest.character.StatType.ATK, Equipment.UPGRADE_STAT_STEP);
            }
            controller.saveNow();

            int expectedAtk = c.getAttack();
            int expectedMaxHp = c.getMaxHp();
            int expectedInt = c.getIntelligence();
            int savesAfterEquip = repo.saveCalls.get();

            fx(() -> {
                router.show("PROFILE");
                root.applyCss();
                root.layout();
                assertEquals(String.valueOf(expectedAtk), ((Label) root.lookup("#profile-atk")).getText());
                assertEquals(String.valueOf(expectedInt), ((Label) root.lookup("#profile-int")).getText());
                assertEquals("120/" + expectedMaxHp, ((Label) root.lookup("#profile-hp-value")).getText());
                assertEquals("Pedang Latihan +5", ((Label) root.lookup("#profile-equip-weapon")).getText());
                assertTrue(((Label) root.lookup("#profile-equip-bonus-weapon")).getText().contains("+12 ATK"));
                assertEquals("Zirah Kulit", ((Label) root.lookup("#profile-equip-armor")).getText());
                assertEquals("Cincin Fokus", ((Label) root.lookup("#profile-equip-accessory")).getText());
                if (evidenceDir != null) {
                    saveSnapshot(stage.getScene(), evidenceDir.resolve("3C_profile_warrior_equipped_plus5.png"));
                }
                return null;
            });
            assertEquals(savesAfterEquip, repo.saveCalls.get());

            controller.unequip(EquipSlot.WEAPON);
            fx(() -> {
                router.show("PROFILE");
                root.applyCss();
                root.layout();
                assertEquals("Kosong", ((Label) root.lookup("#profile-equip-weapon")).getText());
                assertEquals("14", ((Label) root.lookup("#profile-atk")).getText());
                return null;
            });

            controller.logout();
            GameController reloaded = new GameController(repo);
            reloaded.login("warrior_p", "secret123");
            assertEquals(145, reloaded.getState().getUser().getCharacter().getMaxHp());

            reloaded.logout();
            controller.register("mage_long", "secret123");
            controller.createCharacter("Mage", "W".repeat(20));
            Character mage = controller.getState().getUser().getCharacter();
            mage.setHpToOne();
            mage.gainXP(mage.xpToNextLevel() - 1);
            Slime dummy = new Slime(200, 5);
            for (int cast = 0; cast < 4; cast++) {
                mage.useSkill(0, dummy);
            }
            assertEquals(0, mage.getMp());
            controller.saveNow();

            int hpBefore = mage.getHp();
            int mpBefore = mage.getMp();
            int xpBefore = mage.getXp();
            int savesBeforeMageProfile = repo.saveCalls.get();

            fx(() -> {
                router.show("PROFILE");
                root.applyCss();
                root.layout();
                assertEquals("W".repeat(20), ((Label) root.lookup("#profile-name")).getText());
                assertEquals("Mage • Level 1", ((Label) root.lookup("#profile-class-level")).getText());
                assertEquals("1/80", ((Label) root.lookup("#profile-hp-value")).getText());
                assertEquals("0/60", ((Label) root.lookup("#profile-mp-value")).getText());
                assertEquals("99/100", ((Label) root.lookup("#profile-xp-value")).getText());
                assertEquals(0.0, ((ProgressBar) root.lookup("#profile-mp-bar")).getProgress(), 0.001);
                assertEquals(0.99, ((ProgressBar) root.lookup("#profile-xp-bar")).getProgress(), 0.001);
                assertTrue(((Label) root.lookup("#profile-detail")).getText().contains("Fireball"));
                assertTrue(root.lookup("#profile-skill-mp-note").isVisible(), "MP 0 harus menandai MP kurang");
                assertEquals("Kosong", ((Label) root.lookup("#profile-equip-armor")).getText(),
                        "Pindah akun tidak boleh membocorkan equipment akun sebelumnya");
                if (evidenceDir != null) {
                    saveSnapshot(stage.getScene(), evidenceDir.resolve("3C_profile_mage_mp0_longname.png"));
                }
                return null;
            });
            assertEquals(hpBefore, mage.getHp());
            assertEquals(mpBefore, mage.getMp());
            assertEquals(xpBefore, mage.getXp());
            assertEquals(savesBeforeMageProfile, repo.saveCalls.get());

            controller.logout();
            controller.register("archer_p", "secret123");
            controller.createCharacter("Archer", "Lira");
            fx(() -> {
                router.show("PROFILE");
                root.applyCss();
                root.layout();
                assertEquals("Archer • Level 1", ((Label) root.lookup("#profile-class-level")).getText());
                assertTrue(((Label) root.lookup("#profile-detail")).getText().contains("PiercingShot"));
                return null;
            });

            if (evidenceDir != null) {
                Files.createDirectories(evidenceDir);
                Files.writeString(evidenceDir.resolve("profile-open-latency-us.txt"),
                        "samples_us=" + openLatenciesUs + "\n", StandardCharsets.UTF_8);
            }
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void profileFallsBackToInitialAndClassWhenAvatarSheetIsMissing() throws Exception {
        Path evidenceDir = resolveEvidenceDir();
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("fallback_p", "secret123");
        controller.createCharacter("Mage", "Nara");

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router router = new Router(controller, stage, root);
                HubAssets emptyAssets = HubAssets.empty();
                assertNull(emptyAssets.getPlayerSheet());
                ProfilePanel fallbackPanel = new ProfilePanel(controller, router);
                root.getChildren().setAll(fallbackPanel.getView());
                fallbackPanel.refresh();
                stage.setX(-2000);
                stage.setY(-2000);
                stage.show();
                root.applyCss();
                root.layout();

                assertNull(root.lookup("#profile-portrait-image"));
                assertNotNull(root.lookup("#profile-portrait-fallback"));
                assertEquals("Nara", ((Label) root.lookup("#profile-name")).getText());
                if (evidenceDir != null) {
                    saveSnapshot(scene, evidenceDir.resolve("3C_profile_fallback_no_sheet.png"));
                }
                return null;
            });
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    private static Path resolveEvidenceDir() {
        String dir = System.getProperty("studyquest.profile.evidenceDir");
        return (dir == null || dir.isBlank()) ? null : Path.of(dir);
    }

    private static void saveSnapshot(Scene scene, Path output) throws IOException {
        WritableImage image = scene.snapshot(null);
        int width = (int) image.getWidth();
        int height = (int) image.getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        Files.createDirectories(output.getParent());
        PixelReader reader = image.getPixelReader();
        ByteArrayOutputStream raw = new ByteArrayOutputStream(height * (1 + width * 4));
        for (int y = 0; y < height; y++) {
            raw.write(0);
            for (int x = 0; x < width; x++) {
                int argb = reader.getArgb(x, y);
                raw.write((argb >> 16) & 0xFF);
                raw.write((argb >> 8) & 0xFF);
                raw.write(argb & 0xFF);
                raw.write((argb >> 24) & 0xFF);
            }
        }
        ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        try (DeflaterOutputStream deflater = new DeflaterOutputStream(compressed)) {
            deflater.write(raw.toByteArray());
        }
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(output))) {
            out.write(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});
            ByteArrayOutputStream ihdr = new ByteArrayOutputStream(13);
            try (DataOutputStream ihdrOut = new DataOutputStream(ihdr)) {
                ihdrOut.writeInt(width);
                ihdrOut.writeInt(height);
                ihdrOut.writeByte(8);
                ihdrOut.writeByte(6);
                ihdrOut.writeByte(0);
                ihdrOut.writeByte(0);
                ihdrOut.writeByte(0);
            }
            writeChunk(out, "IHDR", ihdr.toByteArray());
            writeChunk(out, "IDAT", compressed.toByteArray());
            writeChunk(out, "IEND", new byte[0]);
        }
    }

    private static void writeChunk(DataOutputStream out, String type, byte[] data) throws IOException {
        out.writeInt(data.length);
        byte[] typeBytes = type.getBytes(StandardCharsets.US_ASCII);
        out.write(typeBytes);
        out.write(data);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(data);
        out.writeInt((int) crc.getValue());
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(15, TimeUnit.SECONDS);
    }

    private static final class CountingRepository implements DataRepository {
        private final FileDataRepository delegate;
        final AtomicInteger saveCalls = new AtomicInteger();

        CountingRepository(Path folder) {
            this.delegate = new FileDataRepository(folder);
        }

        @Override
        public void save(GameState state) throws IOException {
            saveCalls.incrementAndGet();
            delegate.save(state);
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
}
