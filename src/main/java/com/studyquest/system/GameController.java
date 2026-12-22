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

/** Facade sesi dan akun; method modul lain ditambahkan oleh pemiliknya. */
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

    /** Konstruktor dengan sumber waktu terkendali untuk pengujian pergantian tanggal. */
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
        battleService.clearSession();
    }

    /** Gagal login atau gagal simpan rollover tidak mengganti sesi maupun battle yang sedang aktif. */
    public void login(String username, String password) {
        GameState loadedState = auth.login(username, password);
        loadedState.rewire();
        QuestFacadeService.OverduePreparation prepared = questService.prepareOverdue(loadedState, currentDate());
        state = prepared.state();
        battleService.clearSession();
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
        if (battleService.isBattleVictorySavePending()) {
            battleService.persistBattleVictoryIo();
            return;
        }
        repository.save(state);
        battleService.clearLossSavePending();
    }

    /** Gagal simpan atau battle belum tuntas mempertahankan sesi agar pengguna dapat menyelesaikannya terlebih dahulu. */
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
        battleService.requireNoUnfinishedBattle();
        LocalDate today = currentDate();
        Quest quest = QuestFactory.create(type, title, desc, deadline, difficulty, subTasks, today);
        QuestFacadeService.CreateQuestResult result = questService.persistNewQuest(state, quest);
        state = result.state();
        return result.quest();
    }

    /**
     * Membuat Boss Quest baru dengan jenis monster eksplisit dari UI S07.
     */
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

    /**
     * Memperbarui data quest yang ada dan menyimpannya (TRD §7.1).
     * Memakai kandidat state terpisah agar kegagalan simpan tidak meninggalkan mutasi di memori.
     */
    public boolean updateQuest(Quest quest) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        LocalDate today = currentDate();
        processOverdue(today);
        QuestFacadeService.UpdateQuestResult result = questService.updateQuest(state, quest, today);
        state = result.state();
        return result.updated();
    }

    /**
     * Memperbarui atribut yang dapat diedit pada quest tanpa memutasi entitas aktif sebelum simpan berhasil.
     */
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

    /**
     * Menghapus quest berdasarkan id dan menyimpannya (TRD §7.1).
     */
    public boolean deleteQuest(int id) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        processOverdue(currentDate());
        QuestFacadeService.DeleteQuestResult result = questService.deleteQuest(state, id);
        state = result.state();
        return result.removed();
    }

    /**
     * Mengubah status centang satu sub-tugas pada Weekly atau Boss Quest dan menyimpannya (TRD §7.1).
     */
    public void toggleSubTask(int questId, int index) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        processOverdue(currentDate());
        questService.toggleSubTask(state, questId, index, this::saveNow);
    }

    /**
     * Menyelesaikan quest, memberi reward, menerbitkan event, dan menyimpan state (TRD §7.1).
     * Memakai kandidat state terpisah agar kegagalan simpan memulihkan seluruh status, XP, gold, streak, dan prestasi.
     */
    public Reward completeQuest(int questId) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        LocalDate today = currentDate();
        processOverdue(today);
        QuestFacadeService.CompleteQuestResult result = questService.completeQuest(state, questId, today);
        state = result.state();
        return result.reward();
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
        if (session.getUser().getCharacter() == null || !session.getQuestManager().hasPendingOverdue(today)) {
            return 0;
        }
        battleService.requireNoUnfinishedBattle();
        QuestFacadeService.OverduePreparation prepared = questService.prepareOverdue(session, today);
        state = prepared.state();
        return prepared.processedCount();
    }

    /**
     * Memulai battle boss untuk quest tertentu (TRD §7.1).
     *
     * @param questId id quest boss nonnegatif
     * @return mesin battle yang sedang berjalan
     */
    public BattleEngine startBossBattle(int questId) {
        return battleService.startBossBattle(requireActiveCharacter(), questId);
    }

    /** True jika kemenangan battle terakhir gagal disimpan dan menunggu percobaan simpan ulang. */
    public boolean isBattleVictorySavePending() {
        return battleService.isBattleVictorySavePending();
    }

    /** True jika kekalahan atau penyerahan battle terakhir gagal disimpan dan menunggu simpan ulang. */
    public boolean isBattleLossSavePending() {
        return battleService.isBattleLossSavePending();
    }

    /** Mesin battle yang terakhir dimulai pada sesi ini (atau null jika tidak ada). */
    public BattleEngine getActiveBattle() {
        return battleService.getActiveBattle();
    }

    /** ID Boss Quest yang sedang atau terakhir dilawan pada sesi ini (-1 jika tidak ada). */
    public int getActiveQuestId() {
        return battleService.getActiveQuestId();
    }

    /** Mencoba menyimpan ulang hasil battle yang gagal tersimpan sebelumnya. */
    public void retrySaveBattleResult() {
        requireActiveCharacter();
        battleService.retrySaveBattleResult();
    }

    /**
     * Meneruskan aksi pemain ke battle yang sedang berjalan.
     *
     * @param action aksi Attack, Skill, Use Item, atau Defend
     * @param param indeks skill atau item
     */
    public void battleAction(BattleAction action, int param) {
        battleService.battleAction(action, param);
    }

    /** Menyerah pada battle yang sedang berjalan dan menyimpan HP karakter yang menjadi 1. */
    public void surrenderBattle() {
        battleService.surrenderBattle();
    }

    /**
     * Menyerah hanya bila masih ada battle yang belum selesai, untuk mempersiapkan state saat
     * penutupan jendela (O-BOSS di PRD §8). Method ini tidak menyimpan ke disk; pemanggil
     * bertanggung jawab memanggil {@link #saveNow()} satu kali setelahnya.
     */
    public void surrenderBattleIfActive() {
        battleService.surrenderBattleIfActive();
    }

    /**
     * Mengklaim reward monster satu kali. Jika tas penuh, seluruh reward ditahan dan exception
     * dilempar sebelum state berubah (O-CLAIM).
     *
     * @param questId id quest boss yang menang
     * @return reward yang diberikan
     */
    public Reward claimBossReward(int questId) {
        return battleService.claimBossReward(requireActiveCharacter(), questId);
    }

    /**
     * Membeli item dari katalog toko berdasarkan ID katalog dan menyimpan perubahan secara atomik (TRD §7.1).
     */
    public void buyItem(String itemId) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        state = inventoryService.buyItem(state, itemId);
    }

    /**
     * Menjual item milik karakter (di tas atau sedang terpasang) dengan harga 50% dan menyimpan perubahan (TRD §7.1).
     */
    public int sellItem(Item item) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        InventoryFacadeService.SellResult result = inventoryService.sellItem(state, item);
        state = result.state();
        return result.earned();
    }

    /**
     * Memakai item dari tas (consumable habis dipakai; equipment dipasang) dan menyimpan perubahan (TRD §7.1).
     */
    public boolean useItem(Item item) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        InventoryFacadeService.UseResult result = inventoryService.useItem(state, item);
        state = result.state();
        return result.used();
    }

    /**
     * Memasang equipment dari tas ke slot yang sesuai dan menyimpan perubahan secara atomik (TRD §7.1).
     */
    public void equip(Equipment equipment) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        state = inventoryService.equip(state, equipment);
    }

    /**
     * Melepas equipment dari slot ke tas dan menyimpan perubahan secara atomik (TRD §7.1).
     */
    public void unequip(EquipSlot slot) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        state = inventoryService.unequip(state, slot);
    }

    /**
     * Menempa equipment milik karakter (+1 sampai +5) dan menyimpan perubahan secara atomik (TRD §7.1).
     */
    public void upgradeEquipment(Equipment equipment) {
        requireActiveCharacter();
        battleService.requireNoUnfinishedBattle();
        state = inventoryService.upgradeEquipment(state, equipment);
    }

    /**
     * Membeli perluasan kapasitas tas (+1 slot seharga 100 gold, maks 25) dan menyimpan perubahan (TRD §7.1).
     */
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
