package com.studyquest.item;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.Monster;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Character;
import com.studyquest.character.User;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Reward;
import com.studyquest.system.DataRepository;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Uji integrasi facade GameController Modul 3, atomisitas rollback, dan persistensi FileDataRepository. */
class InventoryShopIntegrationIT {
    @TempDir Path folder;

    @Test
    void fullBuyUseEquipSwapUnequipUpgradeSellExpandAndPersistFlow() throws Exception {
        FileDataRepository repo = new FileDataRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("m3player", "secret123");
        controller.createCharacter("Warrior", "Ksatria");

        // Validasi penolakan beli: ID kosong/asing, gold kurang, level kurang
        assertThrows(IllegalArgumentException.class, () -> controller.buyItem(null));
        assertThrows(IllegalArgumentException.class, () -> controller.buyItem("  "));
        assertThrows(IllegalArgumentException.class, () -> controller.buyItem("UNKNOWN_ID"));
        assertThrows(InsufficientGoldException.class, () -> controller.buyItem("POT_HP"));

        controller.getState().getUser().getCharacter().getInventory().addGold(2500);
        controller.saveNow();
        assertThrows(IllegalArgumentException.class, () -> controller.buyItem("IRON_SWORD"));

        // Beli consumable, pakai HP/MP/XP boost (naik ke Lv 2)
        controller.buyItem("POT_HP");
        controller.buyItem("POT_MP");
        controller.buyItem("XP_BOOST");
        controller.buyItem("XP_BOOST");
        assertEquals(2500 - 30 - 30 - 60 - 60, hero(controller).getInventory().getGold());

        hero(controller).takeDamage(60);
        hero(controller).useSkill(0, dummyMonster());
        controller.saveNow();

        int hpBefore = hero(controller).getHp();
        int mpBefore = hero(controller).getMp();
        assertTrue(controller.useItem(hero(controller).getInventory().getItems().get(0)));
        assertEquals(hpBefore + 50, hero(controller).getHp());
        assertTrue(controller.useItem(hero(controller).getInventory().getItems().get(0)));
        assertEquals(Math.min(hero(controller).getMaxMp(), mpBefore + 30), hero(controller).getMp());
        assertTrue(controller.useItem(hero(controller).getInventory().getItems().get(0)));
        assertEquals(1, hero(controller).getLevel());
        assertTrue(controller.useItem(hero(controller).getInventory().getItems().get(0)));
        assertEquals(2, hero(controller).getLevel());
        assertEquals(0, hero(controller).getInventory().size());

        // Beli equipment di Lv 2, pasang, tukar saat tas penuh, tolak unequip saat penuh, jual item terpasang saat penuh
        controller.buyItem("IRON_SWORD");
        controller.buyItem("MAGE_STAFF");
        controller.buyItem("LEATHER_ARMOR");

        Equipment ironSword = (Equipment) hero(controller).getInventory().getItems().get(0);
        int baseAtk = hero(controller).getAttack();
        int baseInt = hero(controller).getIntelligence();
        int baseMaxHp = hero(controller).getMaxHp();

        controller.equip(ironSword);
        assertEquals(baseAtk + 5, hero(controller).getAttack());
        assertSame(hero(controller).getInventory().getEquipped(EquipSlot.WEAPON),
                hero(controller).getInventory().getEquipped(EquipSlot.WEAPON));
        assertEquals("IRON_SWORD", hero(controller).getInventory().getEquipped(EquipSlot.WEAPON).getId());

        Equipment leatherArmor = (Equipment) hero(controller).getInventory().getItems().get(1);
        controller.equip(leatherArmor);
        assertEquals(baseMaxHp + 30, hero(controller).getMaxHp());

        // Isi tas sampai 20/20 (saat ini ada 1 item di tas: MAGE_STAFF)
        while (!hero(controller).getInventory().isFull()) {
            hero(controller).getInventory().addItem(new Consumable("PAD_" + hero(controller).getInventory().size(),
                    "Pad", 10, EffectType.HEAL_HP, 5));
        }
        controller.saveNow();
        assertTrue(hero(controller).getInventory().isFull());

        // Beli saat penuh ditolak secara atomik
        int goldBeforeFullBuy = hero(controller).getInventory().getGold();
        assertThrows(InventoryFullException.class, () -> controller.buyItem("POT_HP"));
        assertEquals(goldBeforeFullBuy, hero(controller).getInventory().getGold());

        // Swap equipment saat tas penuh tetap berhasil (size tetap 20)
        Equipment mageStaff = (Equipment) hero(controller).getInventory().getItems().get(0);
        controller.equip(mageStaff);
        assertEquals(baseAtk, hero(controller).getAttack());
        assertEquals(baseInt + 6, hero(controller).getIntelligence());
        assertEquals("MAGE_STAFF", hero(controller).getInventory().getEquipped(EquipSlot.WEAPON).getId());
        assertEquals(20, hero(controller).getInventory().size());

        // Unequip saat penuh ditolak atomik
        assertThrows(InventoryFullException.class, () -> controller.unequip(EquipSlot.WEAPON));
        assertEquals("MAGE_STAFF", hero(controller).getInventory().getEquipped(EquipSlot.WEAPON).getId());

        // Jual item terpasang saat tas penuh berhasil (+50 Gold, stat INT kembali dasar)
        int goldBeforeSell = hero(controller).getInventory().getGold();
        int earnedEquipped = controller.sellItem(hero(controller).getInventory().getEquipped(EquipSlot.WEAPON));
        assertEquals(50, earnedEquipped);
        assertNull(hero(controller).getInventory().getEquipped(EquipSlot.WEAPON));
        assertEquals(baseInt, hero(controller).getIntelligence());
        assertEquals(goldBeforeSell + 50, hero(controller).getInventory().getGold());

        // Jual 1 filler di tas -> slot jadi 19/20, lalu unequip + equip ulang
        int earnedBag = controller.sellItem(hero(controller).getInventory().getItems().get(0));
        assertEquals(5, earnedBag);
        assertEquals(19, hero(controller).getInventory().size());

        // Upgrade armor terpasang dari +0 ke +5 -> maxHp naik +5 per level (+25 total)
        for (int lvl = 1; lvl <= Equipment.MAX_UPGRADE_LEVEL; lvl++) {
            Equipment equippedArmor = hero(controller).getInventory().getEquipped(EquipSlot.ARMOR);
            controller.upgradeEquipment(equippedArmor);
            Equipment updatedArmor = hero(controller).getInventory().getEquipped(EquipSlot.ARMOR);
            assertEquals(lvl, updatedArmor.getUpgradeLevel());
            assertEquals(baseMaxHp + 30 + (5 * lvl), hero(controller).getMaxHp());
        }
        assertThrows(IllegalStateException.class,
                () -> controller.upgradeEquipment(hero(controller).getInventory().getEquipped(EquipSlot.ARMOR)));

        // Upgrade equipment di tas (IRON_SWORD) ke +2 -> stat karakter tidak berubah sebelum dipasang
        Equipment bagSword = findEquipmentById(hero(controller).getInventory().getItems(), "IRON_SWORD");
        assertNotNull(bagSword);
        controller.upgradeEquipment(bagSword);
        bagSword = findEquipmentById(hero(controller).getInventory().getItems(), "IRON_SWORD");
        controller.upgradeEquipment(bagSword);
        bagSword = findEquipmentById(hero(controller).getInventory().getItems(), "IRON_SWORD");
        assertEquals(2, bagSword.getUpgradeLevel());
        assertEquals(7, bagSword.getBonusAtk());
        assertEquals(baseAtk, hero(controller).getAttack());

        // Perluasan tas dari 20 ke 25 lalu tolak 26
        for (int expectedCap = 21; expectedCap <= Inventory.MAX_CAPACITY; expectedCap++) {
            controller.buyBagExpansion();
            assertEquals(expectedCap, hero(controller).getInventory().getCapacity());
        }
        int goldAtMaxCap = hero(controller).getInventory().getGold();
        assertThrows(IllegalArgumentException.class, controller::buyBagExpansion);
        assertEquals(goldAtMaxCap, hero(controller).getInventory().getGold());

        // Persistensi logout -> login ulang lewat FileDataRepository + rewire()
        int finalGold = hero(controller).getInventory().getGold();
        int finalMaxHp = hero(controller).getMaxHp();
        int finalBagSize = hero(controller).getInventory().size();
        controller.logout();

        GameController reopened = new GameController(new FileDataRepository(folder));
        reopened.login("m3player", "secret123");
        Character reloadedHero = hero(reopened);
        assertEquals(finalGold, reloadedHero.getInventory().getGold());
        assertEquals(25, reloadedHero.getInventory().getCapacity());
        assertEquals(finalBagSize, reloadedHero.getInventory().size());
        assertEquals(finalMaxHp, reloadedHero.getMaxHp());
        Equipment reloadedArmor = reloadedHero.getInventory().getEquipped(EquipSlot.ARMOR);
        assertNotNull(reloadedArmor);
        assertEquals(5, reloadedArmor.getUpgradeLevel());
        assertEquals(55, reloadedArmor.getBonusHp());
        assertEquals(6, reopened.getState().getShop().getCatalog().size());
    }

