package com.studyquest.ui.battle;

import java.util.Locale;
import java.util.Set;
import com.studyquest.character.Character;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Inventory;

final class BattleAppearance {
    static final Set<String> KNOWN_MATERIALS = Set.of(
            "WOOD", "IRON", "GOLD", "DIAMOND", "OBSIDIAN",
            "WATER", "FIRE", "BLACK", "LIGHT", "SUN", "STAR", "COSMIC");

    private static final Set<String> KNOWN_WEAPON_IDS = buildKnownWeaponIds();
    private static final Set<String> KNOWN_ARMOR_IDS = buildKnownArmorIds();
    private static final Set<String> KNOWN_ACCESSORY_IDS = Set.of(
            "slime_gel", "goblin_fang", "dragon_scale");

    private final String heroClass;
    private final String weaponId;
    private final String weaponName;
    private final boolean knownWeapon;
    private final String armorId;
    private final String armorName;
    private final boolean knownArmor;
    private final String accessoryId;
    private final String accessoryName;
    private final boolean knownAccessory;
    private final Equipment accessoryItem;

    private BattleAppearance(
            String heroClass,
            String weaponId,
            String weaponName,
            boolean knownWeapon,
            String armorId,
            String armorName,
            boolean knownArmor,
            String accessoryId,
            String accessoryName,
            boolean knownAccessory,
            Equipment accessoryItem) {
        this.heroClass = heroClass;
        this.weaponId = weaponId;
        this.weaponName = weaponName;
        this.knownWeapon = knownWeapon;
        this.armorId = armorId;
        this.armorName = armorName;
        this.knownArmor = knownArmor;
        this.accessoryId = accessoryId;
        this.accessoryName = accessoryName;
        this.knownAccessory = knownAccessory;
        this.accessoryItem = accessoryItem;
    }

    static BattleAppearance capture(Character player) {
        if (player == null) {
            return new BattleAppearance("Warrior", "", "", false, "", "", false, "", "", false, null);
        }
        String hero = normalizeHeroClass(player.getClassName());
        Inventory inventory = player.getInventory();
        Equipment weapon = inventory != null ? inventory.getEquipped(EquipSlot.WEAPON) : null;
        Equipment armor = inventory != null ? inventory.getEquipped(EquipSlot.ARMOR) : null;
        Equipment accessory = inventory != null ? inventory.getEquipped(EquipSlot.ACCESSORY) : null;

        String rawWeaponId = weapon != null && weapon.getId() != null ? weapon.getId().trim() : "";
        String rawWeaponName = weapon != null && weapon.getName() != null ? weapon.getName().trim() : "";
        boolean isKnownWeapon = !rawWeaponId.isEmpty() && KNOWN_WEAPON_IDS.contains(rawWeaponId);

        String rawArmorId = armor != null && armor.getId() != null ? armor.getId().trim() : "";
        String rawArmorName = armor != null && armor.getName() != null ? armor.getName().trim() : "";
        boolean isKnownArmor = !rawArmorId.isEmpty() && KNOWN_ARMOR_IDS.contains(rawArmorId);

        String rawAccId = accessory != null && accessory.getId() != null ? accessory.getId().trim() : "";
        String rawAccName = accessory != null && accessory.getName() != null ? accessory.getName().trim() : "";
        boolean isKnownAcc = !rawAccId.isEmpty() && KNOWN_ACCESSORY_IDS.contains(rawAccId);

        return new BattleAppearance(
                hero,
                rawWeaponId,
                rawWeaponName,
                isKnownWeapon,
                rawArmorId,
                rawArmorName,
                isKnownArmor,
                rawAccId,
                rawAccName,
                isKnownAcc,
                accessory);
    }

    static String normalizeHeroClass(String className) {
        if (className == null) {
            return "Warrior";
        }
        String trimmed = className.trim();
        if ("Archer".equalsIgnoreCase(trimmed)) {
            return "Archer";
        }
        if ("Mage".equalsIgnoreCase(trimmed)) {
            return "Mage";
        }
        return "Warrior";
    }

