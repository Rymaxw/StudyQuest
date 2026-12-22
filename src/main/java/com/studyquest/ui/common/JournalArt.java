package com.studyquest.ui.common;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import com.studyquest.battle.MonsterType;
import com.studyquest.item.Consumable;
import com.studyquest.item.EquipSlot;
import com.studyquest.item.Equipment;
import com.studyquest.item.Item;
import com.studyquest.quest.BossQuest;
import com.studyquest.quest.Quest;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

public final class JournalArt {
    static final int ITEM_NATIVE_SIZE = 48;
    static final int BANNER_COMPACT_W = 192;
    static final int BANNER_COMPACT_H = 56;
    public static final int BANNER_WIDE_W = 880;
    public static final int BANNER_WIDE_H = 136;

    public enum Banner {
        SLIME("/assets/journal/banners/banner-slime-compact.png",
                "/assets/journal/banners/banner-slime-wide.png",
                "Boss Slime"),
        GOBLIN("/assets/journal/banners/banner-goblin-compact.png",
                "/assets/journal/banners/banner-goblin-wide.png",
                "Boss Goblin"),
        DRAGON("/assets/journal/banners/banner-dragon-compact.png",
                "/assets/journal/banners/banner-dragon-wide.png",
                "Boss Dragon"),
        DAILY("/assets/journal/banners/banner-daily-owl-compact.png",
                "/assets/journal/banners/banner-daily-owl-wide.png",
                "Quest Harian"),
        WEEKLY("/assets/journal/banners/banner-weekly-fox-compact.png",
                "/assets/journal/banners/banner-weekly-fox-wide.png",
                "Quest Mingguan");

        private final String compactPath;
        private final String widePath;
        private final String accessibleLabel;

        Banner(String compactPath, String widePath, String accessibleLabel) {
            this.compactPath = compactPath;
            this.widePath = widePath;
            this.accessibleLabel = accessibleLabel;
        }

        String compactPath() {
            return compactPath;
        }

        String widePath() {
            return widePath;
        }

        public String accessibleLabel() {
            return accessibleLabel;
        }
    }

    private static final String FALLBACK_ACCESSORY_PATH = "/assets/journal/items/item-fallback-accessory.png";
    private static final String FALLBACK_CONSUMABLE_PATH = "/assets/journal/items/item-fallback-consumable.png";
    private static final String FALLBACK_EQUIPMENT_PATH = "/assets/journal/items/item-fallback-equipment.png";

