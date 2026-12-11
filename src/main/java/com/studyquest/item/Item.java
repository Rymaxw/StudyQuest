package com.studyquest.item;

import com.studyquest.character.Character;
import java.io.Serializable;
import java.util.Objects;

public abstract class Item implements Purchasable, Serializable {
    private static final long serialVersionUID = 1L;
    public static final int MIN_LEVEL_BOUND = 1;

    private final String id;
    private final String name;
    private final String description;
    private final int price;
    private final Rarity rarity;
    private final int minLevel;

    protected Item(String id, String name, int price, int minLevel) {
        this(id, name, "", price, Rarity.COMMON, minLevel);
    }

    public Item(String id, String name, String description, int price, Rarity rarity, int minLevel) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("ID item tidak boleh kosong.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Nama item tidak boleh kosong.");
        }
        if (price < 0 || minLevel < MIN_LEVEL_BOUND) {
            throw new IllegalArgumentException("Harga atau level item tidak valid.");
        }
        if (rarity == null) {
            throw new IllegalArgumentException("Rarity item tidak boleh null.");
        }

        this.id = id;
        this.name = name;
        this.description = description != null ? description : "";
        this.price = price;
        this.rarity = rarity;
        this.minLevel = minLevel;
    }

    public String getId() {
        return this.id;
    }

    public String getName() {
        return this.name;
    }

    public String getDescription() {
        return this.description;
    }

    @Override
    public int getPrice() {
        return this.price;
    }

    public Rarity getRarity() {
        return this.rarity;
    }

    public int getMinLevel() {
        return this.minLevel;
    }

    @Override
    public boolean canBePurchasedBy(Character c) {
        return c != null
                && c.getLevel() >= this.minLevel
                && c.getInventory() != null
                && c.getInventory().getGold() >= this.price;
    }

    public String getItemType() {
        return "ITEM";
    }

    @Override
    public String toString() {
        return String.format("%s [%s | %s] (%d Gold)",
                this.name, getItemType(), this.rarity.getLabel(), this.price);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        Item other = (Item) o;
        return Objects.equals(this.id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.id);
    }
}
