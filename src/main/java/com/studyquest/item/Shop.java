package com.studyquest.item;

import com.studyquest.character.Character;
import com.studyquest.character.StatType;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class Shop implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final double SELL_RATIO = 0.5;
    public static final int BAG_EXPANSION_COST = 100;
    public static final int BAG_EXPANSION_STEP = 1;

    private transient List<Item> catalog;
    private final double sellRatio;

    public Shop() {
        this.catalog = new ArrayList<>();
        this.sellRatio = SELL_RATIO;
        loadDefaultCatalog();
    }

    public void loadDefaultCatalog() {
        if (this.catalog == null) {
            this.catalog = new ArrayList<>();
        }
        this.catalog.clear();
        this.catalog.addAll(ShopCatalogFactory.createDefaultCatalog());
    }

    public List<Item> getCatalog() {
        return List.copyOf(ensureCatalog());
    }

    public List<Item> filterByType(String type) {
        List<Item> currentCatalog = ensureCatalog();
        if (type == null || type.equalsIgnoreCase("ALL")) {
            return List.copyOf(currentCatalog);
        }
        List<Item> filtered = new ArrayList<>();
        for (Item item : currentCatalog) {
            if (item.getItemType().equalsIgnoreCase(type)) {
                filtered.add(item);
            }
        }
        return List.copyOf(filtered);
    }

    public Item findById(String id) {
        if (id == null) {
            return null;
        }
        for (Item item : ensureCatalog()) {
            if (item.getId().equals(id)) {
                return item;
            }
        }
        return null;
    }

    public void buy(Item item, Character character) {
        if (item == null || character == null || character.getInventory() == null) {
            throw new IllegalArgumentException("Item dan karakter tidak boleh null.");
        }
        if (character.getLevel() < item.getMinLevel()) {
            throw new IllegalArgumentException(
                    "Level karakter minimal " + item.getMinLevel() + " untuk membeli " + item.getName() + ".");
        }

        Inventory inv = character.getInventory();
        if (inv.isFull()) {
            throw new InventoryFullException(inv.getCapacity());
        }

        Item purchased = copyItem(item);
        if (!inv.canAddReference(purchased)) {
            throw new IllegalArgumentException("Objek item sudah ada di tas atau sedang terpasang.");
        }

        inv.spendGold(item.getPrice());
        inv.addItem(purchased);
    }

    public int sell(Item item, Character character) {
        if (item == null || character == null || character.getInventory() == null || isCatalogTemplate(item)) {
            return 0;
        }

        Inventory inv = character.getInventory();
        if (item instanceof Equipment eq && inv.getEquipped(eq.getSlot()) == eq) {
            int earned = getSellPrice(eq);
            Math.addExact(inv.getGold(), earned);
            inv.removeEquipped(eq, character);
            inv.addGold(earned);
            return earned;
        }

        if (!inv.containsExactReference(item)) {
            return 0;
        }

        int earned = getSellPrice(item);
        Math.addExact(inv.getGold(), earned);
        inv.removeItem(item);
        inv.addGold(earned);
        return earned;
    }

    public void upgradeEquipment(Equipment equipment, Character character) {
        if (equipment == null || character == null || character.getInventory() == null) {
            throw new IllegalArgumentException("Equipment dan karakter tidak boleh null.");
        }
        if (isCatalogTemplate(equipment)) {
            throw new IllegalArgumentException("Beli equipment terlebih dahulu sebelum di-upgrade.");
        }

        Inventory inv = character.getInventory();
        if (!inv.ownsReference(equipment)) {
            throw new IllegalArgumentException("Equipment tidak dimiliki oleh karakter.");
        }
        boolean equippedOnCharacter = inv.getEquipped(equipment.getSlot()) == equipment;
        if (equipment.isEquipped() && !equippedOnCharacter) {
            throw new IllegalStateException("Equipment sedang terpasang pada karakter lain.");
        }
        if (!equipment.canUpgrade()) {
            throw new IllegalStateException(
                    "Equipment sudah mencapai level upgrade maksimal (+" + Equipment.MAX_UPGRADE_LEVEL + ").");
        }

        int deltaHp = equipment.getBonusHp() > 0 ? Equipment.UPGRADE_HP_STEP : 0;
        int deltaAtk = equipment.getBonusAtk() > 0 ? Equipment.UPGRADE_STAT_STEP : 0;
        int deltaInt = equipment.getBonusInt() > 0 ? Equipment.UPGRADE_STAT_STEP : 0;
        Math.addExact(equipment.getBonusHp(), deltaHp);
        Math.addExact(equipment.getBonusAtk(), deltaAtk);
        Math.addExact(equipment.getBonusInt(), deltaInt);
        if (equippedOnCharacter) {
            Math.addExact(character.getMaxHp(), deltaHp);
            Math.addExact(character.getAttack(), deltaAtk);
            Math.addExact(character.getIntelligence(), deltaInt);
        }

        int cost = equipment.getUpgradeCost();
        inv.spendGold(cost);

        equipment.upgrade();

        if (equippedOnCharacter) {
            applyStatDelta(character, StatType.HP, deltaHp);
            applyStatDelta(character, StatType.ATK, deltaAtk);
            applyStatDelta(character, StatType.INT, deltaInt);
        }
    }

    public void buyBagExpansion(Character character) {
        if (character == null || character.getInventory() == null) {
            throw new IllegalArgumentException("Karakter wajib memiliki inventory.");
        }
        Inventory inv = character.getInventory();
        if (inv.getCapacity() + BAG_EXPANSION_STEP > Inventory.MAX_CAPACITY) {
            throw new IllegalArgumentException("Kapasitas tas sudah maksimal (" + Inventory.MAX_CAPACITY + " slot).");
        }

        inv.spendGold(BAG_EXPANSION_COST);
        inv.expandCapacity(BAG_EXPANSION_STEP);
    }

    public int getSellPrice(Item item) {
        if (item == null) {
            return 0;
        }
        return (int) Math.floor(item.getPrice() * this.sellRatio);
    }

    private List<Item> ensureCatalog() {
        if (this.catalog == null) {
            this.catalog = new ArrayList<>();
            loadDefaultCatalog();
        }
        return this.catalog;
    }

    private boolean isCatalogTemplate(Item item) {
        for (Item template : ensureCatalog()) {
            if (template == item) {
                return true;
            }
        }
        return false;
    }

    private Item copyItem(Item item) {
        if (item instanceof Consumable cons) {
            return new Consumable(
                    cons.getId(),
                    cons.getName(),
                    cons.getDescription(),
                    cons.getPrice(),
                    cons.getRarity(),
                    cons.getMinLevel(),
                    cons.getEffectType(),
                    cons.getEffectValue()
            );
        }
        if (item instanceof Equipment eq) {
            if (eq.getUpgradeLevel() > 0) {
                throw new IllegalArgumentException("Equipment yang sudah di-upgrade tidak dapat dibeli ulang.");
            }
            return new Equipment(
                    eq.getId(),
                    eq.getName(),
                    eq.getDescription(),
                    eq.getPrice(),
                    eq.getRarity(),
                    eq.getMinLevel(),
                    eq.getSlot(),
                    eq.getBonusHp(),
                    eq.getBonusAtk(),
                    eq.getBonusInt()
            );
        }
        return item;
    }

    private static void applyStatDelta(Character character, StatType type, int delta) {
        if (delta != 0) {
            character.modifyStat(type, delta);
        }
    }
}
