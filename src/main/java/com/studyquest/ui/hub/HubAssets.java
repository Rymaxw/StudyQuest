package com.studyquest.ui.hub;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;

final class HubAssets {
    static final String DEFAULT_BASE = "/assets/hub/";
    static final int PIXEL_SCALE = 2;
    static final List<String> DESTINATIONS = List.of("S05", "S08", "S09", "S10", "S11", "S12");

    private final Image roomImage;
    private final int roomTopOffsetY;
    private final Map<String, ObjectAsset> objectAssets;
    private final Image playerSheet;
    private final int playerCellWidth;
    private final int playerCellHeight;
    private final int playerFootAnchorX;
    private final int playerFootAnchorY;
    private final Image coinImage;

    record ObjectAsset(String destination, Image image, int cropX, int cropY, int width, int height) {
        double stageX() {
            return cropX * (double) PIXEL_SCALE;
        }

        double stageY(int roomTopOffsetY) {
            return (cropY - roomTopOffsetY) * (double) PIXEL_SCALE;
        }

        double stageWidth() {
            return width * (double) PIXEL_SCALE;
        }

        double stageHeight() {
            return height * (double) PIXEL_SCALE;
        }

        boolean isOpaqueAtStagePoint(double stageX, double stageY, int roomTopOffsetY) {
            double localX = (stageX - stageX()) / PIXEL_SCALE;
            double localY = (stageY - stageY(roomTopOffsetY)) / PIXEL_SCALE;
            int px = (int) Math.floor(localX);
            int py = (int) Math.floor(localY);
            if (px < 0 || py < 0 || px >= width || py >= height) {
                return false;
            }
            PixelReader reader = image.getPixelReader();
            if (reader == null) {
                return false;
            }
            return (reader.getArgb(px, py) >>> 24) > 0;
        }
    }

    private HubAssets(
            Image roomImage,
            int roomTopOffsetY,
            Map<String, ObjectAsset> objectAssets,
            Image playerSheet,
            int playerCellWidth,
            int playerCellHeight,
            int playerFootAnchorX,
            int playerFootAnchorY,
            Image coinImage) {
        this.roomImage = roomImage;
        this.roomTopOffsetY = roomTopOffsetY;
        this.objectAssets = Collections.unmodifiableMap(objectAssets);
        this.playerSheet = playerSheet;
        this.playerCellWidth = playerCellWidth;
        this.playerCellHeight = playerCellHeight;
        this.playerFootAnchorX = playerFootAnchorX;
        this.playerFootAnchorY = playerFootAnchorY;
        this.coinImage = coinImage;
    }

    static HubAssets empty() {
        return new HubAssets(null, 45, Map.of(), null, 48, 48, 24, 45, null);
    }

    static HubAssets loadDefault() {
        return loadFrom(DEFAULT_BASE);
    }

    static HubAssets loadFrom(String resourceBase) {
        if (resourceBase == null || resourceBase.isBlank()) {
            return empty();
        }
        String base = resourceBase.endsWith("/") ? resourceBase : resourceBase + "/";
        Properties manifest = loadProperties(base + "manifest.properties");
        if (manifest == null) {
            return empty();
        }

        int roomW = parseInt(manifest, "room.width", 640);
        int roomH = parseInt(manifest, "room.height", 292);
        int roomTop = parseInt(manifest, "room.topOffsetY", 45);
        Image room = loadValidatedImage(base + manifest.getProperty("room.file", "room.png"), roomW, roomH);

        Map<String, ObjectAsset> objects = new LinkedHashMap<>();
        for (String dest : DESTINATIONS) {
            String prefix = "object." + dest + ".";
            String file = manifest.getProperty(prefix + "file");
            int w = parseInt(manifest, prefix + "width", -1);
            int h = parseInt(manifest, prefix + "height", -1);
            int cropX = parseInt(manifest, prefix + "cropX", -1);
            int cropY = parseInt(manifest, prefix + "cropY", -1);
            if (file == null || w <= 0 || h <= 0 || cropX < 0 || cropY < 0) {
                continue;
            }
            Image img = loadValidatedImage(base + file, w, h);
            if (img != null) {
                objects.put(dest, new ObjectAsset(dest, img, cropX, cropY, w, h));
            }
        }

        int cellW = parseInt(manifest, "player.cellWidth", 48);
        int cellH = parseInt(manifest, "player.cellHeight", 48);
        int cols = parseInt(manifest, "player.cols", 3);
        int rows = parseInt(manifest, "player.rows", 4);
        int footX = parseInt(manifest, "player.footAnchorX", 24);
        int footY = parseInt(manifest, "player.footAnchorY", 45);
        Image sheet = loadValidatedSheet(
                base + manifest.getProperty("player.file", "player.png"), cellW, cellH, cols, rows);

        Image coin = loadValidatedImage(base + manifest.getProperty("coin.file", "coin.png"), 16, 16);

        return new HubAssets(room, roomTop, objects, sheet, cellW, cellH, footX, footY, coin);
    }

