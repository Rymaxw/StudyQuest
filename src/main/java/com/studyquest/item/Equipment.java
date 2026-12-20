package com.studyquest.item;

import com.studyquest.character.Character;
import com.studyquest.character.StatType;
import java.util.ArrayList;
import java.util.List;

public class Equipment extends Item implements Usable {
    private static final long serialVersionUID = 1L;
    public static final int MAX_UPGRADE_LEVEL = 5;
    public static final int UPGRADE_BASE_COST = 50;
    public static final int UPGRADE_HP_STEP = 5;
    public static final int UPGRADE_STAT_STEP = 1;

    private final EquipSlot slot;
    private int bonusHp;
    private int bonusAtk;
    private int bonusInt;
    private int upgradeLevel;
    private boolean equipped;

    public Equipment(String id, String name, int price, EquipSlot slot, int hp, int atk, int intl) {
        this(id, name, buildDefaultDescription(slot, hp, atk, intl),
                price, Rarity.COMMON, MIN_LEVEL_BOUND, slot, hp, atk, intl);
    }

    public Equipment(String id, String name, String description, int price, Rarity rarity, int minLevel,
                     EquipSlot slot, int hp, int atk, int intl) {
        super(id, name, description, price, rarity, minLevel);
        if (slot == null) {
            throw new IllegalArgumentException("EquipSlot tidak boleh null.");
        }
        if (hp < 0 || atk < 0 || intl < 0) {
            throw new IllegalArgumentException("Bonus stat equipment tidak boleh negatif.");
        }
        this.slot = slot;
        this.bonusHp = hp;
        this.bonusAtk = atk;
        this.bonusInt = intl;
        this.upgradeLevel = 0;
        this.equipped = false;
    }

    private static String buildDefaultDescription(EquipSlot slot, int hp, int atk, int intl) {
        List<String> parts = new ArrayList<>();
        if (hp != 0) {
            parts.add("+" + hp + " HP");
        }
        if (atk != 0) {
            parts.add("+" + atk + " ATK");
        }
        if (intl != 0) {
            parts.add("+" + intl + " INT");
        }
        String prefix = slot != null ? slot.getLabel() : "Equipment";
        return parts.isEmpty() ? prefix : prefix + " (" + String.join(", ", parts) + ")";
    }

    @Override
    public boolean canUse(Character target) {
        return target != null && target.getLevel() >= getMinLevel();
    }

    /**
     * Memasang equipment pada karakter (melalui Inventory jika tersedia).
     *
     * @param target karakter yang akan memakai equipment
     * @return true jika equipment berhasil dipasang
     */
    @Override
    public boolean use(Character target) {
        if (!canUse(target) || this.equipped || target.getInventory() == null) {
            return false;
        }
        Inventory inv = target.getInventory();
        if (!inv.containsExactReference(this)) {
            return false;
        }
        inv.equip(this, target);
        return true;
    }

    void equip(Character c) {
        if (c != null && !this.equipped) {
            applyBonuses(c, 1);
            this.equipped = true;
        }
    }

    void unequip(Character c) {
        if (c != null && this.equipped) {
            applyBonuses(c, -1);
            this.equipped = false;
        }
    }

    void replaceEquipped(Equipment old, Character c) {
        if (old == null || c == null) {
            throw new IllegalArgumentException("Equipment lama dan karakter wajib diisi.");
        }
        if (!old.equipped || this.equipped || old.slot != this.slot) {
            throw new IllegalStateException("Status pemasangan equipment tidak valid untuk pertukaran.");
        }
        int deltaHp = Math.subtractExact(this.bonusHp, old.bonusHp);
        int deltaAtk = Math.subtractExact(this.bonusAtk, old.bonusAtk);
        int deltaInt = Math.subtractExact(this.bonusInt, old.bonusInt);

        if (Math.addExact(c.getMaxHp(), deltaHp) < 1) {
            throw new IllegalArgumentException("Stat HP tidak boleh di bawah batas minimum.");
        }
        if (Math.addExact(c.getAttack(), deltaAtk) < 0) {
            throw new IllegalArgumentException("Stat ATK tidak boleh di bawah batas minimum.");
        }
        if (Math.addExact(c.getIntelligence(), deltaInt) < 0) {
            throw new IllegalArgumentException("Stat INT tidak boleh di bawah batas minimum.");
        }

        if (deltaHp != 0) {
            c.modifyStat(StatType.HP, deltaHp);
        }
        if (deltaAtk != 0) {
            c.modifyStat(StatType.ATK, deltaAtk);
        }
        if (deltaInt != 0) {
            c.modifyStat(StatType.INT, deltaInt);
        }
        old.equipped = false;
        this.equipped = true;
    }

