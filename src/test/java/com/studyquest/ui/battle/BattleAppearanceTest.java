package com.studyquest.ui.battle;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Archer;
import com.studyquest.character.Character;
import com.studyquest.character.Mage;
import com.studyquest.character.Warrior;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Inventory;
import com.studyquest.item.Rarity;
import com.studyquest.item.Shop;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BattleAppearanceTest {
    @TempDir Path folder;

    @Test
    void capturesAll48ArmoryItemsPlusLegacyMageStaffAndLeatherArmor() {
        Shop shop = new Shop();
        Warrior hero = new Warrior("Tester");
        hero.gainXP(100_000);

        int verifiedWeapons = 0;
        int verifiedArmors = 0;
        for (var item : shop.getCatalog()) {
            if (!(item instanceof Equipment eq)) {
                continue;
            }
            Equipment copy = new Equipment(eq.getId(), eq.getName(), eq.getDescription(),
                    eq.getPrice(), eq.getRarity(), 1, eq.getSlot(),
                    eq.getBonusHp(), eq.getBonusAtk(), eq.getBonusInt());
            Inventory inv = hero.getInventory();
            if (inv.getEquipped(eq.getSlot()) != null) {
                inv.unequip(eq.getSlot(), hero);
                inv.removeItem(inv.getItems().getLast());
            }
            inv.addItem(copy);
            inv.equip(copy, hero);

            BattleAppearance app = BattleAppearance.capture(hero);
            if (eq.getSlot() == EquipSlot.WEAPON) {
                assertEquals(eq.getId(), app.weaponId());
                assertEquals(eq.getId(), app.painterWeaponId());
                assertTrue(app.hasWeapon());
                assertTrue(app.isKnownWeapon(), "Expected known weapon: " + eq.getId());
                assertNotEquals("UNKNOWN", app.weaponCategory());
                assertNotEquals("UNKNOWN", app.weaponMaterial());
                verifiedWeapons++;
            } else if (eq.getSlot() == EquipSlot.ARMOR) {
                assertEquals(eq.getId(), app.armorId());
                assertEquals(eq.getId(), app.painterArmorId());
                assertTrue(app.hasArmor());
                assertTrue(app.isKnownArmor(), "Expected known armor: " + eq.getId());
                assertNotEquals("UNKNOWN", app.armorMaterial());
                verifiedArmors++;
            }
        }
        assertEquals(37, verifiedWeapons, "36 armory weapons + MAGE_STAFF");
        assertEquals(13, verifiedArmors, "12 armory armors + LEATHER_ARMOR");
    }

    @Test
    void archerGearSwitchUnequipBagIsolationAndReloadPersistence() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("geartest", "secret123");
        controller.createCharacter("Archer", "Robin");
        Character archer = controller.getState().getUser().getCharacter();
        archer.gainXP(200_000);
        archer.getInventory().addGold(500_000);

        controller.buyItem("COSMIC_BOW");
        controller.buyItem("SUN_ARMOR");
        controller.buyItem("IRON_SWORD");
        controller.buyItem("DIAMOND_STAFF");
        archer = controller.getState().getUser().getCharacter();

        Equipment cosmicBow = findById(archer, "COSMIC_BOW");
        Equipment sunArmor = findById(archer, "SUN_ARMOR");
        Equipment ironSword = findById(archer, "IRON_SWORD");
        Equipment slimeGel = new Equipment("slime_gel", "Gel Slime", 10, EquipSlot.ACCESSORY, 10, 0, 0);
        archer.getInventory().addItem(slimeGel);

        archer.getInventory().equip(cosmicBow, archer);
        archer.getInventory().equip(sunArmor, archer);
        archer.getInventory().equip(slimeGel, archer);
        controller.saveNow();

        BattleAppearance app1 = BattleAppearance.capture(archer);
        assertEquals("Archer", app1.heroClass());
        assertEquals("COSMIC_BOW", app1.weaponId());
        assertEquals("BOW", app1.weaponCategory());
        assertEquals("COSMIC", app1.weaponMaterial());
        assertEquals("SUN_ARMOR", app1.armorId());
        assertEquals("SUN", app1.armorMaterial());
        assertEquals("slime_gel", app1.accessoryId());
        assertEquals("Gel Slime", app1.accessoryName());
        assertTrue(app1.isKnownAccessory());

        archer.getInventory().equip(ironSword, archer);
        BattleAppearance app2 = BattleAppearance.capture(archer);
        assertEquals("IRON_SWORD", app2.weaponId());
        assertEquals("SWORD", app2.weaponCategory());
        assertEquals("IRON", app2.weaponMaterial());
        assertEquals("SUN_ARMOR", app2.armorId());
        assertEquals("slime_gel", app2.accessoryId());

        archer.getInventory().unequip(EquipSlot.WEAPON, archer);
        BattleAppearance app3 = BattleAppearance.capture(archer);
        assertEquals("", app3.weaponId());
        assertEquals("", app3.painterWeaponId());
        assertFalse(app3.hasWeapon());
        assertEquals("NONE", app3.weaponCategory());
        assertEquals("SUN_ARMOR", app3.armorId());

        archer.getInventory().unequip(EquipSlot.ARMOR, archer);
        BattleAppearance app4 = BattleAppearance.capture(archer);
        assertEquals("", app4.armorId());
        assertEquals("", app4.painterArmorId());
        assertFalse(app4.hasArmor());

        archer.getInventory().equip(ironSword, archer);
        archer.getInventory().equip(sunArmor, archer);
        BossQuest boss = controller.createBossQuest("Boss Gear", "", LocalDate.now().plusDays(5),
                Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));
        controller.saveNow();
        controller.logout();

        GameController reopened = new GameController(new FileDataRepository(folder));
        reopened.login("geartest", "secret123");
        BattleEngine engine = reopened.startBossBattle(boss.getId());
        BattleAppearance reloaded = BattleAppearance.capture(engine.getPlayer());
        assertEquals("Archer", reloaded.heroClass());
        assertEquals("IRON_SWORD", reloaded.weaponId());
        assertEquals("SUN_ARMOR", reloaded.armorId());
        assertEquals("slime_gel", reloaded.accessoryId());
    }

    @Test
    void foreignIdsUseNeutralIndicatorWithRealNameAndEmptySlotsDrawNothing() {
        Mage mage = new Mage("Merlin");
        BattleAppearance empty = BattleAppearance.capture(mage);
        assertEquals("Mage", empty.heroClass());
        assertFalse(empty.hasWeapon());
        assertFalse(empty.hasArmor());
        assertFalse(empty.hasAccessory());
        assertEquals("", empty.weaponId());
        assertEquals("", empty.armorId());
        assertTrue(empty.hudSummaryText().contains("Tangan Kosong"));
        assertTrue(empty.hudSummaryText().contains("Tanpa Armor"));

        Equipment foreignWeapon = new Equipment("MYSTIC_FLUTE", "Seruling Kuno", "Custom",
                50, Rarity.RARE, 1, EquipSlot.WEAPON, 0, 4, 2);
        Equipment foreignArmor = new Equipment("SILK_CLOAK", "Jubah Sutra", "Custom",
                50, Rarity.RARE, 1, EquipSlot.ARMOR, 15, 0, 0);
        Equipment foreignAcc = new Equipment("ANCIENT_RING", "Cincin Kuno", "Custom",
                50, Rarity.RARE, 1, EquipSlot.ACCESSORY, 5, 0, 1);

        mage.getInventory().addItem(foreignWeapon);
        mage.getInventory().addItem(foreignArmor);
        mage.getInventory().addItem(foreignAcc);
        mage.getInventory().equip(foreignWeapon, mage);
        mage.getInventory().equip(foreignArmor, mage);
        mage.getInventory().equip(foreignAcc, mage);

        BattleAppearance custom = BattleAppearance.capture(mage);
        assertTrue(custom.hasWeapon());
        assertFalse(custom.isKnownWeapon());
        assertEquals("UNKNOWN", custom.weaponCategory());
        assertTrue(custom.hudSummaryText().contains("[Gear] Seruling Kuno"));

        assertTrue(custom.hasArmor());
        assertFalse(custom.isKnownArmor());
        assertTrue(custom.hudSummaryText().contains("[Armor] Jubah Sutra"));

        assertTrue(custom.hasAccessory());
        assertFalse(custom.isKnownAccessory());
        assertTrue(custom.accessoryHudText().contains("Netral"));
        assertTrue(custom.accessoryHudText().contains("Cincin Kuno"));
    }

    private static Equipment findById(Character hero, String id) {
        for (var item : hero.getInventory().getItems()) {
            if (item instanceof Equipment eq && id.equals(eq.getId())) {
                return eq;
            }
        }
        throw new AssertionError("Missing equipment " + id);
    }
}
