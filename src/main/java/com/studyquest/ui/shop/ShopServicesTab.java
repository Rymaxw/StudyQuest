package com.studyquest.ui.shop;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import com.studyquest.character.Character;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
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
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Tab Layanan pada ShopPanel (S09): perluasan tas dan upgrade equipment. */
final class ShopServicesTab {
    record OwnedEquipmentEntry(Equipment equipment, boolean equipped) {}

    private final GameController controller;
    private final Consumer<String> onOk;
    private final Consumer<String> onError;
    private final IntConsumer onRefreshAfterUpgrade;

    private final Label bagInfoLabel = new Label();
    private final Label bagNoteLabel = new Label();
    private final Button expandBagButton = new Button();
    private final ListView<OwnedEquipmentEntry> upgradeList = new ListView<>();
    private final Label upgradeNote = new Label();
    private final Button upgradeButton = new Button();
    private final Tab tab;

    private boolean syncing;

    ShopServicesTab(
            GameController controller,
            Consumer<String> onOk,
            Consumer<String> onError,
            IntConsumer onRefreshAfterUpgrade
    ) {
        this.controller = controller;
        this.onOk = onOk;
        this.onError = onError;
        this.onRefreshAfterUpgrade = onRefreshAfterUpgrade;
        this.tab = buildTab();
    }

    Tab getTab() {
        return tab;
    }

    private Tab buildTab() {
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
            if (!syncing) {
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
        Tab servicesTab = new Tab("Layanan", content);
        servicesTab.setId("shop-tab-services");
        return servicesTab;
    }

    void refresh(Character character, int preferredUpgradeIndex) {
        if (character == null) {
            syncing = true;
            try {
                upgradeList.getItems().clear();
            } finally {
                syncing = false;
            }
            bagInfoLabel.setText("Kapasitas tas: 0/25 slot.");
            bagNoteLabel.setText("");
            expandBagButton.setDisable(true);
            updateUpgradeAction();
            return;
        }

        Inventory inv = character.getInventory();
        List<OwnedEquipmentEntry> ownedEquipment = collectOwnedEquipment(inv);
        int prevIndex = upgradeList.getSelectionModel().getSelectedIndex();
        syncing = true;
        try {
            upgradeList.getItems().setAll(ownedEquipment);
            ItemPresentation.selectIndexBounded(
                    upgradeList,
                    preferredUpgradeIndex >= 0 ? preferredUpgradeIndex : prevIndex
            );
        } finally {
            syncing = false;
        }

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

    private void updateUpgradeAction() {
        Character character = ItemPresentation.activeCharacter(controller);
        OwnedEquipmentEntry selected = ItemPresentation.selectedItem(upgradeList);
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
            upgradeNote.setText("Pratinjau +" + nextLevel + ": " + ItemPresentation.formatUpgradePreview(eq) + "." + equippedNote);
            upgradeNote.getStyleClass().remove("status-note-warn");
            upgradeButton.setDisable(false);
        }
    }

    private void handleExpandBag() {
        try {
            controller.buyBagExpansion();
            Character after = ItemPresentation.activeCharacter(controller);
            onRefreshAfterUpgrade.accept(-1);
            onOk.accept("Kapasitas tas bertambah menjadi " + after.getInventory().getCapacity()
                    + "/" + Inventory.MAX_CAPACITY + " slot.");
        } catch (RuntimeException exception) {
            onRefreshAfterUpgrade.accept(-1);
            onError.accept(exception.getMessage());
        }
    }

    private void handleUpgrade() {
        int selectedIndex = upgradeList.getSelectionModel().getSelectedIndex();
        OwnedEquipmentEntry entry = ItemPresentation.selectedItem(upgradeList);
        if (entry == null) {
            return;
        }
        Equipment target = entry.equipment();
        String baseName = target.getName();
        int nextLevel = target.getUpgradeLevel() + 1;
        try {
            controller.upgradeEquipment(target);
            onRefreshAfterUpgrade.accept(selectedIndex);
            String extra = entry.equipped() ? " Stat karakter ikut diperbarui." : "";
            onOk.accept(baseName + " berhasil di-upgrade ke +" + nextLevel + "." + extra);
        } catch (RuntimeException exception) {
            onRefreshAfterUpgrade.accept(selectedIndex);
            onError.accept(exception.getMessage());
        }
    }

    private final class UpgradeEquipmentCell extends ListCell<OwnedEquipmentEntry> {
        private final ImageView iconView = ItemPresentation.createListIconView();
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
                ItemPresentation.resetEmptyItemRow(
                        iconView, rarityLabel, card, "item-row-disabled", "item-row-selected");
                setAccessibleText(null);
                setGraphic(null);
                setText(null);
                return;
            }
            Equipment eq = entry.equipment();
            ItemPresentation.bindItemIcon(iconView, eq);

            String prefix = entry.equipped() ? "[Terpasang] " : "";
            String display = prefix + ItemPresentation.formatDisplayName(eq);
            nameLabel.setText(display);
            ItemPresentation.applyRarityBadge(rarityLabel, eq.getRarity());
            levelLabel.setText("Level +" + eq.getUpgradeLevel() + "/+" + Equipment.MAX_UPGRADE_LEVEL);

            Character character = ItemPresentation.activeCharacter(controller);
            int gold = character != null ? character.getInventory().getGold() : 0;
            card.getStyleClass().removeAll("item-row-disabled", "item-row-selected");
            String costText;
            if (!eq.canUpgrade()) {
                metaLabel.setText(eq.getSlot().getLabel() + "  |  " + ItemPresentation.formatEquipmentBonuses(eq));
                costText = "Maksimal (+" + Equipment.MAX_UPGRADE_LEVEL + ")";
                card.getStyleClass().add("item-row-disabled");
            } else {
                int cost = eq.getUpgradeCost();
                metaLabel.setText(eq.getSlot().getLabel() + "  |  " + ItemPresentation.formatUpgradePreview(eq));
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
            ItemPresentation.updateSelectionClass(card, selected, isEmpty());
        }
    }
}
