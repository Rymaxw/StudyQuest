package com.studyquest.battle;

/**
 * Jenis monster beserta stat dasar PRD §8 dan reward monster sesuai acuan BSD §9.
 * Enum otomatis Serializable sehingga aman disimpan di BossQuest.
 */
public enum MonsterType {
    SLIME("Slime", 60, 8, 30, 15),
    GOBLIN("Goblin", 100, 14, 60, 30),
    DRAGON("Dragon", 250, 25, 150, 80);

    private final String displayName;
    private final int baseHp;
    private final int baseAttack;
    private final int baseXpReward;
    private final int baseGoldReward;

    MonsterType(String displayName, int baseHp, int baseAttack, int baseXpReward, int baseGoldReward) {
        this.displayName = displayName;
        this.baseHp = baseHp;
        this.baseAttack = baseAttack;
        this.baseXpReward = baseXpReward;
        this.baseGoldReward = baseGoldReward;
    }

    public String getDisplayName() { return displayName; }
    public int getBaseHp() { return baseHp; }
    public int getBaseAttack() { return baseAttack; }
    public int getBaseXpReward() { return baseXpReward; }
    public int getBaseGoldReward() { return baseGoldReward; }
}
