package com.studyquest.quest;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Character;
import com.studyquest.item.Item;
import com.studyquest.system.EventType;
import com.studyquest.system.GameEvent;
import com.studyquest.system.GameEventListener;

/**
 * Pengelola daftar quest, pemrosesan keterlambatan, pemberian reward, dan penerbit GameEvent.
 */
public class QuestManager implements Serializable {
    private static final long serialVersionUID = 1L;

    private final List<Quest> quests = new ArrayList<>();
    private int nextId = 1;
    private transient List<GameEventListener> listeners = new ArrayList<>();

    public Quest addQuest(Quest quest) {
        Objects.requireNonNull(quest, "Quest wajib diisi.");
        if (quest.getId() == 0) {
            quest.assignId(nextId);
            nextId++;
        } else {
            if (findById(quest.getId()) != null) {
                throw new IllegalArgumentException("ID quest sudah ada: " + quest.getId());
            }
            if (quest.getId() >= nextId) {
                nextId = quest.getId() + 1;
            }
        }
        quests.add(quest);
        return quest;
    }

    public boolean updateQuest(Quest updatedQuest) {
        Objects.requireNonNull(updatedQuest, "Quest wajib diisi.");
        Quest existing = findById(updatedQuest.getId());
        if (existing == null) {
            throw new IllegalArgumentException("Quest dengan id " + updatedQuest.getId() + " tidak ditemukan.");
        }
        if (!existing.getClass().equals(updatedQuest.getClass())) {
            throw new IllegalArgumentException("Jenis quest tidak dapat diubah.");
        }
        MonsterType bossType = updatedQuest instanceof BossQuest boss ? boss.getBossType() : null;
        List<String> subTasks = null;
        if (updatedQuest instanceof WeeklyQuest weekly) {
            subTasks = weekly.getSubTasks();
        } else if (updatedQuest instanceof BossQuest boss) {
            subTasks = boss.getSubTasks();
        }
        updateQuestFields(
                existing.getId(),
                updatedQuest.getTitle(),
                updatedQuest.getDescription(),
                updatedQuest.getDeadline(),
                updatedQuest.getDifficulty(),
                bossType,
                subTasks);
        return true;
    }

    /**
     * Memperbarui hanya atribut yang boleh diedit pada entitas quest milik akun aktif
     * tanpa mengganti objek tersimpan maupun menghapus riwayat status, penalti, atau reward battle.
     */
    public Quest updateQuestFields(int questId, String title, String description, LocalDate deadline,
            Difficulty difficulty, MonsterType bossType, List<String> subTasks) {
        Quest existing = findById(questId);
        if (existing == null) {
            throw new IllegalArgumentException("Quest dengan id " + questId + " tidak ditemukan.");
        }
        if (existing.getStatus() != QuestStatus.ACTIVE) {
            throw new IllegalStateException("Quest yang sudah selesai atau gagal tidak dapat diubah.");
        }
        if (title == null || title.strip().isEmpty() || title.strip().length() > Quest.MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("Judul quest harus 1 sampai 100 karakter.");
        }
        Objects.requireNonNull(difficulty, "Tingkat kesulitan wajib diisi.");

        if (!(existing instanceof DailyQuest)) {
            Objects.requireNonNull(deadline, "Deadline quest wajib diisi.");
            if (deadline.isBefore(existing.getCreatedAt())) {
                throw new IllegalArgumentException("Deadline tidak boleh sebelum tanggal pembuatan.");
            }
            if (subTasks == null || subTasks.isEmpty()) {
                throw new IllegalArgumentException("Minimal harus ada 1 sub-tugas.");
            }
            for (String task : subTasks) {
                if (task == null || task.strip().isEmpty()) {
                    throw new IllegalArgumentException("Nama sub-tugas tidak boleh kosong.");
                }
            }
        }
        if (existing instanceof BossQuest existingBoss) {
            MonsterType targetBossType = bossType != null ? bossType : existingBoss.getBossType();
            if (existingBoss.isBossDefeated() && targetBossType != existingBoss.getBossType()) {
                throw new IllegalStateException("Jenis boss tidak dapat diubah setelah boss dikalahkan.");
            }
        }

        existing.setTitle(title);
        existing.setDescription(description);
        existing.setDifficulty(difficulty);
        if (!(existing instanceof DailyQuest)) {
            existing.setDeadline(deadline);
        }
        if (existing instanceof WeeklyQuest weekly) {
            weekly.setSubTasks(subTasks);
        } else if (existing instanceof BossQuest boss) {
            boss.setSubTasks(subTasks);
            if (!boss.isBossDefeated() && bossType != null) {
                boss.setBossType(bossType);
            }
        }
        return existing;
    }