    @Test
    void deepCopyExactReferencePreservesSpecificDuplicateInstanceAndNoOps() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("dupuser", "secret123");
        controller.createCharacter("Warrior", "Duplikat");
        hero(controller).gainXP(100);
        hero(controller).getInventory().addGold(1000);
        controller.saveNow();

        // Beli 2 POT_HP dan 2 IRON_SWORD
        controller.buyItem("POT_HP");
        controller.buyItem("POT_HP");
        controller.buyItem("IRON_SWORD");
        controller.buyItem("IRON_SWORD");

        // Upgrade hanya IRON_SWORD kedua (indeks 3) dua kali -> indeks 2 tetap +0
        controller.upgradeEquipment((Equipment) hero(controller).getInventory().getItems().get(3));
        controller.upgradeEquipment((Equipment) hero(controller).getInventory().getItems().get(3));
        assertEquals(0, ((Equipment) hero(controller).getInventory().getItems().get(2)).getUpgradeLevel());
        assertEquals(2, ((Equipment) hero(controller).getInventory().getItems().get(3)).getUpgradeLevel());

        // Pasang hanya IRON_SWORD kedua (+2) -> yang terpasang harus +2, yang di tas tetap +0
        int baseAtk = hero(controller).getAttack();
        controller.equip((Equipment) hero(controller).getInventory().getItems().get(3));
        Equipment equipped = hero(controller).getInventory().getEquipped(EquipSlot.WEAPON);
        assertNotNull(equipped);
        assertEquals(2, equipped.getUpgradeLevel());
        assertEquals(baseAtk + 7, hero(controller).getAttack());
        assertEquals(0, ((Equipment) hero(controller).getInventory().getItems().get(2)).getUpgradeLevel());

