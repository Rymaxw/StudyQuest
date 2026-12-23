package com.studyquest.system;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Archer;
import com.studyquest.character.AuthService;
import com.studyquest.character.Character;
import com.studyquest.character.Mage;
import com.studyquest.character.Warrior;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Item;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Quest;
import com.studyquest.quest.QuestFactory;
import com.studyquest.quest.Reward;

public final class GameController {
    private final DataRepository repository;
    private final AuthService auth;
    private final Clock clock;
    private final QuestFacadeService questService;
    private final InventoryFacadeService inventoryService;
    private final BattleFacadeService battleService;
    private GameState state;

    public GameController(DataRepository repository) {
        this(repository, Clock.systemDefaultZone());
    }

    public GameController(DataRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
        this.auth = new AuthService(repository);
        this.questService = new QuestFacadeService(repository);
        this.inventoryService = new InventoryFacadeService(repository);
        this.battleService = new BattleFacadeService(
                repository,
                () -> this.state,
                updated -> this.state = updated,
                this::currentDate,
                this::saveNow
        );
    }

    public Clock getClock() {
        return clock;
    }

    public LocalDate currentDate() {
        return LocalDate.now(clock);
    }

    public GameState getState() {
        return state;
    }

    public List<Achievement> getAchievements() {
        return requireSession().getTracker().getAchievements();
    }

    public StudyStats getStats() {
        return requireSession().getStats();
    }

    private GameState requireSession() {
        if (state == null) {
            throw new IllegalStateException("Masuk ke akun terlebih dahulu.");
        }
        return state;
    }

    public void register(String username, String password) {
        state = auth.register(username, password);
        battleService.clearSession();
    }

    public void login(String username, String password) {
        GameState loadedState = auth.login(username, password);
        loadedState.rewire();
        QuestFacadeService.OverduePreparation prepared = questService.prepareOverdue(loadedState, currentDate());
        state = prepared.state();
        battleService.clearSession();
    }

    public void createCharacter(String jobClass, String name) {
        if (state == null) {
            throw new IllegalStateException("Masuk ke akun terlebih dahulu.");
        }
        if (state.getUser().getCharacter() != null) {
            throw new IllegalStateException("Karakter sudah dibuat.");
        }
        Character character = switch (jobClass == null ? "" : jobClass) {
            case "Warrior" -> new Warrior(name);
            case "Mage" -> new Mage(name);
            case "Archer" -> new Archer(name);
            default -> throw new IllegalArgumentException("Pilih class karakter.");
        };
        GameState candidateState = new GameState(state.getUser().withCharacter(character));
        try {
            repository.save(candidateState);
        } catch (IOException exception) {
            throw new UncheckedIOException("Karakter belum tersimpan. Coba lagi.", exception);
        }
        state = candidateState;
    }

    /** Prioritaskan simpan kemenangan battle tertunda agar HP berkurang tidak tersimpan tanpa status menang. */
    public void saveNow() throws IOException {
        if (state == null) {
            return;
        }
        if (battleService.isBattleVictorySavePending()) {
            battleService.persistBattleVictoryIo();
            return;
        }
        repository.save(state);
        battleService.clearLossSavePending();
    }

    public void logout() {
        battleService.requireNoUnfinishedBattle();
        try {
            saveNow();
        } catch (IOException exception) {
            throw new UncheckedIOException("Gagal menyimpan. Kamu belum keluar.", exception);
        }
        state = null;
        battleService.clearSession();
    }

    public List<Quest> getQuests() {
        return requireSession().getQuestManager().getAllQuests();
    }

    public Quest getQuestById(int questId) {
        return requireSession().getQuestManager().findById(questId);
    }

