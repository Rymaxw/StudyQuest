package com.studyquest.ui;

import com.studyquest.ui.HubAvatar.Facing;
import com.studyquest.ui.HubAvatar.Pose;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;

final class HubAvatarArt {
    static final int GRID_SIZE = 16;
    static final int SCALE = 2;
    static final int SPRITE_SIZE = GRID_SIZE * SCALE;

    private static final int TRANSPARENT = 0x00000000;
    private static final int OUTLINE = 0xFF30251C;
    private static final int HAIR = 0xFF67442D;
    private static final int SKIN = 0xFFF3C28B;
    private static final int TUNIC = 0xFF245A50;
    private static final int TUNIC_DARK = 0xFF1A423B;
    private static final int COLLAR = 0xFFFFF8E8;
    private static final int SCARF = 0xFFE7A73C;
    private static final int BAG = 0xFF7A4E2D;
    private static final int SHOE_DARK = 0xFF2A1F18;
    private static final int SHOE_NEAR = 0xFF5C4332;

    private static final String[] DOWN_IDLE = {
            "......OOO.......",
            ".....OHHHO......",
            "....OHHHHHO.....",
            "....OHSSSHO.....",
            "....OSOSOSO.....",
            "....OSSSSSO.....",
            ".....OAAAO......",
            "...OOCAAACO.....",
            "..OOTTTTTTOO....",
            "..OSTTCTTSO.....",
            "..O.OTTTTO.O....",
            "....OTTTTO......",
            "....OT..TO......",
            "....OK..KO......",
            "....OK..KO......",
            "....OO..OO......"
    };

    private static final String[] DOWN_STEP_A = {
            "......OOO.......",
            ".....OHHHO......",
            "....OHHHHHO.....",
            "....OHSSSHO.....",
            "....OSOSOSO.....",
            "....OSSSSSO.....",
            ".....OAAAO......",
            "...OOCAAACO.....",
            "..OOTTTTTTO.....",
            "..OSTTCTTSO.....",
            "..OOOTTTTOO.....",
            "....OTTTTO......",
            "...OOT..TO......",
            "...OK...OKO.....",
            "...OK...OO......",
            "...OO..........."
    };

    private static final String[] DOWN_STEP_B = {
            "......OOO.......",
            ".....OHHHO......",
            "....OHHHHHO.....",
            "....OHSSSHO.....",
            "....OSOSOSO.....",
            "....OSSSSSO.....",
            ".....OAAAO......",
            "....OCAAACO.....",
            "....OTTTTTTOO...",
            "....OSTTCTTSO...",
            "....OOTTTTOOO...",
            ".....OTTTTO.....",
            ".....OT..TOO....",
            "....OKO...KO....",
            ".....OO...KO....",
            "..........OO...."
    };

    private static final String[] UP_IDLE = {
            "......OOO.......",
            ".....OHHHO......",
            "....OHHHHHO.....",
            "....OHHHHHO.....",
            "....OHHHHHO.....",
            "....OHHHHHO.....",
            ".....OAAAO......",
            "...OOTAAATO.....",
            "..OOTOBBBTOO....",
            "..OSTOBCBTSO....",
            "..O.OOBBBO.O....",
            "....OTTTTO......",
            "....OT..TO......",
            "....OK..KO......",
            "....OK..KO......",
            "....OO..OO......"
    };

    private static final String[] UP_STEP_A = {
            "......OOO.......",
            ".....OHHHO......",
            "....OHHHHHO.....",
            "....OHHHHHO.....",
            "....OHHHHHO.....",
            "....OHHHHHO.....",
            ".....OAAAO......",
            "...OOTAAATO.....",
            "..OOTOBBBTO.....",
            "..OSTOBCBTSO....",
            "..OOOOBBBOO.....",
            "....OTTTTO......",
            "...OOT..TO......",
            "...OK...OKO.....",
            "...OK...OO......",
            "...OO..........."
    };

    private static final String[] UP_STEP_B = {
            "......OOO.......",
            ".....OHHHO......",
            "....OHHHHHO.....",
            "....OHHHHHO.....",
            "....OHHHHHO.....",
            "....OHHHHHO.....",
            ".....OAAAO......",
            "....OTAAATO.....",
            "....OTOBBBTOO...",
            "....OSTOBCBTSO..",
            "....OOBBBOOO....",
            ".....OTTTTO.....",
            ".....OT..TOO....",
            "....OKO...KO....",
            ".....OO...KO....",
            "..........OO...."
    };

    private static final String[] RIGHT_IDLE = {
            "......OOO.......",
            ".....OHHHO......",
            "....OHHHHHO.....",
            "....OHHSSSO.....",
            "....OHHSSOSO....",
            "....OHHSSSO.....",
            ".....OAAAO......",
            "...OOBAAACO.....",
            "..OBBOTTTTO.....",
            "..OBCOTTSO......",
            "..OBBOTTTO......",
            "...OOOTTTTO.....",
            ".....OK.LO......",
            ".....OK.LO......",
            ".....OK.LO......",
            ".....OO.OO......"
    };

    private static final String[] RIGHT_STEP_A = {
            "......OOO.......",
            ".....OHHHO......",
            "....OHHHHHO.....",
            "....OHHSSSO.....",
            "....OHHSSOSO....",
            "....OHHSSSO.....",
            ".....OAAAO......",
            "...OOBAAACO.....",
            "..OBBOTTTDOO....",
            "..OBCOTTTSO.....",
            "..OBBOTTO.O.....",
            "...OOOTTTTO.....",
            "....OK..OLO.....",
            "...OKO...LO.....",
            "....OO...LO.....",
            ".........OO....."
    };

