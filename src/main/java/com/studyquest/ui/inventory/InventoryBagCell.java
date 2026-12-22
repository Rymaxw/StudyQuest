package com.studyquest.ui.inventory;

import com.studyquest.item.Item;
import com.studyquest.ui.common.ItemPresentation;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Cell daftar item isi tas pada InventoryPanel (S08). */
final class InventoryBagCell extends ListCell<Item> {
    private final ImageView iconView = ItemPresentation.createListIconView();
    private final Label nameLabel = new Label();
    private final Label rarityLabel = new Label();
    private final Label metaLabel = new Label();
    private final HBox card;

    InventoryBagCell() {
        nameLabel.getStyleClass().add("item-name");
        metaLabel.getStyleClass().add("item-meta");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox top = new HBox(8, nameLabel, spacer, rarityLabel);
        top.setAlignment(Pos.CENTER_LEFT);
        VBox info = new VBox(3, top, metaLabel);
        HBox.setHgrow(info, Priority.ALWAYS);
        card = new HBox(10, iconView, info);
        card.setAlignment(Pos.CENTER_LEFT);
        card.getStyleClass().add("item-row");
    }

    @Override
    protected void updateItem(Item item, boolean empty) {
        super.updateItem(item, empty);
        if (empty || item == null) {
            ItemPresentation.resetEmptyItemRow(iconView, rarityLabel, card, "item-row-selected");
            setAccessibleText(null);
            setGraphic(null);
            setText(null);
            return;
        }
        ItemPresentation.bindItemIcon(iconView, item);
        String display = ItemPresentation.formatDisplayName(item);
        String meta = ItemPresentation.formatTypeLabel(item) + "  |  " + ItemPresentation.formatEffect(item)
                + "  |  Min Lv " + item.getMinLevel();
        nameLabel.setText(display);
        ItemPresentation.applyRarityBadge(rarityLabel, item.getRarity());
        metaLabel.setText(meta);
        ItemPresentation.updateSelectionClass(card, isSelected(), false);
        setAccessibleText(display + ", " + item.getRarity().getLabel() + ", " + meta);
        setText(null);
        setGraphic(card);
    }

    @Override
    public void updateSelected(boolean selected) {
        super.updateSelected(selected);
        ItemPresentation.updateSelectionClass(card, selected, isEmpty());
    }
}
