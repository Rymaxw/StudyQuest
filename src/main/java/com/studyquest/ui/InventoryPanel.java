package com.studyquest.ui;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import com.studyquest.character.Character;
import com.studyquest.item.Consumable;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Inventory;
import com.studyquest.item.InventoryFullException;
import com.studyquest.item.Item;
import com.studyquest.item.Rarity;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Panel S08: Inventaris, pemakaian consumable, dan pemasangan atau pelepasan equipment. */
public final class InventoryPanel implements Panel {
    static final String FILTER_ALL = "ALL";
    static final String FILTER_CONSUMABLE = "CONSUMABLE";
    static final String FILTER_EQUIPMENT = "EQUIPMENT";
    static final String FILTER_SWORD = "SWORD";
    static final String FILTER_BOW = "BOW";
    static final String FILTER_STAFF = "STAFF";
    static final String FILTER_ARMOR = "ARMOR";

    private final GameController controller;
    private final StackPane view = new StackPane();
    private final VBox sheet = new VBox(8);
    private final Label goldCapacityLabel = new Label();
    private final Label statsLabel = new Label();
    private final Label statusLabel = new Label();
    private final ToggleGroup filterGroup = new ToggleGroup();
    private final ListView<Item> bagList = new ListView<>();
    private final Label emptyLabel = new Label();
    private final Map<EquipSlot, SlotCard> slotCards = new EnumMap<>(EquipSlot.class);
    private final Label detailTitle = new Label();
    private final Label detailMeta = new Label();
    private final Label detailDesc = new Label();
    private final Label actionNote = new Label();
    private final Button primaryAction = new Button();

    private String activeFilter = FILTER_ALL;
    private EquipSlot selectedEquippedSlot;
    private boolean syncingSelection;

    public InventoryPanel(GameController controller, Router router) {
        this.controller = controller;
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

        ToggleButton allBtn = filterButton("Semua", "inventory-filter-all", FILTER_ALL);
        ToggleButton consBtn = filterButton("Consumable", "inventory-filter-consumable", FILTER_CONSUMABLE);
        ToggleButton equipBtn = filterButton("Equipment", "inventory-filter-equipment", FILTER_EQUIPMENT);
        ToggleButton swordBtn = filterButton("Sword", "inventory-filter-sword", FILTER_SWORD);
        ToggleButton bowBtn = filterButton("Bow", "inventory-filter-bow", FILTER_BOW);
        ToggleButton staffBtn = filterButton("Staff", "inventory-filter-staff", FILTER_STAFF);
        ToggleButton armorBtn = filterButton("Armor", "inventory-filter-armor", FILTER_ARMOR);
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
        bagList.setCellFactory(list -> new BagItemCell());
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
        ToggleButton button = new ToggleButton(text);
        button.setId(id);
        button.setAccessibleText("Filter tas: " + text);
        button.getStyleClass().add("filter-btn");
        button.setToggleGroup(filterGroup);
        button.setOnAction(event -> {
            if (!button.isSelected()) {
                button.setSelected(true);
                return;
            }
            activeFilter = filterValue;
            refreshView(-1);
        });
        return button;
    }

    private VBox buildEquipmentAndDetailColumn() {
        Label slotsTitle = new Label("Equipment Terpasang");
        slotsTitle.getStyleClass().add("section-title");

        VBox slotsBox = new VBox(6);
        for (EquipSlot slot : EquipSlot.values()) {
            SlotCard card = new SlotCard(slot);
            slotCards.put(slot, card);
            slotsBox.getChildren().add(card.root);
        }

        Label detailHeading = new Label("Detail & Aksi");
        detailHeading.getStyleClass().add("section-title");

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
        primaryAction.setOnAction(event -> handlePrimaryAction());

        VBox detailPane = new VBox(6, detailScroll, primaryAction);
        detailPane.getStyleClass().add("detail-pane");
        detailPane.setMinHeight(0);
        VBox.setVgrow(detailPane, Priority.ALWAYS);

        VBox column = new VBox(6, slotsTitle, slotsBox, detailHeading, detailPane);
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
            for (SlotCard card : slotCards.values()) {
                card.update(null, false, false);
            }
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
            int targetIndex = preferredBagIndex >= 0 ? preferredBagIndex : previousIndex;
            if (targetIndex < 0) {
                targetIndex = 0;
            } else if (targetIndex >= filtered.size()) {
                targetIndex = filtered.size() - 1;
            }
            bagList.getSelectionModel().select(targetIndex);
        } else {
            bagList.getSelectionModel().clearSelection();
        }
        syncingSelection = false;

