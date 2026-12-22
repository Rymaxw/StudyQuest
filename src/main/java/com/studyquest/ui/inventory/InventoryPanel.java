package com.studyquest.ui.inventory;

import java.util.ArrayList;
import java.util.List;
import com.studyquest.character.Character;
import com.studyquest.item.Consumable;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Inventory;
import com.studyquest.item.InventoryFullException;
import com.studyquest.item.Item;
import com.studyquest.item.Rarity;
import com.studyquest.system.GameController;
import com.studyquest.ui.Panel;
import com.studyquest.ui.Router;
import com.studyquest.ui.common.ItemPresentation;
import com.studyquest.ui.common.SceneBackdrop;
import com.studyquest.ui.common.UiSupport;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Panel S08: Inventaris, pemakaian consumable, dan pemasangan atau pelepasan equipment. */
public final class InventoryPanel implements Panel {
    private final GameController controller;
    private final StackPane view = new StackPane();
    private final VBox sheet = new VBox(8);
    private final Label goldCapacityLabel = new Label();
    private final Label statsLabel = new Label();
    private final Label statusLabel = new Label();
    private final ToggleGroup filterGroup = new ToggleGroup();
    private final ListView<Item> bagList = new ListView<>();
    private final Label emptyLabel = new Label();
    private final InventoryEquipmentSlotsView equipmentSlotsView;
    private final InventoryDetailPane detailPane;

    private String activeFilter = ItemPresentation.FILTER_ALL;
    private EquipSlot selectedEquippedSlot;
    private boolean syncingSelection;

    public InventoryPanel(GameController controller, Router router) {
        this.controller = controller;
        this.equipmentSlotsView = new InventoryEquipmentSlotsView(this::selectEquippedSlot, this::handleUnequip);
        this.detailPane = new InventoryDetailPane(this::handlePrimaryAction);

        view.setId("inventory-panel");
        view.getStyleClass().add("item-panel");
        sheet.getStyleClass().add("paper");
        sheet.setMaxWidth(1160);
        sheet.setMinHeight(0);

        goldCapacityLabel.setId("inventory-gold-capacity");
        goldCapacityLabel.getStyleClass().add("summary-accent");

        Button backButton = UiSupport.button("Kembali ke markas", "inventory-back", router::backToHub);
        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        HBox header = new HBox(16, UiSupport.title("Inventaris"), headerSpacer, goldCapacityLabel, backButton);
        header.getStyleClass().add("panel-heading");

        statsLabel.setId("inventory-stats");
        statsLabel.setWrapText(true);
        statsLabel.setMinHeight(Region.USE_PREF_SIZE);
        statsLabel.setMaxWidth(Double.MAX_VALUE);
        statsLabel.getStyleClass().add("summary-bar");

        statusLabel.setId("inventory-status");
        statusLabel.setWrapText(true);
        statusLabel.setMinHeight(Region.USE_PREF_SIZE);

        VBox leftColumn = buildBagColumn();
        VBox rightColumn = buildEquipmentAndDetailColumn();
        HBox body = new HBox(18, leftColumn, rightColumn);
        VBox.setVgrow(body, Priority.ALWAYS);

        sheet.getChildren().addAll(header, statsLabel, body, statusLabel);
        view.getChildren().add(sheet);
        view.getStyleClass().add("scene-items");
        SceneBackdrop.install(view, SceneBackdrop.Art.STUDY, true);
    }

    private VBox buildBagColumn() {
        Label bagTitle = new Label("Isi Tas");
        bagTitle.getStyleClass().add("section-title");

        ToggleButton allBtn = filterButton("Semua", "inventory-filter-all", ItemPresentation.FILTER_ALL);
        ToggleButton consBtn = filterButton("Consumable", "inventory-filter-consumable", ItemPresentation.FILTER_CONSUMABLE);
        ToggleButton equipBtn = filterButton("Equipment", "inventory-filter-equipment", ItemPresentation.FILTER_EQUIPMENT);
        ToggleButton swordBtn = filterButton("Sword", "inventory-filter-sword", ItemPresentation.FILTER_SWORD);
        ToggleButton bowBtn = filterButton("Bow", "inventory-filter-bow", ItemPresentation.FILTER_BOW);
        ToggleButton staffBtn = filterButton("Staff", "inventory-filter-staff", ItemPresentation.FILTER_STAFF);
        ToggleButton armorBtn = filterButton("Armor", "inventory-filter-armor", ItemPresentation.FILTER_ARMOR);
        allBtn.setSelected(true);
        HBox primaryFilterRow = new HBox(8, allBtn, consBtn, equipBtn);
        primaryFilterRow.setAlignment(Pos.CENTER_LEFT);
        HBox gearFilterRow = new HBox(8, swordBtn, bowBtn, staffBtn, armorBtn);
        gearFilterRow.setAlignment(Pos.CENTER_LEFT);
        VBox filterRow = new VBox(6, primaryFilterRow, gearFilterRow);

        bagList.setId("inventory-list");
        bagList.setMinHeight(0);
        bagList.setAccessibleText("Daftar item di dalam tas");
        emptyLabel.setId("inventory-empty");
        emptyLabel.getStyleClass().add("empty-state");
        emptyLabel.setWrapText(true);
        bagList.setPlaceholder(emptyLabel);
        bagList.setCellFactory(list -> new InventoryBagCell());
        bagList.getSelectionModel().selectedIndexProperty().addListener((obs, oldIdx, newIdx) -> {
            if (syncingSelection) {
                return;
            }
            if (newIdx != null && newIdx.intValue() >= 0) {
                selectedEquippedSlot = null;
                refreshSlotHighlights();
                updateDetailPane();
            } else if (selectedEquippedSlot == null) {
                updateDetailPane();
            }
        });
        VBox.setVgrow(bagList, Priority.ALWAYS);

        VBox column = new VBox(8, bagTitle, filterRow, bagList);
        HBox.setHgrow(column, Priority.ALWAYS);
        column.setPrefWidth(560);
        column.setMinHeight(0);
        return column;
    }

