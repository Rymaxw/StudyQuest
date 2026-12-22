package com.studyquest.ui.common;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import com.studyquest.MainApp;
import com.studyquest.battle.MonsterFactory;
import com.studyquest.battle.MonsterType;
import com.studyquest.character.Character;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Item;
import com.studyquest.system.FileDataRepository;
import com.studyquest.system.GameController;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TabPane;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.studyquest.ui.Router;

class ItemArtIT {
    @TempDir Path folder;

    @BeforeAll
    static void startFx() {
        Platform.startup(() -> Platform.setImplicitExit(false));
    }

    @AfterAll
    static void stopFx() throws Exception {
        fx(() -> {
            new ArrayList<>(Window.getWindows()).forEach(Window::hide);
            return null;
        });
        Platform.exit();
    }

    @Test
    void inventoryAndShopRenderExactItemIconsIncludingXpBoostDropsSlotsAndRecycledCells() throws Exception {
        GameController controller = new GameController(new FileDataRepository(folder));
        controller.register("itemart", "secret123");
        controller.createCharacter("Warrior", "ArtHero");
        Character c = controller.getState().getUser().getCharacter();
        c.gainXP(150);
        c.getInventory().addGold(1000);
        controller.buyItem("POT_HP");
        controller.buyItem("POT_MP");
        controller.buyItem("XP_BOOST");
        controller.buyItem("IRON_SWORD");
        controller.buyItem("LEATHER_ARMOR");
        c = controller.getState().getUser().getCharacter();
        for (MonsterType type : MonsterType.values()) {
            c.getInventory().addItem(MonsterFactory.create(type, 2).getReward().getBonusItem());
        }
        Equipment armor = c.getInventory().getItems().stream()
                .filter(Equipment.class::isInstance)
                .map(Equipment.class::cast)
                .filter(eq -> eq.getSlot() == EquipSlot.ARMOR)
                .findFirst().orElseThrow();
        controller.equip(armor);

        Stage stage = fx(Stage::new);
        try {
            StackPane root = fx(StackPane::new);
            Router router = fx(() -> {
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(MainApp.class.getResource("/styles/theme.css").toExternalForm());
                stage.setScene(scene);
                Router r = new Router(controller, stage, root);
                r.show("S08");
                stage.setX(-2000);
                stage.setY(-2000);
                stage.show();
                root.applyCss();
                root.layout();
                return r;
            });

            fx(() -> {
                @SuppressWarnings("unchecked")
                ListView<Item> bagList = (ListView<Item>) root.lookup("#inventory-list");
                assertNotNull(bagList);
                int xpIdx = -1;
                for (int i = 0; i < bagList.getItems().size(); i++) {
                    if ("XP_BOOST".equals(bagList.getItems().get(i).getId())) {
                        xpIdx = i;
                        break;
                    }
                }
                assertTrue(xpIdx >= 0, "XP_BOOST must be in bag");
                bagList.getSelectionModel().select(xpIdx);
                root.applyCss();
                root.layout();

                long visibleIcons = bagList.lookupAll(".journal-item-art").stream()
                        .filter(ImageView.class::isInstance)
                        .map(ImageView.class::cast)
                        .filter(iv -> iv.isVisible() && iv.getImage() != null)
                        .count();
                assertTrue(visibleIcons >= 5, "Visible bag rows must render crisp item icons");

                Label detailTitle = (Label) root.lookup("#inventory-detail-title");
                assertNotNull(detailTitle.getGraphic(), "Detail title must display 24x24 icon for XP_BOOST");
                assertSame(JournalArt.itemImage("XP_BOOST"), ((ImageView) detailTitle.getGraphic()).getImage());

                ImageView armorSlotIcon = (ImageView) root.lookup("#inventory-slot-icon-armor");
                assertNotNull(armorSlotIcon);
                assertTrue(armorSlotIcon.isVisible());
                assertSame(JournalArt.itemImage("LEATHER_ARMOR"), armorSlotIcon.getImage());

                ImageView weaponSlotIcon = (ImageView) root.lookup("#inventory-slot-icon-weapon");
                assertNotNull(weaponSlotIcon);
                assertFalse(weaponSlotIcon.isVisible(), "Empty slot must not display an icon");
                return null;
            });

            fx(() -> {
                router.show("S09");
                root.applyCss();
                root.layout();
                long buyIcons = root.lookupAll(".journal-item-art").stream()
                        .filter(ImageView.class::isInstance)
                        .map(ImageView.class::cast)
                        .filter(iv -> iv.isVisible() && iv.getImage() != null)
                        .count();
                assertTrue(buyIcons >= 5, "Shop Buy tab must render at least 5 visible item icons");

                TabPane tabs = (TabPane) root.lookup("#shop-tabs");
                tabs.getSelectionModel().select(1);
                root.applyCss();
                root.layout();
                long sellIcons = root.lookupAll(".journal-item-art").stream()
                        .filter(ImageView.class::isInstance)
                        .map(ImageView.class::cast)
                        .filter(iv -> iv.isVisible() && iv.getImage() != null)
                        .count();
                assertTrue(sellIcons >= 4, "Shop Sell tab must render owned item icons");

                tabs.getSelectionModel().select(2);
                root.applyCss();
                root.layout();
                long upgIcons = root.lookupAll(".journal-item-art").stream()
                        .filter(ImageView.class::isInstance)
                        .map(ImageView.class::cast)
                        .filter(iv -> iv.isVisible() && iv.getImage() != null)
                        .count();
                assertTrue(upgIcons >= 2, "Shop Upgrade tab must render equipment icons");
                return null;
            });
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(15, TimeUnit.SECONDS);
    }
}