        // Jual IRON_SWORD +0 di tas -> tidak menyentuh yang +2 di slot WEAPON
        int earned = controller.sellItem(hero(controller).getInventory().getItems().get(2));
        assertEquals(50, earned);
        assertEquals(2, hero(controller).getInventory().getEquipped(EquipSlot.WEAPON).getUpgradeLevel());

        // Pakai POT_HP kedua (indeks 1) -> tinggal 1 POT_HP
        hero(controller).takeDamage(20);
        controller.saveNow();
        assertTrue(controller.useItem(hero(controller).getInventory().getItems().get(1)));
        assertEquals(1, hero(controller).getInventory().size());

        // No-op & validasi argumen invalid
        assertEquals(0, controller.sellItem(null));
        assertEquals(0, controller.sellItem(controller.getState().getShop().findById("POT_HP")));
        assertFalse(controller.useItem(null));
        assertFalse(controller.useItem(controller.getState().getShop().findById("POT_HP")));
        assertDoesNotThrow(() -> controller.unequip(EquipSlot.ACCESSORY));
        assertDoesNotThrow(() -> controller.equip(hero(controller).getInventory().getEquipped(EquipSlot.WEAPON)));
        assertThrows(NullPointerException.class, () -> controller.equip(null));
        assertThrows(NullPointerException.class, () -> controller.unequip(null));
        assertThrows(IllegalArgumentException.class, () -> controller.upgradeEquipment(null));
        assertThrows(IllegalArgumentException.class,
                () -> controller.upgradeEquipment((Equipment) controller.getState().getShop().findById("IRON_SWORD")));
        Equipment foreign = new Equipment("FOREIGN", "Asing", 50, EquipSlot.WEAPON, 0, 2, 0);
        assertThrows(IllegalArgumentException.class, () -> controller.equip(foreign));
        assertThrows(IllegalArgumentException.class, () -> controller.upgradeEquipment(foreign));
    }

    @Test
    void allSevenFacadeMethodsBlockedDuringUnfinishedBattle() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("battlelock", "secret123");
        controller.createCharacter("Warrior", "Petarung");
        hero(controller).getInventory().addGold(500);
        controller.saveNow();
        controller.buyItem("POT_HP");
        controller.buyItem("LEATHER_ARMOR");
        controller.equip((Equipment) hero(controller).getInventory().getItems().get(1));
        controller.buyItem("LEATHER_ARMOR");

        BossQuest boss = controller.createBossQuest("Boss Guard", "",
                LocalDate.now().plusDays(3), Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));
        controller.startBossBattle(boss.getId());

        Item pot = hero(controller).getInventory().getItems().get(0);
        Equipment bagArmor = (Equipment) hero(controller).getInventory().getItems().get(1);

        assertThrows(IllegalStateException.class, () -> controller.buyItem("POT_HP"));
        assertThrows(IllegalStateException.class, () -> controller.sellItem(pot));
        assertThrows(IllegalStateException.class, () -> controller.useItem(pot));
        assertThrows(IllegalStateException.class, () -> controller.equip(bagArmor));
        assertThrows(IllegalStateException.class, () -> controller.unequip(EquipSlot.ARMOR));
        assertThrows(IllegalStateException.class, () -> controller.upgradeEquipment(bagArmor));
        assertThrows(IllegalStateException.class, controller::buyBagExpansion);

        controller.surrenderBattle();
        assertDoesNotThrow(controller::buyBagExpansion);
        assertEquals(21, hero(controller).getInventory().getCapacity());
    }

    @Test
    void saveFailureRollsBackAllSevenFacadeMethodsAtomically() throws Exception {
        FailOnceRepository repo = new FailOnceRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("rollm3", "secret123");
        controller.createCharacter("Warrior", "Rollback");
        hero(controller).gainXP(100);
        hero(controller).getInventory().addGold(1000);
        controller.saveNow();

        controller.buyItem("POT_HP");
        controller.buyItem("IRON_SWORD");
        controller.buyItem("LEATHER_ARMOR");
        controller.equip((Equipment) hero(controller).getInventory().getItems().get(2));
        hero(controller).takeDamage(40);
        controller.saveNow();

        // 1. buyItem gagal simpan
        int gold = hero(controller).getInventory().getGold();
        int size = hero(controller).getInventory().size();
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.buyItem("POT_MP"));
        assertEquals(gold, hero(controller).getInventory().getGold());
        assertEquals(size, hero(controller).getInventory().size());

        // 2. sellItem gagal simpan
        Item pot = hero(controller).getInventory().getItems().get(0);
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.sellItem(pot));
        assertEquals(gold, hero(controller).getInventory().getGold());
        assertEquals(size, hero(controller).getInventory().size());

        // 3. useItem gagal simpan
        int hp = hero(controller).getHp();
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.useItem(pot));
        assertEquals(hp, hero(controller).getHp());
        assertEquals(size, hero(controller).getInventory().size());

        // 4. equip gagal simpan
        Equipment sword = (Equipment) hero(controller).getInventory().getItems().get(1);
        int atk = hero(controller).getAttack();
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.equip(sword));
        assertNull(hero(controller).getInventory().getEquipped(EquipSlot.WEAPON));
        assertEquals(atk, hero(controller).getAttack());

        // 5. unequip gagal simpan
        int maxHp = hero(controller).getMaxHp();
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.unequip(EquipSlot.ARMOR));
        assertNotNull(hero(controller).getInventory().getEquipped(EquipSlot.ARMOR));
        assertEquals(maxHp, hero(controller).getMaxHp());

        // 6. upgradeEquipment gagal simpan
        Equipment equippedArmor = hero(controller).getInventory().getEquipped(EquipSlot.ARMOR);
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.upgradeEquipment(equippedArmor));
        assertEquals(0, hero(controller).getInventory().getEquipped(EquipSlot.ARMOR).getUpgradeLevel());
        assertEquals(maxHp, hero(controller).getMaxHp());
        assertEquals(gold, hero(controller).getInventory().getGold());

        // 7. buyBagExpansion gagal simpan
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, controller::buyBagExpansion);
        assertEquals(20, hero(controller).getInventory().getCapacity());
        assertEquals(gold, hero(controller).getInventory().getGold());

        // Percobaan ulang berhasil bersih
        controller.buyBagExpansion();
        assertEquals(21, hero(controller).getInventory().getCapacity());
    }

    @Test
    void nullAggregateFieldsInModernSaveRewireShopAndSupportTransactions() throws Exception {
        FileDataRepository repo = new FileDataRepository(folder);
        GameController setup = new GameController(repo);
        setup.register("legacyshop", "secret123");
        setup.createCharacter("Mage", "Penyihir");
        hero(setup).getInventory().addGold(100);
        setup.saveNow();

        // Simulasi save lama M1 (shop, stats, tracker null)
        GameState legacy = repo.load("legacyshop");
        for (String fieldName : new String[] {"shop", "stats", "tracker"}) {
            Field field = GameState.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(legacy, null);
        }
        repo.save(legacy);

        GameController reopened = new GameController(repo);
        reopened.login("legacyshop", "secret123");
        assertNotNull(reopened.getState().getShop());
        assertEquals(6, reopened.getState().getShop().getCatalog().size());

        reopened.buyItem("POT_MP");
        assertEquals(70, hero(reopened).getInventory().getGold());
        assertEquals(1, hero(reopened).getInventory().size());
    }

    @Test
    void controllerEquipmentSwapPreservesHpRollbackOnSaveFailureAndWorksViaUseItem() throws Exception {
        FailOnceRepository repo = new FailOnceRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("swapctrl", "secret123");
        controller.createCharacter("Warrior", "Swapper");
        hero(controller).gainXP(100); // Lv2: maxHp 140, hp 140
        hero(controller).getInventory().addGold(1500);
        controller.saveNow();

        controller.buyItem("LEATHER_ARMOR");
        controller.buyItem("LEATHER_ARMOR");
        Equipment armorZero = (Equipment) hero(controller).getInventory().getItems().get(0);
        controller.equip(armorZero);
        hero(controller).heal(30); // 170/170
        controller.saveNow();

        for (int i = 0; i < Equipment.MAX_UPGRADE_LEVEL; i++) {
            Equipment bagArmor = (Equipment) hero(controller).getInventory().getItems().get(0);
            controller.upgradeEquipment(bagArmor);
        }

        // Swap ke +5 melalui controller.equip -> 170/195 tanpa heal
        Equipment armorPlus5 = (Equipment) hero(controller).getInventory().getItems().get(0);
        controller.equip(armorPlus5);
        assertEquals(195, hero(controller).getMaxHp());
        assertEquals(170, hero(controller).getHp());
        assertEquals(5, hero(controller).getInventory().getEquipped(EquipSlot.ARMOR).getUpgradeLevel());

        // Pulihkan penuh 195/195 lalu gagal simpan saat swap ke +0 -> sesi & disk tetap +5 (195/195)
        hero(controller).heal(25);
        controller.saveNow();
        assertEquals(195, hero(controller).getHp());

        Equipment bagArmorZero = (Equipment) hero(controller).getInventory().getItems().get(0);
        repo.failNextSave = true;
        assertThrows(UncheckedIOException.class, () -> controller.equip(bagArmorZero));
        assertEquals(195, hero(controller).getMaxHp());
        assertEquals(195, hero(controller).getHp());
        assertEquals(5, hero(controller).getInventory().getEquipped(EquipSlot.ARMOR).getUpgradeLevel());
        GameState diskAfterFail = repo.load("swapctrl");
        assertEquals(195, diskAfterFail.getUser().getCharacter().getMaxHp());
        assertEquals(195, diskAfterFail.getUser().getCharacter().getHp());
        assertEquals(5, diskAfterFail.getUser().getCharacter().getInventory().getEquipped(EquipSlot.ARMOR).getUpgradeLevel());

        // Retry swap ke +0 berhasil -> 170/170
        controller.equip((Equipment) hero(controller).getInventory().getItems().get(0));
        assertEquals(170, hero(controller).getMaxHp());
        assertEquals(170, hero(controller).getHp());
        assertEquals(0, hero(controller).getInventory().getEquipped(EquipSlot.ARMOR).getUpgradeLevel());

        // Swap kembali ke +5 melalui controller.useItem -> 170/195 tanpa heal
        Equipment bagPlus5 = (Equipment) hero(controller).getInventory().getItems().get(0);
        assertTrue(controller.useItem(bagPlus5));
        assertEquals(195, hero(controller).getMaxHp());
        assertEquals(170, hero(controller).getHp());
        assertEquals(5, hero(controller).getInventory().getEquipped(EquipSlot.ARMOR).getUpgradeLevel());

        // Logout & login ulang memverifikasi persistensi disk
        controller.logout();
        GameController reopened = new GameController(repo);
        reopened.login("swapctrl", "secret123");
        assertEquals(195, hero(reopened).getMaxHp());
        assertEquals(170, hero(reopened).getHp());
        assertEquals(5, hero(reopened).getInventory().getEquipped(EquipSlot.ARMOR).getUpgradeLevel());
        assertEquals(1, hero(reopened).getInventory().size());
        assertEquals(0, ((Equipment) hero(reopened).getInventory().getItems().get(0)).getUpgradeLevel());
    }

    @Test
    void bossRewardClaimDefersWhenBagFullThenSucceedsAfterSellingOneItem() throws Exception {
        FileDataRepository repo = new FileDataRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("bossfull", "secret123");
        controller.createCharacter("Warrior", "Pemburu");
        hero(controller).getInventory().addGold(600);
        controller.saveNow();

        BossQuest boss = controller.createBossQuest(
                "Boss Slime", "Kalahkan slime",
                LocalDate.now().plusDays(5), Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));

        for (int i = 0; i < Inventory.INITIAL_CAPACITY; i++) {
            controller.buyItem("POT_HP");
        }
        assertTrue(hero(controller).getInventory().isFull());

        BattleEngine engine = controller.startBossBattle(boss.getId());
        int turns = 0;
        while (engine.getState() == BattleState.PLAYER_TURN && turns < 50) {
            controller.battleAction(BattleAction.ATTACK, 0);
            turns++;
        }
        assertEquals(BattleState.WON, engine.getState(), "Warrior harus mengalahkan Slime dalam batas iterasi.");
        Reward expectedReward = engine.getResult().getReward();

        int goldBeforeClaim = hero(controller).getInventory().getGold();
        int xpBeforeClaim = hero(controller).getXp();
        int levelBeforeClaim = hero(controller).getLevel();
        int sizeBeforeClaim = hero(controller).getInventory().size();

        assertThrows(InventoryFullException.class, () -> controller.claimBossReward(boss.getId()));
        BossQuest afterFailedClaim = (BossQuest) controller.getQuestById(boss.getId());
        assertTrue(afterFailedClaim.hasPendingBattleReward());
        assertFalse(afterFailedClaim.isBattleRewardClaimed());
        assertEquals(goldBeforeClaim, hero(controller).getInventory().getGold());
        assertEquals(xpBeforeClaim, hero(controller).getXp());
        assertEquals(levelBeforeClaim, hero(controller).getLevel());
        assertEquals(sizeBeforeClaim, hero(controller).getInventory().size());

        // Jual satu POT_HP (+15 gold) lalu logout/login
        int earned = controller.sellItem(hero(controller).getInventory().getItems().get(0));
        assertEquals(15, earned);
        assertEquals(19, hero(controller).getInventory().size());
        controller.logout();

        GameController reopened = new GameController(repo);
        reopened.login("bossfull", "secret123");
        Reward claimed = reopened.claimBossReward(boss.getId());
        assertEquals(expectedReward, claimed);
        assertEquals(1, reopened.getStats().getBossesDefeated());

        BossQuest claimedBoss = (BossQuest) reopened.getQuestById(boss.getId());
        assertTrue(claimedBoss.isBattleRewardClaimed());
        assertFalse(claimedBoss.isAcademicDone());

        GameState disk = repo.load("bossfull");
        BossQuest diskBoss = (BossQuest) disk.getQuestManager().findById(boss.getId());
        assertTrue(diskBoss.isBattleRewardClaimed());
        assertFalse(diskBoss.isAcademicDone());
        assertEquals(1, disk.getStats().getBossesDefeated());

        assertThrows(IllegalStateException.class, () -> reopened.claimBossReward(boss.getId()));
    }

    @Test
    void battleVictorySaveFailureGuardsAllSevenItemFacadesUntilRetry() throws Exception {
        FailOnceRepository repo = new FailOnceRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("guardwin", "secret123");
        controller.createCharacter("Warrior", "Penjaga");
        hero(controller).gainXP(100);
        hero(controller).getInventory().addGold(500);
        controller.saveNow();

        controller.buyItem("POT_HP");
        controller.buyItem("LEATHER_ARMOR");
        controller.buyItem("IRON_SWORD");
        controller.equip((Equipment) hero(controller).getInventory().getItems().get(1));

        BossQuest boss = controller.createBossQuest(
                "Boss Guard", "Uji guard pending save",
                LocalDate.now().plusDays(5), Difficulty.EASY, MonsterType.SLIME, List.of("Sub 1"));
        BattleEngine engine = controller.startBossBattle(boss.getId());
        int guardTurns = 0;
        while (engine.getState() == BattleState.PLAYER_TURN && engine.getMonster().getHp() > 20 && guardTurns < 50) {
            controller.battleAction(BattleAction.ATTACK, 0);
            guardTurns++;
        }

        repo.failNextSave = true;
        boolean failedOnWin = false;
        while (engine.getState() == BattleState.PLAYER_TURN && guardTurns < 60) {
            guardTurns++;
            try {
                controller.battleAction(BattleAction.ATTACK, 0);
            } catch (UncheckedIOException expected) {
                failedOnWin = true;
                break;
            }
        }
        assertTrue(failedOnWin, "Simpan kemenangan battle harus gagal.");
        assertTrue(controller.isBattleVictorySavePending());

        Item pot = hero(controller).getInventory().getItems().get(0);
        Equipment sword = (Equipment) hero(controller).getInventory().getItems().get(1);
        Equipment equippedArmor = hero(controller).getInventory().getEquipped(EquipSlot.ARMOR);

        // Semua 7 facade (termasuk jalur no-op) ditolak sebelum retrySaveBattleResult()
        assertThrows(IllegalStateException.class, () -> controller.buyItem("POT_HP"));
        assertThrows(IllegalStateException.class, () -> controller.sellItem(pot));
        assertThrows(IllegalStateException.class, () -> controller.sellItem(null));
        assertThrows(IllegalStateException.class, () -> controller.useItem(pot));
        assertThrows(IllegalStateException.class, () -> controller.useItem(null));
        assertThrows(IllegalStateException.class, () -> controller.equip(sword));
        assertThrows(IllegalStateException.class, () -> controller.equip(equippedArmor));
        assertThrows(IllegalStateException.class, () -> controller.unequip(EquipSlot.ARMOR));
        assertThrows(IllegalStateException.class, () -> controller.unequip(EquipSlot.ACCESSORY));
        assertThrows(IllegalStateException.class, () -> controller.upgradeEquipment(sword));
        assertThrows(IllegalStateException.class, controller::buyBagExpansion);

        // Setelah retrySaveBattleResult(), aksi item kembali diizinkan
        controller.retrySaveBattleResult();
        assertFalse(controller.isBattleVictorySavePending());
        assertDoesNotThrow(controller::buyBagExpansion);
        assertEquals(21, hero(controller).getInventory().getCapacity());
    }

    private static Character hero(GameController controller) {
        return controller.getState().getUser().getCharacter();
    }

    private static Equipment findEquipmentById(List<Item> items, String id) {
        for (Item item : items) {
            if (item instanceof Equipment eq && eq.getId().equals(id)) {
                return eq;
            }
        }
        return null;
    }

    private static Monster dummyMonster() {
        return new Monster("Dummy", 200, 1) {
            @Override public int attack() { return 0; }
            @Override public int specialAbility() { return 0; }
            @Override public boolean chooseAction() { return false; }
        };
    }

    private static final class FailOnceRepository implements DataRepository {
        private final FileDataRepository delegate;
        boolean failNextSave;

        private FailOnceRepository(Path folder) {
            this.delegate = new FileDataRepository(folder);
        }

        @Override
        public void save(GameState state) throws IOException {
            if (failNextSave) {
                failNextSave = false;
                throw new IOException("Simulasi gagal simpan disk.");
            }
            delegate.save(state);
        }

        @Override
        public GameState load(String username) throws IOException {
            return delegate.load(username);
        }

        @Override
        public boolean exists(String username) {
            return delegate.exists(username);
        }
    }
}