    public boolean removeQuest(int id) {
        for (int i = 0; i < quests.size(); i++) {
            if (quests.get(i).getId() == id) {
                quests.remove(i);
                return true;
            }
        }
        return false;
    }

    public Quest findById(int id) {
        for (Quest quest : quests) {
            if (quest.getId() == id) {
                return quest;
            }
        }
        return null;
    }

    public List<Quest> getAllQuests() {
        return Collections.unmodifiableList(new ArrayList<>(quests));
    }

    public List<Quest> getActiveQuests() {
        List<Quest> active = new ArrayList<>();
        for (Quest quest : quests) {
            if (quest.getStatus() == QuestStatus.ACTIVE) {
                active.add(quest);
            }
        }
        return active;
    }

    public List<Quest> filterByType(String type) {
        if (type == null || type.isBlank()
                || type.equalsIgnoreCase("ALL")
                || type.equalsIgnoreCase("Semua")) {
            return getAllQuests();
        }
        String target = type.strip();
        List<Quest> filtered = new ArrayList<>();
        for (Quest quest : quests) {
            if (quest.getType().equalsIgnoreCase(target)) {
                filtered.add(quest);
            }
        }
        return filtered;
    }

    public List<Quest> filterByStatus(QuestStatus status) {
        if (status == null) {
            return getAllQuests();
        }
        List<Quest> filtered = new ArrayList<>();
        for (Quest quest : quests) {
            if (quest.getStatus() == status) {
                filtered.add(quest);
            }
        }
        return filtered;
    }

    public List<Quest> sortByDeadline() {
        List<Quest> sorted = new ArrayList<>(quests);
        sorted.sort(Comparator.comparing(Quest::getDeadline).thenComparingInt(Quest::getId));
        return sorted;
    }

    /**
     * Memperbarui seluruh Daily Quest agar siap pada tanggal hari ini.
     */
    public void refreshDailyQuests(LocalDate today) {
        Objects.requireNonNull(today, "Tanggal hari ini wajib diisi.");
        for (Quest quest : quests) {
            if (quest instanceof DailyQuest daily) {
                daily.refreshForDate(today);
            }
        }
    }

    /**
     * Menyelesaikan quest berdasarkan id, memberikan XP/gold ke karakter, dan mengirim event (TRD §7).
     *
     * @param id id quest yang diselesaikan
     * @param character karakter penerima reward
     * @return reward yang diterima karakter
     */
    public Reward completeQuest(int id, Character character) {
        return completeQuest(id, character, LocalDate.now());
    }

    /**
     * Varian deterministik {@link #completeQuest(int, Character)} dengan tanggal uji.
     */
    public Reward completeQuest(int id, Character character, LocalDate today) {
        Objects.requireNonNull(character, "Karakter wajib diisi.");
        Objects.requireNonNull(today, "Tanggal hari ini wajib diisi.");
        Quest quest = findById(id);
        if (quest == null) {
            throw new IllegalArgumentException("Quest dengan id " + id + " tidak ditemukan.");
        }
        boolean wasOverdue = quest.isOverdue(today);
        boolean onTime = quest instanceof DailyQuest || !today.isAfter(quest.getDeadline());
        Reward reward = quest.complete(character, today);

        if (reward.getBonusItem() != null && character.getInventory().isFull()) {
            throw new IllegalStateException("Tas penuh untuk menerima bonus item.");
        }
        character.gainXP(reward.getXp());
        character.getInventory().addGold(reward.getGold());
        Item bonus = reward.getBonusItem();
        if (bonus != null) {
            character.getInventory().addItem(bonus);
        }

        if (wasOverdue && applyOverdueFlagIfNeeded(quest)) {
            fireEvent(new GameEvent(EventType.QUEST_OVERDUE, 0, today, false));
        }
        fireEvent(new GameEvent(EventType.QUEST_COMPLETED, reward.getXp(), today, onTime));
        return reward;
    }

