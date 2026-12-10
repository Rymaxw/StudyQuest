package com.studyquest.quest;

import java.io.Serializable;
import java.util.Objects;
import com.studyquest.item.Item;

/**
 * Value object untuk hadiah quest atau boss (XP, gold, dan item bonus opsional).
 */
public final class Reward implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int xp;
    private final int gold;
    private final Item bonusItem;

    public Reward(int xp, int gold) {
        this(xp, gold, null);
    }

    public Reward(int xp, int gold, Item bonusItem) {
        if (xp < 0 || gold < 0) {
            throw new IllegalArgumentException("Reward XP dan gold tidak boleh negatif.");
        }
        this.xp = xp;
        this.gold = gold;
        this.bonusItem = bonusItem;
    }

    /**
     * Mengembalikan jumlah XP pada reward ini.
     *
     * @return nilai XP nonnegatif
     */
    public int getXp() {
        return xp;
    }

    /**
     * Mengembalikan jumlah gold pada reward ini.
     *
     * @return nilai gold nonnegatif
     */
    public int getGold() {
        return gold;
    }

    /**
     * Mengembalikan item bonus pada reward ini, atau null jika tidak ada.
     *
     * @return item bonus atau null
     */
    public Item getBonusItem() {
        return bonusItem;
    }

    /**
     * Mengalikan nilai XP dan gold dengan faktor tertentu (item bonus tetap dipertahankan).
     *
     * @param factor faktor pengali nonnegatif
     * @return objek Reward baru hasil perkalian
     */
    public Reward multiply(double factor) {
        if (Double.isNaN(factor) || Double.isInfinite(factor) || Double.compare(factor, 0.0) < 0) {
            throw new IllegalArgumentException("Faktor pengali reward tidak valid.");
        }
        double scaledXp = xp * factor;
        double scaledGold = gold * factor;
        if (!Double.isFinite(scaledXp) || !Double.isFinite(scaledGold)) {
            throw new ArithmeticException("Hasil perkalian reward melebihi batas maksimum.");
        }
        int newXp = Math.toIntExact(Math.round(scaledXp));
        int newGold = Math.toIntExact(Math.round(scaledGold));
        return new Reward(newXp, newGold, bonusItem);
    }

    /**
     * Menjumlahkan reward ini dengan reward lain.
     *
     * @param other reward lain yang akan ditambahkan
     * @return objek Reward baru hasil penjumlahan
     */
    public Reward plus(Reward other) {
        Objects.requireNonNull(other, "Reward tambahan wajib diisi.");
        if (this.bonusItem != null && other.bonusItem != null) {
            throw new IllegalArgumentException("Tidak dapat menggabungkan dua reward yang sama-sama memiliki item bonus.");
        }
        int totalXp = Math.addExact(this.xp, other.xp);
        int totalGold = Math.addExact(this.gold, other.gold);
        Item combinedItem = this.bonusItem != null ? this.bonusItem : other.bonusItem;
        return new Reward(totalXp, totalGold, combinedItem);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Reward other)) {
            return false;
        }
        return xp == other.xp
                && gold == other.gold
                && Objects.equals(bonusItem, other.bonusItem);
    }

    @Override
    public int hashCode() {
        return Objects.hash(xp, gold, bonusItem);
    }

    @Override
    public String toString() {
        return "Reward{xp=" + xp + ", gold=" + gold + ", bonusItem=" + bonusItem + "}";
    }
}
