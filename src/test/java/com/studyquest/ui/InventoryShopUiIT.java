package com.studyquest.ui;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import com.studyquest.MainApp;
import com.studyquest.character.Character;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Item;
import com.studyquest.system.DataRepository;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.ListView;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Uji end-to-end JavaFX untuk S08 (InventoryPanel) dan S09 (ShopPanel) pada ukuran tetap 1280x720. */
class InventoryShopUiIT {
    @TempDir Path folder;

    @BeforeAll
    static void startFx() throws Exception {
        CountDownLatch ready = new CountDownLatch(1);
        Platform.startup(() -> {
            Platform.setImplicitExit(false);
            ready.countDown();
        });
        assertTrue(ready.await(10, TimeUnit.SECONDS), "JavaFX gagal dimulai");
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
    void fullInventoryAndShopClickThroughBoundsDialogAndRollback() throws Exception {
        FailOnceRepository repo = new FailOnceRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("shopui", "secret123");
        controller.createCharacter("Warrior", "Farrel");

        StackPane root = fx(StackPane::new);
        Stage stage = fx(() -> {
            Scene scene = new Scene(root, 1280, 720);
            scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
            Stage s = new Stage();
            s.setScene(scene);
            return s;
        });
        Router router = fx(() -> {
            Router r = new Router(controller, stage, root);
            r.backToHub();
            layout(root);
            return r;
        });

        try {
            // 1. S08 empty state awal dari HubView (#object-S08)
            fx(() -> {
                click(root, "object-S08");
                assertEquals("S08", router.getCurrentScreen());
                assertWithinBounds(root);
                assertNoSlopCopy(root);
                assertTrue(labelText(root, "inventory-empty").contains("Tas masih kosong"));
                assertTrue(button(root, "inventory-primary-action").isDisabled());
                assertTrue(button(root, "inventory-unequip-weapon").isDisabled());
                assertTrue(button(root, "inventory-unequip-armor").isDisabled());
                assertTrue(button(root, "inventory-unequip-accessory").isDisabled());
                click(root, "inventory-back");
                assertEquals("S04", router.getCurrentScreen());
                return null;
            });

            // 2. S09 katalog awal, filter, dan validasi nonaktif saat Lv 1 & Gold 0
            fx(() -> {
                click(root, "object-S09");
                assertEquals("S09", router.getCurrentScreen());
                assertWithinBounds(root);
                assertNoSlopCopy(root);

                ListView<Item> catalog = listView(root, "shop-catalog-list");
                assertEquals(6, catalog.getItems().size());

                toggle(root, "shop-filter-consumable");
                assertEquals(3, catalog.getItems().size());
                toggle(root, "shop-filter-equipment");
                assertEquals(3, catalog.getItems().size());
                toggle(root, "shop-filter-all");
                assertEquals(6, catalog.getItems().size());

                // POT_HP ditolak karena Gold kurang
                catalog.getSelectionModel().select(0);
                layout(root);
                assertTrue(button(root, "shop-buy-button").isDisabled());
                assertTrue(labelText(root, "shop-buy-note").contains("Gold kamu kurang 30"));

                // IRON_SWORD ditolak karena Level kurang (min Lv 2)
                catalog.getSelectionModel().select(3);
                layout(root);
                assertTrue(button(root, "shop-buy-button").isDisabled());
                assertTrue(labelText(root, "shop-buy-note").contains("minimal Lv 2"));

                // Cek tab Jual & Layanan saat kosong + tanpa em dash/emoji
                TabPane tabs = (TabPane) root.lookup("#shop-tabs");
                tabs.getSelectionModel().select(1);
                layout(root);
                assertWithinBounds(root);
                assertNoSlopCopy(root);
                assertTrue(button(root, "shop-sell-button").isDisabled());

                tabs.getSelectionModel().select(2);
                layout(root);
                assertWithinBounds(root);
                assertNoSlopCopy(root);
                assertTrue(button(root, "shop-expand-bag").isDisabled());
                assertTrue(button(root, "shop-upgrade-button").isDisabled());

                tabs.getSelectionModel().select(0);
                layout(root);
                return null;
            });

            // 3. Naikkan ke Lv 2, tambah 1000 Gold, kurangi HP, lalu beli item & pakai layanan
            fx(() -> {
                Character c = controller.getState().getUser().getCharacter();
                c.gainXP(100);
                c.getInventory().addGold(1000);
                c.takeDamage(60);
                controller.saveNow();
                router.show("S09");
                layout(root);

                ListView<Item> catalog = listView(root, "shop-catalog-list");
                // Beli POT_HP (0), IRON_SWORD (3), MAGE_STAFF (4), LEATHER_ARMOR (5)
                for (int idx : new int[] {0, 3, 4, 5}) {
                    catalog.getSelectionModel().select(idx);
                    layout(root);
                    assertFalse(button(root, "shop-buy-button").isDisabled());
                    click(root, "shop-buy-button");
                    assertTrue(labelText(root, "shop-status").contains("berhasil dibeli"));
                }
                assertEquals(690, controller.getState().getUser().getCharacter().getInventory().getGold());

                // Tab Layanan: perluas tas (+1 slot -> 21/25) & upgrade IRON_SWORD (+0 -> +1)
                TabPane tabs = (TabPane) root.lookup("#shop-tabs");
                tabs.getSelectionModel().select(2);
                layout(root);
                assertFalse(button(root, "shop-expand-bag").isDisabled());
                click(root, "shop-expand-bag");
                assertEquals(21, controller.getState().getUser().getCharacter().getInventory().getCapacity());
                assertTrue(labelText(root, "shop-status").contains("21/25"));

                ListView<?> upgradeList = listView(root, "shop-upgrade-list");
                assertEquals(3, upgradeList.getItems().size());
                upgradeList.getSelectionModel().select(0); // IRON_SWORD
                layout(root);
                assertFalse(button(root, "shop-upgrade-button").isDisabled());
                click(root, "shop-upgrade-button");
                assertTrue(labelText(root, "shop-status").contains("berhasil di-upgrade ke +1"));
                assertEquals(540, controller.getState().getUser().getCharacter().getInventory().getGold());

                // Kembali ke HubView -> pastikan HUD Gold ikut diperbarui
                click(root, "shop-back");
                assertEquals("S04", router.getCurrentScreen());
                assertTrue(labelText(root, "hub-hud").contains("Gold 540"));
                return null;
            });

            // 4. S08: filter, pakai consumable (cek HP & empty state filter), pasang, swap, lepas
            fx(() -> {
                click(root, "object-S08");
                assertEquals("S08", router.getCurrentScreen());
                layout(root);

                ListView<Item> bag = listView(root, "inventory-list");
                assertEquals(4, bag.getItems().size());

                // Filter consumable -> pakai POT_HP -> filter consumable jadi empty state
                toggle(root, "inventory-filter-consumable");
                assertEquals(1, bag.getItems().size());
                bag.getSelectionModel().select(0);
                layout(root);
                int hpBefore = controller.getState().getUser().getCharacter().getHp();
                assertEquals("Pakai item", button(root, "inventory-primary-action").getText());
                click(root, "inventory-primary-action");
                assertTrue(controller.getState().getUser().getCharacter().getHp() > hpBefore);
                assertTrue(labelText(root, "inventory-status").contains("Potion HP dipakai"));
                assertEquals(0, bag.getItems().size());
                assertTrue(labelText(root, "inventory-empty").contains("Tidak ada item bertipe ini"));

                // Kembali ke filter Semua -> pasang IRON_SWORD +1, swap dengan MAGE_STAFF, lepas via tombol slot
                toggle(root, "inventory-filter-all");
                assertEquals(3, bag.getItems().size());
                int baseAtk = controller.getState().getUser().getCharacter().getAttack();
                int baseInt = controller.getState().getUser().getCharacter().getIntelligence();
                int baseMaxHp = controller.getState().getUser().getCharacter().getMaxHp();

                bag.getSelectionModel().select(0); // IRON_SWORD +1 (+6 ATK)
                layout(root);
                assertEquals("Pasang ke Weapon", button(root, "inventory-primary-action").getText());
                click(root, "inventory-primary-action");
                assertEquals(baseAtk + 6, controller.getState().getUser().getCharacter().getAttack());
                assertFalse(button(root, "inventory-unequip-weapon").isDisabled());

                // Pilih MAGE_STAFF -> cek catatan swap -> pasang
                bag.getSelectionModel().select(0); // MAGE_STAFF (+6 INT)
                layout(root);
                assertTrue(labelText(root, "inventory-action-note").contains("Akan menukar Iron Sword +1"));
                click(root, "inventory-primary-action");
                assertEquals(baseAtk, controller.getState().getUser().getCharacter().getAttack());
                assertEquals(baseInt + 6, controller.getState().getUser().getCharacter().getIntelligence());

                // Lepas MAGE_STAFF lewat tombol slot -> pasang ulang IRON_SWORD +1 dan LEATHER_ARMOR
                click(root, "inventory-unequip-weapon");
                assertNull(controller.getState().getUser().getCharacter().getInventory().getEquipped(EquipSlot.WEAPON));
                assertEquals(baseInt, controller.getState().getUser().getCharacter().getIntelligence());

                // Pasang LEATHER_ARMOR (indeks 0) dan IRON_SWORD +1 (indeks 0 setelah armor terpasang)
                for (int i = 0; i < bag.getItems().size(); i++) {
                    if ("LEATHER_ARMOR".equals(bag.getItems().get(i).getId())) {
                        bag.getSelectionModel().select(i);
                        break;
                    }
                }
                layout(root);
                click(root, "inventory-primary-action");
                assertEquals(baseMaxHp + 30, controller.getState().getUser().getCharacter().getMaxHp());

                for (int i = 0; i < bag.getItems().size(); i++) {
                    if ("IRON_SWORD".equals(bag.getItems().get(i).getId())) {
                        bag.getSelectionModel().select(i);
                        break;
                    }
                }
                layout(root);
                click(root, "inventory-primary-action");
                assertEquals(baseAtk + 6, controller.getState().getUser().getCharacter().getAttack());

                assertWithinBounds(root);
                assertNoSlopCopy(root);
                click(root, "inventory-back");
                return null;
            });

            // 5. S09: upgrade equipment terpasang + jual bag item + konfirmasi Alert jual item terpasang (Cancel lalu OK)
            fx(() -> {
                click(root, "object-S09");
                TabPane tabs = (TabPane) root.lookup("#shop-tabs");
                tabs.getSelectionModel().select(2);
                layout(root);

                int atkBefore = controller.getState().getUser().getCharacter().getAttack();
                ListView<?> upgradeList = listView(root, "shop-upgrade-list");
                upgradeList.getSelectionModel().select(0); // [Terpasang] Iron Sword +1
                layout(root);
                click(root, "shop-upgrade-button");
                assertEquals(atkBefore + 1, controller.getState().getUser().getCharacter().getAttack());
                assertTrue(labelText(root, "shop-status").contains("Stat karakter ikut diperbarui"));

                // Tab Jual: jual MAGE_STAFF di tas (langsung tanpa dialog)
                tabs.getSelectionModel().select(1);
                layout(root);
                ListView<?> sellList = listView(root, "shop-sell-list");
                assertEquals(3, sellList.getItems().size()); // 2 terpasang + 1 di tas
                int goldBeforeBagSell = controller.getState().getUser().getCharacter().getInventory().getGold();
                sellList.getSelectionModel().select(2); // MAGE_STAFF di tas
                layout(root);
                click(root, "shop-sell-button");
                assertEquals(goldBeforeBagSell + 50,
                        controller.getState().getUser().getCharacter().getInventory().getGold());
                assertTrue(labelText(root, "shop-status").contains("+50 Gold"));

                // Pilih [Terpasang] Iron Sword +2 (indeks 0)
                sellList.getSelectionModel().select(0);
                layout(root);
                assertTrue(labelText(root, "shop-sell-note").contains("sedang terpasang"));
                return null;
            });

            // Jual item terpasang: klik CANCEL -> batal tanpa perubahan
            int atkBeforeCancel = fx(() -> controller.getState().getUser().getCharacter().getAttack());
            clickButtonAndChooseDialog(root, "shop-sell-button", ButtonType.CANCEL);
            fx(() -> {
                assertNotNull(controller.getState().getUser().getCharacter().getInventory().getEquipped(EquipSlot.WEAPON));
                assertEquals(atkBeforeCancel, controller.getState().getUser().getCharacter().getAttack());
                return null;
            });

            // Jual item terpasang: klik OK -> terjual, stat turun, gold bertambah +50
            int goldBeforeEqSell = fx(() -> controller.getState().getUser().getCharacter().getInventory().getGold());
            clickButtonAndChooseDialog(root, "shop-sell-button", ButtonType.OK);
            fx(() -> {
                assertNull(controller.getState().getUser().getCharacter().getInventory().getEquipped(EquipSlot.WEAPON));
                assertEquals(atkBeforeCancel - 7, controller.getState().getUser().getCharacter().getAttack());
                assertEquals(goldBeforeEqSell + 50,
                        controller.getState().getUser().getCharacter().getInventory().getGold());
                assertTrue(labelText(root, "shop-status").contains("+50 Gold"));
                return null;
            });

            // 6. Verifikasi error gagal simpan tidak terhapus oleh refresh di S09 dan S08
            fx(() -> {
                TabPane tabs = (TabPane) root.lookup("#shop-tabs");
                tabs.getSelectionModel().select(0);
                layout(root);
                ListView<Item> catalog = listView(root, "shop-catalog-list");
                catalog.getSelectionModel().select(0); // POT_HP
                layout(root);
                int goldBeforeFail = controller.getState().getUser().getCharacter().getInventory().getGold();
                repo.failNextSave = true;
                click(root, "shop-buy-button");
                assertTrue(labelText(root, "shop-status").contains("belum tersimpan"));
                assertEquals(goldBeforeFail, controller.getState().getUser().getCharacter().getInventory().getGold());

                click(root, "shop-back");
                click(root, "object-S08");
                layout(root);
                Equipment equippedArmor = controller.getState().getUser().getCharacter().getInventory()
                        .getEquipped(EquipSlot.ARMOR);
                assertNotNull(equippedArmor);
                repo.failNextSave = true;
                click(root, "inventory-unequip-armor");
                assertTrue(labelText(root, "inventory-status").contains("belum tersimpan"));
                assertNotNull(controller.getState().getUser().getCharacter().getInventory()
                        .getEquipped(EquipSlot.ARMOR));
                return null;
            });
        } finally {
            fx(() -> {
                stage.close();
                return null;
            });
        }
    }

    private static void clickButtonAndChooseDialog(StackPane root, String buttonId, ButtonType choice) throws Exception {
        FutureTask<Void> action = new FutureTask<>(() -> {
            ((Button) root.lookup("#" + buttonId)).fire();
            return null;
        });
        Platform.runLater(action);
        await(() -> Window.getWindows().stream().anyMatch(w -> w.isShowing()
                && w.getScene() != null && w.getScene().getRoot() instanceof DialogPane));
        fx(() -> {
            Window dialogWindow = Window.getWindows().stream()
                    .filter(w -> w.isShowing() && w.getScene() != null && w.getScene().getRoot() instanceof DialogPane)
                    .findFirst()
                    .orElseThrow();
            DialogPane pane = (DialogPane) dialogWindow.getScene().getRoot();
            Button targetButton = (Button) pane.lookupButton(choice);
            assertNotNull(targetButton, "Tombol dialog " + choice + " tidak ditemukan");
            targetButton.fire();
            return null;
        });
        action.get(10, TimeUnit.SECONDS);
    }

    private static void assertWithinBounds(StackPane root) {
        layout(root);
        assertTrue(root.getLayoutBounds().getWidth() <= 1280.0,
                "Lebar panel melebihi 1280px: " + root.getLayoutBounds().getWidth());
        assertTrue(root.getLayoutBounds().getHeight() <= 720.0,
                "Tinggi panel melebihi 720px: " + root.getLayoutBounds().getHeight());
    }

    private static void assertNoSlopCopy(Parent root) {
        checkNodeCopy(root);
    }

    private static void checkNodeCopy(Node node) {
        if (node instanceof Labeled labeled && labeled.getText() != null) {
            String text = labeled.getText();
            assertFalse(text.contains("\u2014"), "Ditemukan em dash pada teks UI: " + text);
            assertFalse(containsDecorativeEmoji(text), "Ditemukan emoji dekoratif pada teks UI: " + text);
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                checkNodeCopy(child);
            }
        }
    }

