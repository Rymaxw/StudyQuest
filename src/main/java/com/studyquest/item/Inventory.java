package com.studyquest.item;

import com.studyquest.character.Character;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Penyimpanan item, saldo gold, dan equipment aktif milik satu karakter.
 */
public final class Inventory implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final int INITIAL_CAPACITY = 20;
    public static final int MAX_CAPACITY = 25;

    private final List<Item> items;
    private final Map<EquipSlot, Equipment> equipped;
    private int gold;
    private int capacity;

    public Inventory() {
        this(INITIAL_CAPACITY);
    }

    public Inventory(int capacity) {
        if (capacity <= 0 || capacity > MAX_CAPACITY) {
            throw new IllegalArgumentException("Kapasitas inventory harus antara 1 dan " + MAX_CAPACITY + ".");
        }
        this.items = new ArrayList<>();
        this.equipped = new EnumMap<>(EquipSlot.class);
        this.gold = 0;
        this.capacity = capacity;
    }

    /**
     * Menambahkan objek item ke tas (1 objek = 1 slot).
     *
     * @param item item yang ditambahkan
     * @throws InventoryFullException jika jumlah item sudah mencapai kapasitas tas
     */
    public void addItem(Item item) {
        Objects.requireNonNull(item, "Item wajib diisi.");
        if (isFull()) {
            throw new InventoryFullException(this.capacity);
        }
        if (containsExactReference(item)
                || (item instanceof Equipment eq && this.equipped.get(eq.getSlot()) == eq)) {
            throw new IllegalArgumentException("Objek item sudah ada di tas atau sedang terpasang.");
        }
        this.items.add(item);
    }

    public boolean removeItem(Item item) {
        if (item == null) {
            return false;
        }
        for (int idx = 0; idx < this.items.size(); idx++) {
            if (this.items.get(idx) == item) {
                this.items.remove(idx);
                return true;
            }
        }
        return this.items.remove(item);
    }

    public boolean contains(Item item) {
        return item != null && this.items.contains(item);
    }

    /**
     * Memakai item dari tas pada karakter target (consumable dihapus setelah dipakai; equipment dipasang).
     *
     * @param item item di dalam tas
     * @param character karakter pemakai
     * @return true jika pemakaian berhasil
     */
    public boolean useItem(Item item, Character character) {
        Objects.requireNonNull(character, "Karakter wajib diisi.");
        if (item == null || !this.items.contains(item)) {
            return false;
        }

        Item targetItem = findOwnedInstance(item);
        if (targetItem instanceof Equipment eq) {
            if (!eq.canUse(character)) {
                return false;
            }
            equip(eq, character);
            return true;
        }

        if (targetItem instanceof Usable usable) {
            if (!usable.use(character)) {
                return false;
            }
            removeItem(targetItem);
            return true;
        }

        return false;
    }

    /**
     * Memasang equipment ke slot yang sesuai dan mengembalikan equipment lama ke tas (BSD §4.5).
     * Item yang sedang terpasang tidak berada di daftar {@code items}.
     *
     * @param equipment equipment yang akan dipasang
     * @param character karakter pemilik
     */
    public void equip(Equipment equipment, Character character) {
        Objects.requireNonNull(equipment, "Equipment wajib diisi.");
        Objects.requireNonNull(character, "Karakter wajib diisi.");
        if (!equipment.canUse(character)) {
            throw new IllegalStateException(
                    "Level karakter minimal " + equipment.getMinLevel() + " untuk memasang equipment ini.");
        }

        Equipment old = this.equipped.get(equipment.getSlot());
        if (old == equipment && equipment.isEquipped()) {
            removeExactReference(equipment);
            return;
        }
        if (equipment.isEquipped()) {
            throw new IllegalStateException("Equipment sudah sedang terpasang.");
        }

        boolean wasInBag = containsExactReference(equipment);
        if (!wasInBag && old != null && isFull()) {
            throw new InventoryFullException(this.capacity);
        }

        if (wasInBag) {
            removeExactReference(equipment);
        }
        if (old != null) {
            old.unequip(character);
            this.items.add(old);
        }

        equipment.equip(character);
        this.equipped.put(equipment.getSlot(), equipment);
    }

    /**
     * Melepas equipment dari slot dan mengembalikannya ke tas.
     *
     * @param slot slot equipment yang dilepas
     * @param character karakter pemilik
     */
    public void unequip(EquipSlot slot, Character character) {
        if (slot == null || character == null) {
            return;
        }
        Equipment eq = this.equipped.get(slot);
        if (eq == null) {
            return;
        }
        if (isFull()) {
            throw new InventoryFullException(this.capacity);
        }
        this.equipped.remove(slot);
        eq.unequip(character);
        this.items.add(eq);
    }

    boolean removeEquipped(Equipment equipment, Character character) {
        if (equipment == null || character == null) {
            return false;
        }
        if (this.equipped.get(equipment.getSlot()) != equipment) {
            return false;
        }
        this.equipped.remove(equipment.getSlot());
        equipment.unequip(character);
        return true;
    }

    public Equipment getEquipped(EquipSlot slot) {
        return slot != null ? this.equipped.get(slot) : null;
    }

    public Map<EquipSlot, Equipment> getEquipped() {
        return Collections.unmodifiableMap(this.equipped);
    }

    public List<Item> getItems() {
        return List.copyOf(this.items);
    }

    public List<Item> getItemsByType(String type) {
        if (type == null) {
            return Collections.emptyList();
        }
        List<Item> filtered = new ArrayList<>();
        for (Item item : this.items) {
            if (item.getItemType().equalsIgnoreCase(type)) {
                filtered.add(item);
            }
        }
        return List.copyOf(filtered);
    }

    /**
     * Menambahkan gold nonnegatif ke saldo.
     *
     * @param amount jumlah gold yang ditambahkan
     */
    public void addGold(int amount) {
        requireNonNegative(amount);
        this.gold = Math.addExact(this.gold, amount);
    }

    /**
     * Mengurangi saldo gold jika mencukupi; menolak tanpa perubahan jika kurang.
     *
     * @param amount jumlah gold yang dibelanjakan
     * @throws InsufficientGoldException jika saldo lebih kecil dari kebutuhan
     */
    public void spendGold(int amount) {
        requireNonNegative(amount);
        if (amount > this.gold) {
            throw new InsufficientGoldException(amount, this.gold);
        }
        this.gold -= amount;
    }

    /**
     * Memperluas kapasitas tas dengan jumlah positif, maksimal 25 slot.
     *
     * @param amount tambahan slot tas
     */
    public void expandCapacity(int amount) {
        if (amount <= 0 || (long) this.capacity + amount > MAX_CAPACITY) {
            throw new IllegalArgumentException("Kapasitas tas maksimal " + MAX_CAPACITY + " slot.");
        }
        this.capacity += amount;
    }

    public int getGold() {
        return this.gold;
    }

    public int getCapacity() {
        return this.capacity;
    }

    public boolean isFull() {
        return this.items.size() >= this.capacity;
    }

    public int size() {
        return this.items.size();
    }

    boolean ownsReference(Equipment equipment) {
        if (equipment == null) {
            return false;
        }
        return containsExactReference(equipment) || this.equipped.get(equipment.getSlot()) == equipment;
    }

    private boolean containsExactReference(Item item) {
        for (Item existing : this.items) {
            if (existing == item) {
                return true;
            }
        }
        return false;
    }

    private boolean removeExactReference(Item item) {
        for (int idx = 0; idx < this.items.size(); idx++) {
            if (this.items.get(idx) == item) {
                this.items.remove(idx);
                return true;
            }
        }
        return false;
    }

    private Item findOwnedInstance(Item query) {
        for (Item item : this.items) {
            if (item == query) {
                return item;
            }
        }
        for (Item item : this.items) {
            if (item.equals(query)) {
                return item;
            }
        }
        return query;
    }

    private static void requireNonNegative(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Jumlah tidak boleh negatif.");
        }
    }
}
