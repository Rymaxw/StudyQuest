package com.studyquest.system;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.BattleState;
import com.studyquest.battle.Monster;
import com.studyquest.battle.MonsterFactory;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Archer;
import com.studyquest.character.AuthService;
import com.studyquest.character.Character;
import com.studyquest.character.Mage;
import com.studyquest.character.Warrior;
import com.studyquest.item.Inventory;
import com.studyquest.item.InventoryFullException;
import com.studyquest.item.Item;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.DailyQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Quest;
import com.studyquest.quest.QuestFactory;
import com.studyquest.quest.Reward;
import com.studyquest.quest.WeeklyQuest;

/** Facade sesi dan akun; method modul lain ditambahkan oleh pemiliknya. */
public final class GameController {
    private final DataRepository repository;
    private final AuthService auth;
    private GameState state;
    private BattleEngine activeBattle;
    private int activeQuestId = -1;
    private final Map<Integer, Reward> pendingBossRewards = new HashMap<>();
    private final Set<Integer> claimedBossRewards = new HashSet<>();

    public GameController(DataRepository repository) {
        this.repository = Objects.requireNonNull(repository);
        this.auth = new AuthService(repository);
    }

    /** Sesi aktif atau null sebelum login; UI hanya membaca lewat getter. */
    public GameState getState() {
        return state;
    }

    /** Daftar lengkap pencapaian akun aktif, termasuk yang masih terkunci di S11. */
    public List<Achievement> getAchievements() {
        return requireSession().getTracker().getAchievements();
    }

    /** Statistik akun aktif untuk ringkasan markas dan grafik belajar S12. */
    public StudyStats getStats() {
        return requireSession().getStats();
    }

    private GameState requireSession() {
        if (state == null) {
            throw new IllegalStateException("Masuk ke akun terlebih dahulu.");
        }
        return state;
    }

    /** Publikasikan sesi hanya setelah registrasi tersimpan. */
    public void register(String username, String password) {
        state = auth.register(username, password);
        clearBattleSession();
    }

    /** Gagal login tidak mengganti sesi; mengevaluasi overdue quest saat masuk. */
    public void login(String username, String password) {
        GameState loadedState = auth.login(username, password);
        loadedState.rewire();
        state = loadedState;
        clearBattleSession();
        processOverdue();
    }

    /** Karakter hanya dibuat sekali; simpan kandidat dahulu untuk mencegah perubahan parsial. */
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

    /** Tidak melakukan apa pun tanpa sesi; error disk diteruskan ke UI. */
    public void saveNow() throws IOException {
        if (state != null) {
            repository.save(state);
        }
    }

    /** Gagal simpan mempertahankan sesi agar pengguna dapat mencoba lagi. */
    public void logout() {
        try {
            saveNow();
        } catch (IOException exception) {
            throw new UncheckedIOException("Gagal menyimpan. Kamu belum keluar.", exception);
        }
        state = null;
        clearBattleSession();
    }

    /** Daftar seluruh quest akun aktif (hanya baca untuk UI S05). */
    public List<Quest> getQuests() {
        return requireSession().getQuestManager().getAllQuests();
    }

    /** Mencari satu quest milik akun aktif berdasarkan id (atau null jika tidak ada). */
    public Quest getQuestById(int questId) {
        return requireSession().getQuestManager().findById(questId);
    }

    /**
     * Membuat quest baru dan langsung menyimpannya ke data akun (TRD §7.1).
     */
    public Quest createQuest(String type, String title, String desc, LocalDate deadline,
            Difficulty difficulty, List<String> subTasks) {
        requireActiveCharacter();
        Quest quest = QuestFactory.create(type, title, desc, deadline, difficulty, subTasks);
        return persistNewQuest(quest);
    }

    /**
     * Membuat Boss Quest baru dengan jenis monster eksplisit dari UI S07.
     */
    public BossQuest createBossQuest(String title, String desc, LocalDate deadline,
            Difficulty difficulty, MonsterType bossType, List<String> subTasks) {
        requireActiveCharacter();
        BossQuest bossQuest = QuestFactory.createBoss(title, desc, deadline, difficulty, bossType, subTasks);
        persistNewQuest(bossQuest);
        return bossQuest;
    }

    private Quest persistNewQuest(Quest quest) {
        state.getQuestManager().addQuest(quest);
        try {
            saveNow();
        } catch (IOException exception) {
            state.getQuestManager().removeQuest(quest.getId());
            throw new UncheckedIOException("Quest belum tersimpan. Coba lagi.", exception);
        }
        return quest;
    }

