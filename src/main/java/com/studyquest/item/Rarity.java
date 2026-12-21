package com.studyquest.item;

public enum Rarity {
    COMMON("Common"),
    RARE("Rare"),
    EPIC("Epic"),
    LEGEND("Legend"),
    MYTHIC("Mythic"),
    DIVINE("Divine");

    private final String label;

    Rarity(String label) {
        this.label = label;
    }

    public String getLabel() {
        return this.label;
    }
}
