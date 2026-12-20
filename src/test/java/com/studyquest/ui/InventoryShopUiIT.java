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
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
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

        if (root.lookup("#inventory-panel") != null) {
            assertNodeWithinSceneBounds(root, "inventory-panel");
            assertNodeWithinSceneBounds(root, "inventory-primary-action");
            assertNodeWithinSceneBounds(root, "inventory-status");
            assertNodeWithinSceneBounds(root, "inventory-unequip-armor");
            assertNodeWithinSceneBounds(root, "inventory-back");
        }
        if (root.lookup("#shop-panel") != null) {
            assertNodeWithinSceneBounds(root, "shop-panel");
            assertNodeWithinSceneBounds(root, "shop-status");
            assertNodeWithinSceneBounds(root, "shop-back");
            TabPane tabs = (TabPane) root.lookup("#shop-tabs");
            if (tabs != null && tabs.getSelectionModel().getSelectedItem() != null) {
                Tab activeTab = tabs.getSelectionModel().getSelectedItem();
                if ("shop-tab-buy".equals(activeTab.getId())) {
                    assertNodeWithinSceneBounds(root, "shop-buy-button");
                } else if ("shop-tab-sell".equals(activeTab.getId())) {
                    assertNodeWithinSceneBounds(root, "shop-sell-button");
                } else if ("shop-tab-services".equals(activeTab.getId())) {
                    assertNodeWithinSceneBounds(root, "shop-expand-bag");
                    assertNodeWithinSceneBounds(root, "shop-upgrade-button");
                }
            }
        }
    }

    private static void assertNodeWithinSceneBounds(StackPane root, String id) {
        Node node = root.lookup("#" + id);
        assertNotNull(node, "Node #" + id + " tidak ditemukan");
        if (!node.isVisible()) {
            return;
        }
        Bounds bounds = node.localToScene(node.getLayoutBounds());
        assertTrue(bounds.getMinX() >= -1.0,
                "Node #" + id + " keluar kiri layar: minX=" + bounds.getMinX());
        assertTrue(bounds.getMinY() >= -1.0,
                "Node #" + id + " keluar atas layar: minY=" + bounds.getMinY());
        assertTrue(bounds.getMaxX() <= 1281.0,
                "Node #" + id + " keluar kanan layar: maxX=" + bounds.getMaxX());
        assertTrue(bounds.getMaxY() <= 721.0,
                "Node #" + id + " keluar bawah layar: maxY=" + bounds.getMaxY());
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

    @Test
    void sellTabRequiresExplicitSelectionAndPreventsAccidentalSecondSell() throws Exception {
        FailOnceRepository repo = new FailOnceRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("sellguard", "secret123");
        controller.createCharacter("Warrior", "Penjual");
        controller.getState().getUser().getCharacter().gainXP(100); // Lv2
        controller.getState().getUser().getCharacter().getInventory().addGold(2000);
        controller.saveNow();

        // Isi tas: [Iron Sword +1, Mage Staff, Leather Armor, Potion HP]
        controller.buyItem("IRON_SWORD");
        controller.upgradeEquipment((Equipment) controller.getState().getUser().getCharacter().getInventory().getItems().get(0));
        controller.buyItem("MAGE_STAFF");
        controller.buyItem("LEATHER_ARMOR");
        controller.buyItem("POT_HP");

        StackPane root = fx(StackPane::new);
        Stage stage = fx(() -> {
            Scene scene = new Scene(root, 1280, 720);
            scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
            Stage s = new Stage();
            s.setScene(scene);
            return s;
        });
        fx(() -> {
            Router r = new Router(controller, stage, root);
            r.show("S09");
            layout(root);
            return r;
        });

        try {
            fx(() -> {
                TabPane tabs = (TabPane) root.lookup("#shop-tabs");
                tabs.getSelectionModel().select(1); // Jual
                layout(root);
                assertWithinBounds(root);

                ListView<?> sellList = listView(root, "shop-sell-list");
                Button sellButton = button(root, "shop-sell-button");
                assertEquals(-1, sellList.getSelectionModel().getSelectedIndex());
                assertTrue(sellButton.isDisabled());

                // Pilih indeks 1 (Mage Staff), lalu panggil Button.fire() dua kali tanpa memilih ulang
                sellList.getSelectionModel().select(1);
                layout(root);
                assertFalse(sellButton.isDisabled());

                int goldBefore = controller.getState().getUser().getCharacter().getInventory().getGold();
                int savesBefore = repo.saveCount;
                sellButton.fire();
                layout(root);
                sellButton.fire();
                layout(root);

                var freshInv = controller.getState().getUser().getCharacter().getInventory();
                assertEquals(goldBefore + 50, freshInv.getGold());
                assertEquals(3, freshInv.size());
                assertTrue(freshInv.getItems().stream().anyMatch(i -> "LEATHER_ARMOR".equals(i.getId())));
                assertEquals(goldBefore + 50, repo.load("sellguard").getUser().getCharacter().getInventory().getGold());
                assertEquals(savesBefore + 1, repo.saveCount);
                assertEquals(-1, sellList.getSelectionModel().getSelectedIndex());
                assertTrue(sellButton.isDisabled());

                // Upgrade Iron Sword ke +5 lewat tab Layanan, lalu jual baris terakhir (Potion HP) dua kali
                tabs.getSelectionModel().select(2); // Layanan
                layout(root);
                ListView<?> upgradeList = listView(root, "shop-upgrade-list");
                upgradeList.getSelectionModel().select(0); // Iron Sword +1
                layout(root);
                for (int i = 0; i < 4; i++) {
                    click(root, "shop-upgrade-button");
                }
                tabs.getSelectionModel().select(1); // Jual
                layout(root);
                assertEquals(-1, sellList.getSelectionModel().getSelectedIndex());

                int goldBeforeLast = controller.getState().getUser().getCharacter().getInventory().getGold();
                sellList.getSelectionModel().select(2); // baris terakhir: Potion HP
                layout(root);
                sellButton.fire();
                layout(root);
                sellButton.fire();
                layout(root);

                var afterLast = controller.getState().getUser().getCharacter().getInventory();
                assertEquals(goldBeforeLast + 15, afterLast.getGold());
                assertEquals(2, afterLast.size());
                assertEquals(5, ((Equipment) afterLast.getItems().get(0)).getUpgradeLevel());
                assertEquals("LEATHER_ARMOR", afterLast.getItems().get(1).getId());
                assertEquals(-1, sellList.getSelectionModel().getSelectedIndex());
                assertTrue(sellButton.isDisabled());

                // Duplikat dengan level berbeda: beli Iron Sword +0, pilih eksplisit dan jual hanya +0
                tabs.getSelectionModel().select(0);
                layout(root);
                controller.buyItem("IRON_SWORD");
                tabs.getSelectionModel().select(1);
                layout(root);
                // Refresh agar item baru masuk sellList
                click(root, "shop-back");
                click(root, "object-S09");
                TabPane reopenedTabs = (TabPane) root.lookup("#shop-tabs");
                reopenedTabs.getSelectionModel().select(1);
                layout(root);

                ListView<?> reopenedSellList = listView(root, "shop-sell-list");
                Button reopenedSellBtn = button(root, "shop-sell-button");
                assertEquals(3, reopenedSellList.getItems().size());
                reopenedSellList.getSelectionModel().select(2); // Iron Sword +0
                layout(root);
                reopenedSellBtn.fire();
                layout(root);

                var afterDup = controller.getState().getUser().getCharacter().getInventory();
                assertEquals(2, afterDup.size());
                assertEquals(5, ((Equipment) afterDup.getItems().get(0)).getUpgradeLevel());
                assertEquals("LEATHER_ARMOR", afterDup.getItems().get(1).getId());

                // Error FailOnceRepository -> tampilkan error, tanpa mutasi, lalu pilih ulang dan retry
                int goldBeforeFail = afterDup.getGold();
                reopenedSellList.getSelectionModel().select(1); // Leather Armor
                layout(root);
                repo.failNextSave = true;
                reopenedSellBtn.fire();
                layout(root);
                assertTrue(labelText(root, "shop-status").contains("belum tersimpan"));
                assertEquals(goldBeforeFail, controller.getState().getUser().getCharacter().getInventory().getGold());
                assertEquals(2, controller.getState().getUser().getCharacter().getInventory().size());

                reopenedSellList.getSelectionModel().select(1); // pilih ulang eksplisit untuk retry
                layout(root);
                reopenedSellBtn.fire();
                layout(root);
                assertEquals(goldBeforeFail + 40, controller.getState().getUser().getCharacter().getInventory().getGold());
                assertEquals(1, controller.getState().getUser().getCharacter().getInventory().size());

                // Pasang Iron Sword +5 untuk uji CANCEL lalu OK pada item terpasang
                controller.equip((Equipment) controller.getState().getUser().getCharacter().getInventory().getItems().get(0));
                click(root, "shop-back");
                click(root, "object-S09");
                ((TabPane) root.lookup("#shop-tabs")).getSelectionModel().select(1);
                layout(root);
                listView(root, "shop-sell-list").getSelectionModel().select(0);
                layout(root);
                return null;
            });

            int goldBeforeCancel = fx(() -> controller.getState().getUser().getCharacter().getInventory().getGold());
            clickButtonAndChooseDialog(root, "shop-sell-button", ButtonType.CANCEL);
            fx(() -> {
                assertNotNull(controller.getState().getUser().getCharacter().getInventory().getEquipped(EquipSlot.WEAPON));
                assertEquals(goldBeforeCancel, controller.getState().getUser().getCharacter().getInventory().getGold());
                assertEquals(0, listView(root, "shop-sell-list").getSelectionModel().getSelectedIndex());
                return null;
            });

            clickButtonAndChooseDialog(root, "shop-sell-button", ButtonType.OK);
            fx(() -> {
                assertNull(controller.getState().getUser().getCharacter().getInventory().getEquipped(EquipSlot.WEAPON));
                assertEquals(goldBeforeCancel + 50, controller.getState().getUser().getCharacter().getInventory().getGold());
                assertEquals(-1, listView(root, "shop-sell-list").getSelectionModel().getSelectedIndex());
                assertTrue(button(root, "shop-sell-button").isDisabled());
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
    void inventoryDetailReflectsLiveUpgradedBonusesAcrossViews() throws Exception {
        FailOnceRepository repo = new FailOnceRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("detailui", "secret123");
        controller.createCharacter("Warrior", "Penempa");
        controller.getState().getUser().getCharacter().gainXP(100);
        controller.getState().getUser().getCharacter().getInventory().addGold(5000);
        controller.saveNow();

        controller.buyItem("IRON_SWORD"); // idx 0
        controller.buyItem("IRON_SWORD"); // idx 1 (tetap +0)
        controller.buyItem("LEATHER_ARMOR"); // idx 2
        controller.buyItem("MAGE_STAFF"); // idx 3
        controller.buyItem("POT_HP"); // idx 4

        // Upgrade sword[0] +1, armor[2] +5, staff[3] +1
        controller.upgradeEquipment((Equipment) controller.getState().getUser().getCharacter().getInventory().getItems().get(0));
        for (int i = 0; i < 5; i++) {
            controller.upgradeEquipment((Equipment) controller.getState().getUser().getCharacter().getInventory().getItems().get(2));
        }
        controller.upgradeEquipment((Equipment) controller.getState().getUser().getCharacter().getInventory().getItems().get(3));

        StackPane root = fx(StackPane::new);
        Stage stage = fx(() -> {
            Scene scene = new Scene(root, 1280, 720);
            scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
            Stage s = new Stage();
            s.setScene(scene);
            return s;
        });
        fx(() -> {
            Router r = new Router(controller, stage, root);
            r.show("S08");
            layout(root);
            return r;
        });

        try {
            fx(() -> {
                int atkBefore = controller.getState().getUser().getCharacter().getAttack();
                int hpBefore = controller.getState().getUser().getCharacter().getMaxHp();
                ListView<Item> bag = listView(root, "inventory-list");

                // Iron Sword +1 -> judul +1, detail +6 ATK, tanpa +5 ATK
                bag.getSelectionModel().select(0);
                layout(root);
                assertEquals("Iron Sword +1", labelText(root, "inventory-detail-title"));
                assertTrue(labelText(root, "inventory-detail-desc").contains("+6 ATK"));
                assertFalse(labelText(root, "inventory-detail-desc").contains("+5 ATK"));

                // Duplikat Iron Sword +0 -> detail +5 ATK
                bag.getSelectionModel().select(1);
                layout(root);
                assertEquals("Iron Sword", labelText(root, "inventory-detail-title"));
                assertTrue(labelText(root, "inventory-detail-desc").contains("+5 ATK"));

                // Leather Armor +5 -> detail +55 HP
                bag.getSelectionModel().select(2);
                layout(root);
                assertEquals("Leather Armor +5", labelText(root, "inventory-detail-title"));
                assertTrue(labelText(root, "inventory-detail-desc").contains("+55 HP"));
                assertFalse(labelText(root, "inventory-detail-desc").contains("+30 HP"));

                // Mage Staff +1 -> detail +7 INT
                bag.getSelectionModel().select(3);
                layout(root);
                assertEquals("Mage Staff +1", labelText(root, "inventory-detail-title"));
                assertTrue(labelText(root, "inventory-detail-desc").contains("+7 INT"));
                assertFalse(labelText(root, "inventory-detail-desc").contains("+6 INT"));

                // Consumable tetap menampilkan deskripsi katalog
                bag.getSelectionModel().select(4);
                layout(root);
                assertFalse(labelText(root, "inventory-detail-desc").isBlank());

                // Melihat detail tidak mengubah stat karakter
                assertEquals(atkBefore, controller.getState().getUser().getCharacter().getAttack());
                assertEquals(hpBefore, controller.getState().getUser().getCharacter().getMaxHp());

                // Upgrade Iron Sword +1 -> +5 lewat S09 lalu kembali ke S08
                click(root, "inventory-back");
                click(root, "object-S09");
                TabPane tabs = (TabPane) root.lookup("#shop-tabs");
                tabs.getSelectionModel().select(2);
                layout(root);
                ListView<?> upgradeList = listView(root, "shop-upgrade-list");
                upgradeList.getSelectionModel().select(0); // Iron Sword +1
                layout(root);
                for (int i = 0; i < 4; i++) {
                    click(root, "shop-upgrade-button");
                }
                click(root, "shop-back");
                click(root, "object-S08");
                layout(root);

                // Filter Equipment dan cek Iron Sword +5 (+10 ATK)
                toggle(root, "inventory-filter-equipment");
                ListView<Item> filteredBag = listView(root, "inventory-list");
                filteredBag.getSelectionModel().select(0);
                layout(root);
                assertEquals("Iron Sword +5", labelText(root, "inventory-detail-title"));
                assertTrue(labelText(root, "inventory-detail-desc").contains("+10 ATK"));
                assertFalse(labelText(root, "inventory-detail-desc").contains("+5 ATK"));

                // Pasang Iron Sword +0, lalu pilih Iron Sword +5 di tas (slot sudah terisi)
                filteredBag.getSelectionModel().select(1);
                layout(root);
                click(root, "inventory-primary-action");
                filteredBag.getSelectionModel().select(0); // Iron Sword +5
                layout(root);
                assertTrue(labelText(root, "inventory-action-note").contains("Iron Sword"));
                assertTrue(labelText(root, "inventory-detail-desc").contains("+10 ATK"));

                // Pasang Iron Sword +5, cek stat, lalu lepas dan pastikan detail tetap +10 ATK
                click(root, "inventory-primary-action");
                assertEquals(atkBefore + 10, controller.getState().getUser().getCharacter().getAttack());
                click(root, "inventory-unequip-weapon");
                assertEquals(atkBefore, controller.getState().getUser().getCharacter().getAttack());
                assertTrue(labelText(root, "inventory-detail-desc").contains("+10 ATK"));
                assertWithinBounds(root);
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
    void slotCardUnequipDisablesWhenBagFullBoundsAndContrastChecks() throws Exception {
        FailOnceRepository repo = new FailOnceRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("fullui", "secret123");
        controller.createCharacter("Warrior", "Kapasitas");
        controller.getState().getUser().getCharacter().gainXP(100);
        controller.getState().getUser().getCharacter().getInventory().addGold(3000);
        controller.saveNow();

        controller.buyItem("LEATHER_ARMOR");
        controller.equip((Equipment) controller.getState().getUser().getCharacter().getInventory().getItems().get(0));
        for (int i = 0; i < 20; i++) {
            controller.buyItem("POT_HP");
        }

        StackPane root = fx(StackPane::new);
        Stage stage = fx(() -> {
            Scene scene = new Scene(root, 1280, 720);
            scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
            Stage s = new Stage();
            s.setScene(scene);
            return s;
        });
        fx(() -> {
            Router r = new Router(controller, stage, root);
            r.show("S08");
            layout(root);
            return r;
        });

        try {
            fx(() -> {
                // 20/20: tombol Lepas pada kartu slot nonaktif, tapi slot tetap dapat dipilih via keyboard Enter
                assertTrue(button(root, "inventory-unequip-armor").isDisabled());
                Node armorSlot = root.lookup("#inventory-slot-armor");
                assertNotNull(armorSlot);
                armorSlot.fireEvent(new KeyEvent(
                        KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false));
                layout(root);
                assertTrue(button(root, "inventory-primary-action").isDisabled());
                assertTrue(labelText(root, "inventory-action-note").contains("Tas penuh (20/20)"));
                assertWithinBounds(root);

                // Pindah filter tetap menjaga tombol Lepas nonaktif
                toggle(root, "inventory-filter-equipment");
                assertTrue(button(root, "inventory-unequip-armor").isDisabled());
                toggle(root, "inventory-filter-all");
                assertTrue(button(root, "inventory-unequip-armor").isDisabled());

                // Perluas kapasitas ke 21 -> tombol Lepas pulih
                controller.buyBagExpansion();
                click(root, "inventory-back");
                click(root, "object-S08");
                layout(root);
                assertFalse(button(root, "inventory-unequip-armor").isDisabled());

                // Perluas ke 25 dan isi penuh 25/25 -> tombol Lepas kembali nonaktif
                for (int i = 0; i < 4; i++) {
                    controller.buyBagExpansion();
                }
                for (int i = 0; i < 5; i++) {
                    controller.buyItem("POT_HP");
                }
                click(root, "inventory-back");
                click(root, "object-S08");
                layout(root);
                assertTrue(button(root, "inventory-unequip-armor").isDisabled());

                // Pakai 1 POT_HP (24/25) -> tombol Lepas kembali aktif
                listView(root, "inventory-list").getSelectionModel().select(0);
                layout(root);
                click(root, "inventory-primary-action");
                assertFalse(button(root, "inventory-unequip-armor").isDisabled());

                // Cek kontras warna terapan setelah CSS (rasio >= 4.5)
                // 1) Error banner #9b1c1c di atas #fff8e8 (paper)
                repo.failNextSave = true;
                click(root, "inventory-unequip-armor");
                Label invStatus = (Label) root.lookup("#inventory-status");
                assertTrue(invStatus.getStyleClass().contains("status-banner-error"));
                assertWithinBounds(root);
                Color errorFg = asColor(invStatus.getTextFill());
                Region paper = (Region) root.lookup(".paper");
                Color paperBg = firstBackgroundColor(paper);
                assertTrue(contrastRatio(errorFg, paperBg) >= 4.5,
                        "Kontras error banner kurang dari 4.5: " + contrastRatio(errorFg, paperBg));

                // 2) Warning note #8a4b08 di atas #f3ead8 (detail-pane) dan #fff8e8 (paper)
                Label warnNote = (Label) root.lookup("#inventory-action-note");
                Color warnFg = asColor(warnNote.getTextFill());
                Region detailPane = (Region) root.lookup(".detail-pane");
                Color detailBg = firstBackgroundColor(detailPane);
                assertTrue(contrastRatio(warnFg, detailBg) >= 4.5,
                        "Kontras warning di detail-pane kurang dari 4.5: " + contrastRatio(warnFg, detailBg));
                assertTrue(contrastRatio(warnFg, paperBg) >= 4.5,
                        "Kontras warning di paper kurang dari 4.5: " + contrastRatio(warnFg, paperBg));

                // 3) Baris nonaktif S09: teks #53514d di atas #f0efeb
                controller.getState().getUser().getCharacter().getInventory().spendGold(
                        controller.getState().getUser().getCharacter().getInventory().getGold());
                click(root, "inventory-back");
                click(root, "object-S09");
                layout(root);
                assertWithinBounds(root);
                Region disabledRow = (Region) root.lookup(".item-row-disabled");
                assertNotNull(disabledRow, "Baris katalog nonaktif harus terender saat gold 0.");
                Label disabledLabel = (Label) disabledRow.lookup(".label");
                assertNotNull(disabledLabel);
                Color disabledFg = asColor(disabledLabel.getTextFill());
                Color disabledBg = firstBackgroundColor(disabledRow);
                assertTrue(contrastRatio(disabledFg, disabledBg) >= 4.5,
                        "Kontras teks baris nonaktif kurang dari 4.5: " + contrastRatio(disabledFg, disabledBg));
                return null;
            });
        } finally {
            fx(() -> {
                stage.close();
                return null;
            });
        }
    }

    private static Color asColor(Paint paint) {
        assertInstanceOf(Color.class, paint, "Paint harus bertipe Color: " + paint);
        return (Color) paint;
    }

    private static Color firstBackgroundColor(Region region) {
        assertNotNull(region, "Region latar belakang tidak ditemukan");
        Background bg = region.getBackground();
        assertNotNull(bg, "Background region null");
        assertFalse(bg.getFills().isEmpty(), "Background fills kosong");
        BackgroundFill fill = bg.getFills().get(0);
        return asColor(fill.getFill());
    }

    private static double contrastRatio(Color c1, Color c2) {
        double l1 = relativeLuminance(c1);
        double l2 = relativeLuminance(c2);
        double lighter = Math.max(l1, l2);
        double darker = Math.min(l1, l2);
        return (lighter + 0.05) / (darker + 0.05);
    }

    private static double relativeLuminance(Color c) {
        return 0.2126 * linearize(c.getRed())
                + 0.7152 * linearize(c.getGreen())
                + 0.0722 * linearize(c.getBlue());
    }

    private static double linearize(double channel) {
        return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }

    private static final class FailOnceRepository implements DataRepository {
        private final FileDataRepository delegate;
        boolean failNextSave;
        int saveCount;

        private FailOnceRepository(Path folder) {
            this.delegate = new FileDataRepository(folder);
        }

        @Override
        public void save(GameState state) throws IOException {
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Gagal simpan sementara.");
            }
            saveCount++;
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
