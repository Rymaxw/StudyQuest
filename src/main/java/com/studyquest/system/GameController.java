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
import com.studyquest.quest.Reward;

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

    /** Gagal login tidak mengganti sesi; evaluasi overdue menunggu integrasi Modul 2. */
    public void login(String username, String password) {
        GameState loadedState = auth.login(username, password);
        loadedState.rewire();
        state = loadedState;
        clearBattleSession();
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

    /**
     * Memulai battle boss untuk quest tertentu (TRD §7.1).
     *
     * <p>Modul 2 belum menyediakan BossQuest/QuestManager di branch ini, jadi questId
     * sementara memetakan jenis bos dan progres pelemahan 0. Ganti pemetaan ini dengan
     * {@code BossQuest.getBossType()} dan {@code getSubTaskProgress()} setelah integrasi S06.</p>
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
        MonsterType type = MonsterType.values()[Math.floorMod(questId, MonsterType.values().length)];
        Monster monster = MonsterFactory.createWeakened(type, character.getLevel(), 0.0);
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
        if (claimedBossRewards.contains(questId)) {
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
        if (activeBattle.getState() == BattleState.WON && !claimedBossRewards.contains(activeQuestId)) {
            pendingBossRewards.put(activeQuestId, activeBattle.getResult().getReward());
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
