package com.studyquest.item;

public final class InventoryFullException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final int capacity;

    public InventoryFullException(String message) {
        super(message);
        this.capacity = -1;
    }

    public InventoryFullException(int capacity) {
        super("Inventory sudah penuh! Kapasitas maksimal: " + capacity + " item.");
        this.capacity = capacity;
    }

    public int getCapacity() {
        return this.capacity;
    }
}
