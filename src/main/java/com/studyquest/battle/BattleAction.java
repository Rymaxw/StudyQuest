package com.studyquest.battle;

public enum BattleAction {
    ATTACK("Serang"),
    SKILL("Skill"),
    USE_ITEM("Pakai Item"),
    DEFEND("Bertahan");

    private final String label;

    BattleAction(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
