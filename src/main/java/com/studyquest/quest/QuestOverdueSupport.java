package com.studyquest.quest;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import com.studyquest.character.Character;
import com.studyquest.system.EventType;
import com.studyquest.system.GameEvent;

/** Helper stateless untuk evaluasi keterlambatan (overdue/failed) dan rollover Daily Quest. */
final class QuestOverdueSupport {
    private QuestOverdueSupport() {
    }

    static boolean hasPendingOverdue(List<Quest> quests, LocalDate today) {
        Objects.requireNonNull(today, "Tanggal hari ini wajib diisi.");
        for (Quest quest : quests) {
            if (quest instanceof DailyQuest) {
                if (today.isAfter(quest.getDeadline())) {
                    return true;
                }
                continue;
            }
            if (quest.getStatus() != QuestStatus.ACTIVE) {
                continue;
            }
            long daysLate = quest.getDaysLate(today);
            if (daysLate <= 0) {
                continue;
            }
            if (quest instanceof WeeklyQuest weekly) {
                if (!weekly.isOverduePenaltyApplied()
                        || (daysLate > Quest.LATE_MAX_DAYS && !weekly.isFailedPenaltyApplied())) {
                    return true;
                }
            } else if (quest instanceof BossQuest boss) {
                if (!boss.isOverduePenaltyApplied()
                        || (daysLate > Quest.LATE_MAX_DAYS && !boss.isFailedPenaltyApplied())) {
                    return true;
                }
            }
        }
        return false;
    }

    static int checkOverdue(
            List<Quest> quests,
            Character character,
            LocalDate today,
            Consumer<GameEvent> eventPublisher
    ) {
        Objects.requireNonNull(character, "Karakter wajib diisi.");
        Objects.requireNonNull(today, "Tanggal hari ini wajib diisi.");
        int processedCount = 0;

        for (Quest quest : quests) {
            if (quest instanceof DailyQuest daily) {
                daily.refreshForDate(today);
                continue;
            }
            if (quest.getStatus() != QuestStatus.ACTIVE) {
                continue;
            }
            long daysLate = quest.getDaysLate(today);
            if (daysLate <= 0) {
                continue;
            }

            boolean changed = false;
            if (applyOverdueFlagIfNeeded(quest)) {
                eventPublisher.accept(new GameEvent(EventType.QUEST_OVERDUE, 0, today, false));
                changed = true;
            }
            if (daysLate > Quest.LATE_MAX_DAYS && applyFailedPenaltyIfNeeded(quest)) {
                character.loseXP(Quest.FAILED_XP_PENALTY);
                eventPublisher.accept(new GameEvent(EventType.QUEST_FAILED, 0, today, false));
                changed = true;
            }
            if (changed) {
                processedCount++;
            }
        }
        return processedCount;
    }

    static boolean applyOverdueFlagIfNeeded(Quest quest) {
        if (quest instanceof WeeklyQuest weekly && !weekly.isOverduePenaltyApplied()) {
            weekly.markOverduePenaltyApplied();
            return true;
        }
        if (quest instanceof BossQuest boss && !boss.isOverduePenaltyApplied()) {
            boss.markOverduePenaltyApplied();
            return true;
        }
        return false;
    }

    static boolean applyFailedPenaltyIfNeeded(Quest quest) {
        if (quest instanceof WeeklyQuest weekly && !weekly.isFailedPenaltyApplied()) {
            weekly.markFailedPenaltyApplied();
            weekly.markFailed();
            return true;
        }
        if (quest instanceof BossQuest boss && !boss.isFailedPenaltyApplied()) {
            boss.markFailedPenaltyApplied();
            boss.markFailed();
            return true;
        }
        return false;
    }
}
