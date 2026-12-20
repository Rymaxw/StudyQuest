package com.studyquest.system;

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
}
