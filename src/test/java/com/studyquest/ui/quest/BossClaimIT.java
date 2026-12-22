package com.studyquest.ui.quest;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import com.studyquest.MainApp;
import com.studyquest.battle.BattleAction;
import com.studyquest.battle.BattleEngine;
import com.studyquest.battle.MonsterType;
import com.studyquest.item.Consumable;
import com.studyquest.item.EffectType;
import com.studyquest.item.Inventory;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.Reward;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Router;

/**
 * Uji UI S06 & S10 untuk klaim reward tertunda sesudah restart dan pesan pemulihan data ambigu (Fix B).
 */
class BossClaimIT {
    @TempDir Path folder;

    @BeforeAll
    static void startFx() {
        Platform.startup(() -> Platform.setImplicitExit(false));
    }

    @AfterAll
    static void stopFx() {
        Platform.exit();
    }

    @Test
    void deferredClaimAfterRestartAndAmbiguousLegacyMessageInQuestDetail() throws Exception {
        FileDataRepository repo = new FileDataRepository(folder);
        GameController controller = new GameController(repo);
        controller.register("claimuser", "secret123");
        controller.createCharacter("Warrior", "Claimer");

        BossQuest pendingBoss = controller.createBossQuest("Boss Klaim S06", "",
                LocalDate.now().plusDays(5), Difficulty.MEDIUM, MonsterType.SLIME, List.of("Sub 1"));
        String longDescription = String.join("\n",
                java.util.stream.IntStream.rangeClosed(1, 25)
                        .mapToObj(i -> "Baris deskripsi tugas besar ke-" + i
                                + " dengan rincian panjang untuk memastikan area detail dapat digulir.")
                        .toList());
        BossQuest legacyBoss = controller.createBossQuest("Boss Ambigu Lama", longDescription,
                LocalDate.now().plusDays(5), Difficulty.EASY, MonsterType.GOBLIN, List.of("Sub 1"));

        // Penuhi tas 20 slot lalu menangkan battle
        Inventory inv = controller.getState().getUser().getCharacter().getInventory();
        for (int i = 0; i < Inventory.INITIAL_CAPACITY; i++) {
            inv.addItem(new Consumable("f_" + i, "Filler " + i, 1, EffectType.HEAL_HP, 5));
        }
        controller.saveNow();

        BattleEngine engine = controller.startBossBattle(pendingBoss.getId());
        while (engine.getState() == com.studyquest.battle.BattleState.PLAYER_TURN) {
            controller.battleAction(BattleAction.ATTACK, 0);
        }
        Reward expectedReward = engine.getResult().getReward();

        // Tandai boss kedua sebagai legacy ambigu (kalah, belum diklaim, tanpa payload)
        ((BossQuest) controller.getQuestById(legacyBoss.getId())).markBossDefeated();
        controller.saveNow();
        controller.logout();

        // Login ulang pada controller baru
        GameController reopened = new GameController(repo);
        reopened.login("claimuser", "secret123");

        FutureTask<Void> task = new FutureTask<>(() -> {
            StackPane root = new StackPane();
            Scene scene = new Scene(root, 1280, 720);
            scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
            Stage stage = new Stage();
            stage.setScene(scene);
            Router router = new Router(reopened, stage, root);

            // S05: memilih Boss dengan reward tertunda atau ambigu menonaktifkan tombol Hapus dan memberi umpan balik jelas
            router.show("S05");
            root.applyCss();
            root.layout();
            @SuppressWarnings("unchecked")
            TableView<com.studyquest.quest.Quest> table = (TableView<com.studyquest.quest.Quest>) root.lookup("#quest-table");
            Button deleteBtn = (Button) root.lookup("#quest-delete");
            Label boardStatus = (Label) root.lookup("#quest-board-status");
            table.getSelectionModel().select(reopened.getQuestById(pendingBoss.getId()));
            assertTrue(deleteBtn.isDisabled(), "Tombol Hapus harus nonaktif untuk Boss dengan reward tertunda");
            assertTrue(boardStatus.getText().contains("tertunda diklaim"));
            table.getSelectionModel().select(reopened.getQuestById(legacyBoss.getId()));
            assertTrue(deleteBtn.isDisabled(), "Tombol Hapus harus nonaktif untuk Boss dengan riwayat klaim ambigu");
            assertTrue(boardStatus.getText().contains("belum dapat dipastikan"));

            // S06 untuk boss dengan reward tertunda: tombol klaim tampil, gagal saat tas penuh
            router.showQuestDetail(pendingBoss.getId());
            root.applyCss();
            root.layout();
            Button claimBtn = (Button) root.lookup("#quest-detail-claim");
            assertNotNull(claimBtn, "Tombol klaim reward tertunda harus muncul setelah restart");
            claimBtn.fire();
            root.applyCss();
            root.layout();
            Label status = (Label) root.lookup("#quest-detail-status");
            assertTrue(status.getText().contains("Kosongkan 1 slot"));

            // Kosongkan 1 slot lalu klaim langsung lewat controller dan refresh S06
            Inventory activeInv = reopened.getState().getUser().getCharacter().getInventory();
            activeInv.removeItem(activeInv.getItems().getFirst());
            Reward claimed = reopened.claimBossReward(pendingBoss.getId());
            assertEquals(expectedReward, claimed);
            router.showQuestDetail(pendingBoss.getId());
            root.applyCss();
            root.layout();
            assertNull(root.lookup("#quest-detail-claim"), "Tombol klaim harus hilang sesudah diklaim");

            // S06 untuk boss legacy ambigu dengan deskripsi panjang: scroll pane aktif, semua label utuh, tombol tetap terlihat
            router.showQuestDetail(legacyBoss.getId());
            root.applyCss();
            root.layout();
            assertNull(root.lookup("#quest-detail-claim"), "Boss ambigu tidak boleh menampilkan tombol klaim");
            ScrollPane detailScroll = (ScrollPane) root.lookup("#quest-detail-scroll");
            Label descLabel = (Label) root.lookup("#quest-detail-description");
            Label bossInfo = (Label) root.lookup("#quest-detail-boss");
            Label recovery = (Label) root.lookup("#quest-detail-recovery");
            Button battleBtn = (Button) root.lookup("#quest-detail-battle");
            assertNotNull(detailScroll);
            assertNotNull(descLabel);
            assertNotNull(bossInfo);
            assertNotNull(recovery);
            assertNotNull(battleBtn);
            assertTrue(recovery.isVisible());
            assertTrue(recovery.getText().contains("tidak dapat dipastikan"));
            assertTrue(descLabel.getHeight() >= descLabel.prefHeight(descLabel.getWidth()) - 1.0,
                    "Deskripsi multiline panjang tidak boleh terpotong di dalam ScrollPane");
            assertTrue(bossInfo.getHeight() >= bossInfo.prefHeight(bossInfo.getWidth()) - 1.0,
                    "Label info boss tidak boleh terpotong secara vertikal");
            assertTrue(recovery.getHeight() >= recovery.prefHeight(recovery.getWidth()) - 1.0,
                    "Label pesan pemulihan tidak boleh terpotong secara vertikal");
            assertTrue(battleBtn.localToScene(battleBtn.getBoundsInLocal()).getMaxY() <= 720.0,
                    "Baris aksi S06 harus tetap berada di dalam layar 1280x720 walau deskripsi panjang");
            assertTrue(root.getLayoutBounds().getWidth() <= 1280.0);
            assertTrue(root.getLayoutBounds().getHeight() <= 720.0);

            stage.close();
            return null;
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);
    }
}