    /**
     * Memeriksa quest yang melewati deadline, menerapkan penalti sekali, dan mengaktifkan ulang Daily (TRD §7).
     * Aman dipanggil berulang kali tanpa menggandakan penalti.
     *
     * @param character karakter yang menerima penalti XP jika ada quest FAILED
     * @return jumlah quest yang baru diproses penaltinya pada pemanggilan ini
     */
    public int checkOverdue(Character character) {
        return checkOverdue(character, LocalDate.now());
    }

    /**
     * Varian deterministik {@link #checkOverdue(Character)} dengan tanggal uji.
     */
    public int checkOverdue(Character character, LocalDate today) {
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
                fireEvent(new GameEvent(EventType.QUEST_OVERDUE, 0, today, false));
                changed = true;
            }
            if (daysLate > Quest.LATE_MAX_DAYS && applyFailedPenaltyIfNeeded(quest)) {
                character.loseXP(Quest.FAILED_XP_PENALTY);
                fireEvent(new GameEvent(EventType.QUEST_FAILED, 0, today, false));
                changed = true;
            }
            if (changed) {
                processedCount++;
            }
        }
        return processedCount;
    }

    /**
     * Mencatat kemenangan battle pada Boss Quest dan menerbitkan event BOSS_DEFEATED (TRD §7).
     *
     * @param id id Boss Quest yang boss-nya dikalahkan
     */
    public void recordBossDefeated(int id) {
        recordBossDefeated(id, (Reward) null, LocalDate.now());
    }

    /**
     * Varian deterministik {@link #recordBossDefeated(int)} dengan tanggal uji.
     */
    public void recordBossDefeated(int id, LocalDate today) {
        recordBossDefeated(id, null, today);
    }

    /**
     * Mencatat kemenangan battle beserta payload reward tertunda dan menerbitkan event BOSS_DEFEATED tepat sekali.
     *
     * @param id id Boss Quest yang boss-nya dikalahkan
     * @param pendingReward reward nyata hasil battle engine (boleh null untuk pemanggilan kompatibilitas lama)
     * @param today tanggal kejadian
     */
    public void recordBossDefeated(int id, Reward pendingReward, LocalDate today) {
        Objects.requireNonNull(today, "Tanggal kejadian wajib diisi.");
        Quest quest = findById(id);
        if (!(quest instanceof BossQuest bossQuest)) {
            throw new IllegalArgumentException("Boss Quest dengan id " + id + " tidak ditemukan.");
        }
        if (!bossQuest.isBossDefeated()) {
            if (pendingReward != null) {
                bossQuest.markBossDefeated(pendingReward);
            } else {
                bossQuest.markBossDefeated();
            }
            fireEvent(new GameEvent(EventType.BOSS_DEFEATED, 0, today, false));
        }
    }

    public void addListener(GameEventListener listener) {
        Objects.requireNonNull(listener, "Listener wajib diisi.");
        List<GameEventListener> list = ensureListeners();
        if (!list.contains(listener)) {
            list.add(listener);
        }
    }

    public void removeListener(GameEventListener listener) {
        ensureListeners().remove(listener);
    }

    protected void fireEvent(GameEvent event) {
        Objects.requireNonNull(event, "Event wajib diisi.");
        List<GameEventListener> snapshot = new ArrayList<>(ensureListeners());
        for (GameEventListener listener : snapshot) {
            listener.onEvent(event);
        }
    }

    private List<GameEventListener> ensureListeners() {
        if (listeners == null) {
            listeners = new ArrayList<>();
        }
        return listeners;
    }

    private boolean applyOverdueFlagIfNeeded(Quest quest) {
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

    private boolean applyFailedPenaltyIfNeeded(Quest quest) {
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

    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        listeners = new ArrayList<>();
    }
}
