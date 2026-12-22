package com.studyquest.ui.battle;

import java.util.Objects;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.Monster;
import com.studyquest.character.Character;
import com.studyquest.item.Item;

final class TurnPlayback {
    static final long WINDUP_END_MS = 160L;
    static final long STRIKE_END_MS = 340L;
    static final long HIT_END_MS = 450L;
    static final long RESPONSE_END_MS = 820L;
    static final long TOTAL_DURATION_MS = 950L;

    static final double BOSS_HIT_PROGRESS = 0.36;
    static final double RETURN_HIT_PROGRESS = 0.82;

    enum Phase {
        IDLE,
        WINDUP,
        STRIKE,
        HIT,
        RESPONSE,
        SETTLE,
        DONE
    }

    record Snapshot(
            int playerHp,
            int playerMaxHp,
            int playerMp,
            int playerMaxMp,
            int monsterHp,
            int monsterMaxHp,
            BattleState state,
            int monsterTurnCount,
            String monsterLastActionName,
            int logSize) {

        static Snapshot capture(BattleEngine engine) {
            Objects.requireNonNull(engine, "BattleEngine wajib diisi.");
            Character player = engine.getPlayer();
            Monster monster = engine.getMonster();
            return new Snapshot(
                    player.getHp(),
                    player.getMaxHp(),
                    player.getMp(),
                    player.getMaxMp(),
                    monster.getHp(),
                    monster.getMaxHp(),
                    engine.getState(),
                    monster.getTurnCount(),
                    monster.getLastActionName() == null ? "" : monster.getLastActionName(),
                    engine.getLog() != null ? engine.getLog().getEntries().size() : 0);
        }
    }

    private final BattleEngine engine;
    private final BattleAction action;
    private final String actionLabel;
    private final Item usedItem;
    private final Snapshot before;
    private final Snapshot after;
    private final boolean hasMonsterResponse;
    private final String responseName;
    private final String bossCallout;
    private final String heroCallout;
    private final boolean bossCalloutIsNumeric;
    private final boolean heroCalloutIsNumeric;

    private record Callout(String text, boolean numeric) {}

    private TurnPlayback(
            BattleEngine engine,
            BattleAction action,
            String actionLabel,
            Item usedItem,
            Snapshot before,
            Snapshot after) {
        this.engine = Objects.requireNonNull(engine, "BattleEngine wajib diisi.");
        this.action = Objects.requireNonNull(action, "BattleAction wajib diisi.");
        this.actionLabel = actionLabel == null ? action.name() : actionLabel;
        this.usedItem = usedItem;
        this.before = Objects.requireNonNull(before, "Snapshot sebelum wajib diisi.");
        this.after = Objects.requireNonNull(after, "Snapshot sesudah wajib diisi.");

        boolean won = after.state() == BattleState.WON;
        this.hasMonsterResponse = !won && after.monsterTurnCount() > before.monsterTurnCount();
        this.responseName = this.hasMonsterResponse ? after.monsterLastActionName() : "";

        boolean slimeRegen = this.hasMonsterResponse && "Regenerasi".equals(this.responseName);
        Callout boss = resolveBossCallout(action, this.actionLabel, before, after, slimeRegen);
        this.bossCallout = boss.text();
        this.bossCalloutIsNumeric = boss.numeric();

        Callout hero = resolveHeroCallout(action, usedItem, before, after,
                this.hasMonsterResponse, slimeRegen, this.responseName);
        this.heroCallout = hero.text();
        this.heroCalloutIsNumeric = hero.numeric();
    }

    private static Callout resolveBossCallout(
            BattleAction action,
            String actionLabel,
            Snapshot before,
            Snapshot after,
            boolean slimeRegen
    ) {
        if (action == BattleAction.ATTACK || action == BattleAction.SKILL) {
            if (slimeRegen) {
                return new Callout(action == BattleAction.SKILL ? actionLabel : "Serang!", false);
            }
            int monsterHpLost = before.monsterHp() - after.monsterHp();
            if (monsterHpLost > 0) {
                return new Callout("-" + monsterHpLost, true);
            }
            return new Callout(action == BattleAction.SKILL ? actionLabel : "Serang!", false);
        }
        return slimeRegen ? new Callout("Regenerasi", false) : new Callout("", false);
    }