        boolean bagFull = inv.isFull();
        for (EquipSlot slot : EquipSlot.values()) {
            slotCards.get(slot).update(inv.getEquipped(slot), selectedEquippedSlot == slot, bagFull);
        }
        updateDetailPane();
    }

    private List<Item> filterBagItems(Inventory inv) {
        if (FILTER_ALL.equals(activeFilter)) {
            return new ArrayList<>(inv.getItems());
        }
        if (FILTER_CONSUMABLE.equals(activeFilter) || FILTER_EQUIPMENT.equals(activeFilter)) {
            return new ArrayList<>(inv.getItemsByType(activeFilter));
        }
        List<Item> filtered = new ArrayList<>();
        for (Item item : inv.getItems()) {
            if (matchesFilter(item, activeFilter)) {
                filtered.add(item);
            }
        }
        return filtered;
    }

    static boolean matchesFilter(Item item, String filter) {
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
        boolean bagFull = inv != null && inv.isFull();
        for (EquipSlot slot : EquipSlot.values()) {
            Equipment eq = inv != null ? inv.getEquipped(slot) : null;
            slotCards.get(slot).update(eq, selectedEquippedSlot == slot, bagFull);
        }
    }

    private void updateDetailPane() {
        Character character = activeCharacter();
        if (character == null) {
            setEmptyDetail();
            return;
        }
        Inventory inv = character.getInventory();
        if (selectedEquippedSlot != null) {
            Equipment equipped = inv.getEquipped(selectedEquippedSlot);
            if (equipped != null) {
                showEquippedDetail(equipped, inv);
                return;
            }
            selectedEquippedSlot = null;
        }

        Item selected = selectedBagItem();
        if (selected == null) {
            setEmptyDetail();
            return;
        }
        showBagItemDetail(selected, character, inv);
    }

    private void setEmptyDetail() {
        detailTitle.setGraphic(null);
        detailTitle.setText("Belum ada item dipilih");
        detailMeta.setText("");
        detailDesc.setText("Pilih item di daftar tas atau klik slot equipment terpasang untuk melihat detail dan aksi.");
        actionNote.setText("");
        primaryAction.setText("Pilih item terlebih dahulu");
        primaryAction.setDisable(true);
    }

    private void showBagItemDetail(Item item, Character character, Inventory inv) {
        ImageView detailIcon = JournalArt.createItemView(item, 24);
        detailTitle.setGraphic(detailIcon);
        detailTitle.setGraphicTextGap(detailIcon != null ? 8 : 0);
        detailTitle.setText(formatItemDisplayName(item));
        detailMeta.setText(formatItemTypeLabel(item) + "  |  " + item.getRarity().getLabel()
                + "  |  Min Lv " + item.getMinLevel() + "  |  Di dalam tas");
        if (item instanceof Equipment equipment) {
            detailDesc.setText(equipment.getSlot().getLabel() + " (" + formatEquipmentBonuses(equipment) + ")");
        } else {
            detailDesc.setText(item.getDescription().isBlank() ? formatItemEffect(item) : item.getDescription());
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
                actionNote.setText("Efek: " + formatItemEffect(consumable) + ". Item habis setelah dipakai.");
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
                    actionNote.setText("Akan menukar " + formatItemDisplayName(existing) + " kembali ke tas.");
                } else {
                    actionNote.setText("Bonus: " + formatEquipmentBonuses(equipment) + ".");
                }
                primaryAction.setDisable(false);
            }
        } else {
            primaryAction.setText("Tidak dapat dipakai");
            actionNote.setText("Item ini hanya disimpan sebagai koleksi di tas.");
            primaryAction.setDisable(true);
        }
    }

    private void showEquippedDetail(Equipment equipped, Inventory inv) {
        ImageView detailIcon = JournalArt.createItemView(equipped, 24);
        detailTitle.setGraphic(detailIcon);
        detailTitle.setGraphicTextGap(detailIcon != null ? 8 : 0);
        detailTitle.setText(formatItemDisplayName(equipped));
        detailMeta.setText("Equipment (" + equipped.getSlot().getLabel() + ")  |  "
                + equipped.getRarity().getLabel() + "  |  Terpasang");
        detailDesc.setText("Bonus aktif: " + formatEquipmentBonuses(equipped)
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
        String name = formatItemDisplayName(equipment);
        String previousName = previous != null ? formatItemDisplayName(previous) : null;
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
        String name = formatItemDisplayName(current);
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
        int index = bagList.getSelectionModel().getSelectedIndex();
        if (index < 0 || index >= bagList.getItems().size()) {
            return null;
        }
        return bagList.getItems().get(index);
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

    static String formatItemDisplayName(Item item) {
        if (item instanceof Equipment eq && eq.getUpgradeLevel() > 0) {
            return eq.getName() + " +" + eq.getUpgradeLevel();
        }
        return item.getName();
    }

    static String formatItemTypeLabel(Item item) {
        if (item instanceof Consumable) {
            return "Consumable";
        }
        if (item instanceof Equipment eq) {
            return "Equipment (" + eq.getSlot().getLabel() + ")";
        }
        return "Item";
    }

    static String formatItemEffect(Item item) {
        if (item instanceof Consumable cons) {
            return cons.getEffectType().getLabel() + " +" + cons.getEffectValue();
        }
        if (item instanceof Equipment eq) {
            return formatEquipmentBonuses(eq);
        }
        return item.getDescription();
    }

    static String formatEquipmentBonuses(Equipment eq) {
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

    static String rarityStyleClass(Rarity rarity) {
        return switch (rarity) {
            case COMMON -> "rarity-common";
            case RARE -> "rarity-rare";
            case EPIC, LEGEND, MYTHIC, DIVINE -> "rarity-epic";
        };
    }

    static String rarityInlineStyle(Rarity rarity) {
        return switch (rarity) {
            case COMMON, RARE, EPIC -> "";
            case LEGEND -> "-fx-text-fill: #7a3e00; -fx-border-color: #b4690e; -fx-background-color: #fff2cc; -fx-background-radius: 3;";
            case MYTHIC -> "-fx-text-fill: #1a3a7a; -fx-border-color: #2864c6; -fx-background-color: #e8f1ff; -fx-background-radius: 3;";
            case DIVINE -> "-fx-text-fill: #50187a; -fx-border-color: #7634b1; -fx-background-color: #f3e8ff; -fx-background-radius: 3;";
        };
    }

    static void applyRarityBadge(Label label, Rarity rarity) {
        label.setText(rarity.getLabel());
        label.getStyleClass().removeAll("rarity-common", "rarity-rare", "rarity-epic");
        label.getStyleClass().add(rarityStyleClass(rarity));
        label.setStyle(rarityInlineStyle(rarity));
    }

    static void clearRarityBadge(Label label) {
        label.setText("");
        label.getStyleClass().removeAll("rarity-common", "rarity-rare", "rarity-epic");
        label.setStyle("");
    }

    private final class BagItemCell extends ListCell<Item> {
        private final ImageView iconView = new ImageView();
        private final Label nameLabel = new Label();
        private final Label rarityLabel = new Label();
        private final Label metaLabel = new Label();
        private final HBox card;

        private BagItemCell() {
            iconView.setFitWidth(48);
            iconView.setFitHeight(48);
            iconView.setPreserveRatio(true);
            iconView.setSmooth(false);
            iconView.setMouseTransparent(true);
            iconView.setFocusTraversable(false);
            iconView.getStyleClass().add("journal-item-art");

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
                iconView.setImage(null);
                iconView.setVisible(false);
                iconView.setManaged(false);
                clearRarityBadge(rarityLabel);
                card.getStyleClass().remove("item-row-selected");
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

            String display = formatItemDisplayName(item);
            String meta = formatItemTypeLabel(item) + "  |  " + formatItemEffect(item)
                    + "  |  Min Lv " + item.getMinLevel();
            nameLabel.setText(display);
            applyRarityBadge(rarityLabel, item.getRarity());
            metaLabel.setText(meta);
            card.getStyleClass().remove("item-row-selected");
            if (isSelected()) {
                card.getStyleClass().add("item-row-selected");
            }
            setAccessibleText(display + ", " + item.getRarity().getLabel() + ", " + meta);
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

    private final class SlotCard {
        private final EquipSlot slot;
        private final HBox root = new HBox(10);
        private final ImageView iconView = new ImageView();
        private final Label itemLabel = new Label();
        private final Label bonusLabel = new Label();
        private final Button unequipBtn;

        private SlotCard(EquipSlot slot) {
            this.slot = slot;
            String key = slot.name().toLowerCase();
            root.setId("inventory-slot-" + key);
            root.getStyleClass().add("slot-card");
            root.setAlignment(Pos.CENTER_LEFT);
            root.setFocusTraversable(true);

            iconView.setId("inventory-slot-icon-" + key);
            iconView.setFitWidth(48);
            iconView.setFitHeight(48);
            iconView.setPreserveRatio(true);
            iconView.setSmooth(false);
            iconView.setMouseTransparent(true);
            iconView.setFocusTraversable(false);
            iconView.getStyleClass().add("journal-item-art");
            iconView.setVisible(false);
            iconView.setManaged(false);

            Label slotTitle = new Label(slot.getLabel());
            slotTitle.getStyleClass().add("slot-label");
            itemLabel.getStyleClass().add("item-name");
            bonusLabel.getStyleClass().add("item-meta");

            VBox info = new VBox(2, slotTitle, itemLabel, bonusLabel);
            HBox.setHgrow(info, Priority.ALWAYS);

            unequipBtn = UiSupport.button("Lepas", "inventory-unequip-" + key, () -> handleUnequip(slot));
            unequipBtn.getStyleClass().add("secondary-btn");
            unequipBtn.setAccessibleText("Lepas equipment dari slot " + slot.getLabel());

            root.getChildren().addAll(iconView, info, unequipBtn);
            root.setOnMouseClicked(event -> selectEquippedSlot(slot));
            root.setOnKeyPressed(event -> {
                if (event.getCode() == KeyCode.ENTER || event.getCode() == KeyCode.SPACE) {
                    selectEquippedSlot(slot);
                    event.consume();
                }
            });
        }

        private void update(Equipment equipment, boolean selected, boolean bagFull) {
            root.getStyleClass().remove("slot-card-selected");
            if (selected) {
                root.getStyleClass().add("slot-card-selected");
            }
            if (equipment == null) {
                iconView.setImage(null);
                iconView.setVisible(false);
                iconView.setManaged(false);
                itemLabel.setText("Kosong");
                bonusLabel.setText("Belum ada equipment terpasang");
                unequipBtn.setDisable(true);
                root.setAccessibleText("Slot " + slot.getLabel() + ": kosong");
            } else {
                Image icon = JournalArt.itemImage(equipment);
                iconView.setImage(icon);
                boolean hasIcon = icon != null;
                iconView.setVisible(hasIcon);
                iconView.setManaged(hasIcon);
                String display = formatItemDisplayName(equipment);
                String bonus = formatEquipmentBonuses(equipment);
                itemLabel.setText(display);
                bonusLabel.setText(bonus + "  |  " + equipment.getRarity().getLabel());
                unequipBtn.setDisable(bagFull);
                root.setAccessibleText("Slot " + slot.getLabel() + ": " + display + ", "
                        + equipment.getRarity().getLabel() + ", " + bonus);
            }
        }
    }
}