    private static final Map<String, String> ITEM_PATHS = Map.ofEntries(
            Map.entry("POT_HP", "/assets/journal/items/item-pot-hp.png"),
            Map.entry("POT_MP", "/assets/journal/items/item-pot-mp.png"),
            Map.entry("XP_BOOST", "/assets/journal/items/item-xp-boost.png"),
            Map.entry("MAGE_STAFF", "/assets/journal/items/item-mage-staff.png"),
            Map.entry("LEATHER_ARMOR", "/assets/journal/items/item-leather-armor.png"),
            Map.entry("slime_gel", "/assets/journal/items/item-slime-gel.png"),
            Map.entry("goblin_fang", "/assets/journal/items/item-goblin-fang.png"),
            Map.entry("dragon_scale", "/assets/journal/items/item-dragon-scale.png"),
            Map.entry("WOOD_SWORD", "/assets/journal/items/armory/Wood-Sword.png"),
            Map.entry("WOOD_BOW", "/assets/journal/items/armory/Wood-Bow.png"),
            Map.entry("WOOD_STAFF", "/assets/journal/items/armory/Wood-Staff.png"),
            Map.entry("WOOD_ARMOR", "/assets/journal/items/armory/Wood-Armor.png"),
            Map.entry("IRON_SWORD", "/assets/journal/items/armory/Iron-Sword.png"),
            Map.entry("IRON_BOW", "/assets/journal/items/armory/Iron-Bow.png"),
            Map.entry("IRON_STAFF", "/assets/journal/items/armory/Iron-Staff.png"),
            Map.entry("IRON_ARMOR", "/assets/journal/items/armory/Iron-Armor.png"),
            Map.entry("GOLD_SWORD", "/assets/journal/items/armory/Gold-Sword.png"),
            Map.entry("GOLD_BOW", "/assets/journal/items/armory/Gold-Bow.png"),
            Map.entry("GOLD_STAFF", "/assets/journal/items/armory/Gold-Staff.png"),
            Map.entry("GOLD_ARMOR", "/assets/journal/items/armory/Gold-Armor.png"),
            Map.entry("DIAMOND_SWORD", "/assets/journal/items/armory/Diamond-Sword.png"),
            Map.entry("DIAMOND_BOW", "/assets/journal/items/armory/Diamond-Bow.png"),
            Map.entry("DIAMOND_STAFF", "/assets/journal/items/armory/Diamond-Staff.png"),
            Map.entry("DIAMOND_ARMOR", "/assets/journal/items/armory/Diamond-Armor.png"),
            Map.entry("OBSIDIAN_SWORD", "/assets/journal/items/armory/Obsidian-Sword.png"),
            Map.entry("OBSIDIAN_BOW", "/assets/journal/items/armory/Obsidian-Bow.png"),
            Map.entry("OBSIDIAN_STAFF", "/assets/journal/items/armory/Obsidian-Staff.png"),
            Map.entry("OBSIDIAN_ARMOR", "/assets/journal/items/armory/Obsidian-Armor.png"),
            Map.entry("WATER_SWORD", "/assets/journal/items/armory/Water-Sword.png"),
            Map.entry("WATER_BOW", "/assets/journal/items/armory/Water-Bow.png"),
            Map.entry("WATER_STAFF", "/assets/journal/items/armory/Water-Staff.png"),
            Map.entry("WATER_ARMOR", "/assets/journal/items/armory/Water-Armor.png"),
            Map.entry("FIRE_SWORD", "/assets/journal/items/armory/Fire-Sword.png"),
            Map.entry("FIRE_BOW", "/assets/journal/items/armory/Fire-Bow.png"),
            Map.entry("FIRE_STAFF", "/assets/journal/items/armory/Fire-Staff.png"),
            Map.entry("FIRE_ARMOR", "/assets/journal/items/armory/Fire-Armor.png"),
            Map.entry("BLACK_SWORD", "/assets/journal/items/armory/Black-Sword.png"),
            Map.entry("BLACK_BOW", "/assets/journal/items/armory/Black-Bow.png"),
            Map.entry("BLACK_STAFF", "/assets/journal/items/armory/Black-Staff.png"),
            Map.entry("BLACK_ARMOR", "/assets/journal/items/armory/Black-Armor.png"),
            Map.entry("LIGHT_SWORD", "/assets/journal/items/armory/Light-Sword.png"),
            Map.entry("LIGHT_BOW", "/assets/journal/items/armory/Light-Bow.png"),
            Map.entry("LIGHT_STAFF", "/assets/journal/items/armory/Light-Staff.png"),
            Map.entry("LIGHT_ARMOR", "/assets/journal/items/armory/Light-Armor.png"),
            Map.entry("SUN_SWORD", "/assets/journal/items/armory/Sun-Sword.png"),
            Map.entry("SUN_BOW", "/assets/journal/items/armory/Sun-Bow.png"),
            Map.entry("SUN_STAFF", "/assets/journal/items/armory/Sun-Staff.png"),
            Map.entry("SUN_ARMOR", "/assets/journal/items/armory/Sun-Armor.png"),
            Map.entry("STAR_SWORD", "/assets/journal/items/armory/Star-Sword.png"),
            Map.entry("STAR_BOW", "/assets/journal/items/armory/Star-Bow.png"),
            Map.entry("STAR_STAFF", "/assets/journal/items/armory/Star-Staff.png"),
            Map.entry("STAR_ARMOR", "/assets/journal/items/armory/Star-Armor.png"),
            Map.entry("COSMIC_SWORD", "/assets/journal/items/armory/Cosmic-Sword.png"),
            Map.entry("COSMIC_BOW", "/assets/journal/items/armory/Cosmic-Bow.png"),
            Map.entry("COSMIC_STAFF", "/assets/journal/items/armory/Cosmic-Staff.png"),
            Map.entry("COSMIC_ARMOR", "/assets/journal/items/armory/Cosmic-Armor.png"));

