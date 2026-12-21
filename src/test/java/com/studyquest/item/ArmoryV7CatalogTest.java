package com.studyquest.item;

import static org.junit.jupiter.api.Assertions.*;

import com.studyquest.character.Archer;
import com.studyquest.character.Character;
import com.studyquest.character.Mage;
import com.studyquest.character.Warrior;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArmoryV7CatalogTest {
    private static final double PHI = (1.0 + Math.sqrt(5.0)) / 2.0;

    private record TierSpec(
            String idPrefix,
            String name,
            int n,
            int minLevel,
            Rarity rarity,
            int expectedAtk,
            int expectedInt,
            int expectedHp,
            int expectedWeaponPrice,
            int expectedArmorPrice
    ) {}

    private static final List<TierSpec> R2_TIERS = List.of(
            new TierSpec("WOOD", "Wood", -1, 1, Rarity.COMMON, 4, 5, 24, 60, 50),
            new TierSpec("IRON", "Iron", 0, 2, Rarity.COMMON, 5, 6, 30, 100, 80),
            new TierSpec("GOLD", "Gold", 1, 4, Rarity.COMMON, 6, 8, 38, 160, 130),
            new TierSpec("DIAMOND", "Diamond", 2, 6, Rarity.RARE, 8, 10, 49, 260, 210),
            new TierSpec("OBSIDIAN", "Obsidian", 3, 8, Rarity.RARE, 10, 12, 62, 420, 340),
            new TierSpec("WATER", "Water", 4, 10, Rarity.RARE, 13, 16, 79, 690, 550),
            new TierSpec("FIRE", "Fire", 4, 10, Rarity.RARE, 13, 16, 79, 690, 550),
            new TierSpec("BLACK", "Black", 5, 13, Rarity.EPIC, 17, 20, 100, 1110, 890),
            new TierSpec("LIGHT", "Light", 5, 13, Rarity.EPIC, 17, 20, 100, 1110, 890),
            new TierSpec("SUN", "Sun", 6, 16, Rarity.LEGEND, 21, 25, 127, 1790, 1440),
            new TierSpec("STAR", "Star", 7, 20, Rarity.MYTHIC, 27, 32, 162, 2900, 2320),
            new TierSpec("COSMIC", "Cosmic", 8, 25, Rarity.DIVINE, 34, 41, 206, 4700, 3760)
    );

    @TempDir Path folder;

    @Test
    @DisplayName("1. Enam item legacy persis di indeks 0..5, total 53 item unik, dan 6 tingkat rarity")
    void testLegacyPrefixPreservedAndRarityEnumComplete() {
        assertArrayEquals(
                new Rarity[] {Rarity.COMMON, Rarity.RARE, Rarity.EPIC, Rarity.LEGEND, Rarity.MYTHIC, Rarity.DIVINE},
                Rarity.values()
        );
        assertEquals("Common", Rarity.COMMON.getLabel());
        assertEquals("Rare", Rarity.RARE.getLabel());
        assertEquals("Epic", Rarity.EPIC.getLabel());
        assertEquals("Legend", Rarity.LEGEND.getLabel());
        assertEquals("Mythic", Rarity.MYTHIC.getLabel());
        assertEquals("Divine", Rarity.DIVINE.getLabel());

        Shop shop = new Shop();
        List<Item> catalog = shop.getCatalog();
        assertEquals(53, catalog.size());
        assertEquals(3, shop.filterByType("CONSUMABLE").size());
        assertEquals(50, shop.filterByType("EQUIPMENT").size());

        assertEquals("POT_HP", catalog.get(0).getId());
        assertEquals("Potion HP", catalog.get(0).getName());
        assertEquals(30, catalog.get(0).getPrice());
        assertEquals(Rarity.COMMON, catalog.get(0).getRarity());
        assertEquals(1, catalog.get(0).getMinLevel());

        assertEquals("POT_MP", catalog.get(1).getId());
        assertEquals("Potion MP", catalog.get(1).getName());
        assertEquals(30, catalog.get(1).getPrice());

        assertEquals("XP_BOOST", catalog.get(2).getId());
        assertEquals("XP Booster", catalog.get(2).getName());
        assertEquals(60, catalog.get(2).getPrice());
        assertEquals(Rarity.RARE, catalog.get(2).getRarity());

        Equipment ironSword = assertInstanceOf(Equipment.class, catalog.get(3));
        assertEquals("IRON_SWORD", ironSword.getId());
        assertEquals("Iron Sword", ironSword.getName());
        assertEquals(100, ironSword.getPrice());
        assertEquals(Rarity.COMMON, ironSword.getRarity());
        assertEquals(2, ironSword.getMinLevel());
        assertEquals(EquipSlot.WEAPON, ironSword.getSlot());
        assertEquals(0, ironSword.getBonusHp());
        assertEquals(5, ironSword.getBonusAtk());
        assertEquals(0, ironSword.getBonusInt());

        Equipment mageStaff = assertInstanceOf(Equipment.class, catalog.get(4));
        assertEquals("MAGE_STAFF", mageStaff.getId());
        assertEquals("Mage Staff", mageStaff.getName());
        assertEquals(100, mageStaff.getPrice());
        assertEquals(Rarity.COMMON, mageStaff.getRarity());
        assertEquals(2, mageStaff.getMinLevel());
        assertEquals(EquipSlot.WEAPON, mageStaff.getSlot());
        assertEquals(0, mageStaff.getBonusHp());
        assertEquals(0, mageStaff.getBonusAtk());
        assertEquals(6, mageStaff.getBonusInt());

        Equipment leatherArmor = assertInstanceOf(Equipment.class, catalog.get(5));
        assertEquals("LEATHER_ARMOR", leatherArmor.getId());
        assertEquals("Leather Armor", leatherArmor.getName());
        assertEquals(80, leatherArmor.getPrice());
        assertEquals(Rarity.COMMON, leatherArmor.getRarity());
        assertEquals(1, leatherArmor.getMinLevel());
        assertEquals(EquipSlot.ARMOR, leatherArmor.getSlot());
        assertEquals(30, leatherArmor.getBonusHp());
        assertEquals(0, leatherArmor.getBonusAtk());
        assertEquals(0, leatherArmor.getBonusInt());

        Set<String> seenIds = new HashSet<>();
        for (Item item : catalog) {
            assertTrue(seenIds.add(item.getId()), "ID duplikat ditemukan: " + item.getId());
        }
        assertEquals(53, seenIds.size());
    }

    @Test
    @DisplayName("2. Matriks 48 equipment R2 (12 tier x 4 tipe) persis rumus phi dan Katalog.html")
    void testFull48ItemR2MatrixMatchesFormulaAndKatalog() {
        Shop shop = new Shop();
        assertEquals(12, R2_TIERS.size());
        int verifiedCount = 0;

        for (TierSpec tier : R2_TIERS) {
            int formulaWeaponPrice = (int) (Math.round((100.0 * Math.pow(PHI, tier.n())) / 10.0) * 10.0);
            int formulaArmorPrice = (int) (Math.round((80.0 * Math.pow(PHI, tier.n())) / 10.0) * 10.0);
            int formulaAtk = (int) Math.round(5.0 * Math.pow(PHI, tier.n() / 2.0));
            int formulaInt = (int) Math.round(6.0 * Math.pow(PHI, tier.n() / 2.0));
            int formulaHp = (int) Math.round(30.0 * Math.pow(PHI, tier.n() / 2.0));

            assertEquals(tier.expectedWeaponPrice(), formulaWeaponPrice, tier.name() + " weapon price formula");
            assertEquals(tier.expectedArmorPrice(), formulaArmorPrice, tier.name() + " armor price formula");
            assertEquals(tier.expectedAtk(), formulaAtk, tier.name() + " ATK formula");
            assertEquals(tier.expectedInt(), formulaInt, tier.name() + " INT formula");
            assertEquals(tier.expectedHp(), formulaHp, tier.name() + " HP formula");

            Equipment sword = assertInstanceOf(Equipment.class, shop.findById(tier.idPrefix() + "_SWORD"));
            assertEquipmentSpec(sword, tier.name() + " Sword", tier.expectedWeaponPrice(),
                    tier.rarity(), tier.minLevel(), EquipSlot.WEAPON, 0, tier.expectedAtk(), 0);
            verifiedCount++;

            Equipment bow = assertInstanceOf(Equipment.class, shop.findById(tier.idPrefix() + "_BOW"));
            assertEquipmentSpec(bow, tier.name() + " Bow", tier.expectedWeaponPrice(),
                    tier.rarity(), tier.minLevel(), EquipSlot.WEAPON, 0, tier.expectedAtk(), 0);
            verifiedCount++;

            Equipment staff = assertInstanceOf(Equipment.class, shop.findById(tier.idPrefix() + "_STAFF"));
            assertEquipmentSpec(staff, tier.name() + " Staff", tier.expectedWeaponPrice(),
                    tier.rarity(), tier.minLevel(), EquipSlot.WEAPON, 0, 0, tier.expectedInt());
            verifiedCount++;

            Equipment armor = assertInstanceOf(Equipment.class, shop.findById(tier.idPrefix() + "_ARMOR"));
            assertEquipmentSpec(armor, tier.name() + " Armor", tier.expectedArmorPrice(),
                    tier.rarity(), tier.minLevel(), EquipSlot.ARMOR, tier.expectedHp(), 0, 0);
            verifiedCount++;
        }
        assertEquals(48, verifiedCount);
    }

    @Test
    @DisplayName("3. Tanpa class lock: Warrior, Mage, dan Archer dapat membeli & memakai semua tipe gear termasuk Cosmic")
    void testNoClassLocksAcrossAllClassesAndGearTypes() {
        Shop shop = new Shop();
        List<Character> heroes = List.of(new Warrior("Wira"), new Mage("Sari"), new Archer("Raka"));
        List<String> ids = List.of("WOOD_SWORD", "SUN_BOW", "STAR_STAFF", "COSMIC_SWORD", "COSMIC_ARMOR");

        for (Character hero : heroes) {
            levelUpTo(hero, 25);
            hero.getInventory().addGold(25000);
            int baseAtk = hero.getAttack();
            int baseInt = hero.getIntelligence();
            int baseHp = hero.getMaxHp();

            for (String id : ids) {
                Item catalogItem = shop.findById(id);
                assertNotNull(catalogItem);
                shop.buy(catalogItem, hero);
            }

            List<Item> bag = hero.getInventory().getItems();
            assertEquals(ids.size(), bag.size());

            Equipment cosmicSword = findById(bag, "COSMIC_SWORD");
            Equipment cosmicArmor = findById(bag, "COSMIC_ARMOR");
            hero.getInventory().equip(cosmicSword, hero);
            hero.getInventory().equip(cosmicArmor, hero);
            assertEquals(baseAtk + 34, hero.getAttack());
            assertEquals(baseHp + 206, hero.getMaxHp());

            Equipment starStaff = findById(hero.getInventory().getItems(), "STAR_STAFF");
            hero.getInventory().equip(starStaff, hero);
            assertEquals(baseAtk, hero.getAttack());
            assertEquals(baseInt + 32, hero.getIntelligence());

            Equipment sunBow = findById(hero.getInventory().getItems(), "SUN_BOW");
            hero.getInventory().equip(sunBow, hero);
            assertEquals(baseAtk + 21, hero.getAttack());
            assertEquals(baseInt, hero.getIntelligence());
        }
    }

    @Test
    @DisplayName("4. Transaksi V7: level lock, gold lock, upgrade +5 live stat sync, dan jual 50% (termasuk Cosmic)")
    void testTransactionsUpgradePlus5AndFiftyPercentSellAcrossTiers() {
        Shop shop = new Shop();
        Warrior hero = new Warrior("Astra");
        hero.getInventory().addGold(50000);

        shop.buy(shop.findById("WOOD_BOW"), hero);
        assertEquals(50000 - 60, hero.getInventory().getGold());
        assertThrows(IllegalArgumentException.class, () -> shop.buy(shop.findById("COSMIC_SWORD"), hero));
        assertEquals(50000 - 60, hero.getInventory().getGold());

        levelUpTo(hero, 24);
        assertThrows(IllegalArgumentException.class, () -> shop.buy(shop.findById("COSMIC_ARMOR"), hero));

        levelUpTo(hero, 25);
        int goldBeforeCosmic = hero.getInventory().getGold();
        shop.buy(shop.findById("COSMIC_SWORD"), hero);
        shop.buy(shop.findById("COSMIC_ARMOR"), hero);
        assertEquals(goldBeforeCosmic - 4700 - 3760, hero.getInventory().getGold());

        Equipment cosmicSword = findById(hero.getInventory().getItems(), "COSMIC_SWORD");
        Equipment cosmicArmor = findById(hero.getInventory().getItems(), "COSMIC_ARMOR");
        int baseAtk = hero.getAttack();
        int baseMaxHp = hero.getMaxHp();

        hero.getInventory().equip(cosmicSword, hero);
        hero.getInventory().equip(cosmicArmor, hero);
        assertEquals(baseAtk + 34, hero.getAttack());
        assertEquals(baseMaxHp + 206, hero.getMaxHp());

        for (int lv = 1; lv <= Equipment.MAX_UPGRADE_LEVEL; lv++) {
            assertEquals(50 * lv, cosmicSword.getUpgradeCost());
            shop.upgradeEquipment(cosmicSword, hero);
            assertEquals(baseAtk + 34 + lv, hero.getAttack());

            assertEquals(50 * lv, cosmicArmor.getUpgradeCost());
            shop.upgradeEquipment(cosmicArmor, hero);
            assertEquals(baseMaxHp + 206 + (5 * lv), hero.getMaxHp());
        }
        assertThrows(IllegalStateException.class, () -> shop.upgradeEquipment(cosmicSword, hero));
        assertThrows(IllegalStateException.class, () -> shop.upgradeEquipment(cosmicArmor, hero));

        int goldBeforeSell = hero.getInventory().getGold();
        assertEquals(2350, shop.sell(cosmicSword, hero));
        assertEquals(baseAtk, hero.getAttack());
        assertEquals(1880, shop.sell(cosmicArmor, hero));
        assertEquals(baseMaxHp, hero.getMaxHp());
        Equipment woodBow = findById(hero.getInventory().getItems(), "WOOD_BOW");
        assertEquals(30, shop.sell(woodBow, hero));
        assertEquals(goldBeforeSell + 2350 + 1880 + 30, hero.getInventory().getGold());
    }

    @Test
    @DisplayName("5. Persistensi FileDataRepository & GameState.rewire mempertahankan gear V7 + legacy dan 53 katalog")
    void testPersistenceRoundTripWithCosmicAndLegacyEquipment() throws Exception {
        FileDataRepository repo = new FileDataRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("v7persist", "secret123");
        controller.createCharacter("Mage", "Celeste");

        Character hero = controller.getState().getUser().getCharacter();
        levelUpTo(hero, 25);
        hero.getInventory().addGold(25000);
        controller.saveNow();

        controller.buyItem("COSMIC_STAFF");
        controller.buyItem("COSMIC_ARMOR");
        controller.buyItem("MAGE_STAFF");
        controller.buyItem("LEATHER_ARMOR");
        controller.buyItem("SUN_BOW");
        controller.buyItem("STAR_SWORD");

        Equipment cosmicStaff = findById(controller.getState().getUser().getCharacter().getInventory().getItems(), "COSMIC_STAFF");
        controller.equip(cosmicStaff);
        Equipment cosmicArmor = findById(controller.getState().getUser().getCharacter().getInventory().getItems(), "COSMIC_ARMOR");
        controller.equip(cosmicArmor);
        controller.upgradeEquipment(controller.getState().getUser().getCharacter().getInventory().getEquipped(EquipSlot.WEAPON));
        controller.upgradeEquipment(controller.getState().getUser().getCharacter().getInventory().getEquipped(EquipSlot.ARMOR));

        int expectedInt = controller.getState().getUser().getCharacter().getIntelligence();
        int expectedMaxHp = controller.getState().getUser().getCharacter().getMaxHp();
        int expectedGold = controller.getState().getUser().getCharacter().getInventory().getGold();
        controller.logout();

        GameController reopened = new GameController(new FileDataRepository(folder));
        reopened.login("v7persist", "secret123");
        GameState state = reopened.getState();
        assertEquals(53, state.getShop().getCatalog().size());
        assertNotNull(state.getShop().findById("COSMIC_SWORD"));
        assertNotNull(state.getShop().findById("MAGE_STAFF"));
        assertNotNull(state.getShop().findById("LEATHER_ARMOR"));

        Character reloaded = state.getUser().getCharacter();
        assertEquals(expectedInt, reloaded.getIntelligence());
        assertEquals(expectedMaxHp, reloaded.getMaxHp());
        assertEquals(expectedGold, reloaded.getInventory().getGold());

        Equipment reloadedStaff = reloaded.getInventory().getEquipped(EquipSlot.WEAPON);
        assertNotNull(reloadedStaff);
        assertEquals("COSMIC_STAFF", reloadedStaff.getId());
        assertEquals(Rarity.DIVINE, reloadedStaff.getRarity());
        assertEquals(1, reloadedStaff.getUpgradeLevel());
        assertEquals(42, reloadedStaff.getBonusInt());

        Equipment reloadedArmor = reloaded.getInventory().getEquipped(EquipSlot.ARMOR);
        assertNotNull(reloadedArmor);
        assertEquals("COSMIC_ARMOR", reloadedArmor.getId());
        assertEquals(Rarity.DIVINE, reloadedArmor.getRarity());
        assertEquals(1, reloadedArmor.getUpgradeLevel());
        assertEquals(211, reloadedArmor.getBonusHp());

        assertEquals(4, reloaded.getInventory().size());
        assertNotNull(findById(reloaded.getInventory().getItems(), "MAGE_STAFF"));
        assertNotNull(findById(reloaded.getInventory().getItems(), "LEATHER_ARMOR"));
        assertNotNull(findById(reloaded.getInventory().getItems(), "SUN_BOW"));
        assertNotNull(findById(reloaded.getInventory().getItems(), "STAR_SWORD"));
    }

    private static void assertEquipmentSpec(
            Equipment eq,
            String expectedName,
            int expectedPrice,
            Rarity expectedRarity,
            int expectedMinLevel,
            EquipSlot expectedSlot,
            int expectedHp,
            int expectedAtk,
            int expectedInt
    ) {
        assertEquals(expectedName, eq.getName(), eq.getId() + " name");
        assertEquals(expectedPrice, eq.getPrice(), eq.getId() + " price");
        assertEquals(expectedRarity, eq.getRarity(), eq.getId() + " rarity");
        assertEquals(expectedMinLevel, eq.getMinLevel(), eq.getId() + " minLevel");
        assertEquals(expectedSlot, eq.getSlot(), eq.getId() + " slot");
        assertEquals(expectedHp, eq.getBonusHp(), eq.getId() + " HP");
        assertEquals(expectedAtk, eq.getBonusAtk(), eq.getId() + " ATK");
        assertEquals(expectedInt, eq.getBonusInt(), eq.getId() + " INT");
    }

    private static void levelUpTo(Character c, int targetLevel) {
        while (c.getLevel() < targetLevel) {
            c.gainXP(c.xpToNextLevel());
        }
    }

    private static Equipment findById(List<Item> items, String id) {
        for (Item item : items) {
            if (item instanceof Equipment eq && id.equals(eq.getId())) {
                return eq;
            }
        }
        return null;
    }
}