    public Quest createQuest(String type, String title, String desc, LocalDate deadline,
            Difficulty difficulty, List<String> subTasks) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        LocalDate today = currentDate();
        Quest quest = QuestFactory.create(type, title, desc, deadline, difficulty, subTasks, today);
        QuestFacadeService.CreateQuestResult result = questService.persistNewQuest(state, quest);
        state = result.state();
        return result.quest();
    }

    public BossQuest createBossQuest(String title, String desc, LocalDate deadline,
            Difficulty difficulty, MonsterType bossType, List<String> subTasks) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        LocalDate today = currentDate();
        BossQuest bossQuest = QuestFactory.createBoss(title, desc, deadline, difficulty, bossType, subTasks, today);
        QuestFacadeService.CreateQuestResult result = questService.persistNewQuest(state, bossQuest);
        state = result.state();
        return (BossQuest) result.quest();
    }

    public boolean updateQuest(Quest quest) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        LocalDate today = currentDate();
        processOverdue(today);
        QuestFacadeService.UpdateQuestResult result = questService.updateQuest(state, quest, today);
        state = result.state();
        return result.updated();
    }

    public Quest updateQuest(int questId, String title, String description, LocalDate deadline,
            Difficulty difficulty, MonsterType bossType, List<String> subTasks) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        LocalDate today = currentDate();
        processOverdue(today);
        QuestFacadeService.UpdateQuestFieldsResult result = questService.updateQuestFields(
                state, questId, title, description, deadline, difficulty, bossType, subTasks, today);
        state = result.state();
        return result.quest();
    }

    public boolean deleteQuest(int id) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        processOverdue(currentDate());
        QuestFacadeService.DeleteQuestResult result = questService.deleteQuest(state, id);
        state = result.state();
        return result.removed();
    }

    public void toggleSubTask(int questId, int index) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        processOverdue(currentDate());
        questService.toggleSubTask(state, questId, index, this::saveNow);
    }

    public Reward completeQuest(int questId) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        LocalDate today = currentDate();
        processOverdue(today);
        QuestFacadeService.CompleteQuestResult result = questService.completeQuest(state, questId, today);
        state = result.state();
        return result.reward();
    }

    public int processOverdue() {
        return processOverdue(currentDate());
    }

    private int processOverdue(LocalDate today) {
        GameState session = requireSession();
        if (session.getUser().getCharacter() == null || !session.getQuestManager().hasPendingOverdue(today)) {
            return 0;
        }
        battleService.requireNoUnfinishedBattle();
        QuestFacadeService.OverduePreparation prepared = questService.prepareOverdue(session, today);
        state = prepared.state();
        return prepared.processedCount();
    }

    public BattleEngine startBossBattle(int questId) {
        return battleService.startBossBattle(requireActiveCharacter(), questId);
    }

    public boolean isBattleVictorySavePending() {
        return battleService.isBattleVictorySavePending();
    }

    public boolean isBattleLossSavePending() {
        return battleService.isBattleLossSavePending();
    }

    public BattleEngine getActiveBattle() {
        return battleService.getActiveBattle();
    }

    public int getActiveQuestId() {
        return battleService.getActiveQuestId();
    }

    public void retrySaveBattleResult() {
        requireActiveCharacter();
        battleService.retrySaveBattleResult();
    }

    public void battleAction(BattleAction action, int param) {
        battleService.battleAction(action, param);
    }

    public void surrenderBattle() {
        battleService.surrenderBattle();
    }

    /** Tidak menyimpan ke disk; pemanggil wajib memanggil {@link #saveNow()} setelahnya. */
    public void surrenderBattleIfActive() {
        battleService.surrenderBattleIfActive();
    }

    public Reward claimBossReward(int questId) {
        return battleService.claimBossReward(requireActiveCharacter(), questId);
    }

    public void buyItem(String itemId) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        state = inventoryService.buyItem(state, itemId);
    }

    public int sellItem(Item item) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        InventoryFacadeService.SellResult result = inventoryService.sellItem(state, item);
        state = result.state();
        return result.earned();
    }

    public boolean useItem(Item item) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        InventoryFacadeService.UseResult result = inventoryService.useItem(state, item);
        state = result.state();
        return result.used();
    }

    public void equip(Equipment equipment) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        state = inventoryService.equip(state, equipment);
    }

    public void unequip(EquipSlot slot) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        state = inventoryService.unequip(state, slot);
    }

    public void upgradeEquipment(Equipment equipment) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        state = inventoryService.upgradeEquipment(state, equipment);
    }

    public void buyBagExpansion() {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        state = inventoryService.buyBagExpansion(state);
    }

    private Character requireActiveCharacter() {
        if (state == null) {
            throw new IllegalStateException("Masuk ke akun terlebih dahulu.");
        }
        Character character = state.getUser().getCharacter();
        if (character == null) {
            throw new IllegalStateException("Buat karakter terlebih dahulu.");
        }
        return character;
    }
}
