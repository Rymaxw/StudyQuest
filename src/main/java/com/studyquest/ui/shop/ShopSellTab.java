package com.studyquest.ui.shop;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import com.studyquest.character.Character;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Inventory;
import com.studyquest.item.Item;
import com.studyquest.item.Shop;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import com.studyquest.ui.common.ItemPresentation;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/** Tab Jual pada ShopPanel (S09). */
final class ShopSellTab {
    record OwnedItemEntry(Item item, boolean equipped) {}

    private final GameController controller;
    private final Supplier<Window> ownerWindowSupplier;
    private final Consumer<String> onOk;
    private final Consumer<String> onError;
    private final Runnable onRefreshAll;

    private final ListView<OwnedItemEntry> sellList = new ListView<>();
    private final Label sellNote = new Label();
    private final Button sellButton = new Button();
    private final Tab tab;

    private boolean syncing;

    ShopSellTab(
            GameController controller,
            Supplier<Window> ownerWindowSupplier,
            Consumer<String> onOk,
            Consumer<String> onError,
            Runnable onRefreshAll
    ) {
        this.controller = controller;
        this.ownerWindowSupplier = ownerWindowSupplier;
        this.onOk = onOk;
        this.onError = onError;
        this.onRefreshAll = onRefreshAll;
        this.tab = buildTab();
    }

    Tab getTab() {
        return tab;
    }

    private Tab buildTab() {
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
            if (!syncing) {
                updateAction();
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
        Tab sellTab = new Tab("Jual", content);
        sellTab.setId("shop-tab-sell");
        return sellTab;
    }

    void clearSelection() {
        if (syncing) {
            return;
        }
        syncing = true;
        try {
            sellList.getSelectionModel().clearSelection();
        } finally {
            syncing = false;
        }
        updateAction();
    }

    void refresh(Character character) {
        if (character == null) {
            syncing = true;
            try {
                sellList.getItems().clear();
                sellList.getSelectionModel().clearSelection();
            } finally {
                syncing = false;
            }
            updateAction();
            return;
        }
        List<OwnedItemEntry> ownedItems = collectOwnedItems(character.getInventory());
        syncing = true;
        try {
            sellList.getItems().setAll(ownedItems);
            sellList.getSelectionModel().clearSelection();
        } finally {
            syncing = false;
        }
        updateAction();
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

    private void updateAction() {
        Character character = ItemPresentation.activeCharacter(controller);
        OwnedItemEntry selected = ItemPresentation.selectedItem(sellList);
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

    private void handleSell() {
        Character character = ItemPresentation.activeCharacter(controller);
        OwnedItemEntry entry = ItemPresentation.selectedItem(sellList);
        if (character == null || entry == null) {
            return;
        }
        Item target = entry.item();
        Inventory inv = character.getInventory();
        if (!isOwnedByIdentity(inv, target, entry.equipped())) {
            onRefreshAll.run();
            onError.accept("Item yang dipilih sudah tidak tersedia untuk dijual.");
            return;
        }
        if (entry.equipped() && target instanceof Equipment eq) {
            if (!confirmSellEquipped(eq)) {
                return;
            }
        }
        String displayName = ItemPresentation.formatDisplayName(target);
        try {
            int earned = controller.sellItem(target);
            onRefreshAll.run();
            onOk.accept(displayName + " terjual seharga +" + earned + " Gold.");
        } catch (RuntimeException exception) {
            onRefreshAll.run();
            onError.accept(exception.getMessage());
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
                ItemPresentation.formatDisplayName(eq) + " sedang terpasang di slot " + eq.getSlot().getLabel()
                        + ". Menjualnya akan melepas equipment ini dan mengurangi bonus "
                        + ItemPresentation.formatEquipmentBonuses(eq)
                        + " dengan harga jual +" + sellPrice(eq) + " Gold. Lanjutkan?",
                ButtonType.OK,
                ButtonType.CANCEL);
        Window owner = ownerWindowSupplier.get();
        if (owner != null) {
            confirm.initOwner(owner);
        }
        confirm.setTitle("Konfirmasi Jual Equipment Terpasang");
        confirm.setHeaderText(null);
        Optional<ButtonType> choice = confirm.showAndWait();
        return choice.isPresent() && choice.get() == ButtonType.OK;
    }

    private int sellPrice(Item item) {
        GameState state = controller.getState();
        Shop shop = state != null ? state.getShop() : null;
        return shop != null ? shop.getSellPrice(item) : 0;
    }

    private final class SellItemCell extends ListCell<OwnedItemEntry> {
        private final ImageView iconView = ItemPresentation.createListIconView();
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
                ItemPresentation.resetEmptyItemRow(iconView, rarityLabel, card, "item-row-selected");
                setAccessibleText(null);
                setGraphic(null);
                setText(null);
                return;
            }
            Item item = entry.item();
            ItemPresentation.bindItemIcon(iconView, item);

            String prefix = entry.equipped() ? "[Terpasang] " : "";
            String display = prefix + ItemPresentation.formatDisplayName(item);
            nameLabel.setText(display);
            ItemPresentation.applyRarityBadge(rarityLabel, item.getRarity());
            int price = sellPrice(item);
            priceLabel.setText("+" + price + " Gold");
            metaLabel.setText(ItemPresentation.formatTypeLabel(item) + "  |  "
                    + ItemPresentation.formatEffect(item)
                    + "  |  Harga dasar " + item.getPrice() + " Gold");
            card.getStyleClass().remove("item-row-selected");
            if (isSelected()) {
                card.getStyleClass().add("item-row-selected");
            }
            setAccessibleText(display + ", +" + price + " Gold");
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
