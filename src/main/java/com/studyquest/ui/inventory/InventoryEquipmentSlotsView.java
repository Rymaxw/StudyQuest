package com.studyquest.ui.inventory;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Inventory;
import com.studyquest.ui.common.ItemPresentation;
import com.studyquest.ui.common.UiSupport;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Sub-komponen tampilan 3 slot equipment terpasang pada InventoryPanel (S08). */
final class InventoryEquipmentSlotsView {
    private final Map<EquipSlot, SlotCard> slotCards = new EnumMap<>(EquipSlot.class);
    private final VBox root = new VBox(6);
    private final Consumer<EquipSlot> onSelectSlot;
    private final Consumer<EquipSlot> onUnequipSlot;

    InventoryEquipmentSlotsView(Consumer<EquipSlot> onSelectSlot, Consumer<EquipSlot> onUnequipSlot) {
        this.onSelectSlot = onSelectSlot;
        this.onUnequipSlot = onUnequipSlot;
        for (EquipSlot slot : EquipSlot.values()) {
            SlotCard card = new SlotCard(slot);
            slotCards.put(slot, card);
            root.getChildren().add(card.cardRoot);
        }
    }

    VBox getRoot() {
        return root;
    }

    void update(Inventory inv, EquipSlot selectedSlot) {
        boolean bagFull = inv != null && inv.isFull();
        for (EquipSlot slot : EquipSlot.values()) {
            Equipment equipped = inv != null ? inv.getEquipped(slot) : null;
            slotCards.get(slot).update(equipped, selectedSlot == slot, bagFull);
        }
    }

    private final class SlotCard {
        private final EquipSlot slot;
        private final HBox cardRoot = new HBox(10);
        private final ImageView iconView = ItemPresentation.createListIconView();
        private final Label itemLabel = new Label();
        private final Label bonusLabel = new Label();
        private final Button unequipBtn;

        private SlotCard(EquipSlot slot) {
            this.slot = slot;
            String key = slot.name().toLowerCase(Locale.ROOT);
            cardRoot.setId("inventory-slot-" + key);
            cardRoot.getStyleClass().add("slot-card");
            cardRoot.setAlignment(Pos.CENTER_LEFT);
            cardRoot.setFocusTraversable(true);

            iconView.setId("inventory-slot-icon-" + key);
            iconView.setVisible(false);
            iconView.setManaged(false);

            Label slotTitle = new Label(slot.getLabel());
            slotTitle.getStyleClass().add("slot-label");
            itemLabel.getStyleClass().add("item-name");
            bonusLabel.getStyleClass().add("item-meta");

            VBox info = new VBox(2, slotTitle, itemLabel, bonusLabel);
            HBox.setHgrow(info, Priority.ALWAYS);

            unequipBtn = UiSupport.button("Lepas", "inventory-unequip-" + key, () -> onUnequipSlot.accept(slot));
            unequipBtn.getStyleClass().add("secondary-btn");
            unequipBtn.setAccessibleText("Lepas equipment dari slot " + slot.getLabel());

            cardRoot.getChildren().addAll(iconView, info, unequipBtn);
            cardRoot.setOnMouseClicked(event -> onSelectSlot.accept(slot));
            cardRoot.setOnKeyPressed(event -> {
                if (event.getCode() == KeyCode.ENTER || event.getCode() == KeyCode.SPACE) {
                    onSelectSlot.accept(slot);
                    event.consume();
                }
            });
        }

        private void update(Equipment equipment, boolean selected, boolean bagFull) {
            cardRoot.getStyleClass().remove("slot-card-selected");
            if (selected) {
                cardRoot.getStyleClass().add("slot-card-selected");
            }
            if (equipment == null) {
                ItemPresentation.bindItemIcon(iconView, null);
                itemLabel.setText("Kosong");
                bonusLabel.setText("Belum ada equipment terpasang");
                unequipBtn.setDisable(true);
                cardRoot.setAccessibleText("Slot " + slot.getLabel() + ": kosong");
                return;
            }
            ItemPresentation.bindItemIcon(iconView, equipment);
            String display = ItemPresentation.formatDisplayName(equipment);
            String bonus = ItemPresentation.formatEquipmentBonuses(equipment);
            itemLabel.setText(display);
            bonusLabel.setText(bonus + "  |  " + equipment.getRarity().getLabel());
            unequipBtn.setDisable(bagFull);
            cardRoot.setAccessibleText("Slot " + slot.getLabel() + ": " + display + ", "
                    + equipment.getRarity().getLabel() + ", " + bonus);
        }
    }
}
