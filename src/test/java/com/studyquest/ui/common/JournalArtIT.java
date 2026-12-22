package com.studyquest.ui.common;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import com.studyquest.battle.MonsterFactory;
import com.studyquest.battle.MonsterType;
import com.studyquest.item.Consumable;
import com.studyquest.item.EffectType;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Item;
import com.studyquest.item.Shop;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.DailyQuest;
import com.studyquest.quest.Difficulty;
import com.studyquest.quest.WeeklyQuest;
import java.time.LocalDate;
import javafx.application.Platform;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class JournalArtIT {
    @BeforeAll
    static void startFx() {
        Platform.startup(() -> Platform.setImplicitExit(false));
    }

    @AfterAll
    static void stopFx() {
        Platform.exit();
    }

    @Test
    void allCatalogAndDropItemsAndFiveBannersLoadCacheIsolateErrorsAndUseDistinctViews() throws Exception {
        fx(() -> {
            Shop shop = new Shop();
            Set<Image> uniqueItemImages = new HashSet<>();
            for (Item item : shop.getCatalog()) {
                Image img = JournalArt.itemImage(item.getId());
                assertNotNull(img, "Catalog item must load icon: " + item.getId());
                assertEquals(48.0, img.getWidth(), 0.1);
                assertEquals(48.0, img.getHeight(), 0.1);
                assertTrue(uniqueItemImages.add(img), "Each catalog item must have distinct icon: " + item.getId());
                assertSame(img, JournalArt.itemImage(item), "Cache must return same Image instance");
            }
            for (MonsterType type : MonsterType.values()) {
                Item drop = MonsterFactory.create(type, 1).getReward().getBonusItem();
                assertNotNull(drop);
                Image img = JournalArt.itemImage(drop.getId());
                assertNotNull(img, "Boss drop must load icon: " + drop.getId());
                assertEquals(48.0, img.getWidth(), 0.1);
                assertEquals(48.0, img.getHeight(), 0.1);
                assertTrue(uniqueItemImages.add(img), "Each drop must have distinct icon: " + drop.getId());
            }
            assertEquals(56, uniqueItemImages.size(),
                    "All 56 actual items (53 catalog + 3 drops) must map to 56 distinct images");

            assertNull(JournalArt.itemImage("pot_hp"), "ID lookup must be case-sensitive");
            assertNull(JournalArt.itemImage("UNKNOWN_ID"));
            Item unknownAccessory = new Equipment("CUSTOM_RING", "Ring", 50, EquipSlot.ACCESSORY, 0, 0, 2);
            Image accFallback = JournalArt.itemImage(unknownAccessory);
            assertNotNull(accFallback, "Unmapped accessory must use neutral accessory fallback");
            Item unknownCons = new Consumable("CUSTOM_HERB", "Herb", 10, EffectType.HEAL_HP, 5);
            assertNotNull(JournalArt.itemImage(unknownCons), "Unmapped consumable must use neutral fallback");

            ImageView v1 = JournalArt.createItemView(shop.findById("XP_BOOST"), 48);
            ImageView v2 = JournalArt.createItemView(shop.findById("XP_BOOST"), 24);
            assertNotSame(v1, v2);
            assertSame(v1.getImage(), v2.getImage());
            assertFalse(v1.isSmooth());
            assertTrue(v1.isPreserveRatio());
            assertTrue(v1.isMouseTransparent());
            assertFalse(v1.isFocusTraversable());

            Set<Image> compactSet = new HashSet<>();
            Set<Image> wideSet = new HashSet<>();
            for (JournalArt.Banner b : JournalArt.Banner.values()) {
                Image compact = JournalArt.bannerCompactImage(b);
                Image wide = JournalArt.bannerWideImage(b);
                assertNotNull(compact, "Compact banner must load: " + b);
                assertNotNull(wide, "Wide banner must load: " + b);
                assertEquals(192.0, compact.getWidth(), 0.1);
                assertEquals(56.0, compact.getHeight(), 0.1);
                assertEquals(880.0, wide.getWidth(), 0.1);
                assertEquals(136.0, wide.getHeight(), 0.1);
                assertTrue(compactSet.add(compact));
                assertTrue(wideSet.add(wide));
            }
            assertEquals(5, compactSet.size());
            assertEquals(5, wideSet.size());

            LocalDate fixed = LocalDate.of(2026, 12, 21);
            assertEquals(JournalArt.Banner.DAILY,
                    JournalArt.bannerFor(new DailyQuest(1, "Dragon Daily", "", Difficulty.EASY, fixed)));
            assertEquals(JournalArt.Banner.WEEKLY,
                    JournalArt.bannerFor(new WeeklyQuest(2, "Slime Weekly", "", fixed, Difficulty.MEDIUM, List.of("Sub"), fixed)));
            assertEquals(JournalArt.Banner.GOBLIN,
                    JournalArt.bannerFor(new BossQuest(3, "Daily Title", "", fixed, Difficulty.HARD, MonsterType.GOBLIN, List.of("Sub"), fixed)));

            assertNull(JournalArt.loadValidated("/assets/journal/items/missing.png", 48, 48));
            assertNull(JournalArt.loadValidated("/styles/theme.css", 48, 48));
            assertNull(JournalArt.loadValidated("/assets/journal/items/item-pot-hp.png", 32, 32));
            assertNotNull(JournalArt.itemImage("POT_HP"));
            return null;
        });
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(15, TimeUnit.SECONDS);
    }
}
