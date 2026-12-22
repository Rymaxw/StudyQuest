package com.studyquest.system;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.Monster;
import com.studyquest.battle.MonsterFactory;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Character;
import com.studyquest.item.Inventory;
import com.studyquest.item.InventoryFullException;
import com.studyquest.item.Item;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Quest;
import com.studyquest.quest.Reward;

/** Delegasi internal GameController untuk sesi Boss Battle, pending-save, dan klaim reward (Modul 4 & 5). */
final class BattleFacadeService {
    private final DataRepository repository;
    private final Supplier<GameState> stateGetter;
    private final Consumer<GameState> stateSetter;
    private final Supplier<LocalDate> todayGetter;
    private final QuestFacadeService.IoSaver saveNow;

    private BattleEngine activeBattle;
    private int activeQuestId = -1;
    private boolean battleVictorySavePending;
    private boolean battleLossSavePending;

    BattleFacadeService(
            DataRepository repository,
            Supplier<GameState> stateGetter,
            Consumer<GameState> stateSetter,
            Supplier<LocalDate> todayGetter,
            QuestFacadeService.IoSaver saveNow
    ) {
        this.repository = Objects.requireNonNull(repository);
        this.stateGetter = Objects.requireNonNull(stateGetter);
        this.stateSetter = Objects.requireNonNull(stateSetter);
        this.todayGetter = Objects.requireNonNull(todayGetter);
        this.saveNow = Objects.requireNonNull(saveNow);
    }

    BattleEngine startBossBattle(Character character, int questId) {
        if (questId <= 0) {
            throw new IllegalArgumentException("Quest boss tidak valid.");
        }
        requireNoUnfinishedBattle();
        Quest quest = stateGetter.get().getQuestManager().findById(questId);
        if (quest == null) {
            throw new IllegalArgumentException("Boss Quest dengan id " + questId + " tidak ditemukan.");
        }
        if (!(quest instanceof BossQuest bossQuest)) {
            throw new IllegalArgumentException("Quest yang dipilih bukan Boss Quest.");
        }
        if (bossQuest.isBattleStateInconsistent()) {
            throw new IllegalStateException("Status battle boss tidak konsisten. Data dipertahankan tanpa perubahan.");
        }
        if (bossQuest.isBossDefeated()) {
            throw new IllegalStateException("Boss pada quest ini sudah dikalahkan.");
        }
        MonsterType type = bossQuest.getBossType();
        double progress = bossQuest.getSubTaskProgress();
        Monster monster = MonsterFactory.createWeakened(type, character.getLevel(), progress);
        BattleEngine battle = new BattleEngine();
        battle.start(character, monster);
        this.activeBattle = battle;
        this.activeQuestId = questId;
        this.battleVictorySavePending = false;
        this.battleLossSavePending = false;
        return battle;
    }

    boolean isBattleVictorySavePending() {
        return battleVictorySavePending;
    }

    boolean isBattleLossSavePending() {
        return battleLossSavePending;
    }

    BattleEngine getActiveBattle() {
        return activeBattle;
    }

    int getActiveQuestId() {
        return activeQuestId;
    }

    void retrySaveBattleResult() {
        if (battleVictorySavePending) {
            if (activeBattle == null || activeBattle.getState() != BattleState.WON) {
                throw new IllegalStateException("Tidak ada hasil kemenangan battle yang menunggu disimpan.");
            }
            persistBattleVictory();
            return;
        }
        if (battleLossSavePending) {
            if (activeBattle == null || activeBattle.getState() != BattleState.LOST) {
                throw new IllegalStateException("Tidak ada hasil kekalahan battle yang menunggu disimpan.");
            }
            try {
                saveNow.save();
            } catch (IOException exception) {
                throw new UncheckedIOException("Gagal menyimpan hasil battle. Coba simpan ulang.", exception);
            }
            return;
        }
        throw new IllegalStateException("Tidak ada hasil battle yang menunggu disimpan.");
    }

    void battleAction(BattleAction action, int param) {
        if (activeBattle == null) {
            throw new IllegalStateException("Tidak ada battle aktif.");
        }
        activeBattle.playerAction(action, param);
        finishBattleIfNeeded();
    }

    void surrenderBattle() {
        if (activeBattle == null) {
            throw new IllegalStateException("Tidak ada battle aktif.");
        }
        activeBattle.surrender();
        finishBattleIfNeeded();
    }

    void surrenderBattleIfActive() {
        if (activeBattle != null && !activeBattle.getState().isFinished()) {
            activeBattle.surrender();
            battleLossSavePending = true;
        }
    }

