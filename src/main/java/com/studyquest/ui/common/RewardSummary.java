package com.studyquest.ui.common;

import java.util.Objects;
import com.studyquest.character.Character;
import com.studyquest.quest.Reward;

public final class RewardSummary {
    private RewardSummary() {}

    public record Snapshot(int level, int maxHp, int attack, int intelligence, int maxMp) {
        public static Snapshot capture(Character character) {
            Objects.requireNonNull(character, "Karakter wajib tersedia sebelum transaksi reward.");
            return new Snapshot(
                    character.getLevel(),
                    character.getMaxHp(),
                    character.getAttack(),
                    character.getIntelligence(),
                    character.getMaxMp());
        }
    }

    public static String format(Snapshot before, Character after, Reward reward) {
        Objects.requireNonNull(before, "Snapshot awal wajib diisi.");
        Objects.requireNonNull(after, "Karakter sesudah reward wajib diisi.");
        Objects.requireNonNull(reward, "Reward wajib diisi.");

        StringBuilder summary = new StringBuilder();
        summary.append("+").append(reward.getXp()).append(" XP · +").append(reward.getGold()).append(" gold");
        if (reward.getBonusItem() != null) {
            summary.append(" · Item: ").append(reward.getBonusItem().getName());
        }
        int levelDelta = after.getLevel() - before.level();
        if (levelDelta > 0) {
            summary.append(" · Level ").append(before.level()).append(" → ").append(after.getLevel())
                    .append(" (+").append(levelDelta).append(")")
                    .append(" · HP maks ").append(before.maxHp()).append(" → ").append(after.getMaxHp())
                    .append(" · ATK ").append(before.attack()).append(" → ").append(after.getAttack())
                    .append(" · INT ").append(before.intelligence()).append(" → ").append(after.getIntelligence())
                    .append(" · HP/MP penuh");
        }
        return summary.toString();
    }
}