    private ToggleButton filterButton(String text, String id, String filterValue) {
        return ItemPresentation.createFilterButton(
                text,
                id,
                "Filter tas: ",
                filterGroup,
                () -> {
                    activeFilter = filterValue;
                    refreshView(-1);
                }
        );
    }

    private VBox buildEquipmentAndDetailColumn() {
        Label slotsTitle = new Label("Equipment Terpasang");
        slotsTitle.getStyleClass().add("section-title");

        Label detailHeading = new Label("Detail & Aksi");
        detailHeading.getStyleClass().add("section-title");

        VBox column = new VBox(6, slotsTitle, equipmentSlotsView.getRoot(), detailHeading, detailPane.getRoot());
        column.setPrefWidth(490);
        column.setMinWidth(450);
        column.setMinHeight(0);
        return column;
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        clearStatus();
        refreshView(-1);
    }

    private void refreshView(int preferredBagIndex) {
        Character character = activeCharacter();
        if (character == null) {
            goldCapacityLabel.setText("Gold: 0  |  Tas: 0/20");
            statsLabel.setText("Masuk ke akun dan pilih karakter terlebih dahulu.");
            syncingSelection = true;
            bagList.getItems().clear();
            syncingSelection = false;
            selectedEquippedSlot = null;
            equipmentSlotsView.update(null, null);
            updateDetailPane();
            return;
        }

        Inventory inv = character.getInventory();
        goldCapacityLabel.setText("Gold: " + inv.getGold() + "  |  Tas: " + inv.size() + "/" + inv.getCapacity());
        statsLabel.setText(character.getName() + " (Lv " + character.getLevel() + ")"
                + "  |  HP " + character.getHp() + "/" + character.getMaxHp()
                + "  |  MP " + character.getMp() + "/" + character.getMaxMp()
                + "  |  XP " + character.getXp() + "/" + character.xpToNextLevel()
                + "  |  ATK " + character.getAttack()
                + "  |  INT " + character.getIntelligence());

        List<Item> filtered = filterBagItems(inv);
        if (inv.size() == 0) {
            emptyLabel.setText("Tas masih kosong. Beli item di Pedagang atau selesaikan quest untuk mendapat reward.");
        } else {
            emptyLabel.setText("Tidak ada item bertipe ini di tas. Ubah filter ke Semua untuk melihat seluruh isi tas.");
        }

        int previousIndex = bagList.getSelectionModel().getSelectedIndex();
        syncingSelection = true;
        bagList.getItems().setAll(filtered);
        if (selectedEquippedSlot != null && inv.getEquipped(selectedEquippedSlot) == null) {
            selectedEquippedSlot = null;
        }
        if (selectedEquippedSlot == null && !filtered.isEmpty()) {
            ItemPresentation.selectIndexBounded(bagList, preferredBagIndex >= 0 ? preferredBagIndex : previousIndex);
        } else {
            bagList.getSelectionModel().clearSelection();
        }
        syncingSelection = false;

        equipmentSlotsView.update(inv, selectedEquippedSlot);
        updateDetailPane();
    }

    private List<Item> filterBagItems(Inventory inv) {
        if (ItemPresentation.FILTER_ALL.equals(activeFilter)) {
            return new ArrayList<>(inv.getItems());
        }
        if (ItemPresentation.FILTER_CONSUMABLE.equals(activeFilter)
                || ItemPresentation.FILTER_EQUIPMENT.equals(activeFilter)) {
            return new ArrayList<>(inv.getItemsByType(activeFilter));
        }
        List<Item> filtered = new ArrayList<>();
        for (Item item : inv.getItems()) {
            if (ItemPresentation.matchesFilter(item, activeFilter)) {
                filtered.add(item);
            }
        }
        return filtered;
    }

    private void selectEquippedSlot(EquipSlot slot) {
        Character character = activeCharacter();
        if (character == null || character.getInventory().getEquipped(slot) == null) {
            return;
        }
        selectedEquippedSlot = slot;
        syncingSelection = true;
        bagList.getSelectionModel().clearSelection();
        syncingSelection = false;
        refreshSlotHighlights();
        updateDetailPane();
    }