    /**
     * Memperbarui data quest yang ada dan menyimpannya (TRD §7.1).
     */
    public boolean updateQuest(Quest quest) {
        requireActiveCharacter();
        boolean updated = state.getQuestManager().updateQuest(quest);
        if (updated) {
            try {
                saveNow();
            } catch (IOException exception) {
                throw new UncheckedIOException("Perubahan quest belum tersimpan. Coba lagi.", exception);
            }
        }
        return updated;
    }

    /**
     * Menghapus quest berdasarkan id dan menyimpannya (TRD §7.1).
     */
    public boolean deleteQuest(int id) {
        requireActiveCharacter();
        Quest existing = state.getQuestManager().findById(id);
        boolean removed = state.getQuestManager().removeQuest(id);
        if (removed) {
            try {
                saveNow();
            } catch (IOException exception) {
                if (existing != null) {
                    state.getQuestManager().addQuest(existing);
                }
                throw new UncheckedIOException("Penghapusan quest belum tersimpan. Coba lagi.", exception);
            }
        }
        return removed;
    }

    /**
     * Mengubah status centang satu sub-tugas pada Weekly atau Boss Quest dan menyimpannya (TRD §7.1).
     */
    public void toggleSubTask(int questId, int index) {
        requireActiveCharacter();
        Quest quest = state.getQuestManager().findById(questId);
        if (quest instanceof WeeklyQuest weekly) {
            weekly.toggleSubTask(index);
            saveSubTaskToggleOrRollback(() -> weekly.toggleSubTask(index));
        } else if (quest instanceof BossQuest boss) {
            boss.toggleSubTask(index);
            saveSubTaskToggleOrRollback(() -> boss.toggleSubTask(index));
        } else if (quest == null) {
            throw new IllegalArgumentException("Quest dengan id " + questId + " tidak ditemukan.");
        } else {
            throw new IllegalArgumentException("Quest ini tidak memiliki sub-tugas.");
        }
    }

    private void saveSubTaskToggleOrRollback(Runnable rollback) {
        try {
            saveNow();
        } catch (IOException exception) {
            rollback.run();
            throw new UncheckedIOException("Perubahan sub-tugas belum tersimpan. Coba lagi.", exception);
        }
    }

    /**
     * Menyelesaikan quest, memberi reward, menerbitkan event, dan menyimpan state (TRD §7.1).
     */
    public Reward completeQuest(int questId) {
        Character character = requireActiveCharacter();
        Reward reward = state.getQuestManager().completeQuest(questId, character);
        try {
            saveNow();
        } catch (IOException exception) {
            throw new UncheckedIOException("Penyelesaian quest belum tersimpan. Coba lagi.", exception);
        }
        return reward;
    }

    /**
     * Mengevaluasi quest overdue/failed saat login dan menyegarkan Daily Quest (TRD §7.1).
     */
    public int processOverdue() {
        GameState session = requireSession();
        Character character = session.getUser().getCharacter();
        if (character == null) {
            return 0;
        }
        LocalDate today = LocalDate.now();
        boolean dailyNeedRefresh = hasDailyNeedingRefresh(session, today);
        int processed = session.getQuestManager().checkOverdue(character, today);
        if (processed > 0 || dailyNeedRefresh) {
            try {
                saveNow();
            } catch (IOException exception) {
                throw new UncheckedIOException("Pembaruan status quest belum tersimpan.", exception);
            }
        }
        return processed;
    }