    private static Callout resolveHeroCallout(
            BattleAction action,
            Item usedItem,
            Snapshot before,
            Snapshot after,
            boolean hasMonsterResponse,
            boolean slimeRegen,
            String responseName
    ) {
        if (hasMonsterResponse && !slimeRegen) {
            boolean ambiguous = action == BattleAction.USE_ITEM || after.state() == BattleState.LOST;
            if (ambiguous) {
                String label = after.state() == BattleState.LOST
                        ? (responseName.isEmpty() ? "Tumbang!" : responseName + "!")
                        : (responseName.isEmpty() ? "Balasan!" : responseName);
                return new Callout(label, false);
            }
            int playerHpLost = before.playerHp() - after.playerHp();
            if (playerHpLost > 0) {
                return new Callout("-" + playerHpLost, true);
            }
            return new Callout(responseName.isEmpty() ? "Bertahan" : responseName, false);
        }
        if (action == BattleAction.DEFEND) {
            return new Callout("Bertahan", false);
        }
        if (action == BattleAction.USE_ITEM) {
            return new Callout(usedItem != null ? usedItem.getName() : "Pakai Item", false);
        }
        return new Callout("", false);
    }

    static TurnPlayback create(
            BattleEngine engine,
            BattleAction action,
            String actionLabel,
            Item usedItem,
            Snapshot before,
            Snapshot after) {
        return new TurnPlayback(engine, action, actionLabel, usedItem, before, after);
    }

    BattleEngine engine() {
        return engine;
    }

    BattleAction action() {
        return action;
    }

    String actionName() {
        return action.name();
    }

    String actionLabel() {
        return actionLabel;
    }

    Item usedItem() {
        return usedItem;
    }

    Snapshot before() {
        return before;
    }

    Snapshot after() {
        return after;
    }

    boolean isWon() {
        return after.state() == BattleState.WON;
    }

    boolean isLost() {
        return after.state() == BattleState.LOST;
    }

    boolean hasMonsterResponse() {
        return hasMonsterResponse;
    }

    String responseName() {
        return responseName;
    }

    boolean isSlimeRegenerated() {
        return hasMonsterResponse && "Regenerasi".equals(responseName);
    }

    String bossCallout() {
        return bossCallout;
    }

    boolean isBossCalloutNumeric() {
        return bossCalloutIsNumeric;
    }

    String heroCallout() {
        return heroCallout;
    }

    boolean isHeroCalloutNumeric() {
        return heroCalloutIsNumeric;
    }

    long durationMs() {
        return isWon() ? HIT_END_MS : TOTAL_DURATION_MS;
    }

    boolean isComplete(double elapsedMs) {
        return elapsedMs >= durationMs();
    }

    double progressAt(double elapsedMs) {
        if (elapsedMs <= 0.0) {
            return 0.0;
        }
        return Math.min(1.0, elapsedMs / (double) TOTAL_DURATION_MS);
    }

    Phase phaseAt(double elapsedMs) {
        if (elapsedMs < 0.0) {
            return Phase.IDLE;
        }
        if (elapsedMs >= durationMs()) {
            return Phase.DONE;
        }
        if (elapsedMs < WINDUP_END_MS) {
            return Phase.WINDUP;
        }
        if (elapsedMs < STRIKE_END_MS) {
            return Phase.STRIKE;
        }
        if (elapsedMs < HIT_END_MS) {
            return Phase.HIT;
        }
        if (elapsedMs < RESPONSE_END_MS) {
            return Phase.RESPONSE;
        }
        return Phase.SETTLE;
    }

    boolean showBossCalloutAt(double elapsedMs) {
        if (bossCallout.isEmpty()) {
            return false;
        }
        double p = progressAt(elapsedMs);
        if (isSlimeRegenerated() && action != BattleAction.ATTACK && action != BattleAction.SKILL) {
            return p >= 0.52 && !isComplete(elapsedMs);
        }
        return p >= BOSS_HIT_PROGRESS && p < 0.78;
    }

    boolean showBossRegenBadgeAt(double elapsedMs) {
        return isSlimeRegenerated() && progressAt(elapsedMs) >= 0.52 && !isComplete(elapsedMs);
    }

    boolean showHeroCalloutAt(double elapsedMs) {
        if (heroCallout.isEmpty()) {
            return false;
        }
        double p = progressAt(elapsedMs);
        if (hasMonsterResponse && !isSlimeRegenerated()) {
            return p >= RETURN_HIT_PROGRESS || (isLost() && p >= 0.76);
        }
        return p >= 0.18 && p < 0.75;
    }
}
