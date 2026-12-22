package com.studyquest.ui.inventory;

import static org.junit.jupiter.api.Assertions.*;

import com.studyquest.MainApp;
import com.studyquest.character.Character;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Item;
import com.studyquest.item.Rarity;
import com.studyquest.item.Shop;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderWidths;
import javafx.scene.layout.HBox;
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
import com.studyquest.ui.Router;
import com.studyquest.ui.common.ItemPresentation;
import com.studyquest.ui.common.JournalArt;

class ArmoryV7UiIT {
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
    void shopAndInventoryRenderAllV7GearFiltersScrollingRarityBadgesAndCosmicIcons() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("v7uiuser", "secret123");
        controller.createCharacter("Archer", "Nova");
        Character c = controller.getState().getUser().getCharacter();
        while (c.getLevel() < 25) {
            c.gainXP(c.xpToNextLevel());
        }
        c.getInventory().addGold(50000);
        controller.saveNow();

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                stage.setX(-2200);
                stage.setY(-2200);
                Router r = new Router(controller, stage, root);
                stage.show();
                return r;
            });

            fx(() -> {
                router.show("S09");
                layout(root);
                assertWithin1280x720(root);
                assertNoSlopCopy(root);

                ListView<Item> catalog = listView(root, "shop-catalog-list");
                assertEquals(53, catalog.getItems().size());

                toggle(root, "shop-filter-consumable");
                assertEquals(3, catalog.getItems().size());
                toggle(root, "shop-filter-equipment");
                assertEquals(50, catalog.getItems().size());
                toggle(root, "shop-filter-sword");
                assertEquals(12, catalog.getItems().size());
                toggle(root, "shop-filter-bow");
                assertEquals(12, catalog.getItems().size());
                toggle(root, "shop-filter-staff");
                assertEquals(13, catalog.getItems().size());
                toggle(root, "shop-filter-armor");
                assertEquals(13, catalog.getItems().size());
                toggle(root, "shop-filter-all");
                assertEquals(53, catalog.getItems().size());

                int cosmicSwordIdx = indexOfId(catalog, "COSMIC_SWORD");
                int cosmicArmorIdx = indexOfId(catalog, "COSMIC_ARMOR");
                assertTrue(cosmicSwordIdx >= 48);
                assertEquals(52, cosmicArmorIdx);

                catalog.scrollTo(cosmicSwordIdx);
                catalog.getSelectionModel().select(cosmicSwordIdx);
                layout(root);
                assertWithin1280x720(root);

                assertTrue(hasLabelWithText(catalog, "Divine"), "Badge rarity Divine wajib terlihat di S09");
                assertTrue(hasLabelWithText(catalog, "Mythic") || hasLabelWithText(catalog, "Cosmic Sword"),
                        "Item tier puncak wajib terlihat setelah scroll");

                checkRarityBadgeContrast(root);

                for (String id : new String[] {
                        "COSMIC_SWORD", "COSMIC_ARMOR", "STAR_STAFF", "SUN_BOW",
                        "BLACK_SWORD", "WATER_BOW", "WOOD_SWORD", "MAGE_STAFF", "LEATHER_ARMOR"
                }) {
                    int idx = indexOfId(catalog, id);
                    assertTrue(idx >= 0, "Katalog wajib memuat " + id);
                    catalog.scrollTo(idx);
                    catalog.getSelectionModel().select(idx);
                    layout(root);
                    assertFalse(button(root, "shop-buy-button").isDisabled(), "Harus bisa membeli " + id);
                    click(root, "shop-buy-button");
                    assertTrue(labelText(root, "shop-status").contains("berhasil dibeli"));
                }

                TabPane tabs = (TabPane) root.lookup("#shop-tabs");
                tabs.getSelectionModel().select(2);
                layout(root);
                assertWithin1280x720(root);
                ListView<?> upgradeList = listView(root, "shop-upgrade-list");
                assertEquals(9, upgradeList.getItems().size());
                upgradeList.getSelectionModel().select(0);
                layout(root);
                click(root, "shop-upgrade-button");
                assertTrue(labelText(root, "shop-status").contains("berhasil di-upgrade ke +1"));
                return null;
            });

            fx(() -> {
                router.show("S08");
                layout(root);
                assertWithin1280x720(root);
                assertNoSlopCopy(root);

                ListView<Item> bag = listView(root, "inventory-list");
                assertEquals(9, bag.getItems().size());

                toggle(root, "inventory-filter-sword");
                assertEquals(3, bag.getItems().size());
                toggle(root, "inventory-filter-bow");
                assertEquals(2, bag.getItems().size());
                toggle(root, "inventory-filter-staff");
                assertEquals(2, bag.getItems().size());
                toggle(root, "inventory-filter-armor");
                assertEquals(2, bag.getItems().size());
                toggle(root, "inventory-filter-all");
                assertEquals(9, bag.getItems().size());

                int swordIdx = indexOfId(bag, "COSMIC_SWORD");
                bag.getSelectionModel().select(swordIdx);
                layout(root);
                assertEquals("Cosmic Sword +1", labelText(root, "inventory-detail-title"));
                assertTrue(labelText(root, "inventory-detail-meta").contains("Divine"));
                assertTrue(labelText(root, "inventory-detail-desc").contains("+35 ATK"));
                Label detailTitle = (Label) root.lookup("#inventory-detail-title");
                assertSame(JournalArt.itemImage("COSMIC_SWORD"), ((ImageView) detailTitle.getGraphic()).getImage());

                click(root, "inventory-primary-action");
                ImageView weaponSlotIcon = (ImageView) root.lookup("#inventory-slot-icon-weapon");
                assertTrue(weaponSlotIcon.isVisible());
                assertSame(JournalArt.itemImage("COSMIC_SWORD"), weaponSlotIcon.getImage());

                int armorIdx = indexOfId(bag, "COSMIC_ARMOR");
                bag.getSelectionModel().select(armorIdx);
                layout(root);
                click(root, "inventory-primary-action");
                ImageView armorSlotIcon = (ImageView) root.lookup("#inventory-slot-icon-armor");
                assertTrue(armorSlotIcon.isVisible());
                assertSame(JournalArt.itemImage("COSMIC_ARMOR"), armorSlotIcon.getImage());

                assertTrue(hasLabelWithText(root.lookup("#inventory-slot-weapon"), "Divine"));
                assertTrue(hasLabelWithText(root.lookup("#inventory-slot-armor"), "Divine"));
                assertInventoryDetailScrollPresentation(root);
                assertWithin1280x720(root);
                assertNoSlopCopy(root);

                Shop shop = new Shop();
                Set<Rarity> seenRarities = EnumSet.noneOf(Rarity.class);
                for (Item item : shop.getCatalog()) {
                    seenRarities.add(item.getRarity());
                    Image img = JournalArt.itemImage(item.getId());
                    assertNotNull(img, "Ikon wajib terpetakan untuk " + item.getId());
                    assertEquals(48.0, img.getWidth(), 0.1);
                    assertEquals(48.0, img.getHeight(), 0.1);
                }
                assertEquals(EnumSet.allOf(Rarity.class), seenRarities);
                return null;
            });
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    @Test
    void shopBuyTabPreservesHighTierRarityInkAcrossDisabledEnabledSelectedAndRecycledCells() throws Exception {
        Path stateDir = folder.resolve("rarity-states");
        GameController controller = new GameController(new FileDataRepository(stateDir));
        controller.register("rarityui", "secret123");
        controller.createCharacter("Warrior", "Rara");
        Character character = controller.getState().getUser().getCharacter();
        character.getInventory().addGold(10000); // Lv1 kaya -> high-tier terkunci oleh level (under-level)
        controller.saveNow();

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                stage.setX(-2200);
                stage.setY(-2200);
                Router r = new Router(controller, stage, root);
                stage.show();
                return r;
            });

            // 1. State under-level (Lv1, 10000 gold): high-tier disabled mempertahankan warna rarity,
            //    common disabled tetap -disabled-ink (#53514d), lalu recycle high -> common -> high
            fx(() -> {
                router.show("S09");
                layout(root);
                ListView<Item> catalog = listView(root, "shop-catalog-list");
                catalog.getSelectionModel().clearSelection();
                layout(root);

                assertCatalogCellRarity(catalog, root, "SUN_SWORD", Rarity.LEGEND, true, false,
                        Color.web("#7a3e00"), Color.web("#fff2cc"), Color.web("#b4690e"));
                assertCatalogCellRarity(catalog, root, "STAR_STAFF", Rarity.MYTHIC, true, false,
                        Color.web("#1a3a7a"), Color.web("#e8f1ff"), Color.web("#2864c6"));
                assertCatalogCellRarity(catalog, root, "COSMIC_SWORD", Rarity.DIVINE, true, false,
                        Color.web("#50187a"), Color.web("#f3e8ff"), Color.web("#7634b1"));
                assertCatalogCellRarity(catalog, root, "IRON_SWORD", Rarity.COMMON, true, false,
                        Color.web("#53514d"), null, null);

                // Recycle dari tier puncak ke common aktif (POT_HP minLv 1) lalu kembali ke DIVINE
                assertCatalogCellRarity(catalog, root, "POT_HP", Rarity.COMMON, false, false,
                        Color.web("#6c5037"), null, null);
                assertCatalogCellRarity(catalog, root, "COSMIC_SWORD", Rarity.DIVINE, true, false,
                        Color.web("#50187a"), Color.web("#f3e8ff"), Color.web("#7634b1"));
                return null;
            });

            // 2. State insufficient gold (Lv25, 0 gold): terkunci oleh gold
            while (character.getLevel() < 25) {
                character.gainXP(character.xpToNextLevel());
            }
            character.getInventory().spendGold(character.getInventory().getGold());
            controller.saveNow();

            fx(() -> {
                router.show("S09");
                layout(root);
                ListView<Item> catalog = listView(root, "shop-catalog-list");
                catalog.getSelectionModel().clearSelection();
                layout(root);

                assertCatalogCellRarity(catalog, root, "SUN_SWORD", Rarity.LEGEND, true, false,
                        Color.web("#7a3e00"), Color.web("#fff2cc"), Color.web("#b4690e"));
                assertCatalogCellRarity(catalog, root, "STAR_STAFF", Rarity.MYTHIC, true, false,
                        Color.web("#1a3a7a"), Color.web("#e8f1ff"), Color.web("#2864c6"));
                assertCatalogCellRarity(catalog, root, "COSMIC_SWORD", Rarity.DIVINE, true, false,
                        Color.web("#50187a"), Color.web("#f3e8ff"), Color.web("#7634b1"));
                return null;
            });

            // 3. State enabled & selected (Lv25, 50000 gold) + verifikasi InventoryDetailPane detailScroll
            character.getInventory().addGold(50000);
            controller.saveNow();

            fx(() -> {
                router.show("S09");
                layout(root);
                ListView<Item> catalog = listView(root, "shop-catalog-list");
                int cosmicIdx = indexOfId(catalog, "COSMIC_SWORD");
                catalog.scrollTo(cosmicIdx);
                catalog.getSelectionModel().select(cosmicIdx);
                layout(root);

                assertCatalogCellRarity(catalog, root, "COSMIC_SWORD", Rarity.DIVINE, false, true,
                        Color.web("#50187a"), Color.web("#f3e8ff"), Color.web("#7634b1"));

                // Recycle kembali ke COMMON lalu kembali ke LEGEND enabled
                assertCatalogCellRarity(catalog, root, "POT_HP", Rarity.COMMON, false, false,
                        Color.web("#6c5037"), null, null);
                assertCatalogCellRarity(catalog, root, "SUN_SWORD", Rarity.LEGEND, false, false,
                        Color.web("#7a3e00"), Color.web("#fff2cc"), Color.web("#b4690e"));

                router.show("S08");
                layout(root);
                assertInventoryDetailScrollPresentation(root);
                return null;
            });
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    private static void checkRarityBadgeContrast(StackPane root) {
        List<String> allRarityClasses = List.of(
                "rarity-common", "rarity-rare", "rarity-epic",
                "rarity-legend", "rarity-mythic", "rarity-divine"
        );
        Label probe = new Label();
        StackPane holder = new StackPane(probe);
        holder.getStyleClass().add("item-panel");
        Scene probeScene = new Scene(holder, 1280, 720);
        probeScene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
        Color defaultRowBg = Color.web("#f3ead8");
        for (Rarity rarity : Rarity.values()) {
            String expectedClass = "rarity-" + rarity.name().toLowerCase(Locale.ROOT);
            assertEquals(expectedClass, ItemPresentation.rarityStyleClass(rarity));

            ItemPresentation.applyRarityBadge(probe, rarity);
            assertEquals(rarity.getLabel(), probe.getText());
            assertTrue(probe.getStyle() == null || probe.getStyle().isEmpty(),
                    "Inline style harus kosong untuk " + rarity);
            List<String> activeRarityClasses = probe.getStyleClass().stream()
                    .filter(allRarityClasses::contains)
                    .toList();
            assertEquals(List.of(expectedClass), activeRarityClasses,
                    "Label harus punya tepat satu kelas rarity untuk " + rarity);

            holder.applyCss();
            holder.layout();
            Color fg = (Color) probe.getTextFill();
            Color bg = firstBgColorOr(probe, defaultRowBg);
            double ratio = contrastRatio(fg, bg);
            assertTrue(ratio >= 4.5,
                    "Kontras badge rarity " + rarity + " kurang dari 4.5: " + ratio);
        }

        ItemPresentation.clearRarityBadge(probe);
        assertEquals("", probe.getText());
        assertTrue(probe.getStyle() == null || probe.getStyle().isEmpty());
        assertTrue(probe.getStyleClass().stream().noneMatch(allRarityClasses::contains),
                "clearRarityBadge harus menghapus seluruh kelas rarity");
    }

    private static void assertCatalogCellRarity(
            ListView<Item> catalog,
            StackPane root,
            String itemId,
            Rarity expectedRarity,
            boolean expectDisabled,
            boolean expectSelected,
            Color expectedTextFill,
            Color expectedPillBg,
            Color expectedBorderColor
    ) {
        int idx = indexOfId(catalog, itemId);
        assertTrue(idx >= 0, "Item katalog tidak ditemukan: " + itemId);
        catalog.scrollTo(idx);
        layout(root);

        ListCell<Item> cell = findRenderedCell(catalog, itemId);
        assertNotNull(cell, "ListCell ter-render wajib ditemukan untuk " + itemId);
        HBox card = assertInstanceOf(HBox.class, cell.getGraphic());
        assertEquals(expectDisabled, card.getStyleClass().contains("item-row-disabled"),
                "Status item-row-disabled tidak sesuai untuk " + itemId);
        assertEquals(expectSelected, card.getStyleClass().contains("item-row-selected"),
                "Status item-row-selected tidak sesuai untuk " + itemId);

        Label rarityLabel = findLabelWithExactText(card, expectedRarity.getLabel());
        assertNotNull(rarityLabel, "Label rarity tidak ditemukan untuk " + itemId);
        assertTrue(rarityLabel.getStyle() == null || rarityLabel.getStyle().isEmpty(),
                "Inline style badge rarity harus kosong pada " + itemId);

        List<String> allRarityClasses = List.of(
                "rarity-common", "rarity-rare", "rarity-epic",
                "rarity-legend", "rarity-mythic", "rarity-divine"
        );
        List<String> presentClasses = rarityLabel.getStyleClass().stream()
                .filter(allRarityClasses::contains)
                .toList();
        assertEquals(List.of(ItemPresentation.rarityStyleClass(expectedRarity)), presentClasses,
                "Tidak boleh ada kelas rarity basi pada " + itemId);

        assertColorEquals(expectedTextFill, (Color) rarityLabel.getTextFill(),
                "Text fill badge rarity tidak sesuai pada " + itemId);

        if (expectedPillBg != null) {
            Color actualBg = firstBgColorOr(rarityLabel, null);
            assertNotNull(actualBg, "Latar pil rarity wajib ada pada " + itemId);
            assertColorEquals(expectedPillBg, actualBg, "Latar pil rarity tidak sesuai pada " + itemId);
        } else {
            assertNull(firstBgColorOr(rarityLabel, null),
                    "Badge non-pil tidak boleh mewarisi latar pil basi pada " + itemId);
        }

        if (expectedBorderColor != null) {
            Border border = rarityLabel.getBorder();
            assertNotNull(border, "Border pil rarity wajib ada pada " + itemId);
            assertFalse(border.getStrokes().isEmpty());
            assertColorEquals(expectedBorderColor, (Color) border.getStrokes().getFirst().getTopStroke(),
                    "Warna border pil rarity tidak sesuai pada " + itemId);
        } else {
            Border border = rarityLabel.getBorder();
            assertTrue(border == null || border.getStrokes().isEmpty(),
                    "Badge tanpa bingkai tidak boleh mewarisi border basi pada " + itemId);
        }

        if (expectDisabled) {
            Label nameLabel = (Label) card.lookup(".item-name");
            assertNotNull(nameLabel);
            assertColorEquals(Color.web("#53514d"), (Color) nameLabel.getTextFill(),
                    "Label non-rarity pada baris nonaktif tetap harus memakai -disabled-ink");
        }
    }

    private static void assertInventoryDetailScrollPresentation(StackPane root) {
        Region detailPane = (Region) root.lookup(".detail-pane");
        assertNotNull(detailPane, ".detail-pane wajib ada di S08");
        assertNotNull(detailPane.getBorder(), "Bingkai luar .detail-pane harus tetap utuh");
        assertFalse(detailPane.getBorder().getStrokes().isEmpty());
        assertEquals(1.0, detailPane.getBorder().getStrokes().getFirst().getWidths().getTop(), 0.001);

        ScrollPane detailScroll = (ScrollPane) root.lookup(".detail-pane .detail-scroll");
        assertNotNull(detailScroll, "detailScroll wajib memiliki kelas detail-scroll");
        assertTrue(detailScroll.getStyleClass().contains("detail-scroll"));

        Region viewport = (Region) detailScroll.lookup(".viewport");
        assertNotNull(viewport, "Viewport detailScroll wajib ditemukan");
        assertNull(firstBgColorOr(viewport, null), "Viewport detailScroll harus transparan");

        Border scrollBorder = detailScroll.getBorder();
        if (scrollBorder != null) {
            assertEquals(Insets.EMPTY, scrollBorder.getInsets(),
                    "detail-scroll harus tanpa bingkai dalam (-fx-border-width: 0)");
            for (BorderStroke stroke : scrollBorder.getStrokes()) {
                BorderWidths widths = stroke.getWidths();
                assertEquals(0.0, widths.getTop(), 0.001);
                assertEquals(0.0, widths.getRight(), 0.001);
                assertEquals(0.0, widths.getBottom(), 0.001);
                assertEquals(0.0, widths.getLeft(), 0.001);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static ListCell<Item> findRenderedCell(ListView<Item> listView, String itemId) {
        for (Node node : listView.lookupAll(".list-cell")) {
            if (node instanceof ListCell<?> raw && !raw.isEmpty() && raw.getItem() instanceof Item item) {
                if (itemId.equals(item.getId())) {
                    return (ListCell<Item>) raw;
                }
            }
        }
        return null;
    }

    private static Label findLabelWithExactText(Node root, String text) {
        if (root instanceof Label label && text.equals(label.getText())) {
            return label;
        }
        if (root instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                Label found = findLabelWithExactText(child, text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static void assertColorEquals(Color expected, Color actual, String message) {
        assertNotNull(actual, message + " (actual null)");
        assertEquals(expected.getRed(), actual.getRed(), 0.01, message + " [R]");
        assertEquals(expected.getGreen(), actual.getGreen(), 0.01, message + " [G]");
        assertEquals(expected.getBlue(), actual.getBlue(), 0.01, message + " [B]");
        assertEquals(expected.getOpacity(), actual.getOpacity(), 0.01, message + " [A]");
    }

    private static Color firstBgColorOr(Region region, Color fallback) {
        Background bg = region.getBackground();
        if (bg != null && !bg.getFills().isEmpty()) {
            BackgroundFill fill = bg.getFills().get(0);
            Paint paint = fill.getFill();
            if (paint instanceof Color c && c.getOpacity() > 0.5) {
                return c;
            }
        }
        return fallback;
    }

    private static double contrastRatio(Color c1, Color c2) {
        double l1 = relativeLuminance(c1);
        double l2 = relativeLuminance(c2);
        return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
    }

    private static double relativeLuminance(Color c) {
        return 0.2126 * linearize(c.getRed())
                + 0.7152 * linearize(c.getGreen())
                + 0.0722 * linearize(c.getBlue());
    }

    private static double linearize(double ch) {
        return ch <= 0.04045 ? ch / 12.92 : Math.pow((ch + 0.055) / 1.055, 2.4);
    }

    private static boolean hasLabelWithText(Node root, String needle) {
        if (root == null) {
            return false;
        }
        if (root instanceof Labeled l && l.getText() != null && l.getText().contains(needle)) {
            return true;
        }
        if (root instanceof Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) {
                if (hasLabelWithText(child, needle)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int indexOfId(ListView<Item> listView, String id) {
        for (int i = 0; i < listView.getItems().size(); i++) {
            if (id.equals(listView.getItems().get(i).getId())) {
                return i;
            }
        }
        return -1;
    }

    private static void assertWithin1280x720(StackPane root) {
        layout(root);
        assertTrue(root.getLayoutBounds().getWidth() <= 1280.0);
        assertTrue(root.getLayoutBounds().getHeight() <= 720.0);
        for (String id : new String[] {
                "inventory-panel", "inventory-primary-action", "inventory-status", "inventory-back",
                "inventory-filter-sword", "inventory-filter-armor",
                "shop-panel", "shop-status", "shop-back", "shop-filter-sword", "shop-filter-armor"
        }) {
            Node n = root.lookup("#" + id);
            if (n != null && n.isVisible()) {
                Bounds b = n.localToScene(n.getLayoutBounds());
                assertTrue(b.getMinX() >= -1.0, id + " minX=" + b.getMinX());
                assertTrue(b.getMinY() >= -1.0, id + " minY=" + b.getMinY());
                assertTrue(b.getMaxX() <= 1281.0, id + " maxX=" + b.getMaxX());
                assertTrue(b.getMaxY() <= 721.0, id + " maxY=" + b.getMaxY());
            }
        }
    }

    private static void assertNoSlopCopy(Node node) {
        if (node instanceof Labeled labeled && labeled.getText() != null) {
            String text = labeled.getText();
            assertFalse(text.contains("\u2014"), "Em dash ditemukan: " + text);
            assertFalse(text.codePoints().anyMatch(cp ->
                    (cp >= 0x1F000 && cp <= 0x1FAFF) || (cp >= 0x2600 && cp <= 0x27BF)),
                    "Emoji dekoratif ditemukan: " + text);
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                assertNoSlopCopy(child);
            }
        }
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

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(20, TimeUnit.SECONDS);
    }
}