    Image getRoomImage() {
        return roomImage;
    }

    int getRoomTopOffsetY() {
        return roomTopOffsetY;
    }

    ObjectAsset getObjectAsset(String destination) {
        return objectAssets.get(destination);
    }

    Map<String, ObjectAsset> getObjectAssets() {
        return objectAssets;
    }

    boolean hasRoomAndAllObjects() {
        return roomImage != null && objectAssets.size() == DESTINATIONS.size();
    }

    Image getPlayerSheet() {
        return playerSheet;
    }

    int getPlayerCellWidth() {
        return playerCellWidth;
    }

    int getPlayerCellHeight() {
        return playerCellHeight;
    }

    int getPlayerFootAnchorX() {
        return playerFootAnchorX;
    }

    int getPlayerFootAnchorY() {
        return playerFootAnchorY;
    }

    Image getCoinImage() {
        return coinImage;
    }

    private static Properties loadProperties(String resourcePath) {
        try (InputStream in = HubAssets.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                return null;
            }
            Properties props = new Properties();
            props.load(in);
            return props;
        } catch (IOException | IllegalArgumentException exception) {
            return null;
        }
    }

    private static int parseInt(Properties props, String key, int fallback) {
        String raw = props.getProperty(key);
        if (raw == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private static Image loadValidatedImage(String resourcePath, int expectedW, int expectedH) {
        try (InputStream in = HubAssets.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                return null;
            }
            Image img = new Image(in);
            if (img.isError()
                    || (int) Math.round(img.getWidth()) != expectedW
                    || (int) Math.round(img.getHeight()) != expectedH) {
                return null;
            }
            PixelReader reader = img.getPixelReader();
            if (reader == null || !hasOpaquePixel(reader, 0, 0, expectedW, expectedH)) {
                return null;
            }
            return img;
        } catch (IOException | RuntimeException exception) {
            return null;
        }
    }

    private static Image loadValidatedSheet(String resourcePath, int cellW, int cellH, int cols, int rows) {
        if (cellW <= 0 || cellH <= 0 || cols != HubAvatar.Pose.values().length || rows != HubAvatar.Facing.values().length) {
            return null;
        }
        int expectedW = cellW * cols;
        int expectedH = cellH * rows;
        Image sheet = loadValidatedImage(resourcePath, expectedW, expectedH);
        if (sheet == null) {
            return null;
        }
        PixelReader reader = sheet.getPixelReader();
        if (reader == null) {
            return null;
        }
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                if (!hasOpaquePixel(reader, col * cellW, row * cellH, cellW, cellH)) {
                    return null;
                }
            }
        }
        return sheet;
    }

    private static boolean hasOpaquePixel(PixelReader reader, int startX, int startY, int w, int h) {
        for (int y = startY; y < startY + h; y++) {
            for (int x = startX; x < startX + w; x++) {
                if ((reader.getArgb(x, y) >>> 24) != 0) {
                    return true;
                }
            }
        }
        return false;
    }
}