    Reward claimBossReward(Character character, int questId) {
        if (battleVictorySavePending && activeQuestId == questId) {
            throw new IllegalStateException("Hasil kemenangan battle belum tersimpan. Simpan ulang terlebih dahulu.");
        }
        if (battleLossSavePending) {
            throw new IllegalStateException("Hasil kekalahan battle belum tersimpan. Simpan ulang terlebih dahulu.");
        }
        GameState currentState = stateGetter.get();
        Quest found = currentState.getQuestManager().findById(questId);
        if (!(found instanceof BossQuest bossQuest)) {
            throw new IllegalArgumentException("Boss Quest dengan id " + questId + " tidak ditemukan.");
        }
        if (bossQuest.isBattleStateInconsistent()) {
            throw new IllegalStateException(
                    "Status reward battle tidak konsisten. Data dipertahankan tanpa pembayaran otomatis.");
        }
        if (bossQuest.isBattleRewardClaimed()) {
            throw new IllegalStateException("Reward boss sudah diklaim.");
        }
        if (bossQuest.isBattleRewardAmbiguous()) {
            throw new IllegalStateException(
                    "Status klaim reward battle lama tidak dapat dipastikan. Data dipertahankan untuk pemulihan manual.");
        }
        if (!bossQuest.hasPendingBattleReward()) {
            throw new IllegalStateException("Tidak ada reward boss yang menunggu diklaim.");
        }
        Reward reward = bossQuest.getPendingBattleReward();
        Inventory inventory = character.getInventory();
        Item bonusItem = reward.getBonusItem();
        if (inventory.isFull()) {
            throw new InventoryFullException(inventory.getCapacity());
        }
        Math.addExact(inventory.getGold(), reward.getGold());
        if (bonusItem != null) {
            inventory.addItem(bonusItem);
        }
        inventory.addGold(reward.getGold());
        LocalDate today = todayGetter.get();
        try {
            character.gainXP(reward.getXp(), () ->
                    currentState.getStats().recordBonusXp(reward.getXp(), today, () -> {
                        bossQuest.markBattleRewardClaimed();
                        try {
                            saveAfterBattle();
                        } catch (RuntimeException saveFailure) {
                            bossQuest.restorePendingBattleReward(reward);
                            throw saveFailure;
                        }
                    }));
        } catch (RuntimeException exception) {
            inventory.spendGold(reward.getGold());
            if (bonusItem != null) {
                inventory.removeItem(bonusItem);
            }
            throw exception;
        }
        return reward;
    }

    void clearSession() {
        activeBattle = null;
        activeQuestId = -1;
        battleVictorySavePending = false;
        battleLossSavePending = false;
    }

    void clearLossSavePending() {
        battleLossSavePending = false;
    }

    void requireNoUnfinishedBattle() {
        if (activeBattle != null && !activeBattle.getState().isFinished()) {
            throw new IllegalStateException("Selesaikan battle yang sedang berjalan terlebih dahulu.");
        }
        if (battleVictorySavePending) {
            throw new IllegalStateException("Simpan hasil kemenangan battle sebelumnya terlebih dahulu.");
        }
        if (battleLossSavePending) {
            throw new IllegalStateException("Simpan hasil kekalahan battle sebelumnya terlebih dahulu.");
        }
    }

    void persistBattleVictoryIo() throws IOException {
        if (activeBattle == null || activeBattle.getState() != BattleState.WON || activeQuestId <= 0) {
            battleVictorySavePending = false;
            return;
        }
        GameState candidate = stateGetter.get().deepCopy();
        candidate.getQuestManager().recordBossDefeated(
                activeQuestId, activeBattle.getResult().getReward(), todayGetter.get());
        try {
            repository.save(candidate);
        } catch (IOException exception) {
            battleVictorySavePending = true;
            throw exception;
        }
        stateSetter.accept(candidate);
        battleVictorySavePending = false;
    }

    private void finishBattleIfNeeded() {
        if (!activeBattle.getState().isFinished()) {
            return;
        }
        if (activeBattle.getState() == BattleState.WON) {
            persistBattleVictory();
            return;
        }
        battleLossSavePending = true;
        saveAfterBattle();
    }

    private void persistBattleVictory() {
        try {
            persistBattleVictoryIo();
        } catch (IOException exception) {
            throw new UncheckedIOException("Gagal menyimpan hasil kemenangan battle. Coba simpan ulang.", exception);
        }
    }

    private void saveAfterBattle() {
        try {
            saveNow.save();
        } catch (IOException exception) {
            throw new UncheckedIOException("Gagal menyimpan hasil battle.", exception);
        }
    }
}
