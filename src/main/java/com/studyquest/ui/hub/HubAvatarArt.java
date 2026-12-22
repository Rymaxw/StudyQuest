package com.studyquest.ui.hub;

import com.studyquest.ui.hub.HubAvatar.Facing;
import com.studyquest.ui.hub.HubAvatar.Pose;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;

final class HubAvatarArt {
    static final int GRID_SIZE = 16;
    static final int SCALE = 2;
    static final int SPRITE_SIZE = GRID_SIZE * SCALE;

    private final Image[][] frames;
    private final Image sheet;
    private final Rectangle2D[][] viewports;
    private final int displayWidth;
    private final int displayHeight;
    private final int footAnchorX;
    private final int footAnchorY;
    private final ImageView view;

    private HubAvatarArt(Image[][] frames) {
        this(null, frames, null, SPRITE_SIZE, SPRITE_SIZE, SPRITE_SIZE / 2, SPRITE_SIZE);
    }

    private HubAvatarArt(Image sheet, Image[][] frames, Rectangle2D[][] viewports,
            int displayWidth, int displayHeight, int footAnchorX, int footAnchorY) {
        this.frames = frames;
        this.sheet = sheet;
        this.viewports = viewports;
        this.displayWidth = displayWidth;
        this.displayHeight = displayHeight;
        this.footAnchorX = footAnchorX;
        this.footAnchorY = footAnchorY;
        this.view = configureImageView(sheet == null ? new ImageView() : new ImageView(sheet),
                displayWidth, displayHeight);
        render(Facing.DOWN, Pose.IDLE);
    }

    private static ImageView configureImageView(ImageView imageView, int width, int height) {
        imageView.setFitWidth(width);
        imageView.setFitHeight(height);
        imageView.setPreserveRatio(false);
        imageView.setSmooth(false);
        imageView.setMouseTransparent(true);
        imageView.setFocusTraversable(false);
        return imageView;
    }

    static HubAvatarArt createDefault() {
        return fromFrames(HubFallbackAvatarSprites.buildDefaultFrames());
    }

    static HubAvatarArt fromSpriteSheet(Image sheet, int cellW, int cellH, int scale, int footX, int footY) {
        int facingCount = Facing.values().length;
        int poseCount = Pose.values().length;
        if (sheet == null || sheet.isError() || cellW <= 0 || cellH <= 0 || scale <= 0) {
            throw new IllegalArgumentException("Sprite sheet avatar tidak valid.");
        }
        int expectedW = cellW * poseCount;
        int expectedH = cellH * facingCount;
        if ((int) Math.round(sheet.getWidth()) != expectedW || (int) Math.round(sheet.getHeight()) != expectedH) {
            throw new IllegalArgumentException("Dimensi sprite sheet harus " + expectedW + "x" + expectedH);
        }
        PixelReader reader = sheet.getPixelReader();
        if (reader == null) {
            throw new IllegalArgumentException("PixelReader sprite sheet tidak tersedia.");
        }

        Image[][] extracted = new Image[facingCount][poseCount];
        Rectangle2D[][] rects = new Rectangle2D[facingCount][poseCount];
        for (int row = 0; row < facingCount; row++) {
            for (int col = 0; col < poseCount; col++) {
                int sx = col * cellW;
                int sy = row * cellH;
                WritableImage cell = new WritableImage(reader, sx, sy, cellW, cellH);
                if (!hasOpaquePixel(cell.getPixelReader(), cellW, cellH)) {
                    throw new IllegalArgumentException("Sel avatar kosong pada " + row + "/" + col);
                }
                extracted[row][col] = cell;
                rects[row][col] = new Rectangle2D(sx, sy, cellW, cellH);
            }
        }
        return new HubAvatarArt(sheet, extracted, rects, cellW * scale, cellH * scale, footX * scale, footY * scale);
    }

    static HubAvatarArt fromFrames(Image[][] frames) {
        validateFrames(frames);
        Image[][] copy = new Image[Facing.values().length][Pose.values().length];
        for (int f = 0; f < Facing.values().length; f++) {
            System.arraycopy(frames[f], 0, copy[f], 0, Pose.values().length);
        }
        return new HubAvatarArt(copy);
    }

    private static void validateFrames(Image[][] frames) {
        int facingCount = Facing.values().length;
        int poseCount = Pose.values().length;
        if (frames == null || frames.length != facingCount) {
            throw new IllegalArgumentException("Set frame avatar harus memiliki 4 arah.");
        }
        for (int f = 0; f < facingCount; f++) {
            if (frames[f] == null || frames[f].length != poseCount) {
                throw new IllegalArgumentException("Setiap arah avatar harus memiliki 3 pose.");
            }
            for (int p = 0; p < poseCount; p++) {
                Image img = frames[f][p];
                if (img == null || img.isError()
                        || (int) Math.round(img.getWidth()) != SPRITE_SIZE
                        || (int) Math.round(img.getHeight()) != SPRITE_SIZE) {
                    throw new IllegalArgumentException("Frame avatar tidak valid pada " + f + "/" + p);
                }
                PixelReader reader = img.getPixelReader();
                if (reader == null || !hasOpaquePixel(reader, SPRITE_SIZE, SPRITE_SIZE)) {
                    throw new IllegalArgumentException("Frame avatar kosong pada " + f + "/" + p);
                }
            }
        }
    }

    private static boolean hasOpaquePixel(PixelReader reader, int width, int height) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if ((reader.getArgb(x, y) >>> 24) != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    boolean isSheetBacked() {
        return sheet != null;
    }

    int getDisplayWidth() {
        return displayWidth;
    }

    int getDisplayHeight() {
        return displayHeight;
    }

    int getFootAnchorX() {
        return footAnchorX;
    }

    int getFootAnchorY() {
        return footAnchorY;
    }

    ImageView createPortraitView(double size) {
        if (sheet == null) {
            return null;
        }
        ImageView portrait = new ImageView(sheet);
        portrait.setViewport(new Rectangle2D(8, 2, 32, 32));
        portrait.setFitWidth(size);
        portrait.setFitHeight(size);
        portrait.setPreserveRatio(true);
        portrait.setSmooth(false);
        portrait.setMouseTransparent(true);
        portrait.setFocusTraversable(false);
        return portrait;
    }

    Node getNode() {
        return view;
    }

    Image getFrame(Facing facing, Pose pose) {
        return frames[facing.ordinal()][pose.ordinal()];
    }

    Rectangle2D getViewport(Facing facing, Pose pose) {
        return viewports == null ? null : viewports[facing.ordinal()][pose.ordinal()];
    }

    void render(Facing facing, Pose pose) {
        if (viewports != null) {
            Rectangle2D nextViewport = viewports[facing.ordinal()][pose.ordinal()];
            if (view.getViewport() != nextViewport) {
                view.setViewport(nextViewport);
            }
            return;
        }
        Image next = frames[facing.ordinal()][pose.ordinal()];
        if (view.getImage() != next) {
            view.setImage(next);
        }
    }
}
