package com.studyquest.ui.shop;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import com.studyquest.character.Character;
import com.studyquest.item.Inventory;
import com.studyquest.item.Item;
import com.studyquest.item.Shop;
import com.studyquest.system.GameController;
import com.studyquest.ui.common.ItemPresentation;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Tab Beli pada ShopPanel (S09). */
final class ShopBuyTab {
    private final GameController controller;
    private final Consumer<String> onOk;
    private final Consumer<String> onError;
    private final IntConsumer onRefreshAfterBuy;

    private final ToggleGroup filterGroup = new ToggleGroup();
    private final ListView<Item> catalogList = new ListView<>();
    private final Label buyNote = new Label();
    private final Button buyButton = new Button();
    private final Tab tab;

    private String activeFilter = ItemPresentation.FILTER_ALL;
    private boolean syncing;

    ShopBuyTab(
            GameController controller,
            Consumer<String> onOk,
            Consumer<String> onError,
            IntConsumer onRefreshAfterBuy
    ) {
        this.controller = controller;
        this.onOk = onOk;
        this.onError = onError;
        this.onRefreshAfterBuy = onRefreshAfterBuy;
        this.tab = buildTab();
    }

    Tab getTab() {
        return tab;
    }

    private Tab buildTab() {
        ToggleButton allBtn = filterButton("Semua", "shop-filter-all", ItemPresentation.FILTER_ALL);
        ToggleButton consBtn = filterButton("Consumable", "shop-filter-consumable", ItemPresentation.FILTER_CONSUMABLE);
        ToggleButton equipBtn = filterButton("Equipment", "shop-filter-equipment", ItemPresentation.FILTER_EQUIPMENT);
        ToggleButton swordBtn = filterButton("Sword", "shop-filter-sword", ItemPresentation.FILTER_SWORD);
        ToggleButton bowBtn = filterButton("Bow", "shop-filter-bow", ItemPresentation.FILTER_BOW);
        ToggleButton staffBtn = filterButton("Staff", "shop-filter-staff", ItemPresentation.FILTER_STAFF);
        ToggleButton armorBtn = filterButton("Armor", "shop-filter-armor", ItemPresentation.FILTER_ARMOR);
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
            if (!syncing) {
                updateAction();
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
        Tab buyTab = new Tab("Beli", content);
        buyTab.setId("shop-tab-buy");
        return buyTab;
    }

    private ToggleButton filterButton(String text, String id, String filterValue) {
        return ItemPresentation.createFilterButton(
                text,
                id,
                "Filter katalog toko: ",
                filterGroup,
                () -> {
                    activeFilter = filterValue;
                    onRefreshAfterBuy.accept(-1);
                }
        );
    }

    void refresh(Character character, Shop shop, int preferredIndex) {
        if (character == null || shop == null) {
            syncing = true;
            try {
                catalogList.getItems().clear();
            } finally {
                syncing = false;
            }
            updateAction();
            return;
        }
        List<Item> catalogItems = filterCatalogItems(shop, activeFilter);
        int prevIndex = catalogList.getSelectionModel().getSelectedIndex();
        syncing = true;
        try {
            catalogList.getItems().setAll(catalogItems);
            ItemPresentation.selectIndexBounded(catalogList, preferredIndex >= 0 ? preferredIndex : prevIndex);
        } finally {
            syncing = false;
        }
        updateAction();
    }

    private static List<Item> filterCatalogItems(Shop shop, String filter) {
        if (ItemPresentation.FILTER_ALL.equals(filter)
                || ItemPresentation.FILTER_CONSUMABLE.equals(filter)
                || ItemPresentation.FILTER_EQUIPMENT.equals(filter)) {
            return shop.filterByType(filter);
        }
        List<Item> filtered = new ArrayList<>();
        for (Item item : shop.filterByType(ItemPresentation.FILTER_EQUIPMENT)) {
            if (ItemPresentation.matchesFilter(item, filter)) {
                filtered.add(item);
            }
        }
        return filtered;
    }

    private void updateAction() {
        Character character = ItemPresentation.activeCharacter(controller);
        Item selected = ItemPresentation.selectedItem(catalogList);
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
            buyNote.setText("Siap membeli " + selected.getName() + " (" + ItemPresentation.formatEffect(selected) + ").");
            buyNote.getStyleClass().remove("status-note-warn");
            buyButton.setDisable(false);
        }
    }

    private void handleBuy() {
        int selectedIndex = catalogList.getSelectionModel().getSelectedIndex();
        Item selected = ItemPresentation.selectedItem(catalogList);
        if (selected == null) {
            return;
        }
        try {
            controller.buyItem(selected.getId());
            onRefreshAfterBuy.accept(selectedIndex);
            onOk.accept(selected.getName() + " berhasil dibeli seharga " + selected.getPrice() + " Gold.");
        } catch (RuntimeException exception) {
            onRefreshAfterBuy.accept(selectedIndex);
            onError.accept(exception.getMessage());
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

    private final class CatalogCell extends ListCell<Item> {
        private final ImageView iconView = ItemPresentation.createListIconView();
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
                ItemPresentation.resetEmptyItemRow(
                        iconView, rarityLabel, card, "item-row-disabled", "item-row-selected");
                setAccessibleText(null);
                setGraphic(null);
                setText(null);
                return;
            }
            ItemPresentation.bindItemIcon(iconView, item);

            nameLabel.setText(item.getName());
            ItemPresentation.applyRarityBadge(rarityLabel, item.getRarity());
            priceLabel.setText(item.getPrice() + " Gold");
            metaLabel.setText(ItemPresentation.formatTypeLabel(item) + "  |  "
                    + ItemPresentation.formatEffect(item) + "  |  Min Lv " + item.getMinLevel());

            Character character = ItemPresentation.activeCharacter(controller);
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
            ItemPresentation.updateSelectionClass(card, selected, isEmpty());
        }
    }
}