    /**
     * Menaikkan level tempa equipment sebesar 1 (maksimal +5).
     * Bonus ATK/INT yang tidak nol bertambah +1 dan bonus HP yang tidak nol bertambah +5.
     */
    public void upgrade() {
        if (!canUpgrade()) {
            throw new IllegalStateException("Equipment sudah mencapai level upgrade maksimal (+" + MAX_UPGRADE_LEVEL + ").");
        }
        int nextHp = this.bonusHp > 0 ? Math.addExact(this.bonusHp, UPGRADE_HP_STEP) : this.bonusHp;
        int nextAtk = this.bonusAtk > 0 ? Math.addExact(this.bonusAtk, UPGRADE_STAT_STEP) : this.bonusAtk;
        int nextInt = this.bonusInt > 0 ? Math.addExact(this.bonusInt, UPGRADE_STAT_STEP) : this.bonusInt;
        this.bonusHp = nextHp;
        this.bonusAtk = nextAtk;
        this.bonusInt = nextInt;
        this.upgradeLevel++;
    }

    /**
     * Menghitung biaya gold untuk upgrade level berikutnya: 50 x (upgradeLevel + 1).
     *
     * @return biaya upgrade dalam gold
     */
    public int getUpgradeCost() {
        return Math.multiplyExact(UPGRADE_BASE_COST, this.upgradeLevel + 1);
    }

    public boolean canUpgrade() {
        return this.upgradeLevel < MAX_UPGRADE_LEVEL;
    }

    public boolean isEquipped() {
        return this.equipped;
    }

    public EquipSlot getSlot() {
        return this.slot;
    }

    public int getBonusHp() {
        return this.bonusHp;
    }

    public int getBonusAtk() {
        return this.bonusAtk;
    }

    public int getBonusInt() {
        return this.bonusInt;
    }

    public int getUpgradeLevel() {
        return this.upgradeLevel;
    }

    @Override
    public String getItemType() {
        return "EQUIPMENT";
    }

    void validateBonuses(Character c, int sign) {
        validateBonusesAgainst(c.getMaxHp(), c.getAttack(), c.getIntelligence(), sign);
    }

    void validateBonusesAgainst(int baseMaxHp, int baseAtk, int baseInt, int sign) {
        if (this.bonusHp != 0 && Math.addExact(baseMaxHp, sign * this.bonusHp) < 1) {
            throw new IllegalArgumentException("Stat HP tidak boleh di bawah batas minimum.");
        }
        if (this.bonusAtk != 0 && Math.addExact(baseAtk, sign * this.bonusAtk) < 0) {
            throw new IllegalArgumentException("Stat ATK tidak boleh di bawah batas minimum.");
        }
        if (this.bonusInt != 0 && Math.addExact(baseInt, sign * this.bonusInt) < 0) {
            throw new IllegalArgumentException("Stat INT tidak boleh di bawah batas minimum.");
        }
    }

    private void applyBonuses(Character c, int sign) {
        validateBonuses(c, sign);
        if (this.bonusHp != 0) {
            c.modifyStat(StatType.HP, sign * this.bonusHp);
        }
        if (this.bonusAtk != 0) {
            c.modifyStat(StatType.ATK, sign * this.bonusAtk);
        }
        if (this.bonusInt != 0) {
            c.modifyStat(StatType.INT, sign * this.bonusInt);
        }
    }
}
