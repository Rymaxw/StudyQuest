package com.studyquest.item;

import com.studyquest.character.Mage;
import com.studyquest.character.Warrior;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class InventoryAndShopTest {

    private Warrior hero;
    private Inventory inventory;
    private Shop shop;

    @BeforeEach
    void setUp() {
        hero = new Warrior("Arthur");
        inventory = hero.getInventory();
        shop = new Shop();
    }

    @Test
    @DisplayName("1. Kapasitas awal 20 item ditolak pada item ke-21, perluasan sampai 25 lalu ditolak")
    void testCapacityAndBagExpansionToMax() {
        assertEquals(20, inventory.getCapacity());
        assertEquals(0, inventory.getGold());

        for (int i = 1; i <= 20; i++) {
            inventory.addItem(new Consumable("POT_" + i, "Potion " + i, 10, EffectType.HEAL_HP, 20));
        }

        assertTrue(inventory.isFull());
        InventoryFullException fullEx = assertThrows(
                InventoryFullException.class,
                () -> inventory.addItem(new Consumable("POT_21", "Potion 21", 10, EffectType.HEAL_HP, 20))
        );
        assertEquals(20, fullEx.getCapacity());

        // Perluasan gagal tanpa mengubah kapasitas jika gold kurang
        inventory.addGold(50);
        assertThrows(InsufficientGoldException.class, () -> shop.buyBagExpansion(hero));
        assertEquals(20, inventory.getCapacity());
        assertEquals(50, inventory.getGold());

        // Perluas bertahap dari 20 -> 25 (5 kali x 100 gold = 500 gold)
        inventory.addGold(550); // total 600
        for (int expectedCap = 21; expectedCap <= 25; expectedCap++) {
            shop.buyBagExpansion(hero);
            assertEquals(expectedCap, inventory.getCapacity());
        }
        assertEquals(100, inventory.getGold());
        assertFalse(inventory.isFull());

        // Pembelian ke-6 (> 25) wajib ditolak tanpa memotong gold
        assertThrows(IllegalArgumentException.class, () -> shop.buyBagExpansion(hero));
        assertEquals(25, inventory.getCapacity());
        assertEquals(100, inventory.getGold());
    }

    @Test
    @DisplayName("2. Katalog BSD §9, beli atomik (gold/level/kapasitas kurang ditolak tanpa perubahan), dan deep copy")
    void testCatalogBuyValidationAndDeepCopy() {
        assertEquals(6, shop.filterByType("ALL").size());
        assertEquals(3, shop.filterByType("CONSUMABLE").size());
        assertEquals(3, shop.filterByType("EQUIPMENT").size());

        Item xpBoost = shop.findById("XP_BOOST");
        assertNotNull(xpBoost);
        assertEquals(Rarity.RARE, xpBoost.getRarity());
        assertEquals(1, xpBoost.getMinLevel());
        assertEquals(60, xpBoost.getPrice());

        Item ironSword = shop.findById("IRON_SWORD");
        assertNotNull(ironSword);
        assertEquals(2, ironSword.getMinLevel());
        assertEquals(100, ironSword.getPrice());
        assertEquals(5, ((Equipment) ironSword).getBonusAtk());

        Item mageStaff = shop.findById("MAGE_STAFF");
        assertNotNull(mageStaff);
        assertEquals(2, mageStaff.getMinLevel());
        assertEquals(6, ((Equipment) mageStaff).getBonusInt());

        // Level karakter masih 1 -> beli IRON_SWORD (minLevel 2) gagal tanpa memotong gold
        inventory.addGold(500);
        assertFalse(ironSword.canBePurchasedBy(hero));
        assertThrows(IllegalArgumentException.class, () -> shop.buy(ironSword, hero));
        assertEquals(500, inventory.getGold());
        assertEquals(0, inventory.size());

        // Naikkan level ke 2 -> beli berhasil & menghasilkan instansiasi baru
        hero.gainXP(100);
        assertEquals(2, hero.getLevel());
        shop.buy(ironSword, hero);
        assertEquals(400, inventory.getGold());
        assertEquals(1, inventory.size());

        Item ownedSword = inventory.getItems().get(0);
        assertNotSame(ironSword, ownedSword);
        assertEquals(ironSword, ownedSword);

        // Beli saat gold kurang ditolak tanpa perubahan
        inventory.spendGold(390); // sisa 10 gold
        InsufficientGoldException goldEx = assertThrows(
                InsufficientGoldException.class,
                () -> shop.buy(shop.findById("POT_HP"), hero)
        );
        assertEquals(30, goldEx.getRequired());
        assertEquals(10, goldEx.getCurrent());
        assertEquals(10, inventory.getGold());
        assertEquals(1, inventory.size());
    }

    @Test
    @DisplayName("3. Penjualan item mengembalikan 50% harga beli dan menghapus item dari tas")
    void testShopSellHalfPrice() {
        inventory.addGold(200);
        Item armor = shop.findById("LEATHER_ARMOR"); // 80 gold
        shop.buy(armor, hero);
        assertEquals(120, inventory.getGold());
        assertEquals(1, inventory.size());

        Item ownedArmor = inventory.getItems().get(0);
        int earned = shop.sell(ownedArmor, hero);
        assertEquals(40, earned);
        assertEquals(160, inventory.getGold());
        assertEquals(0, inventory.size());
        assertFalse(inventory.contains(ownedArmor));
    }

    @Test
    @DisplayName("4. Consumable menerapkan efek, menolak karakter gugur, dan hilang setelah dipakai")
    void testConsumableUsageAndRemoval() {
        inventory.addGold(100);
        shop.buy(shop.findById("POT_HP"), hero); // +50 HP, 30G
        shop.buy(shop.findById("POT_MP"), hero); // +30 MP, 30G

        Item potHp = inventory.getItems().get(0);
        Item potMp = inventory.getItems().get(1);

        hero.takeDamage(70); // 120 -> 50 HP
        assertTrue(inventory.useItem(potHp, hero));
        assertEquals(100, hero.getHp());
        assertEquals(1, inventory.size());
        assertFalse(inventory.contains(potHp));

        // Karakter dengan HP 0 tidak dapat memakai consumable dan item tidak hilang
        hero.takeDamage(999);
        assertEquals(0, hero.getHp());
        assertFalse(inventory.useItem(potMp, hero));
        assertEquals(1, inventory.size());
        assertTrue(inventory.contains(potMp));
    }

    @Test
    @DisplayName("5. Pasang, ganti (mengembalikan lama ke tas tanpa stack), dan lepas equipment (BSD §4.5)")
    void testEquipSwapAndUnequipBsdInvariant() {
        hero.gainXP(100); // level 2
        int baseAtk = hero.getAttack(); // 14 + 4 = 18
        int baseInt = hero.getIntelligence(); // 4 + 1 = 5

        Equipment sword = new Equipment("IRON_SWORD", "Iron Sword", 100, EquipSlot.WEAPON, 0, 5, 0);
        Equipment steelBlade = new Equipment("STEEL_BLADE", "Steel Blade", 200, EquipSlot.WEAPON, 0, 12, 0);
        inventory.addItem(sword);
        inventory.addItem(steelBlade);
        assertEquals(2, inventory.size());

        // Pasang sword -> keluar dari items, masuk ke equipped
        inventory.equip(sword, hero);
        assertEquals(baseAtk + 5, hero.getAttack());
        assertTrue(sword.isEquipped());
        assertSame(sword, inventory.getEquipped(EquipSlot.WEAPON));
        assertFalse(inventory.contains(sword));
        assertEquals(1, inventory.size()); // hanya steelBlade di tas

        // Ganti ke steelBlade -> sword kembali ke items, steelBlade masuk ke equipped tanpa stack
        inventory.equip(steelBlade, hero);
        assertEquals(baseAtk + 12, hero.getAttack());
        assertFalse(sword.isEquipped());
        assertTrue(steelBlade.isEquipped());
        assertSame(steelBlade, inventory.getEquipped(EquipSlot.WEAPON));
        assertTrue(inventory.getItems().contains(sword));
        assertEquals(1, inventory.size());

        // Unequip -> steelBlade kembali ke tas dan stat kembali ke base
        inventory.unequip(EquipSlot.WEAPON, hero);
        assertNull(inventory.getEquipped(EquipSlot.WEAPON));
        assertFalse(steelBlade.isEquipped());
        assertEquals(baseAtk, hero.getAttack());
        assertEquals(baseInt, hero.getIntelligence());
        assertEquals(2, inventory.size());
    }

    @Test
    @DisplayName("6. Upgrade equipment sampai +5 lalu ditolak, dan upgrade item terpasang memperbarui stat karakter")
    void testEquipmentUpgradeToMaxAndEquippedStatSync() {
        Equipment armor = new Equipment("LEATHER_ARMOR", "Leather Armor", 80, EquipSlot.ARMOR, 30, 0, 0);
        Equipment sword = new Equipment("CUSTOM_BLADE", "Rune Blade", 150, EquipSlot.WEAPON, 10, 4, 2);
        inventory.addItem(armor);
        inventory.addItem(sword);
        inventory.equip(sword, hero);

        int baseMaxHp = hero.getMaxHp() - 10;
        int baseAtk = hero.getAttack() - 4;
        int baseInt = hero.getIntelligence() - 2;

        inventory.addGold(1000); // cukup untuk +1..+5 (50+100+150+200+250 = 750)
        int expectedGold = 1000;
        for (int level = 1; level <= Equipment.MAX_UPGRADE_LEVEL; level++) {
            int expectedCost = 50 * level;
            assertEquals(expectedCost, sword.getUpgradeCost());
            shop.upgradeEquipment(sword, hero);
            expectedGold -= expectedCost;

            assertEquals(level, sword.getUpgradeLevel());
            assertEquals(expectedGold, inventory.getGold());
            assertEquals(10 + 5 * level, sword.getBonusHp());
            assertEquals(4 + level, sword.getBonusAtk());
            assertEquals(2 + level, sword.getBonusInt());

            // Stat karakter langsung bertambah sebesar selisihnya
            assertEquals(baseMaxHp + sword.getBonusHp(), hero.getMaxHp());
            assertEquals(baseAtk + sword.getBonusAtk(), hero.getAttack());
            assertEquals(baseInt + sword.getBonusInt(), hero.getIntelligence());
        }

        // Upgrade level ke-6 wajib ditolak tanpa memotong gold
        assertFalse(sword.canUpgrade());
        assertThrows(IllegalStateException.class, () -> shop.upgradeEquipment(sword, hero));
        assertEquals(Equipment.MAX_UPGRADE_LEVEL, sword.getUpgradeLevel());
        assertEquals(expectedGold, inventory.getGold());

        // Unequip setelah upgrade membatalkan seluruh bonus ter-upgrade dengan presisi
        inventory.unequip(EquipSlot.WEAPON, hero);
        assertEquals(baseMaxHp, hero.getMaxHp());
        assertEquals(baseAtk, hero.getAttack());
        assertEquals(baseInt, hero.getIntelligence());
    }

    @Test
    @DisplayName("7. Membeli beberapa item sejenis menempati slot terpisah & menjual item terpasang saat tas penuh")
    void testDuplicateItemSlotsAndSellingEquippedWhenBagFull() {
        hero.gainXP(100); // level 2
        inventory.addGold(500);

        Item potHp = shop.findById("POT_HP");
        shop.buy(potHp, hero);
        shop.buy(potHp, hero);
        assertEquals(2, inventory.size());
        assertNotSame(inventory.getItems().get(0), inventory.getItems().get(1));

        // Beli 2 Iron Sword, pasang satu, isi penuh tas, lalu jual pedang yang terpasang
        Item catalogSword = shop.findById("IRON_SWORD");
        shop.buy(catalogSword, hero);
        shop.buy(catalogSword, hero);

        Equipment sword1 = (Equipment) inventory.getItems().get(2);
        Equipment sword2 = (Equipment) inventory.getItems().get(3);
        inventory.equip(sword1, hero);

        int atkWithSword = hero.getAttack();
        // Isi sisa tas hingga penuh (3 -> 20)
        for (int i = inventory.size(); i < inventory.getCapacity(); i++) {
            inventory.addItem(new Consumable("FILL_" + i, "Filler " + i, 10, EffectType.HEAL_HP, 5));
        }
        assertTrue(inventory.isFull());

        // Menjual sword2 (cadangan di tas) tidak melepas sword1 yang sedang dipakai
        int earnedBackup = shop.sell(sword2, hero);
        assertEquals(50, earnedBackup);
        assertTrue(sword1.isEquipped());
        assertSame(sword1, inventory.getEquipped(EquipSlot.WEAPON));
        assertEquals(atkWithSword, hero.getAttack());

        // Isi lagi 1 slot hingga 20/20 penuh, lalu jual sword1 yang sedang terpasang
        inventory.addItem(new Consumable("FILL_LAST", "Filler Last", 10, EffectType.HEAL_HP, 5));
        assertTrue(inventory.isFull());

        int earnedEquipped = shop.sell(sword1, hero);
        assertEquals(50, earnedEquipped);
        assertFalse(sword1.isEquipped());
        assertNull(inventory.getEquipped(EquipSlot.WEAPON));
        assertEquals(atkWithSword - sword1.getBonusAtk(), hero.getAttack());
    }

    @Test
    @DisplayName("8. Serialisasi Inventory & Shop (katalog transient dimuat ulang via loadDefaultCatalog)")
    void testSerializationAndTransientShopCatalog() throws Exception {
        Mage mage = new Mage("Merlin");
        mage.gainXP(100); // level 2
        Inventory mageInv = mage.getInventory();
        mageInv.addGold(300);

        shop.buy(shop.findById("MAGE_STAFF"), mage);
        shop.buy(shop.findById("POT_MP"), mage);
        Equipment staff = (Equipment) mageInv.getItems().get(0);
        mageInv.equip(staff, mage);
        shop.upgradeEquipment(staff, mage);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(mage);
            oos.writeObject(shop);
        }

        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(baos.toByteArray()))) {
            Mage loadedMage = (Mage) ois.readObject();
            Shop loadedShop = (Shop) ois.readObject();

            // Simulasi GameState.rewire()
            loadedShop.loadDefaultCatalog();

            assertEquals(6, loadedShop.getCatalog().size());
            assertEquals(1, loadedMage.getInventory().size());
            Equipment loadedStaff = loadedMage.getInventory().getEquipped(EquipSlot.WEAPON);
            assertNotNull(loadedStaff);
            assertTrue(loadedStaff.isEquipped());
            assertEquals(1, loadedStaff.getUpgradeLevel());
            assertEquals(7, loadedStaff.getBonusInt());
            assertEquals(mage.getIntelligence(), loadedMage.getIntelligence());
            List<Item> bagConsumables = loadedMage.getInventory().getItemsByType("CONSUMABLE");
            assertEquals(1, bagConsumables.size());
        }
    }

    @Test
    @DisplayName("9. Edge cases: addItem tolak item terpasang, unequip saat tas penuh atomik, upgrade/sell invalid ditolak")
    void testEdgeCasesAtomicityAndInvariants() {
        Equipment armor = new Equipment("ARM_TEST", "Bronze Armor", 15, EquipSlot.ARMOR, 20, 0, 0);
        inventory.addItem(armor);
        inventory.equip(armor, hero);

        // Item yang sedang terpasang tidak boleh ditambahkan lagi ke items (BSD §4.5)
        assertThrows(IllegalArgumentException.class, () -> inventory.addItem(armor));

        // Upgrade equipment yang tidak dimiliki atau template katalog ditolak tanpa memotong gold
        inventory.addGold(500);
        Equipment unowned = new Equipment("FOREIGN", "Foreign Blade", 100, EquipSlot.WEAPON, 0, 5, 0);
        assertThrows(IllegalArgumentException.class, () -> shop.upgradeEquipment(unowned, hero));
        assertThrows(IllegalArgumentException.class,
                () -> shop.upgradeEquipment((Equipment) shop.findById("LEATHER_ARMOR"), hero));
        assertEquals(500, inventory.getGold());

        // Upgrade gagal saat gold kurang bersifat atomik
        inventory.spendGold(470); // sisa 30 gold, butuh 50 gold
        assertThrows(InsufficientGoldException.class, () -> shop.upgradeEquipment(armor, hero));
        assertEquals(0, armor.getUpgradeLevel());
        assertEquals(20, armor.getBonusHp());
        assertEquals(30, inventory.getGold());

        // Menjual item tidak dimiliki mengembalikan 0; harga ganjil dibulatkan ke bawah (floor 50%)
        assertEquals(0, shop.sell(unowned, hero));
        assertEquals(30, inventory.getGold());

        // Unequip saat tas penuh (20/20) ditolak secara atomik tanpa melepas equipment atau mengubah stat
        int maxHpWhileEquipped = hero.getMaxHp();
        for (int i = 0; i < inventory.getCapacity(); i++) {
            inventory.addItem(new Consumable("PAD_" + i, "Pad " + i, 10, EffectType.HEAL_HP, 5));
        }
        assertTrue(inventory.isFull());
        assertThrows(InventoryFullException.class, () -> inventory.unequip(EquipSlot.ARMOR, hero));
        assertSame(armor, inventory.getEquipped(EquipSlot.ARMOR));
        assertTrue(armor.isEquipped());
        assertEquals(maxHpWhileEquipped, hero.getMaxHp());

        // Menjual armor terpasang (harga 15 -> floor 7 gold) tetap berhasil meski tas 20/20
        assertEquals(7, shop.sell(armor, hero));
        assertNull(inventory.getEquipped(EquipSlot.ARMOR));
        assertFalse(armor.isEquipped());
        assertEquals(37, inventory.getGold());
        assertEquals(maxHpWhileEquipped - 20, hero.getMaxHp());
    }

    @Test
    @DisplayName("10. Beli saat tas penuh atomik, RESTORE_MP/XP_BOOST, useItem equipment, dan upgrade non-zero only")
    void testBuyWhenFullConsumableEffectsUseEquipmentAndPartialStatUpgrade() {
        // Isi penuh tas 20/20 lalu coba beli -> ditolak tanpa memotong gold
        inventory.addGold(500);
        for (int i = 0; i < inventory.getCapacity(); i++) {
            inventory.addItem(new Consumable("FULL_" + i, "Full " + i, 10, EffectType.HEAL_HP, 5));
        }
        assertThrows(InventoryFullException.class, () -> shop.buy(shop.findById("POT_HP"), hero));
        assertEquals(500, inventory.getGold());
        assertEquals(20, inventory.size());

        // Kosongkan tas untuk uji RESTORE_MP, XP_BOOST, useItem(Equipment), dan upgrade stat parsial
        for (Item item : inventory.getItems()) {
            inventory.removeItem(item);
        }

        // Uji RESTORE_MP dengan Mage yang kehilangan MP lewat skill
        Mage mage = new Mage("Lyra");
        Inventory mageInv = mage.getInventory();
        mageInv.addGold(300);
        shop.buy(shop.findById("POT_MP"), mage);
        shop.buy(shop.findById("XP_BOOST"), mage);
        shop.buy(shop.findById("XP_BOOST"), mage);

        com.studyquest.battle.Monster dummy = new com.studyquest.battle.Monster("Dummy", 100, 5) {
            @Override public int attack() { return 0; }
            @Override public int specialAbility() { return 0; }
            @Override public boolean chooseAction() { return false; }
        };
        mage.useSkill(0, dummy); // Fireball: -15 MP (60 -> 45)
        assertEquals(45, mage.getMp());
        Item potMp = mageInv.getItems().get(0);
        assertTrue(mageInv.useItem(potMp, mage));
        assertEquals(60, mage.getMp()); // clamped at maxMp
        assertFalse(mageInv.contains(potMp));

        // Uji XP_BOOST menaikkan XP hingga naik level
        Item boost1 = mageInv.getItems().get(0);
        Item boost2 = mageInv.getItems().get(1);
        assertTrue(mageInv.useItem(boost1, mage));
        assertEquals(1, mage.getLevel());
        assertEquals(50, mage.getXp());
        assertTrue(mageInv.useItem(boost2, mage));
        assertEquals(2, mage.getLevel());
        assertEquals(0, mage.getXp());
        assertEquals(0, mageInv.size());

        // Uji useItem(Equipment): ditolak saat level kurang, berhasil saat level cukup
        Equipment lvl2Sword = new Equipment("LVL2_SWD", "Lv2 Sword", "Weapon", 100, Rarity.COMMON, 2,
                EquipSlot.WEAPON, 0, 5, 0);
        inventory.addItem(lvl2Sword);
        assertFalse(inventory.useItem(lvl2Sword, hero)); // hero masih level 1
        assertTrue(inventory.contains(lvl2Sword));
        assertNull(inventory.getEquipped(EquipSlot.WEAPON));

        hero.gainXP(100); // level 2
        assertTrue(inventory.useItem(lvl2Sword, hero));
        assertSame(lvl2Sword, inventory.getEquipped(EquipSlot.WEAPON));
        assertFalse(inventory.contains(lvl2Sword));

        // Uji upgrade non-zero only: LEATHER_ARMOR (HP=30, ATK=0, INT=0) -> hanya HP yang naik +5
        shop.buy(shop.findById("LEATHER_ARMOR"), hero);
        Equipment armor = (Equipment) inventory.getItems().get(0);
        shop.upgradeEquipment(armor, hero);
        assertEquals(1, armor.getUpgradeLevel());
        assertEquals(35, armor.getBonusHp());
        assertEquals(0, armor.getBonusAtk());
        assertEquals(0, armor.getBonusInt());
        int maxHpBefore = hero.getMaxHp();
        inventory.equip(armor, hero);
        assertEquals(maxHpBefore + 35, hero.getMaxHp());
    }

    @Test
    @DisplayName("11. Proteksi identitas objek: tolak equip/sell template katalog, duplikat aman, dan tolak item terpasang karakter lain")
    void testObjectIdentityCatalogProtectionAndDuplicateSafety() {
        hero.gainXP(100); // level 2
        inventory.addGold(500);

        Equipment catalogArmor = (Equipment) shop.findById("LEATHER_ARMOR");
        Equipment catalogSword = (Equipment) shop.findById("IRON_SWORD");

        // Template katalog tidak boleh bisa dipasang gratis lewat equip() ataupun use()
        assertThrows(IllegalArgumentException.class, () -> inventory.equip(catalogArmor, hero));
        assertFalse(catalogArmor.use(hero));
        assertFalse(catalogArmor.isEquipped());
        assertNull(inventory.getEquipped(EquipSlot.ARMOR));

        // Beli 2 Iron Sword, pasang dan upgrade sword1, biarkan sword2 di tas
        shop.buy(catalogSword, hero);
        shop.buy(catalogSword, hero);
        Equipment sword1 = (Equipment) inventory.getItems().get(0);
        Equipment sword2 = (Equipment) inventory.getItems().get(1);
        inventory.equip(sword1, hero);
        shop.upgradeEquipment(sword1, hero);

        // contains/useItem/removeItem pada sword1 yang terpasang tidak boleh menyentuh sword2 di tas
        assertFalse(inventory.contains(sword1));
        assertTrue(inventory.contains(sword2));
        assertFalse(inventory.useItem(sword1, hero));
        assertSame(sword1, inventory.getEquipped(EquipSlot.WEAPON));
        assertTrue(inventory.contains(sword2));
        assertFalse(inventory.removeItem(sword1));
        assertTrue(inventory.contains(sword2));

        // Menjual template katalog atau salinan asing tidak boleh menjual sword1 maupun sword2
        int goldBefore = inventory.getGold();
        assertEquals(0, shop.sell(catalogSword, hero));
        Equipment foreignCopy = new Equipment("IRON_SWORD", "Iron Sword", 100, EquipSlot.WEAPON, 0, 5, 0);
        assertEquals(0, shop.sell(foreignCopy, hero));
        assertSame(sword1, inventory.getEquipped(EquipSlot.WEAPON));
        assertTrue(inventory.contains(sword2));
        assertEquals(goldBefore, inventory.getGold());

        // Menjual sword1 dua kali hanya menjual sword1, tidak menyentuh sword2
        assertEquals(50, shop.sell(sword1, hero));
        assertEquals(0, shop.sell(sword1, hero));
        assertNull(inventory.getEquipped(EquipSlot.WEAPON));
        assertTrue(inventory.contains(sword2));

        // Equipment yang terpasang di karakter lain tidak boleh ditambahkan ke inventory hero
        Mage other = new Mage("Vivi");
        other.getInventory().addGold(200);
        shop.buy(catalogArmor, other);
        Equipment otherArmor = (Equipment) other.getInventory().getItems().get(0);
        other.getInventory().equip(otherArmor, other);
        assertThrows(IllegalArgumentException.class, () -> inventory.addItem(otherArmor));
    }

    @Test
    @DisplayName("12. Batas kapasitas konstruktor, validasi null unequip, dan atomisitas Shop.buy & swap overflow")
    void testCapacityBoundsNullValidationAndBuySwapAtomicity() {
        assertThrows(IllegalArgumentException.class, () -> new Inventory(19));
        assertThrows(IllegalArgumentException.class, () -> new Inventory(26));
        assertEquals(20, new Inventory(20).getCapacity());
        assertEquals(25, new Inventory(25).getCapacity());

        assertThrows(NullPointerException.class, () -> inventory.unequip(null, hero));
        assertThrows(NullPointerException.class, () -> inventory.unequip(EquipSlot.WEAPON, null));

        // Equipment yang sudah di-upgrade tidak boleh bisa dibeli ulang lewat Shop.buy
        inventory.addGold(500);
        shop.buy(shop.findById("LEATHER_ARMOR"), hero);
        Equipment upgradedArmor = (Equipment) inventory.getItems().get(0);
        shop.upgradeEquipment(upgradedArmor, hero);
        int goldAfterUpgrade = inventory.getGold();
        assertThrows(IllegalArgumentException.class, () -> shop.buy(upgradedArmor, hero));
        assertEquals(goldAfterUpgrade, inventory.getGold());
        assertEquals(1, inventory.size());

        // Subclass Item non-Consumable/Equipment yang sudah ada di tas ditolak sebelum gold dipotong
        Item customRelic = new Item("RELIC_1", "Ancient Relic", "Relic", 40, Rarity.EPIC, 1) {
            private static final long serialVersionUID = 1L;
        };
        inventory.addItem(customRelic);
        assertThrows(IllegalArgumentException.class, () -> shop.buy(customRelic, hero));
        assertEquals(goldAfterUpgrade, inventory.getGold());

        // Atomisitas swap saat equipment baru memicu overflow stat: state tidak berubah
        Equipment normalSword = new Equipment("NORM_SWD", "Normal Sword", 50, EquipSlot.WEAPON, 0, 5, 0);
        Equipment overflowSword = new Equipment("OVF_SWD", "Overflow Sword", 50, EquipSlot.WEAPON, 0, Integer.MAX_VALUE, 0);
        inventory.addItem(normalSword);
        inventory.addItem(overflowSword);
        inventory.equip(normalSword, hero);
        int atkBefore = hero.getAttack();
        int sizeBefore = inventory.size();

        assertThrows(ArithmeticException.class, () -> inventory.equip(overflowSword, hero));
        assertSame(normalSword, inventory.getEquipped(EquipSlot.WEAPON));
        assertTrue(normalSword.isEquipped());
        assertFalse(overflowSword.isEquipped());
        assertTrue(inventory.contains(overflowSword));
        assertFalse(inventory.contains(normalSword));
        assertEquals(atkBefore, hero.getAttack());
        assertEquals(sizeBefore, inventory.size());
    }

    @Test
    @DisplayName("13. Deserialisasi Inventory M1 tanpa field equipped, round-trip modern, dan penolakan stream invalid")
    void testLegacyModuleOneInventoryDeserializationAndValidation() throws Exception {
        // Fixture inventory-m1.b64 diserialisasi dari commit historis M1: d277f6e21ebcaf3e7ee660fcea6a90461aa68c88
        byte[] legacyBytes;
        try (InputStream stream = InventoryAndShopTest.class.getResourceAsStream("inventory-m1.b64")) {
            assertNotNull(stream, "Resource inventory-m1.b64 harus tersedia.");
            String b64 = new String(stream.readAllBytes(), StandardCharsets.UTF_8).trim();
            legacyBytes = Base64.getDecoder().decode(b64);
        }

        Inventory legacyInv;
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(legacyBytes))) {
            legacyInv = (Inventory) ois.readObject();
        }
        assertEquals(20, legacyInv.getCapacity());
        assertEquals(200, legacyInv.getGold());
        assertEquals(0, legacyInv.size());
        assertTrue(legacyInv.getItems().isEmpty());
        assertTrue(legacyInv.getEquipped().isEmpty());
        assertNull(legacyInv.getEquipped(EquipSlot.ARMOR));
        assertNull(legacyInv.getEquipped(EquipSlot.WEAPON));
        assertNull(legacyInv.getEquipped(EquipSlot.ACCESSORY));

        // Mutasi setelah deserialisasi M1: addItem, equip, unequip, dan round-trip modern
        Equipment armor = new Equipment("LEATHER_ARMOR", "Leather Armor", 80, EquipSlot.ARMOR, 30, 0, 0);
        legacyInv.addItem(armor);
        assertEquals(1, legacyInv.size());
        assertTrue(legacyInv.getEquipped().isEmpty());

        Warrior carrier = new Warrior("LegacyHero");
        legacyInv.equip(armor, carrier);
        assertSame(armor, legacyInv.getEquipped(EquipSlot.ARMOR));
        assertTrue(armor.isEquipped());
        assertEquals(0, legacyInv.size());

        Inventory roundTripped = serializeRoundTrip(legacyInv);
        assertEquals(20, roundTripped.getCapacity());
        assertEquals(200, roundTripped.getGold());
        assertEquals(0, roundTripped.size());
        assertNotNull(roundTripped.getEquipped(EquipSlot.ARMOR));
        assertTrue(roundTripped.getEquipped(EquipSlot.ARMOR).isEquipped());

        // Format modern dengan gear +5 terpasang dan duplikat di tas
        hero.gainXP(100);
        inventory.addGold(2000);
        shop.buy(shop.findById("IRON_SWORD"), hero);
        shop.buy(shop.findById("IRON_SWORD"), hero);
        Equipment swordEquipped = (Equipment) inventory.getItems().get(0);
        Equipment swordBag = (Equipment) inventory.getItems().get(1);
        inventory.equip(swordEquipped, hero);
        for (int i = 0; i < Equipment.MAX_UPGRADE_LEVEL; i++) {
            shop.upgradeEquipment(swordEquipped, hero);
        }
        Inventory modernCopy = serializeRoundTrip(inventory);
        assertEquals(5, modernCopy.getEquipped(EquipSlot.WEAPON).getUpgradeLevel());
        assertTrue(modernCopy.getEquipped(EquipSlot.WEAPON).isEquipped());
        assertEquals(1, modernCopy.size());
        assertEquals(0, ((Equipment) modernCopy.getItems().get(0)).getUpgradeLevel());
        assertNotSame(modernCopy.getEquipped(EquipSlot.WEAPON), modernCopy.getItems().get(0));
        assertSame(swordBag, inventory.getItems().get(0));

        // Tolak stream modern dengan field equipped eksplisit null
        Inventory nullEquipped = new Inventory();
        setPrivateField(nullEquipped, "equipped", null);
        assertThrows(InvalidObjectException.class, () -> serializeRoundTrip(nullEquipped));

        // Tolak items null, gold negatif, kapasitas di luar batas, dan ukuran melebihi kapasitas
        Inventory nullItems = new Inventory();
        setPrivateField(nullItems, "items", null);
        assertThrows(InvalidObjectException.class, () -> serializeRoundTrip(nullItems));

        Inventory negativeGold = new Inventory();
        setPrivateField(negativeGold, "gold", -5);
        assertThrows(InvalidObjectException.class, () -> serializeRoundTrip(negativeGold));

        Inventory invalidLowCap = new Inventory();
        setPrivateField(invalidLowCap, "capacity", 19);
        assertThrows(InvalidObjectException.class, () -> serializeRoundTrip(invalidLowCap));

        Inventory invalidHighCap = new Inventory();
        setPrivateField(invalidHighCap, "capacity", 26);
        assertThrows(InvalidObjectException.class, () -> serializeRoundTrip(invalidHighCap));

        Inventory oversized = new Inventory(25);
        for (int i = 0; i < 21; i++) {
            oversized.addItem(new Consumable("POT_" + i, "Potion " + i, 10, EffectType.HEAL_HP, 10));
        }
        setPrivateField(oversized, "capacity", 20);
        assertThrows(InvalidObjectException.class, () -> serializeRoundTrip(oversized));
    }

    @Test
    @DisplayName("14. Swap equipment atomik menjepit HP satu kali ke maks akhir tanpa heal")
    void testAtomicEquipmentSwapClampsHpOnceWithoutHealing() {
        hero.gainXP(100); // Warrior Lv2: base maxHp 140, hp 140
        assertEquals(140, hero.getMaxHp());
        assertEquals(140, hero.getHp());

        Equipment armorA = new Equipment("LEATHER_ARMOR", "Leather Armor", 80, EquipSlot.ARMOR, 30, 0, 0);
        Equipment armorB = new Equipment("LEATHER_ARMOR", "Leather Armor", 80, EquipSlot.ARMOR, 30, 0, 0);
        Equipment armorPlus5 = new Equipment("LEATHER_ARMOR", "Leather Armor", 80, EquipSlot.ARMOR, 30, 0, 0);
        for (int i = 0; i < Equipment.MAX_UPGRADE_LEVEL; i++) {
            armorPlus5.upgrade(); // +55 HP
        }
        inventory.addItem(armorA);
        inventory.addItem(armorB);
        inventory.addItem(armorPlus5);

        // Pasang armorA dan pulihkan penuh -> 170/170
        inventory.equip(armorA, hero);
        hero.heal(30);
        assertEquals(170, hero.getMaxHp());
        assertEquals(170, hero.getHp());

        // Swap armor sama kuat (identik) -> tetap 170/170, tidak turun ke 140/170
        inventory.equip(armorB, hero);
        assertEquals(170, hero.getMaxHp());
        assertEquals(170, hero.getHp());
        assertSame(armorB, inventory.getEquipped(EquipSlot.ARMOR));
        assertTrue(armorB.isEquipped());
        assertFalse(armorA.isEquipped());
        assertTrue(inventory.contains(armorA));
        assertFalse(inventory.contains(armorB));
        assertEquals(2, inventory.size());
        assertSame(armorA, inventory.getItems().get(1));

        // Swap ke armor lebih kuat (+55 HP) -> 170/195 tanpa heal
        inventory.equip(armorPlus5, hero);
        assertEquals(195, hero.getMaxHp());
        assertEquals(170, hero.getHp());
        assertSame(armorPlus5, inventory.getEquipped(EquipSlot.ARMOR));

        // HP penuh 195/195 lalu swap ke lebih lemah (+30 HP) -> 170/170
        hero.heal(25);
        assertEquals(195, hero.getHp());
        inventory.equip(armorA, hero);
        assertEquals(170, hero.getMaxHp());
        assertEquals(170, hero.getHp());

        // Terluka 150/195 lalu swap ke lebih lemah (+30 HP) -> 150/170
        inventory.equip(armorPlus5, hero);
        hero.heal(25);
        hero.takeDamage(45);
        assertEquals(150, hero.getHp());
        assertEquals(195, hero.getMaxHp());
        inventory.equip(armorB, hero);
        assertEquals(170, hero.getMaxHp());
        assertEquals(150, hero.getHp());

        // HP 1 pada 1/195 lalu swap ke +30 HP -> 1/170
        inventory.equip(armorPlus5, hero);
        hero.setHpToOne();
        inventory.equip(armorA, hero);
        assertEquals(170, hero.getMaxHp());
        assertEquals(1, hero.getHp());

        // Swap dengan bonus campuran (HP + ATK + INT) dan swap berulang
        Equipment relic1 = new Equipment("REL_1", "Relic A", 100, EquipSlot.ACCESSORY, 20, 4, 3);
        Equipment relic2 = new Equipment("REL_2", "Relic B", 100, EquipSlot.ACCESSORY, 10, 6, 1);
        inventory.addItem(relic1);
        inventory.addItem(relic2);
        int baseAtk = hero.getAttack();
        int baseInt = hero.getIntelligence();
        inventory.equip(relic1, hero);
        hero.heal(hero.getMaxHp());
        assertEquals(190, hero.getMaxHp());
        assertEquals(190, hero.getHp());
        assertEquals(baseAtk + 4, hero.getAttack());
        assertEquals(baseInt + 3, hero.getIntelligence());

        inventory.equip(relic2, hero);
        assertEquals(180, hero.getMaxHp());
        assertEquals(180, hero.getHp());
        assertEquals(baseAtk + 6, hero.getAttack());
        assertEquals(baseInt + 1, hero.getIntelligence());

        // Swap saat tas penuh 20/20 tetap berhasil tanpa melebihi kapasitas
        while (!inventory.isFull()) {
            inventory.addItem(new Consumable("FILL_" + inventory.size(), "Fill", 10, EffectType.HEAL_HP, 5));
        }
        assertTrue(inventory.isFull());
        assertEquals(20, inventory.size());
        inventory.equip(relic1, hero);
        assertEquals(20, inventory.size());
        assertSame(relic1, inventory.getEquipped(EquipSlot.ACCESSORY));
        assertTrue(inventory.contains(relic2));
        assertEquals(190, hero.getMaxHp());
        assertEquals(180, hero.getHp()); // tidak heal saat naik ke 190
    }

    private static Inventory serializeRoundTrip(Inventory source) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(source);
        }
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(baos.toByteArray()))) {
            return (Inventory) ois.readObject();
        }
    }

    private static void setPrivateField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
