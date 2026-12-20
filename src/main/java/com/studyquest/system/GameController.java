package com.studyquest.system;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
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
import com.studyquest.quest.QuestStatus;
import com.studyquest.quest.Reward;
import com.studyquest.quest.WeeklyQuest;

/** Facade sesi dan akun; method modul lain ditambahkan oleh pemiliknya. */
public final class GameController {
    private final DataRepository repository;
    private final AuthService auth;
    private final Clock clock;
    private GameState state;
    private BattleEngine activeBattle;
    private int activeQuestId = -1;
    private boolean battleVictorySavePending;

    public GameController(DataRepository repository) {
        this(repository, Clock.systemDefaultZone());
    }

    /** Konstruktor dengan sumber waktu terkendali untuk pengujian pergantian tanggal. */
    public GameController(DataRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
        this.auth = new AuthService(repository);
    }

    /** Sumber waktu aktif milik controller. */
    public Clock getClock() {
        return clock;
    }

    /** Tanggal sesi saat ini berdasarkan {@link Clock} controller. */
    public LocalDate currentDate() {
        return LocalDate.now(clock);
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

    /**
     * Tidak melakukan apa pun tanpa sesi; jika kemenangan battle terakhir tertunda simpan,
     * simpan kemenangan beserta payload reward secara atomik terlebih dahulu agar HP berkurang
     * tidak pernah tersimpan tanpa status kemenangan.
     */
    public void saveNow() throws IOException {
        if (state == null) {
            return;
        }
        if (battleVictorySavePending) {
            persistBattleVictoryIo();
            return;
        }
        repository.save(state);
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
        LocalDate today = currentDate();
        Quest quest = QuestFactory.create(type, title, desc, deadline, difficulty, subTasks, today);
        return persistNewQuest(quest);
    }

    /**
     * Membuat Boss Quest baru dengan jenis monster eksplisit dari UI S07.
     */
    public BossQuest createBossQuest(String title, String desc, LocalDate deadline,
            Difficulty difficulty, MonsterType bossType, List<String> subTasks) {
        requireActiveCharacter();
        LocalDate today = currentDate();
        BossQuest bossQuest = QuestFactory.createBoss(title, desc, deadline, difficulty, bossType, subTasks, today);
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
     * Memakai kandidat state terpisah agar kegagalan simpan tidak meninggalkan mutasi di memori.
     */
    public boolean updateQuest(Quest quest) {
        requireActiveCharacter();
        requireNoUnfinishedBattle();
        LocalDate today = currentDate();
        processOverdue(today);
        GameState candidate = state.deepCopy();
        boolean updated = candidate.getQuestManager().updateQuest(quest);
        if (updated) {
            if (needsOverdueProcessing(candidate, today)) {
                candidate.getQuestManager().checkOverdue(candidate.getUser().getCharacter(), today);
            }
            try {
                repository.save(candidate);
            } catch (IOException exception) {
                throw new UncheckedIOException("Perubahan quest belum tersimpan. Coba lagi.", exception);
            }
            state = candidate;
        }
        return updated;
    }

    /**
     * Memperbarui atribut yang dapat diedit pada quest tanpa memutasi entitas aktif sebelum simpan berhasil.
     */
    public Quest updateQuest(int questId, String title, String description, LocalDate deadline,
            Difficulty difficulty, MonsterType bossType, List<String> subTasks) {
        requireActiveCharacter();
        requireNoUnfinishedBattle();
        LocalDate today = currentDate();
        processOverdue(today);
        GameState candidate = state.deepCopy();
        Quest updated = candidate.getQuestManager().updateQuestFields(
                questId, title, description, deadline, difficulty, bossType, subTasks);
        if (needsOverdueProcessing(candidate, today)) {
            candidate.getQuestManager().checkOverdue(candidate.getUser().getCharacter(), today);
        }
        try {
            repository.save(candidate);
        } catch (IOException exception) {
            throw new UncheckedIOException("Perubahan quest belum tersimpan. Coba lagi.", exception);
        }
        state = candidate;
        return updated;
    }

    /**
     * Menghapus quest berdasarkan id dan menyimpannya (TRD §7.1).
     */
    public boolean deleteQuest(int id) {
        requireActiveCharacter();
        requireNoUnfinishedBattle();
        LocalDate today = currentDate();
        processOverdue(today);
        Quest existing = state.getQuestManager().findById(id);
        if (existing instanceof BossQuest boss) {
            if (boss.hasPendingBattleReward()) {
                throw new IllegalStateException(
                        "Boss Quest tidak dapat dihapus sebelum reward battle yang tertunda diklaim.");
            }
            if (boss.isBattleRewardAmbiguous() || boss.isBattleStateInconsistent()) {
                throw new IllegalStateException(
                        "Boss Quest tidak dapat dihapus karena status klaim reward battle lama belum dapat dipastikan.");
            }
        }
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
        requireNoUnfinishedBattle();
        LocalDate today = currentDate();
        processOverdue(today);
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
     * Memakai kandidat state terpisah agar kegagalan simpan memulihkan seluruh status, XP, gold, streak, dan prestasi.
     */
    public Reward completeQuest(int questId) {
        requireActiveCharacter();
        requireNoUnfinishedBattle();
        LocalDate today = currentDate();
        processOverdue(today);
        GameState candidate = state.deepCopy();
        Character candidateCharacter = candidate.getUser().getCharacter();
        Reward reward = candidate.getQuestManager().completeQuest(questId, candidateCharacter, today);
        try {
            repository.save(candidate);
        } catch (IOException exception) {
            throw new UncheckedIOException("Penyelesaian quest belum tersimpan. Coba lagi.", exception);
        }
        state = candidate;
        return reward;
    }

    /**
     * Mengevaluasi quest overdue/failed dan menyegarkan Daily Quest menggunakan tanggal sesi (TRD §7.1).
     * Tidak menulis ke disk apabila tidak ada perubahan.
     */
    public int processOverdue() {
        return processOverdue(currentDate());
    }

    private int processOverdue(LocalDate today) {
        GameState session = requireSession();
        Character character = session.getUser().getCharacter();
        if (character == null) {
            return 0;
        }
        if (!needsOverdueProcessing(session, today)) {
            return 0;
        }
        requireNoUnfinishedBattle();
        GameState candidate = session.deepCopy();
        int processed = candidate.getQuestManager().checkOverdue(candidate.getUser().getCharacter(), today);
        try {
            repository.save(candidate);
        } catch (IOException exception) {
            throw new UncheckedIOException("Pembaruan status quest belum tersimpan.", exception);
        }
        state = candidate;
        return processed;
    }

    private static boolean needsOverdueProcessing(GameState session, LocalDate today) {
        for (Quest quest : session.getQuestManager().getAllQuests()) {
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

    /**
     * Memulai battle boss untuk quest tertentu (TRD §7.1).
     *
     * @param questId id quest boss nonnegatif
     * @return mesin battle yang sedang berjalan
     */
    public BattleEngine startBossBattle(int questId) {
        Character character = requireActiveCharacter();
        if (questId <= 0) {
            throw new IllegalArgumentException("Quest boss tidak valid.");
        }
        if (activeBattle != null && !activeBattle.getState().isFinished()) {
            throw new IllegalStateException("Selesaikan battle yang sedang berjalan terlebih dahulu.");
        }
        if (battleVictorySavePending) {
            throw new IllegalStateException("Simpan hasil kemenangan battle sebelumnya terlebih dahulu.");
        }
        Quest quest = state.getQuestManager().findById(questId);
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
        return battle;
    }

    /** True jika kemenangan battle terakhir gagal disimpan dan menunggu percobaan simpan ulang. */
    public boolean isBattleVictorySavePending() {
        return battleVictorySavePending;
    }

    /** Mesin battle yang terakhir dimulai pada sesi ini (atau null jika tidak ada). */
    public BattleEngine getActiveBattle() {
        return activeBattle;
    }

    /** ID Boss Quest yang sedang atau terakhir dilawan pada sesi ini (-1 jika tidak ada). */
    public int getActiveQuestId() {
        return activeQuestId;
    }

    /** Mencoba menyimpan ulang hasil kemenangan battle yang gagal tersimpan sebelumnya. */
    public void retrySaveBattleResult() {
        requireActiveCharacter();
        if (!battleVictorySavePending || activeBattle == null || activeBattle.getState() != BattleState.WON) {
            throw new IllegalStateException("Tidak ada hasil kemenangan battle yang menunggu disimpan.");
        }
        persistBattleVictory();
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
        if (battleVictorySavePending && activeQuestId == questId) {
            throw new IllegalStateException("Hasil kemenangan battle belum tersimpan. Simpan ulang terlebih dahulu.");
        }
        Quest found = state.getQuestManager().findById(questId);
        if (!(found instanceof BossQuest bossQuest)) {
            throw new IllegalArgumentException("Boss Quest dengan id " + questId + " tidak ditemukan.");
        }
        if (bossQuest.isBattleStateInconsistent()) {
            throw new IllegalStateException("Status reward battle tidak konsisten. Data dipertahankan tanpa pembayaran otomatis.");
        }
        if (bossQuest.isBattleRewardClaimed()) {
            throw new IllegalStateException("Reward boss sudah diklaim.");
        }
        if (bossQuest.isBattleRewardAmbiguous()) {
            throw new IllegalStateException("Status klaim reward battle lama tidak dapat dipastikan. Data dipertahankan untuk pemulihan manual.");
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
        LocalDate today = currentDate();
        try {
            character.gainXP(reward.getXp(), () ->
                    state.getStats().recordBonusXp(reward.getXp(), today, () -> {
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

    private void clearBattleSession() {
        activeBattle = null;
        activeQuestId = -1;
        battleVictorySavePending = false;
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
            persistBattleVictory();
            return;
        }
        saveAfterBattle();
    }

    private void requireNoUnfinishedBattle() {
        if (activeBattle != null && !activeBattle.getState().isFinished()) {
            throw new IllegalStateException("Selesaikan battle yang sedang berjalan terlebih dahulu.");
        }
        if (battleVictorySavePending) {
            throw new IllegalStateException("Simpan hasil kemenangan battle sebelumnya terlebih dahulu.");
        }
    }

    private void persistBattleVictory() {
        try {
            persistBattleVictoryIo();
        } catch (IOException exception) {
            throw new UncheckedIOException("Gagal menyimpan hasil kemenangan battle. Coba simpan ulang.", exception);
        }
    }

    private void persistBattleVictoryIo() throws IOException {
        if (activeBattle == null || activeBattle.getState() != BattleState.WON || activeQuestId <= 0) {
            battleVictorySavePending = false;
            return;
        }
        GameState candidate = state.deepCopy();
        candidate.getQuestManager().recordBossDefeated(
                activeQuestId, activeBattle.getResult().getReward(), currentDate());
        try {
            repository.save(candidate);
        } catch (IOException exception) {
            battleVictorySavePending = true;
            throw exception;
        }
        state = candidate;
        battleVictorySavePending = false;
    }

    private void saveAfterBattle() {
        try {
            saveNow();
        } catch (IOException exception) {
            throw new UncheckedIOException("Gagal menyimpan hasil battle.", exception);
        }
    }
}