    private void refreshSlotHighlights() {
        Character character = activeCharacter();
        Inventory inv = character != null ? character.getInventory() : null;
        equipmentSlotsView.update(inv, selectedEquippedSlot);
    }

    private void updateDetailPane() {
        Character character = activeCharacter();
        if (character == null) {
            detailPane.showEmpty();
            return;
        }
        Inventory inv = character.getInventory();
        if (selectedEquippedSlot != null) {
            Equipment equipped = inv.getEquipped(selectedEquippedSlot);
            if (equipped != null) {
                detailPane.showEquipped(equipped, inv);
                return;
            }
            selectedEquippedSlot = null;
        }

        Item selected = selectedBagItem();
        if (selected == null) {
            detailPane.showEmpty();
            return;
        }
        detailPane.showBagItem(selected, character, inv);
    }

    private void handlePrimaryAction() {
        Character character = activeCharacter();
        if (character == null) {
            return;
        }
        if (selectedEquippedSlot != null) {
            handleUnequip(selectedEquippedSlot);
            return;
        }
        int selectedIndex = bagList.getSelectionModel().getSelectedIndex();
        Item selected = selectedBagItem();
        if (selected == null) {
            return;
        }
        if (selected instanceof Consumable consumable) {
            handleUseConsumable(consumable, selectedIndex, character);
        } else if (selected instanceof Equipment equipment) {
            handleEquip(equipment, selectedIndex, character);
        }
    }

    private void handleUseConsumable(Consumable consumable, int selectedIndex, Character before) {
        int hpBefore = before.getHp();
        int mpBefore = before.getMp();
        int levelBefore = before.getLevel();
        try {
            boolean used = controller.useItem(consumable);
            if (!used) {
                refreshView(selectedIndex);
                setErrorStatus("Item tidak dapat dipakai pada kondisi karakter saat ini.");
                return;
            }
            Character after = activeCharacter();
            refreshView(selectedIndex);
            String message = switch (consumable.getEffectType()) {
                case HEAL_HP -> consumable.getName() + " dipakai. HP " + hpBefore + " menjadi "
                        + after.getHp() + "/" + after.getMaxHp() + ".";
                case RESTORE_MP -> consumable.getName() + " dipakai. MP " + mpBefore + " menjadi "
                        + after.getMp() + "/" + after.getMaxMp() + ".";
                case XP_BOOST -> after.getLevel() > levelBefore
                        ? consumable.getName() + " dipakai. Karakter naik ke Lv " + after.getLevel() + "."
                        : consumable.getName() + " dipakai. XP sekarang " + after.getXp() + "/"
                                + after.xpToNextLevel() + ".";
            };
            setOkStatus(message);
        } catch (RuntimeException exception) {
            refreshView(selectedIndex);
            setErrorStatus(exception.getMessage());
        }
    }

    private void handleEquip(Equipment equipment, int selectedIndex, Character before) {
        EquipSlot slot = equipment.getSlot();
        Equipment previous = before.getInventory().getEquipped(slot);
        String name = ItemPresentation.formatDisplayName(equipment);
        String previousName = previous != null ? ItemPresentation.formatDisplayName(previous) : null;
        try {
            controller.equip(equipment);
            selectedEquippedSlot = slot;
            refreshView(-1);
            String message = previousName != null
                    ? name + " dipasang di slot " + slot.getLabel() + ". " + previousName + " dikembalikan ke tas."
                    : name + " dipasang di slot " + slot.getLabel() + ".";
            setOkStatus(message);
        } catch (RuntimeException exception) {
            refreshView(selectedIndex);
            setErrorStatus(exception.getMessage());
        }
    }

    private void handleUnequip(EquipSlot slot) {
        Character character = activeCharacter();
        if (character == null) {
            return;
        }
        Equipment current = character.getInventory().getEquipped(slot);
        if (current == null) {
            return;
        }
        String name = ItemPresentation.formatDisplayName(current);
        try {
            controller.unequip(slot);
            selectedEquippedSlot = null;
            refreshView(Integer.MAX_VALUE);
            setOkStatus(name + " dilepas dan dikembalikan ke tas.");
        } catch (InventoryFullException exception) {
            refreshView(-1);
            setErrorStatus("Tas penuh (" + exception.getCapacity() + "/" + exception.getCapacity()
                    + "). Kosongkan satu slot terlebih dahulu.");
        } catch (RuntimeException exception) {
            refreshView(-1);
            setErrorStatus(exception.getMessage());
        }
    }

    private Item selectedBagItem() {
        return ItemPresentation.selectedItem(bagList);
    }

    private Character activeCharacter() {
        return ItemPresentation.activeCharacter(controller);
    }

    private void clearStatus() {
        ItemPresentation.clearStatus(statusLabel);
    }

    private void setOkStatus(String message) {
        ItemPresentation.setOkStatus(statusLabel, message);
    }

    private void setErrorStatus(String message) {
        ItemPresentation.setErrorStatus(statusLabel, message);
    }

    static void applyRarityBadge(Label label, Rarity rarity) {
        ItemPresentation.applyRarityBadge(label, rarity);
    }
}
