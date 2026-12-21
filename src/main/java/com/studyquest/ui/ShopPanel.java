package com.studyquest.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import com.studyquest.character.Character;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Inventory;
import com.studyquest.item.Item;
import com.studyquest.item.Shop;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Panel S09: Toko untuk pembelian katalog, penjualan item, perluasan tas, dan upgrade equipment. */
public final class ShopPanel implements Panel {
    private static final String FILTER_ALL = InventoryPanel.FILTER_ALL;
    private static final String FILTER_CONSUMABLE = InventoryPanel.FILTER_CONSUMABLE;
    private static final String FILTER_EQUIPMENT = InventoryPanel.FILTER_EQUIPMENT;
    private static final String FILTER_SWORD = InventoryPanel.FILTER_SWORD;
    private static final String FILTER_BOW = InventoryPanel.FILTER_BOW;
    private static final String FILTER_STAFF = InventoryPanel.FILTER_STAFF;
    private static final String FILTER_ARMOR = InventoryPanel.FILTER_ARMOR;

    private final GameController controller;
    private final StackPane view = new StackPane();
    private final VBox sheet = new VBox(12);
    private final Label summaryLabel = new Label();
    private final Label statusLabel = new Label();
    private final TabPane tabs = new TabPane();

    private final ToggleGroup buyFilterGroup = new ToggleGroup();
    private final ListView<Item> catalogList = new ListView<>();
    private final Label buyNote = new Label();
    private final Button buyButton = new Button();

    private final ListView<OwnedItemEntry> sellList = new ListView<>();
    private final Label sellNote = new Label();
    private final Button sellButton = new Button();

    private final Label bagInfoLabel = new Label();
    private final Label bagNoteLabel = new Label();
    private final Button expandBagButton = new Button();
    private final ListView<OwnedEquipmentEntry> upgradeList = new ListView<>();
    private final Label upgradeNote = new Label();
    private final Button upgradeButton = new Button();

    private String activeBuyFilter = FILTER_ALL;
    private boolean syncingLists;