    private static boolean containsDecorativeEmoji(String text) {
        return text.codePoints().anyMatch(cp ->
                (cp >= 0x1F000 && cp <= 0x1FAFF) || (cp >= 0x2600 && cp <= 0x27BF));
    }

    private static void layout(StackPane root) {
        root.applyCss();
        root.layout();
    }

    private static void click(StackPane root, String id) {
        button(root, id).fire();
        layout(root);
    }

    private static void toggle(StackPane root, String id) {
        ToggleButton btn = (ToggleButton) root.lookup("#" + id);
        assertNotNull(btn, "ToggleButton #" + id + " tidak ditemukan");
        btn.fire();
        layout(root);
    }

    private static Button button(StackPane root, String id) {
        Button btn = (Button) root.lookup("#" + id);
        assertNotNull(btn, "Button #" + id + " tidak ditemukan");
        return btn;
    }

    private static String labelText(StackPane root, String id) {
        Label label = (Label) root.lookup("#" + id);
        assertNotNull(label, "Label #" + id + " tidak ditemukan");
        return label.getText();
    }

    @SuppressWarnings("unchecked")
    private static <T> ListView<T> listView(StackPane root, String id) {
        ListView<T> list = (ListView<T>) root.lookup("#" + id);
        assertNotNull(list, "ListView #" + id + " tidak ditemukan");
        return list;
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
        return task.get(20, TimeUnit.SECONDS);
    }

    private static final class FailOnceRepository implements DataRepository {
        private final FileDataRepository delegate;
        boolean failNextSave;

        private FailOnceRepository(Path folder) {
            this.delegate = new FileDataRepository(folder);
        }

        @Override
        public void save(GameState state) throws IOException {
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Gagal simpan sementara.");
            }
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
