package com.studyquest.system;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Objects;
import com.studyquest.character.Character;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Inventory;
import com.studyquest.item.Item;

/** Delegasi internal GameController untuk transaksi copy-on-write Inventory dan Shop (Modul 3). */
final class InventoryFacadeService {
    record SellResult(GameState state, int earned) {}
    record UseResult(GameState state, boolean used) {}

    private final DataRepository repository;

    InventoryFacadeService(DataRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    GameState buyItem(GameState state, String itemId) {
        if (itemId == null || itemId.isBlank()) {
            throw new IllegalArgumentException("ID item wajib diisi.");
        }
        GameState candidate = state.deepCopy();
        Item catalogItem = candidate.getShop().findById(itemId);
        if (catalogItem == null) {
            throw new IllegalArgumentException("Item tidak ditemukan di katalog toko.");
        }
        candidate.getShop().buy(catalogItem, candidate.getUser().getCharacter());
        saveStateCandidate(candidate, "Pembelian item belum tersimpan. Coba lagi.");
        return candidate;
    }

    SellResult sellItem(GameState state, Item item) {
        if (item == null) {
            return new SellResult(state, 0);
        }
        Inventory currentInv = state.getUser().getCharacter().getInventory();
        boolean inBag = findBagItemIndex(currentInv, item) >= 0;
        boolean equipped = item instanceof Equipment eq && currentInv.getEquipped(eq.getSlot()) == eq;
        if (!inBag && !equipped) {
            return new SellResult(state, 0);
        }
        GameState candidate = state.deepCopy();
        Character candidateCharacter = candidate.getUser().getCharacter();
        Inventory candidateInv = candidateCharacter.getInventory();
        Item candidateItem = inBag
                ? resolveBagItem(currentInv, candidateInv, item)
                : resolveOwnedEquipment(currentInv, candidateInv, (Equipment) item);
        if (candidateItem == null) {
            return new SellResult(state, 0);
        }
        int earned = candidate.getShop().sell(candidateItem, candidateCharacter);
        saveStateCandidate(candidate, "Penjualan item belum tersimpan. Coba lagi.");
        return new SellResult(candidate, earned);
    }

    UseResult useItem(GameState state, Item item) {
        if (item == null) {
            return new UseResult(state, false);
        }
        Inventory currentInv = state.getUser().getCharacter().getInventory();
        if (findBagItemIndex(currentInv, item) < 0) {
            return new UseResult(state, false);
        }
        GameState candidate = state.deepCopy();
        Character candidateCharacter = candidate.getUser().getCharacter();
        Item candidateItem = resolveBagItem(currentInv, candidateCharacter.getInventory(), item);
        if (candidateItem == null) {
            return new UseResult(state, false);
        }
        boolean used = candidateCharacter.getInventory().useItem(candidateItem, candidateCharacter);
        if (!used) {
            return new UseResult(state, false);
        }
        saveStateCandidate(candidate, "Pemakaian item belum tersimpan. Coba lagi.");
        return new UseResult(candidate, true);
    }

    GameState equip(GameState state, Equipment equipment) {
        Objects.requireNonNull(equipment, "Equipment wajib diisi.");
        Inventory currentInv = state.getUser().getCharacter().getInventory();
        if (currentInv.getEquipped(equipment.getSlot()) == equipment && equipment.isEquipped()) {
            return state;
        }
        if (equipment.isEquipped()) {
            throw new IllegalStateException("Equipment sudah sedang terpasang.");
        }
        if (findBagItemIndex(currentInv, equipment) < 0) {
            throw new IllegalArgumentException("Equipment tidak ada di dalam inventory.");
        }
        GameState candidate = state.deepCopy();
        Character candidateCharacter = candidate.getUser().getCharacter();
        Item resolved = resolveBagItem(currentInv, candidateCharacter.getInventory(), equipment);
        if (!(resolved instanceof Equipment candidateEquipment)) {
            throw new IllegalArgumentException("Equipment tidak ada di dalam inventory.");
        }
        candidateCharacter.getInventory().equip(candidateEquipment, candidateCharacter);
        saveStateCandidate(candidate, "Pemasangan equipment belum tersimpan. Coba lagi.");
        return candidate;
    }

    GameState unequip(GameState state, EquipSlot slot) {
        Objects.requireNonNull(slot, "Slot equipment wajib diisi.");
        if (state.getUser().getCharacter().getInventory().getEquipped(slot) == null) {
            return state;
        }
        GameState candidate = state.deepCopy();
        Character candidateCharacter = candidate.getUser().getCharacter();
        candidateCharacter.getInventory().unequip(slot, candidateCharacter);
        saveStateCandidate(candidate, "Pelepasan equipment belum tersimpan. Coba lagi.");
        return candidate;
    }

    GameState upgradeEquipment(GameState state, Equipment equipment) {
        if (equipment == null) {
            throw new IllegalArgumentException("Equipment dan karakter tidak boleh null.");
        }
        for (Item template : state.getShop().getCatalog()) {
            if (template == equipment) {
                throw new IllegalArgumentException("Beli equipment terlebih dahulu sebelum di-upgrade.");
            }
        }
        Inventory currentInv = state.getUser().getCharacter().getInventory();
        GameState candidate = state.deepCopy();
        Character candidateCharacter = candidate.getUser().getCharacter();
        Equipment candidateEquipment = resolveOwnedEquipment(currentInv, candidateCharacter.getInventory(), equipment);
        if (candidateEquipment == null) {
            throw new IllegalArgumentException("Equipment tidak dimiliki oleh karakter.");
        }
        candidate.getShop().upgradeEquipment(candidateEquipment, candidateCharacter);
        saveStateCandidate(candidate, "Upgrade equipment belum tersimpan. Coba lagi.");
        return candidate;
    }

    GameState buyBagExpansion(GameState state) {
        GameState candidate = state.deepCopy();
        candidate.getShop().buyBagExpansion(candidate.getUser().getCharacter());
        saveStateCandidate(candidate, "Perluasan tas belum tersimpan. Coba lagi.");
        return candidate;
    }

    private static int findBagItemIndex(Inventory inventory, Item target) {
        List<Item> items = inventory.getItems();
        for (int index = 0; index < items.size(); index++) {
            if (items.get(index) == target) {
                return index;
            }
        }
        return -1;
    }

    private static Item resolveBagItem(Inventory sourceInv, Inventory candidateInv, Item original) {
        int index = findBagItemIndex(sourceInv, original);
        return index >= 0 ? candidateInv.getItems().get(index) : null;
    }

    private static Equipment resolveOwnedEquipment(Inventory sourceInv, Inventory candidateInv, Equipment original) {
        Item bagMatch = resolveBagItem(sourceInv, candidateInv, original);
        if (bagMatch instanceof Equipment candidateBagEquipment) {
            return candidateBagEquipment;
        }
        EquipSlot slot = original.getSlot();
        if (sourceInv.getEquipped(slot) == original) {
            return candidateInv.getEquipped(slot);
        }
        return null;
    }

    private void saveStateCandidate(GameState candidate, String failureMessage) {
        try {
            repository.save(candidate);
        } catch (IOException exception) {
            throw new UncheckedIOException(failureMessage, exception);
        }
    }
}