    private static final String[] RIGHT_STEP_B = {
            "......OOO.......",
            ".....OHHHO......",
            "....OHHHHHO.....",
            "....OHHSSSO.....",
            "....OHHSSOSO....",
            "....OHHSSSO.....",
            ".....OAAAO......",
            "...OOBAAACO.....",
            "..OBBOTTTTO.....",
            "..OBCOTTSOO.....",
            "..OBB.OTTSO.....",
            "...OOOTTTTO.....",
            "....OL..OKO.....",
            "...OLO...KO.....",
            "....OO...KO.....",
            ".........OO....."
    };

    private final Image[][] frames;
    private final Image sheet;
    private final Rectangle2D[][] viewports;
    private final int displayWidth;
    private final int displayHeight;
    private final int footAnchorX;
    private final int footAnchorY;
    private final ImageView view;

    private HubAvatarArt(Image[][] frames) {
        this.frames = frames;
        this.sheet = null;
        this.viewports = null;
        this.displayWidth = SPRITE_SIZE;
        this.displayHeight = SPRITE_SIZE;
        this.footAnchorX = SPRITE_SIZE / 2;
        this.footAnchorY = SPRITE_SIZE;
        this.view = new ImageView();
        this.view.setFitWidth(displayWidth);
        this.view.setFitHeight(displayHeight);
        this.view.setPreserveRatio(false);
        this.view.setSmooth(false);
        this.view.setMouseTransparent(true);
        this.view.setFocusTraversable(false);
        render(Facing.DOWN, Pose.IDLE);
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
        this.view = new ImageView(sheet);
        this.view.setFitWidth(displayWidth);
        this.view.setFitHeight(displayHeight);
        this.view.setPreserveRatio(false);
        this.view.setSmooth(false);
        this.view.setMouseTransparent(true);
        this.view.setFocusTraversable(false);
        render(Facing.DOWN, Pose.IDLE);
    }

    static HubAvatarArt createDefault() {
        Image[][] set = new Image[Facing.values().length][Pose.values().length];
        set[Facing.DOWN.ordinal()][Pose.IDLE.ordinal()] = buildSprite(DOWN_IDLE);
        set[Facing.DOWN.ordinal()][Pose.STEP_A.ordinal()] = buildSprite(DOWN_STEP_A);
        set[Facing.DOWN.ordinal()][Pose.STEP_B.ordinal()] = buildSprite(DOWN_STEP_B);

        set[Facing.UP.ordinal()][Pose.IDLE.ordinal()] = buildSprite(UP_IDLE);
        set[Facing.UP.ordinal()][Pose.STEP_A.ordinal()] = buildSprite(UP_STEP_A);
        set[Facing.UP.ordinal()][Pose.STEP_B.ordinal()] = buildSprite(UP_STEP_B);

        set[Facing.RIGHT.ordinal()][Pose.IDLE.ordinal()] = buildSprite(RIGHT_IDLE);
        set[Facing.RIGHT.ordinal()][Pose.STEP_A.ordinal()] = buildSprite(RIGHT_STEP_A);
        set[Facing.RIGHT.ordinal()][Pose.STEP_B.ordinal()] = buildSprite(RIGHT_STEP_B);

        set[Facing.LEFT.ordinal()][Pose.IDLE.ordinal()] = buildSprite(mirrorHorizontal(RIGHT_IDLE));
        set[Facing.LEFT.ordinal()][Pose.STEP_A.ordinal()] = buildSprite(mirrorHorizontal(RIGHT_STEP_A));
        set[Facing.LEFT.ordinal()][Pose.STEP_B.ordinal()] = buildSprite(mirrorHorizontal(RIGHT_STEP_B));
        return fromFrames(set);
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

    private static WritableImage buildSprite(String[] pattern) {
        if (pattern == null || pattern.length != GRID_SIZE) {
            throw new IllegalArgumentException("Pola sprite harus 16 baris.");
        }
        WritableImage image = new WritableImage(SPRITE_SIZE, SPRITE_SIZE);
        PixelWriter writer = image.getPixelWriter();
        int opaqueCount = 0;
        for (int y = 0; y < GRID_SIZE; y++) {
            String row = pattern[y];
            if (row == null || row.length() != GRID_SIZE) {
                throw new IllegalArgumentException("Baris pola sprite ke-" + y + " harus 16 kolom.");
            }
            for (int x = 0; x < GRID_SIZE; x++) {
                int argb = colorFor(row.charAt(x));
                if ((argb >>> 24) != 0) {
                    opaqueCount++;
                }
                int px = x * SCALE;
                int py = y * SCALE;
                writer.setArgb(px, py, argb);
                writer.setArgb(px + 1, py, argb);
                writer.setArgb(px, py + 1, argb);
                writer.setArgb(px + 1, py + 1, argb);
            }
        }
        if (opaqueCount == 0) {
            throw new IllegalArgumentException("Pola sprite tidak boleh kosong.");
        }
        return image;
    }

    private static String[] mirrorHorizontal(String[] pattern) {
        String[] mirrored = new String[pattern.length];
        for (int y = 0; y < pattern.length; y++) {
            mirrored[y] = new StringBuilder(pattern[y]).reverse().toString();
        }
        return mirrored;
    }

    private static int colorFor(char symbol) {
        return switch (symbol) {
            case '.' -> TRANSPARENT;
            case 'O' -> OUTLINE;
            case 'H' -> HAIR;
            case 'S' -> SKIN;
            case 'T' -> TUNIC;
            case 'D' -> TUNIC_DARK;
            case 'C' -> COLLAR;
            case 'A' -> SCARF;
            case 'B' -> BAG;
            case 'K' -> SHOE_DARK;
            case 'L' -> SHOE_NEAR;
            default -> throw new IllegalArgumentException("Simbol warna sprite tidak dikenal: " + symbol);
        };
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
