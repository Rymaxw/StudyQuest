package com.studyquest.item;

import com.studyquest.character.Character;
import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.Serial;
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

    private List<Item> items;
    private Map<EquipSlot, Equipment> equipped;
    private int gold;
    private int capacity;

    public Inventory() {
        this(INITIAL_CAPACITY);
    }

    public Inventory(int capacity) {
        if (capacity < INITIAL_CAPACITY || capacity > MAX_CAPACITY) {
            throw new IllegalArgumentException(
                    "Kapasitas inventory harus antara " + INITIAL_CAPACITY + " dan " + MAX_CAPACITY + ".");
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
        if (!canAddReference(item)) {
            throw new IllegalArgumentException("Objek item sudah ada di tas atau sedang terpasang.");
        }
        this.items.add(item);
    }

    public boolean removeItem(Item item) {
        if (item == null) {
            return false;
        }
        return removeExactReference(item);
    }

    public boolean contains(Item item) {
        return item != null && containsExactReference(item);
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
        if (item == null || !containsExactReference(item)) {
            return false;
        }

        if (item instanceof Equipment eq) {
            if (!eq.canUse(character) || eq.isEquipped()) {
                return false;
            }
            equip(eq, character);
            return true;
        }

        if (item instanceof Usable usable) {
            if (!usable.use(character)) {
                return false;
            }
            removeExactReference(item);
            return true;
        }

        return false;
    }

    /**
     * Memasang equipment milik tas ke slot yang sesuai dan mengembalikan equipment lama ke tas (BSD §4.5).
     * Item yang sedang terpasang tidak berada di daftar {@code items}.
     *
     * @param equipment equipment yang akan dipasang
     * @param character karakter pemilik
     */
    public void equip(Equipment equipment, Character character) {
        Objects.requireNonNull(equipment, "Equipment wajib diisi.");
        Objects.requireNonNull(character, "Karakter wajib diisi.");

        Equipment old = this.equipped.get(equipment.getSlot());
        if (old == equipment && equipment.isEquipped()) {
            return;
        }
        if (equipment.isEquipped()) {
            throw new IllegalStateException("Equipment sudah sedang terpasang.");
        }
        if (!containsExactReference(equipment)) {
            throw new IllegalArgumentException("Equipment tidak ada di dalam inventory.");
        }
        if (!equipment.canUse(character)) {
            throw new IllegalStateException(
                    "Level karakter minimal " + equipment.getMinLevel() + " untuk memasang equipment ini.");
        }

        int afterUnequipHp = character.getMaxHp();
        int afterUnequipAtk = character.getAttack();
        int afterUnequipInt = character.getIntelligence();
        if (old != null) {
            old.validateBonuses(character, -1);
            afterUnequipHp = Math.subtractExact(afterUnequipHp, old.getBonusHp());
            afterUnequipAtk = Math.subtractExact(afterUnequipAtk, old.getBonusAtk());
            afterUnequipInt = Math.subtractExact(afterUnequipInt, old.getBonusInt());
        }
        equipment.validateBonusesAgainst(afterUnequipHp, afterUnequipAtk, afterUnequipInt, 1);

        if (old != null) {
            equipment.replaceEquipped(old, character);
        } else {
            equipment.equip(character);
        }

        removeExactReference(equipment);
        if (old != null) {
            this.items.add(old);
        }
        this.equipped.put(equipment.getSlot(), equipment);
    }

    /**
     * Melepas equipment dari slot dan mengembalikannya ke tas.
     *
     * @param slot slot equipment yang dilepas
     * @param character karakter pemilik
     */
    public void unequip(EquipSlot slot, Character character) {
        Objects.requireNonNull(slot, "Slot equipment wajib diisi.");
        Objects.requireNonNull(character, "Karakter wajib diisi.");
        Equipment eq = this.equipped.get(slot);
        if (eq == null) {
            return;
        }
        if (isFull()) {
            throw new InventoryFullException(this.capacity);
        }
        eq.unequip(character);
        this.equipped.remove(slot);
        this.items.add(eq);
    }

    boolean removeEquipped(Equipment equipment, Character character) {
        if (equipment == null || character == null) {
            return false;
        }
        if (this.equipped.get(equipment.getSlot()) != equipment) {
            return false;
        }
        equipment.unequip(character);
        this.equipped.remove(equipment.getSlot());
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

    /**
     * Memeriksa apakah jumlah item di tas sudah mencapai kapasitas maksimal saat ini.
     *
     * @return true jika tas penuh
     */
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

    boolean canAddReference(Item item) {
        if (item == null || containsExactReference(item)) {
            return false;
        }
        if (item instanceof Equipment eq && (eq.isEquipped() || this.equipped.get(eq.getSlot()) == eq)) {
            return false;
        }
        return true;
    }

    boolean containsExactReference(Item item) {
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

    private static void requireNonNegative(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Jumlah tidak boleh negatif.");
        }
    }

    @Serial
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        ObjectInputStream.GetField fields = in.readFields();
        int readCapacity = fields.get("capacity", 0);
        if (readCapacity < INITIAL_CAPACITY || readCapacity > MAX_CAPACITY) {
            throw new InvalidObjectException("Kapasitas inventory tidak valid: " + readCapacity);
        }
        int readGold = fields.get("gold", -1);
        if (readGold < 0) {
            throw new InvalidObjectException("Saldo gold inventory tidak valid: " + readGold);
        }
        Object rawItems = fields.get("items", null);
        if (!(rawItems instanceof List<?> rawList)) {
            throw new InvalidObjectException("Daftar item inventory tidak valid.");
        }
        if (rawList.size() > readCapacity) {
            throw new InvalidObjectException("Jumlah item melebihi kapasitas inventory.");
        }
        List<Item> restoredItems = new ArrayList<>(rawList.size());
        for (Object element : rawList) {
            if (!(element instanceof Item item)) {
                throw new InvalidObjectException("Elemen daftar item inventory tidak valid.");
            }
            restoredItems.add(item);
        }

        EnumMap<EquipSlot, Equipment> restoredEquipped = new EnumMap<>(EquipSlot.class);
        if (!fields.defaulted("equipped")) {
            Object rawEquipped = fields.get("equipped", null);
            if (!(rawEquipped instanceof Map<?, ?> rawMap)) {
                throw new InvalidObjectException("Map equipment terpasang tidak valid.");
            }
            for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                if (!(entry.getKey() instanceof EquipSlot slot)
                        || !(entry.getValue() instanceof Equipment eq)
                        || eq.getSlot() != slot) {
                    throw new InvalidObjectException("Entri equipment terpasang tidak valid.");
                }
                restoredEquipped.put(slot, eq);
            }
        }

        this.items = restoredItems;
        this.equipped = restoredEquipped;
        this.gold = readGold;
        this.capacity = readCapacity;
    }
}