    private static boolean hasDailyNeedingRefresh(GameState session, LocalDate today) {
        for (Quest quest : session.getQuestManager().getAllQuests()) {
            if (quest instanceof DailyQuest && today.isAfter(quest.getDeadline())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Memulai battle boss untuk quest tertentu (TRD §7.1).
     *
     * @param questId id quest boss nonnegatif
     * @return mesin battle yang sedang berjalan
     */
    public BattleEngine startBossBattle(int questId) {
        Character character = requireActiveCharacter();
        if (questId < 0) {
            throw new IllegalArgumentException("Quest boss tidak valid.");
        }
        if (activeBattle != null && !activeBattle.getState().isFinished()) {
            throw new IllegalStateException("Selesaikan battle yang sedang berjalan terlebih dahulu.");
        }
        MonsterType type;
        double progress;
        Quest quest = state.getQuestManager().findById(questId);
        if (quest != null) {
            if (!(quest instanceof BossQuest bossQuest)) {
                throw new IllegalArgumentException("Quest yang dipilih bukan Boss Quest.");
            }
            if (bossQuest.isBossDefeated()) {
                throw new IllegalStateException("Boss pada quest ini sudah dikalahkan.");
            }
            type = bossQuest.getBossType();
            progress = bossQuest.getSubTaskProgress();
        } else {
            type = MonsterType.values()[Math.floorMod(questId, MonsterType.values().length)];
            progress = 0.0;
        }
        Monster monster = MonsterFactory.createWeakened(type, character.getLevel(), progress);
        BattleEngine battle = new BattleEngine();
        battle.start(character, monster);
        this.activeBattle = battle;
        this.activeQuestId = questId;
        return battle;
    }

    /**
     * Meneruskan aksi pemain ke battle yang sedang berjalan.
     *
     * @param action aksi Attack, Skill, Use Item, atau Defend
     * @param param indeks skill atau item
     */
    public void battleAction(BattleAction action, int param) {
        if (activeBattle == null) {
            throw new IllegalStateException("Tidak ada battle aktif.");
        }
        activeBattle.playerAction(action, param);
        finishBattleIfNeeded();
    }

    /** Menyerah pada battle yang sedang berjalan dan menyimpan HP karakter yang menjadi 1. */
    public void surrenderBattle() {
        if (activeBattle == null) {
            throw new IllegalStateException("Tidak ada battle aktif.");
        }
        activeBattle.surrender();
        finishBattleIfNeeded();
    }

    /**
     * Menyerah hanya bila masih ada battle yang belum selesai, untuk mempersiapkan state saat
     * penutupan jendela (O-BOSS di PRD §8). Method ini tidak menyimpan ke disk; pemanggil
     * bertanggung jawab memanggil {@link #saveNow()} satu kali setelahnya.
     */
    public void surrenderBattleIfActive() {
        if (activeBattle != null && !activeBattle.getState().isFinished()) {
            activeBattle.surrender();
        }
    }

    /**
     * Mengklaim reward monster satu kali. Jika tas penuh, seluruh reward ditahan dan exception
     * dilempar sebelum state berubah (O-CLAIM).
     *
     * @param questId id quest boss yang menang
     * @return reward yang diberikan
     */
    public Reward claimBossReward(int questId) {
        Character character = requireActiveCharacter();
        Quest found = state.getQuestManager().findById(questId);
        BossQuest bossQuest = found instanceof BossQuest bq ? bq : null;
        if ((bossQuest != null && bossQuest.isBattleRewardClaimed()) || claimedBossRewards.contains(questId)) {
            throw new IllegalStateException("Reward boss sudah diklaim.");
        }
        Reward reward = pendingBossRewards.get(questId);
        if (reward == null) {
            throw new IllegalStateException("Tidak ada reward boss yang menunggu diklaim.");
        }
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
        try {
            character.gainXP(reward.getXp(), () ->
                    state.getStats().recordBonusXp(reward.getXp(), LocalDate.now(), this::saveAfterBattle));
        } catch (RuntimeException exception) {
            inventory.spendGold(reward.getGold());
            if (bonusItem != null) {
                inventory.removeItem(bonusItem);
            }
            throw exception;
        }
        if (bossQuest != null && !bossQuest.isBattleRewardClaimed()) {
            bossQuest.markBattleRewardClaimed();
            saveAfterBattle();
        }
        pendingBossRewards.remove(questId);
        claimedBossRewards.add(questId);
        return reward;
    }

    private void clearBattleSession() {
        activeBattle = null;
        activeQuestId = -1;
        pendingBossRewards.clear();
        claimedBossRewards.clear();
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

    private void finishBattleIfNeeded() {
        if (!activeBattle.getState().isFinished()) {
            return;
        }
        if (activeBattle.getState() == BattleState.WON) {
            if (state.getQuestManager().findById(activeQuestId) instanceof BossQuest) {
                state.getQuestManager().recordBossDefeated(activeQuestId);
            }
            if (!claimedBossRewards.contains(activeQuestId)) {
                pendingBossRewards.put(activeQuestId, activeBattle.getResult().getReward());
            }
        }
        saveAfterBattle();
    }

    private void saveAfterBattle() {
        try {
            saveNow();
        } catch (IOException exception) {
            throw new UncheckedIOException("Gagal menyimpan hasil battle.", exception);
        }
    }
}