    public ShopPanel(GameController controller, Router router) {
        this.controller = controller;
        view.setId("shop-panel");
        view.getStyleClass().add("item-panel");
        sheet.getStyleClass().add("paper");
        sheet.setMaxWidth(1160);

        summaryLabel.setId("shop-summary");
        summaryLabel.getStyleClass().add("summary-accent");

        Button backButton = UiSupport.button("Kembali ke markas", "shop-back", router::backToHub);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(16, UiSupport.title("Toko"), spacer, summaryLabel, backButton);
        header.getStyleClass().add("panel-heading");

        tabs.setId("shop-tabs");
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getTabs().addAll(buildBuyTab(), buildSellTab(), buildServicesTab());
        tabs.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
            if (!syncingLists) {
                syncingLists = true;
                try {
                    sellList.getSelectionModel().clearSelection();
                } finally {
                    syncingLists = false;
                }
                updateSellAction();
            }
        });
        VBox.setVgrow(tabs, Priority.ALWAYS);

        statusLabel.setId("shop-status");
        statusLabel.setWrapText(true);
        statusLabel.setMinHeight(Region.USE_PREF_SIZE);

        sheet.getChildren().addAll(header, tabs, statusLabel);
        view.getChildren().add(sheet);
        view.getStyleClass().add("scene-items");
        SceneBackdrop.install(view, SceneBackdrop.Art.STUDY, true);
    }

    private Tab buildBuyTab() {
        ToggleButton allBtn = buyFilterButton("Semua", "shop-filter-all", FILTER_ALL);
        ToggleButton consBtn = buyFilterButton("Consumable", "shop-filter-consumable", FILTER_CONSUMABLE);
        ToggleButton equipBtn = buyFilterButton("Equipment", "shop-filter-equipment", FILTER_EQUIPMENT);
        ToggleButton swordBtn = buyFilterButton("Sword", "shop-filter-sword", FILTER_SWORD);
        ToggleButton bowBtn = buyFilterButton("Bow", "shop-filter-bow", FILTER_BOW);
        ToggleButton staffBtn = buyFilterButton("Staff", "shop-filter-staff", FILTER_STAFF);
        ToggleButton armorBtn = buyFilterButton("Armor", "shop-filter-armor", FILTER_ARMOR);
        allBtn.setSelected(true);
        HBox filterBar = new HBox(8, allBtn, consBtn, equipBtn, swordBtn, bowBtn, staffBtn, armorBtn);
        filterBar.setAlignment(Pos.CENTER_LEFT);

        catalogList.setId("shop-catalog-list");
        catalogList.setMinHeight(0);
        catalogList.setAccessibleText("Daftar katalog item toko");
        Label catalogEmpty = new Label("Tidak ada item pada kategori ini.");
        catalogEmpty.getStyleClass().add("empty-state");
        catalogList.setPlaceholder(catalogEmpty);
        catalogList.setCellFactory(list -> new CatalogCell());
        catalogList.getSelectionModel().selectedIndexProperty().addListener((obs, oldIdx, newIdx) -> {
            if (!syncingLists) {
                updateBuyAction();
            }
        });
        VBox.setVgrow(catalogList, Priority.ALWAYS);

        buyNote.setId("shop-buy-note");
        buyNote.setWrapText(true);
        buyNote.setMinHeight(Region.USE_PREF_SIZE);
        HBox.setHgrow(buyNote, Priority.ALWAYS);

        buyButton.setId("shop-buy-button");
        buyButton.setOnAction(event -> handleBuy());

        HBox actionRow = new HBox(12, buyNote, buyButton);
        actionRow.setAlignment(Pos.CENTER_LEFT);

        VBox content = new VBox(10, filterBar, catalogList, actionRow);
        Tab tab = new Tab("Beli", content);
        tab.setId("shop-tab-buy");
        return tab;
    }

    private ToggleButton buyFilterButton(String text, String id, String filterValue) {
        ToggleButton button = new ToggleButton(text);
        button.setId(id);
        button.setAccessibleText("Filter katalog toko: " + text);
        button.getStyleClass().add("filter-btn");
        button.setToggleGroup(buyFilterGroup);
        button.setOnAction(event -> {
            if (!button.isSelected()) {
                button.setSelected(true);
                return;
            }
            activeBuyFilter = filterValue;
            refreshView(-1, -1);
        });
        return button;
    }

    private Tab buildSellTab() {
        sellList.setId("shop-sell-list");
        sellList.setMinHeight(0);
        sellList.setAccessibleText("Daftar item milik karakter yang dapat dijual");
        Label sellEmpty = new Label(
                "Belum ada item untuk dijual. Beli item di tab Beli atau selesaikan quest untuk mendapat reward.");
        sellEmpty.setId("shop-sell-empty");
        sellEmpty.getStyleClass().add("empty-state");
        sellEmpty.setWrapText(true);
        sellList.setPlaceholder(sellEmpty);
        sellList.setCellFactory(list -> new SellItemCell());
        sellList.getSelectionModel().selectedIndexProperty().addListener((obs, oldIdx, newIdx) -> {
            if (!syncingLists) {
                updateSellAction();
            }
        });
        VBox.setVgrow(sellList, Priority.ALWAYS);

        sellNote.setId("shop-sell-note");
        sellNote.setWrapText(true);
        sellNote.setMinHeight(Region.USE_PREF_SIZE);
        HBox.setHgrow(sellNote, Priority.ALWAYS);

        sellButton.setId("shop-sell-button");
        sellButton.setOnAction(event -> handleSell());

        HBox actionRow = new HBox(12, sellNote, sellButton);
        actionRow.setAlignment(Pos.CENTER_LEFT);

        VBox content = new VBox(10, sellList, actionRow);
        Tab tab = new Tab("Jual", content);
        tab.setId("shop-tab-sell");
        return tab;
    }

    private Tab buildServicesTab() {
        Label bagHeading = new Label("Perluasan Tas");
        bagHeading.getStyleClass().add("section-title");
        bagInfoLabel.setId("shop-bag-info");
        bagInfoLabel.setWrapText(true);
        bagNoteLabel.setId("shop-bag-note");
        bagNoteLabel.getStyleClass().add("status-note-warn");
        bagNoteLabel.setWrapText(true);

        VBox bagText = new VBox(4, bagHeading, bagInfoLabel, bagNoteLabel);
        HBox.setHgrow(bagText, Priority.ALWAYS);

        expandBagButton.setId("shop-expand-bag");
        expandBagButton.setText("Perluas tas (+1 slot, " + Shop.BAG_EXPANSION_COST + " Gold)");
        expandBagButton.setOnAction(event -> handleExpandBag());

        HBox bagSection = new HBox(14, bagText, expandBagButton);
        bagSection.setAlignment(Pos.CENTER_LEFT);
        bagSection.getStyleClass().add("detail-pane");

        Label upgradeHeading = new Label("Upgrade Equipment");
        upgradeHeading.getStyleClass().add("section-title");

        upgradeList.setId("shop-upgrade-list");
        upgradeList.setMinHeight(0);
        upgradeList.setAccessibleText("Daftar equipment milik karakter untuk di-upgrade");
        Label upgradeEmpty = new Label(
                "Belum ada equipment untuk di-upgrade. Beli equipment di tab Beli terlebih dahulu.");
        upgradeEmpty.setId("shop-upgrade-empty");
        upgradeEmpty.getStyleClass().add("empty-state");
        upgradeEmpty.setWrapText(true);
        upgradeList.setPlaceholder(upgradeEmpty);
        upgradeList.setCellFactory(list -> new UpgradeEquipmentCell());
        upgradeList.getSelectionModel().selectedIndexProperty().addListener((obs, oldIdx, newIdx) -> {
            if (!syncingLists) {
                updateUpgradeAction();
            }
        });
        VBox.setVgrow(upgradeList, Priority.ALWAYS);

        upgradeNote.setId("shop-upgrade-note");
        upgradeNote.setWrapText(true);
        upgradeNote.setMinHeight(Region.USE_PREF_SIZE);
        HBox.setHgrow(upgradeNote, Priority.ALWAYS);

        upgradeButton.setId("shop-upgrade-button");
        upgradeButton.setOnAction(event -> handleUpgrade());

        HBox upgradeActionRow = new HBox(12, upgradeNote, upgradeButton);
        upgradeActionRow.setAlignment(Pos.CENTER_LEFT);

        VBox content = new VBox(10, bagSection, upgradeHeading, upgradeList, upgradeActionRow);
        Tab tab = new Tab("Layanan", content);
        tab.setId("shop-tab-services");
        return tab;
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        clearStatus();
        refreshView(-1, -1);
    }

    private void refreshView(int preferredBuyIndex, int preferredUpgradeIndex) {
        GameState state = controller.getState();
        Character character = state != null ? state.getUser().getCharacter() : null;
        if (character == null) {
            summaryLabel.setText("Gold: 0  |  Tas: 0/20  |  Lv 1");
            syncingLists = true;
            try {
                catalogList.getItems().clear();
                sellList.getItems().clear();
                sellList.getSelectionModel().clearSelection();
                upgradeList.getItems().clear();
            } finally {
                syncingLists = false;
            }
            updateBuyAction();
            updateSellAction();
            updateServicesSection(null);
            return;
        }

        Inventory inv = character.getInventory();
        Shop shop = state.getShop();
        summaryLabel.setText("Gold: " + inv.getGold()
                + "  |  Tas: " + inv.size() + "/" + inv.getCapacity()
                + "  |  Lv " + character.getLevel());

        List<Item> catalogItems = filterCatalogItems(shop, activeBuyFilter);
        List<OwnedItemEntry> ownedItems = collectOwnedItems(inv);
        List<OwnedEquipmentEntry> ownedEquipment = collectOwnedEquipment(inv);

        int prevBuy = catalogList.getSelectionModel().getSelectedIndex();
        int prevUpgrade = upgradeList.getSelectionModel().getSelectedIndex();

        syncingLists = true;
        try {
            catalogList.getItems().setAll(catalogItems);
            selectIndexBounded(catalogList, preferredBuyIndex >= 0 ? preferredBuyIndex : prevBuy);
            sellList.getItems().setAll(ownedItems);
            sellList.getSelectionModel().clearSelection();
            upgradeList.getItems().setAll(ownedEquipment);
            selectIndexBounded(upgradeList, preferredUpgradeIndex >= 0 ? preferredUpgradeIndex : prevUpgrade);
        } finally {
            syncingLists = false;
        }

        updateBuyAction();
        updateSellAction();
        updateServicesSection(character);
    }

    private static List<Item> filterCatalogItems(Shop shop, String filter) {
        if (FILTER_ALL.equals(filter) || FILTER_CONSUMABLE.equals(filter) || FILTER_EQUIPMENT.equals(filter)) {
            return shop.filterByType(filter);
        }
        List<Item> filtered = new ArrayList<>();
        for (Item item : shop.filterByType(FILTER_EQUIPMENT)) {
            if (InventoryPanel.matchesFilter(item, filter)) {
                filtered.add(item);
            }
        }
        return filtered;
    }

    private static <T> void selectIndexBounded(ListView<T> listView, int preferredIndex) {
        int size = listView.getItems().size();
        if (size == 0) {
            listView.getSelectionModel().clearSelection();
            return;
        }
        int target = preferredIndex < 0 ? 0 : Math.min(preferredIndex, size - 1);
        listView.getSelectionModel().select(target);
    }

    private static List<OwnedItemEntry> collectOwnedItems(Inventory inv) {
        List<OwnedItemEntry> entries = new ArrayList<>();
        for (EquipSlot slot : EquipSlot.values()) {
            Equipment equipped = inv.getEquipped(slot);
            if (equipped != null) {
                entries.add(new OwnedItemEntry(equipped, true));
            }
        }
        for (Item item : inv.getItems()) {
            entries.add(new OwnedItemEntry(item, false));
        }
        return entries;
    }

    private static List<OwnedEquipmentEntry> collectOwnedEquipment(Inventory inv) {
        List<OwnedEquipmentEntry> entries = new ArrayList<>();
        for (EquipSlot slot : EquipSlot.values()) {
            Equipment equipped = inv.getEquipped(slot);
            if (equipped != null) {
                entries.add(new OwnedEquipmentEntry(equipped, true));
            }
        }
        for (Item item : inv.getItems()) {
            if (item instanceof Equipment equipment) {
                entries.add(new OwnedEquipmentEntry(equipment, false));
            }
        }
        return entries;
    }

    private void updateBuyAction() {
        Character character = activeCharacter();
        Item selected = selectedFrom(catalogList);
        if (character == null || selected == null) {
            buyNote.setText("Pilih item dari katalog untuk membeli.");
            buyNote.getStyleClass().remove("status-note-warn");
            buyButton.setText("Pilih item");
            buyButton.setDisable(true);
            return;
        }
        String blockReason = buyBlockReason(selected, character);
        buyButton.setText("Beli (" + selected.getPrice() + " Gold)");
        if (blockReason != null) {
            buyNote.setText(buyDetailedReason(selected, character));
            if (!buyNote.getStyleClass().contains("status-note-warn")) {
                buyNote.getStyleClass().add("status-note-warn");
            }
            buyButton.setDisable(true);
        } else {
            buyNote.setText("Siap membeli " + selected.getName() + " (" + InventoryPanel.formatItemEffect(selected) + ").");
            buyNote.getStyleClass().remove("status-note-warn");
            buyButton.setDisable(false);
        }
    }

    private void updateSellAction() {
        Character character = activeCharacter();
        OwnedItemEntry selected = selectedFrom(sellList);
        if (character == null || selected == null) {
            sellNote.setText("Pilih item milikmu untuk dijual.");
            sellNote.getStyleClass().remove("status-note-warn");
            sellButton.setText("Pilih item");
            sellButton.setDisable(true);
            return;
        }
        int price = sellPrice(selected.item());
        sellButton.setText("Jual (+" + price + " Gold)");
        sellButton.setDisable(false);
        if (selected.equipped()) {
            sellNote.setText("Item sedang terpasang. Menjual item ini akan melepasnya dan mengurangi stat karakter.");
            if (!sellNote.getStyleClass().contains("status-note-warn")) {
                sellNote.getStyleClass().add("status-note-warn");
            }
        } else {
            sellNote.setText("Harga jual 50% dari harga dasar (" + selected.item().getPrice() + " Gold).");
            sellNote.getStyleClass().remove("status-note-warn");
        }
    }

    private void updateServicesSection(Character character) {
        if (character == null) {
            bagInfoLabel.setText("Kapasitas tas: 0/25 slot.");
            bagNoteLabel.setText("");
            expandBagButton.setDisable(true);
            updateUpgradeAction();
            return;
        }
        Inventory inv = character.getInventory();
        int cap = inv.getCapacity();
        bagInfoLabel.setText("Kapasitas saat ini: " + cap + "/" + Inventory.MAX_CAPACITY
                + " slot (terisi " + inv.size() + "). Biaya +1 slot: " + Shop.BAG_EXPANSION_COST + " Gold.");
        if (cap >= Inventory.MAX_CAPACITY) {
            bagNoteLabel.setText("Kapasitas maksimal (" + Inventory.MAX_CAPACITY + " slot) sudah tercapai.");
            expandBagButton.setDisable(true);
        } else if (inv.getGold() < Shop.BAG_EXPANSION_COST) {
            int deficit = Shop.BAG_EXPANSION_COST - inv.getGold();
            bagNoteLabel.setText("Gold kurang " + deficit + ". Selesaikan quest untuk mendapatkannya.");
            expandBagButton.setDisable(true);
        } else {
            bagNoteLabel.setText("");
            expandBagButton.setDisable(false);
        }
        updateUpgradeAction();
    }

    private void updateUpgradeAction() {
        Character character = activeCharacter();
        OwnedEquipmentEntry selected = selectedFrom(upgradeList);
        if (character == null || selected == null) {
            upgradeNote.setText("Pilih equipment milikmu untuk ditempa.");
            upgradeNote.getStyleClass().remove("status-note-warn");
            upgradeButton.setText("Pilih equipment");
            upgradeButton.setDisable(true);
            return;
        }
        Equipment eq = selected.equipment();
        if (!eq.canUpgrade()) {
            upgradeNote.setText("Equipment sudah mencapai level upgrade maksimal (+" + Equipment.MAX_UPGRADE_LEVEL + ").");
            if (!upgradeNote.getStyleClass().contains("status-note-warn")) {
                upgradeNote.getStyleClass().add("status-note-warn");
            }
            upgradeButton.setText("Upgrade maksimal (+" + Equipment.MAX_UPGRADE_LEVEL + ")");
            upgradeButton.setDisable(true);
            return;
        }
        int cost = eq.getUpgradeCost();
        int nextLevel = eq.getUpgradeLevel() + 1;
        upgradeButton.setText("Upgrade ke +" + nextLevel + " (" + cost + " Gold)");
        int gold = character.getInventory().getGold();
        if (gold < cost) {
            int deficit = cost - gold;
            upgradeNote.setText("Gold kurang " + deficit + " untuk upgrade ke +" + nextLevel
                    + ". Selesaikan quest untuk mendapatkannya.");
            if (!upgradeNote.getStyleClass().contains("status-note-warn")) {
                upgradeNote.getStyleClass().add("status-note-warn");
            }
            upgradeButton.setDisable(true);
        } else {
            String equippedNote = selected.equipped() ? " Stat karakter langsung bertambah karena sedang terpasang." : "";
            upgradeNote.setText("Pratinjau +" + nextLevel + ": " + formatUpgradePreview(eq) + "." + equippedNote);
            upgradeNote.getStyleClass().remove("status-note-warn");
            upgradeButton.setDisable(false);
        }
    }

    private void handleBuy() {
        int selectedIndex = catalogList.getSelectionModel().getSelectedIndex();
        Item selected = selectedFrom(catalogList);
        if (selected == null) {
            return;
        }
        try {
            controller.buyItem(selected.getId());
            refreshView(selectedIndex, -1);
            setOkStatus(selected.getName() + " berhasil dibeli seharga " + selected.getPrice() + " Gold.");
        } catch (RuntimeException exception) {
            refreshView(selectedIndex, -1);
            setErrorStatus(exception.getMessage());
        }
    }

    private void handleSell() {
        Character character = activeCharacter();
        OwnedItemEntry entry = selectedFrom(sellList);
        if (character == null || entry == null) {
            return;
        }
        Item target = entry.item();
        Inventory inv = character.getInventory();
        if (!isOwnedByIdentity(inv, target, entry.equipped())) {
            refreshView(-1, -1);
            setErrorStatus("Item yang dipilih sudah tidak tersedia untuk dijual.");
            return;
        }
        if (entry.equipped() && target instanceof Equipment eq) {
            if (!confirmSellEquipped(eq)) {
                return;
            }
        }
        String displayName = InventoryPanel.formatItemDisplayName(target);
        try {
            int earned = controller.sellItem(target);
            refreshView(-1, -1);
            setOkStatus(displayName + " terjual seharga +" + earned + " Gold.");
        } catch (RuntimeException exception) {
            refreshView(-1, -1);
            setErrorStatus(exception.getMessage());
        }
    }

    private static boolean isOwnedByIdentity(Inventory inv, Item target, boolean expectedEquipped) {
        if (expectedEquipped) {
            return target instanceof Equipment eq && inv.getEquipped(eq.getSlot()) == eq;
        }
        return inv.contains(target);
    }

    private boolean confirmSellEquipped(Equipment eq) {
        Alert confirm = new Alert(
                Alert.AlertType.CONFIRMATION,
                InventoryPanel.formatItemDisplayName(eq) + " sedang terpasang di slot " + eq.getSlot().getLabel()
                        + ". Menjualnya akan melepas equipment ini dan mengurangi bonus "
                        + InventoryPanel.formatEquipmentBonuses(eq)
                        + " dengan harga jual +" + sellPrice(eq) + " Gold. Lanjutkan?",
                ButtonType.OK,
                ButtonType.CANCEL);
        if (view.getScene() != null && view.getScene().getWindow() != null) {
            confirm.initOwner(view.getScene().getWindow());
        }
        confirm.setTitle("Konfirmasi Jual Equipment Terpasang");
        confirm.setHeaderText(null);
        Optional<ButtonType> choice = confirm.showAndWait();
        return choice.isPresent() && choice.get() == ButtonType.OK;
    }

    private void handleExpandBag() {
        try {
            controller.buyBagExpansion();
            Character after = activeCharacter();
            refreshView(-1, -1);
            setOkStatus("Kapasitas tas bertambah menjadi " + after.getInventory().getCapacity()
                    + "/" + Inventory.MAX_CAPACITY + " slot.");
        } catch (RuntimeException exception) {
            refreshView(-1, -1);
            setErrorStatus(exception.getMessage());
        }
    }

    private void handleUpgrade() {
        int selectedIndex = upgradeList.getSelectionModel().getSelectedIndex();
        OwnedEquipmentEntry entry = selectedFrom(upgradeList);
        if (entry == null) {
            return;
        }
        Equipment target = entry.equipment();
        String baseName = target.getName();
        int nextLevel = target.getUpgradeLevel() + 1;
        try {
            controller.upgradeEquipment(target);
            refreshView(-1, selectedIndex);
            String extra = entry.equipped() ? " Stat karakter ikut diperbarui." : "";
            setOkStatus(baseName + " berhasil di-upgrade ke +" + nextLevel + "." + extra);
        } catch (RuntimeException exception) {
            refreshView(-1, selectedIndex);
            setErrorStatus(exception.getMessage());
        }
    }

    private static String buyBlockReason(Item item, Character character) {
        Inventory inv = character.getInventory();
        if (character.getLevel() < item.getMinLevel()) {
            return "Level kurang (min Lv " + item.getMinLevel() + ")";
        }
        if (inv.isFull()) {
            return "Tas penuh (" + inv.size() + "/" + inv.getCapacity() + ")";
        }
        if (inv.getGold() < item.getPrice()) {
            return "Gold kurang " + (item.getPrice() - inv.getGold());
        }
        return null;
    }

    private static String buyDetailedReason(Item item, Character character) {
        Inventory inv = character.getInventory();
        if (character.getLevel() < item.getMinLevel()) {
            return "Level karakter minimal Lv " + item.getMinLevel() + " untuk membeli " + item.getName() + ".";
        }
        if (inv.isFull()) {
            return "Tas penuh (" + inv.size() + "/" + inv.getCapacity() + "). Jual item atau perluas tas terlebih dahulu.";
        }
        int deficit = item.getPrice() - inv.getGold();
        return "Gold kamu kurang " + deficit + ". Selesaikan quest untuk mendapatkannya.";
    }

    private static int sellPrice(Item item) {
        return (int) Math.floor(item.getPrice() * Shop.SELL_RATIO);
    }

    private static String formatUpgradePreview(Equipment eq) {
        List<String> parts = new ArrayList<>();
        if (eq.getBonusHp() > 0) {
            parts.add("HP +" + eq.getBonusHp() + " -> +" + (eq.getBonusHp() + Equipment.UPGRADE_HP_STEP));
        }
        if (eq.getBonusAtk() > 0) {
            parts.add("ATK +" + eq.getBonusAtk() + " -> +" + (eq.getBonusAtk() + Equipment.UPGRADE_STAT_STEP));
        }
        if (eq.getBonusInt() > 0) {
            parts.add("INT +" + eq.getBonusInt() + " -> +" + (eq.getBonusInt() + Equipment.UPGRADE_STAT_STEP));
        }
        return parts.isEmpty() ? "Tidak ada stat yang bertambah" : String.join(", ", parts);
    }

    private static <T> T selectedFrom(ListView<T> listView) {
        int index = listView.getSelectionModel().getSelectedIndex();
        if (index < 0 || index >= listView.getItems().size()) {
            return null;
        }
        return listView.getItems().get(index);
    }

    private Character activeCharacter() {
        GameState state = controller.getState();
        return state != null ? state.getUser().getCharacter() : null;
    }

    private void clearStatus() {
        statusLabel.setText("");
        statusLabel.getStyleClass().removeAll("status-banner-ok", "status-banner-error");
    }

    private void setOkStatus(String message) {
        statusLabel.setText(message);
        statusLabel.getStyleClass().removeAll("status-banner-ok", "status-banner-error");
        statusLabel.getStyleClass().add("status-banner-ok");
    }

    private void setErrorStatus(String message) {
        statusLabel.setText(message);
        statusLabel.getStyleClass().removeAll("status-banner-ok", "status-banner-error");
        statusLabel.getStyleClass().add("status-banner-error");
    }

    record OwnedItemEntry(Item item, boolean equipped) {}

    record OwnedEquipmentEntry(Equipment equipment, boolean equipped) {}

    private static ImageView createListIconView() {
        ImageView iconView = new ImageView();
        iconView.setFitWidth(48);
        iconView.setFitHeight(48);
        iconView.setPreserveRatio(true);
        iconView.setSmooth(false);
        iconView.setMouseTransparent(true);
        iconView.setFocusTraversable(false);
        iconView.getStyleClass().add("journal-item-art");
        return iconView;
    }

    private final class CatalogCell extends ListCell<Item> {
        private final ImageView iconView = createListIconView();
        private final Label nameLabel = new Label();
        private final Label rarityLabel = new Label();
        private final Label priceLabel = new Label();
        private final Label metaLabel = new Label();
        private final Label reasonLabel = new Label();
        private final HBox card;

        private CatalogCell() {
            nameLabel.getStyleClass().add("item-name");
            priceLabel.getStyleClass().add("summary-accent");
            metaLabel.getStyleClass().add("item-meta");
            reasonLabel.getStyleClass().add("status-note-warn");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox top = new HBox(10, nameLabel, rarityLabel, spacer, priceLabel);
            top.setAlignment(Pos.CENTER_LEFT);
            Region bottomSpacer = new Region();
            HBox.setHgrow(bottomSpacer, Priority.ALWAYS);
            HBox bottom = new HBox(10, metaLabel, bottomSpacer, reasonLabel);
            bottom.setAlignment(Pos.CENTER_LEFT);
            VBox info = new VBox(3, top, bottom);
            HBox.setHgrow(info, Priority.ALWAYS);
            card = new HBox(10, iconView, info);
            card.setAlignment(Pos.CENTER_LEFT);
            card.getStyleClass().add("item-row");
        }

        @Override
        protected void updateItem(Item item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                iconView.setImage(null);
                iconView.setVisible(false);
                iconView.setManaged(false);
                InventoryPanel.clearRarityBadge(rarityLabel);
                card.getStyleClass().removeAll("item-row-disabled", "item-row-selected");
                setAccessibleText(null);
                setGraphic(null);
                setText(null);
                return;
            }
            Image icon = JournalArt.itemImage(item);
            iconView.setImage(icon);
            boolean hasIcon = icon != null;
            iconView.setVisible(hasIcon);
            iconView.setManaged(hasIcon);

            nameLabel.setText(item.getName());
            InventoryPanel.applyRarityBadge(rarityLabel, item.getRarity());
            priceLabel.setText(item.getPrice() + " Gold");
            metaLabel.setText(InventoryPanel.formatItemTypeLabel(item) + "  |  "
                    + InventoryPanel.formatItemEffect(item) + "  |  Min Lv " + item.getMinLevel());

            Character character = activeCharacter();
            String reason = character != null ? buyBlockReason(item, character) : null;
            card.getStyleClass().removeAll("item-row-disabled", "item-row-selected");
            String statusText;
            if (reason != null) {
                card.getStyleClass().add("item-row-disabled");
                statusText = reason;
            } else {
                statusText = "Tersedia";
            }
            reasonLabel.setText(statusText);
            if (isSelected()) {
                card.getStyleClass().add("item-row-selected");
            }
            setAccessibleText(item.getName() + ", " + item.getRarity().getLabel() + ", "
                    + item.getPrice() + " Gold, " + statusText);
            setText(null);
            setGraphic(card);
        }

        @Override
        public void updateSelected(boolean selected) {
            super.updateSelected(selected);
            card.getStyleClass().remove("item-row-selected");
            if (selected && !isEmpty()) {
                card.getStyleClass().add("item-row-selected");
            }
        }
    }

    private final class SellItemCell extends ListCell<OwnedItemEntry> {
        private final ImageView iconView = createListIconView();
        private final Label nameLabel = new Label();
        private final Label rarityLabel = new Label();
        private final Label priceLabel = new Label();
        private final Label metaLabel = new Label();
        private final HBox card;

        private SellItemCell() {
            nameLabel.getStyleClass().add("item-name");
            priceLabel.getStyleClass().add("summary-accent");
            metaLabel.getStyleClass().add("item-meta");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox top = new HBox(10, nameLabel, rarityLabel, spacer, priceLabel);
            top.setAlignment(Pos.CENTER_LEFT);
            VBox info = new VBox(3, top, metaLabel);
            HBox.setHgrow(info, Priority.ALWAYS);
            card = new HBox(10, iconView, info);
            card.setAlignment(Pos.CENTER_LEFT);
            card.getStyleClass().add("item-row");
        }

        @Override
        protected void updateItem(OwnedItemEntry entry, boolean empty) {
            super.updateItem(entry, empty);
            if (empty || entry == null) {
                iconView.setImage(null);
                iconView.setVisible(false);
                iconView.setManaged(false);
                InventoryPanel.clearRarityBadge(rarityLabel);
                card.getStyleClass().remove("item-row-selected");
                setAccessibleText(null);
                setGraphic(null);
                setText(null);
                return;
            }
            Item item = entry.item();
            Image icon = JournalArt.itemImage(item);
            iconView.setImage(icon);
            boolean hasIcon = icon != null;
            iconView.setVisible(hasIcon);
            iconView.setManaged(hasIcon);

            String prefix = entry.equipped() ? "[Terpasang] " : "";
            String display = prefix + InventoryPanel.formatItemDisplayName(item);
            nameLabel.setText(display);
            InventoryPanel.applyRarityBadge(rarityLabel, item.getRarity());
            priceLabel.setText("+" + sellPrice(item) + " Gold");
            metaLabel.setText(InventoryPanel.formatItemTypeLabel(item) + "  |  "
                    + InventoryPanel.formatItemEffect(item)
                    + "  |  Harga dasar " + item.getPrice() + " Gold");
            card.getStyleClass().remove("item-row-selected");
            if (isSelected()) {
                card.getStyleClass().add("item-row-selected");
            }
            setAccessibleText(display + ", +" + sellPrice(item) + " Gold");
            setText(null);
            setGraphic(card);
        }

        @Override
        public void updateSelected(boolean selected) {
            super.updateSelected(selected);
            card.getStyleClass().remove("item-row-selected");
            if (selected && !isEmpty()) {
                card.getStyleClass().add("item-row-selected");
            }
        }
    }

    private final class UpgradeEquipmentCell extends ListCell<OwnedEquipmentEntry> {
        private final ImageView iconView = createListIconView();
        private final Label nameLabel = new Label();
        private final Label rarityLabel = new Label();
        private final Label levelLabel = new Label();
        private final Label metaLabel = new Label();
        private final Label costLabel = new Label();
        private final HBox card;

        private UpgradeEquipmentCell() {
            nameLabel.getStyleClass().add("item-name");
            levelLabel.getStyleClass().add("summary-accent");
            metaLabel.getStyleClass().add("item-meta");
            costLabel.getStyleClass().add("status-note-warn");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox top = new HBox(10, nameLabel, rarityLabel, spacer, levelLabel);
            top.setAlignment(Pos.CENTER_LEFT);
            Region bottomSpacer = new Region();
            HBox.setHgrow(bottomSpacer, Priority.ALWAYS);
            HBox bottom = new HBox(10, metaLabel, bottomSpacer, costLabel);
            bottom.setAlignment(Pos.CENTER_LEFT);
            VBox info = new VBox(3, top, bottom);
            HBox.setHgrow(info, Priority.ALWAYS);
            card = new HBox(10, iconView, info);
            card.setAlignment(Pos.CENTER_LEFT);
            card.getStyleClass().add("item-row");
        }

        @Override
        protected void updateItem(OwnedEquipmentEntry entry, boolean empty) {
            super.updateItem(entry, empty);
            if (empty || entry == null) {
                iconView.setImage(null);
                iconView.setVisible(false);
                iconView.setManaged(false);
                InventoryPanel.clearRarityBadge(rarityLabel);
                card.getStyleClass().removeAll("item-row-disabled", "item-row-selected");
                setAccessibleText(null);
                setGraphic(null);
                setText(null);
                return;
            }
            Equipment eq = entry.equipment();
            Image icon = JournalArt.itemImage(eq);
            iconView.setImage(icon);
            boolean hasIcon = icon != null;
            iconView.setVisible(hasIcon);
            iconView.setManaged(hasIcon);

            String prefix = entry.equipped() ? "[Terpasang] " : "";
            String display = prefix + InventoryPanel.formatItemDisplayName(eq);
            nameLabel.setText(display);
            InventoryPanel.applyRarityBadge(rarityLabel, eq.getRarity());
            levelLabel.setText("Level +" + eq.getUpgradeLevel() + "/+" + Equipment.MAX_UPGRADE_LEVEL);

            Character character = activeCharacter();
            int gold = character != null ? character.getInventory().getGold() : 0;
            card.getStyleClass().removeAll("item-row-disabled", "item-row-selected");
            String costText;
            if (!eq.canUpgrade()) {
                metaLabel.setText(eq.getSlot().getLabel() + "  |  " + InventoryPanel.formatEquipmentBonuses(eq));
                costText = "Maksimal (+" + Equipment.MAX_UPGRADE_LEVEL + ")";
                card.getStyleClass().add("item-row-disabled");
            } else {
                int cost = eq.getUpgradeCost();
                metaLabel.setText(eq.getSlot().getLabel() + "  |  " + formatUpgradePreview(eq));
                if (gold < cost) {
                    costText = "Gold kurang " + (cost - gold) + " (butuh " + cost + " Gold)";
                    card.getStyleClass().add("item-row-disabled");
                } else {
                    costText = "Biaya " + cost + " Gold";
                }
            }
            costLabel.setText(costText);
            if (isSelected()) {
                card.getStyleClass().add("item-row-selected");
            }
            setAccessibleText(display + ", " + levelLabel.getText() + ", " + costText);
            setText(null);
            setGraphic(card);
        }

        @Override
        public void updateSelected(boolean selected) {
            super.updateSelected(selected);
            card.getStyleClass().remove("item-row-selected");
            if (selected && !isEmpty()) {
                card.getStyleClass().add("item-row-selected");
            }
        }
    }
}