    String heroClass() {
        return heroClass;
    }

    String weaponId() {
        return weaponId;
    }

    String painterWeaponId() {
        return weaponId.isEmpty() ? "" : weaponId.toUpperCase(Locale.ROOT);
    }

    String weaponName() {
        return weaponName;
    }

    boolean hasWeapon() {
        return !weaponId.isEmpty();
    }

    boolean isKnownWeapon() {
        return knownWeapon;
    }

    String armorId() {
        return armorId;
    }

    String painterArmorId() {
        return armorId.isEmpty() ? "" : armorId.toUpperCase(Locale.ROOT);
    }

    String armorName() {
        return armorName;
    }

    boolean hasArmor() {
        return !armorId.isEmpty();
    }

    boolean isKnownArmor() {
        return knownArmor;
    }

    String accessoryId() {
        return accessoryId;
    }

    String accessoryName() {
        return accessoryName;
    }

    boolean hasAccessory() {
        return !accessoryId.isEmpty();
    }

    boolean isKnownAccessory() {
        return knownAccessory;
    }

    Equipment accessoryItem() {
        return accessoryItem;
    }

    String weaponCategory() {
        if (weaponId.isEmpty()) {
            return "NONE";
        }
        if ("MAGE_STAFF".equals(weaponId) || weaponId.endsWith("_STAFF")) {
            return knownWeapon ? "STAFF" : "UNKNOWN";
        }
        if (weaponId.endsWith("_SWORD")) {
            return knownWeapon ? "SWORD" : "UNKNOWN";
        }
        if (weaponId.endsWith("_BOW")) {
            return knownWeapon ? "BOW" : "UNKNOWN";
        }
        return "UNKNOWN";
    }

    String weaponMaterial() {
        if (weaponId.isEmpty()) {
            return "";
        }
        if ("MAGE_STAFF".equals(weaponId)) {
            return "MAGE";
        }
        if (!knownWeapon) {
            return "UNKNOWN";
        }
        int sep = weaponId.indexOf('_');
        return sep > 0 ? weaponId.substring(0, sep) : "UNKNOWN";
    }

    String armorMaterial() {
        if (armorId.isEmpty()) {
            return "";
        }
        if ("LEATHER_ARMOR".equals(armorId)) {
            return "LEATHER";
        }
        if (!knownArmor) {
            return "UNKNOWN";
        }
        int sep = armorId.indexOf('_');
        return sep > 0 ? armorId.substring(0, sep) : "UNKNOWN";
    }

    String hudSummaryText() {
        String weaponText = hasWeapon()
                ? (knownWeapon ? weaponName : "[Gear] " + weaponName)
                : "Tangan Kosong";
        String armorText = hasArmor()
                ? (knownArmor ? armorName : "[Armor] " + armorName)
                : "Tanpa Armor";
        String accText = hasAccessory()
                ? (knownAccessory ? accessoryName : "[Aksesori] " + accessoryName)
                : "Tanpa Aksesori";
        return "Senjata: " + weaponText + "  •  Armor: " + armorText + "  •  Aksesori: " + accText;
    }

    String accessoryHudText() {
        if (!hasAccessory()) {
            return "Aksesori: —";
        }
        return knownAccessory ? "Aksesori: " + accessoryName : "Aksesori [Netral]: " + accessoryName;
    }

    private static Set<String> buildKnownWeaponIds() {
        java.util.HashSet<String> ids = new java.util.HashSet<>();
        ids.add("MAGE_STAFF");
        for (String mat : KNOWN_MATERIALS) {
            ids.add(mat + "_SWORD");
            ids.add(mat + "_BOW");
            ids.add(mat + "_STAFF");
        }
        return Set.copyOf(ids);
    }

    private static Set<String> buildKnownArmorIds() {
        java.util.HashSet<String> ids = new java.util.HashSet<>();
        ids.add("LEATHER_ARMOR");
        for (String mat : KNOWN_MATERIALS) {
            ids.add(mat + "_ARMOR");
        }
        return Set.copyOf(ids);
    }
}