    private static final Object MISSING_SENTINEL = new Object();
    private static final Map<String, Object> CACHE = new ConcurrentHashMap<>();

    private JournalArt() {}

    public static Image itemImage(String itemId) {
        if (itemId == null) {
            return null;
        }
        String path = ITEM_PATHS.get(itemId);
        return path == null ? null : loadValidated(path, ITEM_NATIVE_SIZE, ITEM_NATIVE_SIZE);
    }

    public static Image itemImage(Item item) {
        if (item == null) {
            return null;
        }
        Image exact = itemImage(item.getId());
        if (exact != null) {
            return exact;
        }
        if (item instanceof Equipment equipment) {
            String fallbackPath = equipment.getSlot() == EquipSlot.ACCESSORY
                    ? FALLBACK_ACCESSORY_PATH
                    : FALLBACK_EQUIPMENT_PATH;
            return loadValidated(fallbackPath, ITEM_NATIVE_SIZE, ITEM_NATIVE_SIZE);
        }
        if (item instanceof Consumable) {
            return loadValidated(FALLBACK_CONSUMABLE_PATH, ITEM_NATIVE_SIZE, ITEM_NATIVE_SIZE);
        }
        return loadValidated(FALLBACK_CONSUMABLE_PATH, ITEM_NATIVE_SIZE, ITEM_NATIVE_SIZE);
    }

    public static Banner bannerFor(MonsterType type) {
        if (type == null) {
            return null;
        }
        return switch (type) {
            case SLIME -> Banner.SLIME;
            case GOBLIN -> Banner.GOBLIN;
            case DRAGON -> Banner.DRAGON;
        };
    }

    public static Banner bannerFor(Quest quest) {
        if (quest == null) {
            return null;
        }
        if (quest instanceof BossQuest boss) {
            return bannerFor(boss.getBossType());
        }
        String type = quest.getType();
        if ("Daily".equals(type)) {
            return Banner.DAILY;
        }
        if ("Weekly".equals(type)) {
            return Banner.WEEKLY;
        }
        return null;
    }

    public static Image bannerCompactImage(Banner key) {
        if (key == null) {
            return null;
        }
        return loadValidated(key.compactPath(), BANNER_COMPACT_W, BANNER_COMPACT_H);
    }

    public static Image bannerWideImage(Banner key) {
        if (key == null) {
            return null;
        }
        return loadValidated(key.widePath(), BANNER_WIDE_W, BANNER_WIDE_H);
    }

    public static ImageView createView(Image image, double fitWidth, double fitHeight) {
        if (image == null) {
            return null;
        }
        ImageView view = new ImageView(image);
        view.setFitWidth(fitWidth);
        view.setFitHeight(fitHeight);
        view.setPreserveRatio(true);
        view.setSmooth(false);
        view.setMouseTransparent(true);
        view.setFocusTraversable(false);
        return view;
    }

    public static ImageView createItemView(Item item, double size) {
        return createView(itemImage(item), size, size);
    }

    public static ImageView createCompactBannerView(Banner key, double width, double height) {
        return createView(bannerCompactImage(key), width, height);
    }

    public static ImageView createWideBannerView(Banner key, double width, double height) {
        return createView(bannerWideImage(key), width, height);
    }

    static Image loadValidated(String resourcePath, int expectedW, int expectedH) {
        if (resourcePath == null || resourcePath.isBlank()) {
            return null;
        }
        String cacheKey = resourcePath + "@" + expectedW + "x" + expectedH;
        Object cached = CACHE.computeIfAbsent(cacheKey, k -> decodeResource(resourcePath, expectedW, expectedH));
        return cached instanceof Image img ? img : null;
    }

    private static Object decodeResource(String resourcePath, int expectedW, int expectedH) {
        try (InputStream in = JournalArt.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                return MISSING_SENTINEL;
            }
            Image image = new Image(in);
            if (image.isError()) {
                return MISSING_SENTINEL;
            }
            int w = (int) Math.round(image.getWidth());
            int h = (int) Math.round(image.getHeight());
            if (w != expectedW || h != expectedH) {
                return MISSING_SENTINEL;
            }
            return image;
        } catch (IOException | RuntimeException exception) {
            return MISSING_SENTINEL;
        }
    }
}
