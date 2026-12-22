package com.studyquest.item;

import java.util.ArrayList;
import java.util.List;

/** Pabrik stateless pembangkit katalog bawaan Shop (6 item BSD §9 + 47 equipment V7 R2). */
final class ShopCatalogFactory {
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

    private ShopCatalogFactory() {
    }

    static List<Item> createDefaultCatalog() {
        List<Item> catalog = new ArrayList<>();
        catalog.add(new Consumable("POT_HP", "Potion HP", 30, EffectType.HEAL_HP, 50));
        catalog.add(new Consumable("POT_MP", "Potion MP", 30, EffectType.RESTORE_MP, 30));
        catalog.add(new Consumable(
                "XP_BOOST", "XP Booster", EffectType.XP_BOOST.getLabel() + " +50",
                60, Rarity.RARE, 1, EffectType.XP_BOOST, 50
        ));
        catalog.add(new Equipment(
                "IRON_SWORD", "Iron Sword", "Weapon (+5 ATK)",
                100, Rarity.COMMON, 2, EquipSlot.WEAPON, 0, 5, 0
        ));
        catalog.add(new Equipment(
                "MAGE_STAFF", "Mage Staff", "Weapon (+6 INT)",
                100, Rarity.COMMON, 2, EquipSlot.WEAPON, 0, 0, 6
        ));
        catalog.add(new Equipment("LEATHER_ARMOR", "Leather Armor", 80, EquipSlot.ARMOR, 30, 0, 0));

        for (ArmoryTier tier : ARMORY_TIERS) {
            int weaponPrice = scaledPrice(BASE_WEAPON_PRICE, tier.exponentN());
            int armorPrice = scaledPrice(BASE_ARMOR_PRICE, tier.exponentN());
            int atkBonus = scaledStat(BASE_SWORD_BOW_ATK, tier.exponentN());
            int intBonus = scaledStat(BASE_STAFF_INT, tier.exponentN());
            int hpBonus = scaledStat(BASE_ARMOR_HP, tier.exponentN());

            if (!REUSED_IRON_TIER_PREFIX.equals(tier.idPrefix())) {
                catalog.add(new Equipment(
                        tier.idPrefix() + "_SWORD",
                        tier.displayName() + " Sword",
                        "Weapon (+" + atkBonus + " ATK)",
                        weaponPrice, tier.rarity(), tier.minLevel(),
                        EquipSlot.WEAPON, 0, atkBonus, 0
                ));
            }
            catalog.add(new Equipment(
                    tier.idPrefix() + "_BOW",
                    tier.displayName() + " Bow",
                    "Weapon (+" + atkBonus + " ATK)",
                    weaponPrice, tier.rarity(), tier.minLevel(),
                    EquipSlot.WEAPON, 0, atkBonus, 0
            ));
            catalog.add(new Equipment(
                    tier.idPrefix() + "_STAFF",
                    tier.displayName() + " Staff",
                    "Weapon (+" + intBonus + " INT)",
                    weaponPrice, tier.rarity(), tier.minLevel(),
                    EquipSlot.WEAPON, 0, 0, intBonus
            ));
            catalog.add(new Equipment(
                    tier.idPrefix() + "_ARMOR",
                    tier.displayName() + " Armor",
                    "Armor (+" + hpBonus + " HP)",
                    armorPrice, tier.rarity(), tier.minLevel(),
                    EquipSlot.ARMOR, hpBonus, 0, 0
            ));
        }
        return catalog;
    }

    private static int scaledPrice(double basePrice, int exponentN) {
        double raw = basePrice * Math.pow(PHI, exponentN);
        return (int) (Math.round(raw / PRICE_ROUND_UNIT) * PRICE_ROUND_UNIT);
    }

    private static int scaledStat(double baseStat, int exponentN) {
        return (int) Math.round(baseStat * Math.pow(PHI, exponentN / 2.0));
    }
}
