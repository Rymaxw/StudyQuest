package com.studyquest.system;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.Objects;
import com.studyquest.character.User;
import com.studyquest.item.Shop;
import com.studyquest.quest.QuestManager;

/** Data satu akun. Tracker dan tampilan membaca objek statistik yang sama. */
public final class GameState implements Serializable {
    private static final long serialVersionUID = 1L;
    private final User user;
    private QuestManager questManager;
    private Shop shop;
    private StudyStats stats;
    private AchievementTracker tracker;
    private transient boolean recoveredFromBackup;

    public GameState(User user) {
        this.user = Objects.requireNonNull(user);
        initializeProgress();
    }

    private void initializeProgress() {
        questManager = new QuestManager();
        shop = new Shop();
        stats = new StudyStats();
        tracker = new AchievementTracker(stats);
        questManager.addListener(tracker);
    }

    public User getUser() { return user; }
    public QuestManager getQuestManager() { return questManager; }
    public Shop getShop() { return shop; }
    public StudyStats getStats() { return stats; }
    public AchievementTracker getTracker() { return tracker; }
    public boolean isRecoveredFromBackup() { return recoveredFromBackup; }
    void markRecoveredFromBackup() { recoveredFromBackup = true; }

    void replaceQuestManager(QuestManager updated) {
        QuestManager next = Objects.requireNonNull(updated);
        QuestManager previous = this.questManager;
        for (GameEventListener listener : next.getListeners()) {
            if (listener instanceof AchievementTracker && listener != tracker) {
                next.removeListener(listener);
            }
        }
        next.addListener(tracker);
        if (previous != null && previous != next) {
            for (GameEventListener listener : previous.getListeners()) {
                if (!(listener instanceof AchievementTracker)) {
                    next.addListener(listener);
                }
            }
        }
        this.questManager = next;
    }

    /**
     * Pulihkan katalog transient dan listener setelah muat. Aman dipanggil oleh repository dan saat login.
     */
    public void rewire() {
        Objects.requireNonNull(user, "Akun tidak ada dalam data simpan.");
        if (shop == null && stats == null && tracker == null) {
            // Format awal Modul 1 hanya menyimpan user, karakter, dan inventory.
            initializeProgress();
            return;
        }
        if (shop == null || stats == null || tracker == null || tracker.getStats() != stats) {
            throw new IllegalStateException("Data progres belajar tidak lengkap atau tidak konsisten.");
        }
        if (questManager == null) {
            questManager = new QuestManager();
        }
        shop.loadDefaultCatalog();
        questManager.addListener(tracker);
    }

    /**
     * Membuat salinan mendalam kandidat state akun yang sudah di-rewire satu kali
     * agar perubahan hanya dipublikasikan ke sesi setelah penyimpanan berhasil.
     */
    GameState deepCopy() {
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            try (ObjectOutputStream output = new ObjectOutputStream(buffer)) {
                output.writeObject(this);
            }
            try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(buffer.toByteArray()))) {
                input.setObjectInputFilter(SerializationFilter.create());
                GameState copy = (GameState) input.readObject();
                copy.rewire();
                if (this.recoveredFromBackup) {
                    copy.markRecoveredFromBackup();
                }
                return copy;
            }
        } catch (IOException | ClassNotFoundException exception) {
            throw new IllegalStateException("Gagal menyiapkan salinan data akun.", exception);
        }
    }
}
