package com.studyquest.ui.inventory;

import com.studyquest.character.Character;
import com.studyquest.item.Consumable;
import com.studyquest.item.Equipment;
import com.studyquest.item.Inventory;
import com.studyquest.item.Item;
import com.studyquest.ui.common.ItemPresentation;
import com.studyquest.ui.common.JournalArt;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Sub-komponen panel Detail & Aksi pada InventoryPanel (S08). */
final class InventoryDetailPane {
    private final Label detailTitle = new Label();
    private final Label detailMeta = new Label();
    private final Label detailDesc = new Label();
    private final Label actionNote = new Label();
    private final Button primaryAction = new Button();
    private final VBox root;

    InventoryDetailPane(Runnable onPrimaryAction) {
        detailTitle.setId("inventory-detail-title");
        detailTitle.getStyleClass().add("item-name");
        detailTitle.setWrapText(true);

        detailMeta.setId("inventory-detail-meta");
        detailMeta.getStyleClass().add("item-meta");
        detailMeta.setWrapText(true);

        detailDesc.setId("inventory-detail-desc");
        detailDesc.setWrapText(true);
        detailDesc.setMinHeight(Region.USE_PREF_SIZE);

        actionNote.setId("inventory-action-note");
        actionNote.getStyleClass().add("status-note-warn");
        actionNote.setWrapText(true);
        actionNote.setMinHeight(Region.USE_PREF_SIZE);

        VBox detailInfo = new VBox(4, detailTitle, detailMeta, detailDesc, actionNote);
        ScrollPane detailScroll = new ScrollPane(detailInfo);
        detailScroll.setFitToWidth(true);
        detailScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        detailScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        detailScroll.setMinHeight(0);
        detailScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent; -fx-padding: 0;");
        VBox.setVgrow(detailScroll, Priority.ALWAYS);

        primaryAction.setId("inventory-primary-action");
        primaryAction.setMaxWidth(Double.MAX_VALUE);
        primaryAction.setOnAction(event -> onPrimaryAction.run());

        root = new VBox(6, detailScroll, primaryAction);
        root.getStyleClass().add("detail-pane");
        root.setMinHeight(0);
        VBox.setVgrow(root, Priority.ALWAYS);
    }

    VBox getRoot() {
        return root;
    }

    void showEmpty() {
        detailTitle.setGraphic(null);
        detailTitle.setText("Belum ada item dipilih");
        detailMeta.setText("");
        detailDesc.setText("Pilih item di daftar tas atau klik slot equipment terpasang untuk melihat detail dan aksi.");
        actionNote.setText("");
        primaryAction.setText("Pilih item terlebih dahulu");
        primaryAction.setDisable(true);
    }

    void showBagItem(Item item, Character character, Inventory inv) {
        ImageView detailIcon = JournalArt.createItemView(item, 24);
        detailTitle.setGraphic(detailIcon);
        detailTitle.setGraphicTextGap(detailIcon != null ? 8 : 0);
        detailTitle.setText(ItemPresentation.formatDisplayName(item));
        detailMeta.setText(ItemPresentation.formatTypeLabel(item) + "  |  " + item.getRarity().getLabel()
                + "  |  Min Lv " + item.getMinLevel() + "  |  Di dalam tas");
        if (item instanceof Equipment equipment) {
            detailDesc.setText(equipment.getSlot().getLabel() + " ("
                    + ItemPresentation.formatEquipmentBonuses(equipment) + ")");
        } else {
            detailDesc.setText(item.getDescription().isBlank()
                    ? ItemPresentation.formatEffect(item)
                    : item.getDescription());
        }

        if (item instanceof Consumable consumable) {
            primaryAction.setText("Pakai item");
            if (character.getHp() <= 0) {
                actionNote.setText("HP karakter 0. Consumable tidak dapat dipakai saat karakter gugur.");
                primaryAction.setDisable(true);
            } else if (character.getLevel() < consumable.getMinLevel()) {
                actionNote.setText("Level karakter minimal Lv " + consumable.getMinLevel() + " untuk memakai item ini.");
                primaryAction.setDisable(true);
            } else {
                actionNote.setText("Efek: " + ItemPresentation.formatEffect(consumable) + ". Item habis setelah dipakai.");
                primaryAction.setDisable(false);
            }
        } else if (item instanceof Equipment equipment) {
            primaryAction.setText("Pasang ke " + equipment.getSlot().getLabel());
            if (character.getLevel() < equipment.getMinLevel()) {
                actionNote.setText("Level karakter minimal Lv " + equipment.getMinLevel()
                        + " untuk memasang equipment ini.");
                primaryAction.setDisable(true);
            } else {
                Equipment existing = inv.getEquipped(equipment.getSlot());
                if (existing != null) {
                    actionNote.setText("Akan menukar " + ItemPresentation.formatDisplayName(existing)
                            + " kembali ke tas.");
                } else {
                    actionNote.setText("Bonus: " + ItemPresentation.formatEquipmentBonuses(equipment) + ".");
                }
                primaryAction.setDisable(false);
            }
        } else {
            primaryAction.setText("Tidak dapat dipakai");
            actionNote.setText("Item ini hanya disimpan sebagai koleksi di tas.");
            primaryAction.setDisable(true);
        }
    }

    void showEquipped(Equipment equipped, Inventory inv) {
        ImageView detailIcon = JournalArt.createItemView(equipped, 24);
        detailTitle.setGraphic(detailIcon);
        detailTitle.setGraphicTextGap(detailIcon != null ? 8 : 0);
        detailTitle.setText(ItemPresentation.formatDisplayName(equipped));
        detailMeta.setText("Equipment (" + equipped.getSlot().getLabel() + ")  |  "
                + equipped.getRarity().getLabel() + "  |  Terpasang");
        detailDesc.setText("Bonus aktif: " + ItemPresentation.formatEquipmentBonuses(equipped)
                + (equipped.getUpgradeLevel() > 0 ? " (Upgrade +" + equipped.getUpgradeLevel() + ")" : ""));
        primaryAction.setText("Lepas item");
        if (inv.isFull()) {
            actionNote.setText("Tas penuh (" + inv.size() + "/" + inv.getCapacity()
                    + "). Kosongkan satu slot terlebih dahulu untuk melepas equipment.");
            primaryAction.setDisable(true);
        } else {
            actionNote.setText("Melepas item mengembalikan stat ke nilai dasar dan memindahkannya ke tas.");
            primaryAction.setDisable(false);
        }
    }
}
