package com.studyquest.ui.common;

import java.util.ArrayList;
import java.util.List;
import com.studyquest.character.Character;
import com.studyquest.item.Consumable;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Item;
import com.studyquest.item.Rarity;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;

/** Helper presentasi bersama untuk InventoryPanel (S08) dan ShopPanel (S09). */
public final class ItemPresentation {
    public static final String FILTER_ALL = "ALL";
    public static final String FILTER_CONSUMABLE = "CONSUMABLE";
    public static final String FILTER_EQUIPMENT = "EQUIPMENT";
    public static final String FILTER_SWORD = "SWORD";
    public static final String FILTER_BOW = "BOW";
    public static final String FILTER_STAFF = "STAFF";
    public static final String FILTER_ARMOR = "ARMOR";

    private ItemPresentation() {
    }

    public static boolean matchesFilter(Item item, String filter) {
        if (item == null || filter == null || FILTER_ALL.equals(filter)) {
            return item != null;
        }
        if (FILTER_CONSUMABLE.equals(filter)) {
            return item instanceof Consumable;
        }
        if (FILTER_EQUIPMENT.equals(filter)) {
            return item instanceof Equipment;
        }
        if (!(item instanceof Equipment eq)) {
            return false;
        }
        String id = eq.getId();
        return switch (filter) {
            case FILTER_SWORD -> eq.getSlot() == EquipSlot.WEAPON && id.endsWith("_SWORD");
            case FILTER_BOW -> eq.getSlot() == EquipSlot.WEAPON && id.endsWith("_BOW");
            case FILTER_STAFF -> eq.getSlot() == EquipSlot.WEAPON && id.endsWith("_STAFF");
            case FILTER_ARMOR -> eq.getSlot() == EquipSlot.ARMOR;
            default -> false;
        };
    }

    public static String formatDisplayName(Item item) {
        if (item instanceof Equipment eq && eq.getUpgradeLevel() > 0) {
            return eq.getName() + " +" + eq.getUpgradeLevel();
        }
        return item.getName();
    }

    public static String formatTypeLabel(Item item) {
        if (item instanceof Consumable) {
            return "Consumable";
        }
        if (item instanceof Equipment eq) {
            return "Equipment (" + eq.getSlot().getLabel() + ")";
        }
        return "Item";
    }

    public static String formatEffect(Item item) {
        if (item instanceof Consumable cons) {
            return cons.getEffectType().getLabel() + " +" + cons.getEffectValue();
        }
        if (item instanceof Equipment eq) {
            return formatEquipmentBonuses(eq);
        }
        return item.getDescription();
    }

    public static String formatEquipmentBonuses(Equipment eq) {
        List<String> parts = new ArrayList<>();
        if (eq.getBonusHp() > 0) {
            parts.add("+" + eq.getBonusHp() + " HP");
        }
        if (eq.getBonusAtk() > 0) {
            parts.add("+" + eq.getBonusAtk() + " ATK");
        }
        if (eq.getBonusInt() > 0) {
            parts.add("+" + eq.getBonusInt() + " INT");
        }
        return parts.isEmpty() ? "Tanpa bonus stat" : String.join(", ", parts);
    }

    public static String formatUpgradePreview(Equipment eq) {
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

    public static String rarityStyleClass(Rarity rarity) {
        return switch (rarity) {
            case COMMON -> "rarity-common";
            case RARE -> "rarity-rare";
            case EPIC, LEGEND, MYTHIC, DIVINE -> "rarity-epic";
        };
    }

    public static String rarityInlineStyle(Rarity rarity) {
        return switch (rarity) {
            case COMMON, RARE, EPIC -> "";
            case LEGEND -> "-fx-text-fill: #7a3e00; -fx-border-color: #b4690e; -fx-background-color: #fff2cc; -fx-background-radius: 3;";
            case MYTHIC -> "-fx-text-fill: #1a3a7a; -fx-border-color: #2864c6; -fx-background-color: #e8f1ff; -fx-background-radius: 3;";
            case DIVINE -> "-fx-text-fill: #50187a; -fx-border-color: #7634b1; -fx-background-color: #f3e8ff; -fx-background-radius: 3;";
        };
    }

    public static void applyRarityBadge(Label label, Rarity rarity) {
        label.setText(rarity.getLabel());
        label.getStyleClass().removeAll("rarity-common", "rarity-rare", "rarity-epic");
        label.getStyleClass().add(rarityStyleClass(rarity));
        label.setStyle(rarityInlineStyle(rarity));
    }

    public static void clearRarityBadge(Label label) {
        label.setText("");
        label.getStyleClass().removeAll("rarity-common", "rarity-rare", "rarity-epic");
        label.setStyle("");
    }

    public static ImageView createListIconView() {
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

    public static ToggleButton createFilterButton(
            String text,
            String id,
            String accessiblePrefix,
            ToggleGroup group,
            Runnable onSelect
    ) {
        ToggleButton button = new ToggleButton(text);
        button.setId(id);
        button.setAccessibleText(accessiblePrefix + text);
        button.getStyleClass().add("filter-btn");
        button.setToggleGroup(group);
        button.setOnAction(event -> {
            if (!button.isSelected()) {
                button.setSelected(true);
                return;
            }
            onSelect.run();
        });
        return button;
    }

    public static void clearStatus(Label statusLabel) {
        statusLabel.setText("");
        statusLabel.getStyleClass().removeAll("status-banner-ok", "status-banner-error");
    }

    public static void setOkStatus(Label statusLabel, String message) {
        statusLabel.setText(message);
        statusLabel.getStyleClass().removeAll("status-banner-ok", "status-banner-error");
        statusLabel.getStyleClass().add("status-banner-ok");
    }

    public static void setErrorStatus(Label statusLabel, String message) {
        statusLabel.setText(message);
        statusLabel.getStyleClass().removeAll("status-banner-ok", "status-banner-error");
        statusLabel.getStyleClass().add("status-banner-error");
    }

    public static Character activeCharacter(GameController controller) {
        GameState state = controller.getState();
        return state != null ? state.getUser().getCharacter() : null;
    }

    public static <T> T selectedItem(ListView<T> listView) {
        int index = listView.getSelectionModel().getSelectedIndex();
        if (index < 0 || index >= listView.getItems().size()) {
            return null;
        }
        return listView.getItems().get(index);
    }

    public static <T> void selectIndexBounded(ListView<T> listView, int preferredIndex) {
        int size = listView.getItems().size();
        if (size == 0) {
            listView.getSelectionModel().clearSelection();
            return;
        }
        int target = preferredIndex < 0 ? 0 : Math.min(preferredIndex, size - 1);
        listView.getSelectionModel().select(target);
    }

    public static void bindItemIcon(ImageView iconView, Item item) {
        Image icon = item != null ? JournalArt.itemImage(item) : null;
        iconView.setImage(icon);
        boolean hasIcon = icon != null;
        iconView.setVisible(hasIcon);
        iconView.setManaged(hasIcon);
    }

    public static void resetEmptyItemRow(
            ImageView iconView,
            Label rarityLabel,
            HBox card,
            String... styleClassesToRemove
    ) {
        iconView.setImage(null);
        iconView.setVisible(false);
        iconView.setManaged(false);
        clearRarityBadge(rarityLabel);
        if (styleClassesToRemove != null && styleClassesToRemove.length > 0) {
            card.getStyleClass().removeAll(styleClassesToRemove);
        }
    }

    public static void updateSelectionClass(HBox card, boolean selected, boolean empty) {
        card.getStyleClass().remove("item-row-selected");
        if (selected && !empty) {
            card.getStyleClass().add("item-row-selected");
        }
    }
}
