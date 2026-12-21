package com.studyquest.item;

import com.studyquest.character.Character;
import com.studyquest.character.StatType;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Mengelola katalog toko, transaksi jual-beli, upgrade equipment, dan perluasan tas.
 */
public class Shop implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final double SELL_RATIO = 0.5;
    public static final int BAG_EXPANSION_COST = 100;
    public static final int BAG_EXPANSION_STEP = 1;

    private static final double PHI = (1.0 + Math.sqrt(5.0)) / 2.0;
    private static final double BASE_WEAPON_PRICE = 100.0;
    private static final double BASE_ARMOR_PRICE = 80.0;
    private static final double PRICE_ROUND_UNIT = 10.0;
    private static final double BASE_SWORD_BOW_ATK = 5.0;
    private static final double BASE_STAFF_INT = 6.0;
    private static final double BASE_ARMOR_HP = 30.0;
    private static final String REUSED_IRON_TIER_PREFIX = "IRON";

    private record ArmoryTier(String idPrefix, String displayName, int exponentN, int minLevel, Rarity rarity) {}

    private static final List<ArmoryTier> ARMORY_TIERS = List.of(
            new ArmoryTier("WOOD", "Wood", -1, 1, Rarity.COMMON),
            new ArmoryTier("IRON", "Iron", 0, 2, Rarity.COMMON),
            new ArmoryTier("GOLD", "Gold", 1, 4, Rarity.COMMON),
            new ArmoryTier("DIAMOND", "Diamond", 2, 6, Rarity.RARE),
            new ArmoryTier("OBSIDIAN", "Obsidian", 3, 8, Rarity.RARE),
            new ArmoryTier("WATER", "Water", 4, 10, Rarity.RARE),
            new ArmoryTier("FIRE", "Fire", 4, 10, Rarity.RARE),
            new ArmoryTier("BLACK", "Black", 5, 13, Rarity.EPIC),
            new ArmoryTier("LIGHT", "Light", 5, 13, Rarity.EPIC),
            new ArmoryTier("SUN", "Sun", 6, 16, Rarity.LEGEND),
            new ArmoryTier("STAR", "Star", 7, 20, Rarity.MYTHIC),
            new ArmoryTier("COSMIC", "Cosmic", 8, 25, Rarity.DIVINE)
    );

    private transient List<Item> catalog;
    private final double sellRatio;

    public Shop() {
        this.catalog = new ArrayList<>();
        this.sellRatio = SELL_RATIO;
        loadDefaultCatalog();
    }

    /**
     * Mengisi ulang katalog bawaan BSD §9 (6 item awal persis) ditambah 47 equipment V7 R2 (total 53 item).
     * Dipanggil juga saat GameState.rewire().
     */
    public void loadDefaultCatalog() {
        if (this.catalog == null) {
            this.catalog = new ArrayList<>();
        }
        this.catalog.clear();
        this.catalog.add(new Consumable("POT_HP", "Potion HP", 30, EffectType.HEAL_HP, 50));
        this.catalog.add(new Consumable("POT_MP", "Potion MP", 30, EffectType.RESTORE_MP, 30));
        this.catalog.add(new Consumable(
                "XP_BOOST", "XP Booster", EffectType.XP_BOOST.getLabel() + " +50",
                60, Rarity.RARE, 1, EffectType.XP_BOOST, 50
        ));
        this.catalog.add(new Equipment(
                "IRON_SWORD", "Iron Sword", "Weapon (+5 ATK)",
                100, Rarity.COMMON, 2, EquipSlot.WEAPON, 0, 5, 0
        ));
        this.catalog.add(new Equipment(
                "MAGE_STAFF", "Mage Staff", "Weapon (+6 INT)",
                100, Rarity.COMMON, 2, EquipSlot.WEAPON, 0, 0, 6
        ));
        this.catalog.add(new Equipment("LEATHER_ARMOR", "Leather Armor", 80, EquipSlot.ARMOR, 30, 0, 0));

        for (ArmoryTier tier : ARMORY_TIERS) {
            int weaponPrice = scaledPrice(BASE_WEAPON_PRICE, tier.exponentN());
            int armorPrice = scaledPrice(BASE_ARMOR_PRICE, tier.exponentN());
            int atkBonus = scaledStat(BASE_SWORD_BOW_ATK, tier.exponentN());
            int intBonus = scaledStat(BASE_STAFF_INT, tier.exponentN());
            int hpBonus = scaledStat(BASE_ARMOR_HP, tier.exponentN());

            if (!REUSED_IRON_TIER_PREFIX.equals(tier.idPrefix())) {
                this.catalog.add(new Equipment(
                        tier.idPrefix() + "_SWORD",
                        tier.displayName() + " Sword",
                        "Weapon (+" + atkBonus + " ATK)",
                        weaponPrice, tier.rarity(), tier.minLevel(),
                        EquipSlot.WEAPON, 0, atkBonus, 0
                ));
            }
            this.catalog.add(new Equipment(
                    tier.idPrefix() + "_BOW",
                    tier.displayName() + " Bow",
                    "Weapon (+" + atkBonus + " ATK)",
                    weaponPrice, tier.rarity(), tier.minLevel(),
                    EquipSlot.WEAPON, 0, atkBonus, 0
            ));
            this.catalog.add(new Equipment(
                    tier.idPrefix() + "_STAFF",
                    tier.displayName() + " Staff",
                    "Weapon (+" + intBonus + " INT)",
                    weaponPrice, tier.rarity(), tier.minLevel(),
                    EquipSlot.WEAPON, 0, 0, intBonus
            ));
            this.catalog.add(new Equipment(
                    tier.idPrefix() + "_ARMOR",
                    tier.displayName() + " Armor",
                    "Armor (+" + hpBonus + " HP)",
                    armorPrice, tier.rarity(), tier.minLevel(),
                    EquipSlot.ARMOR, hpBonus, 0, 0
            ));
        }
    }

    private static int scaledPrice(double basePrice, int exponentN) {
        double raw = basePrice * Math.pow(PHI, exponentN);
        return (int) (Math.round(raw / PRICE_ROUND_UNIT) * PRICE_ROUND_UNIT);
    }

    private static int scaledStat(double baseStat, int exponentN) {
        return (int) Math.round(baseStat * Math.pow(PHI, exponentN / 2.0));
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

    /**
     * Membeli item untuk karakter dengan validasi level, kapasitas tas, dan saldo gold secara atomik.
     *
     * @param item item yang dibeli
     * @param character karakter pembeli
     */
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

    /**
     * Menjual item milik karakter (termasuk yang sedang terpasang) dengan harga 50% harga beli.
     *
     * @param item item yang dijual
     * @param character karakter penjual
     * @return gold yang diperoleh (0 jika item tidak dimiliki)
     */
    public int sell(Item item, Character character) {
        if (item == null || character == null || character.getInventory() == null || isCatalogTemplate(item)) {
            return 0;
        }

        Inventory inv = character.getInventory();
        if (item instanceof Equipment eq && inv.getEquipped(eq.getSlot()) == eq) {
            int earned = sellPrice(eq);
            Math.addExact(inv.getGold(), earned);
            inv.removeEquipped(eq, character);
            inv.addGold(earned);
            return earned;
        }

        if (!inv.containsExactReference(item)) {
            return 0;
        }

        int earned = sellPrice(item);
        Math.addExact(inv.getGold(), earned);
        inv.removeItem(item);
        inv.addGold(earned);
        return earned;
    }

    /**
     * Menempa equipment milik karakter (+1 s/d +5) dan langsung memperbarui stat jika sedang terpasang.
     *
     * @param equipment equipment yang di-upgrade
     * @param character karakter pemilik equipment
     */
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

    /**
     * Membeli perluasan tas (+1 slot seharga 100 gold, maksimal 25 slot).
     *
     * @param character karakter pembeli perluasan tas
     */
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

    private int sellPrice(Item item) {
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
