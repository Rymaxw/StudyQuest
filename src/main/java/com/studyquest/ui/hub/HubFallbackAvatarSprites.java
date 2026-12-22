package com.studyquest.ui.hub;

import com.studyquest.ui.hub.HubAvatar.Facing;
import com.studyquest.ui.hub.HubAvatar.Pose;
import javafx.scene.image.Image;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;

/** Pembangkit sprite avatar fallback 16x16 berbasis pola ASCII ketika sprite sheet belum tersedia. */
final class HubFallbackAvatarSprites {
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

    private HubFallbackAvatarSprites() {
    }

    static Image[][] buildDefaultFrames() {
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
        return set;
    }

    private static WritableImage buildSprite(String[] pattern) {
        if (pattern == null || pattern.length != HubAvatarArt.GRID_SIZE) {
            throw new IllegalArgumentException("Pola sprite harus 16 baris.");
        }
        WritableImage image = new WritableImage(HubAvatarArt.SPRITE_SIZE, HubAvatarArt.SPRITE_SIZE);
        PixelWriter writer = image.getPixelWriter();
        int opaqueCount = 0;
        for (int y = 0; y < HubAvatarArt.GRID_SIZE; y++) {
            String row = pattern[y];
            if (row == null || row.length() != HubAvatarArt.GRID_SIZE) {
                throw new IllegalArgumentException("Baris pola sprite ke-" + y + " harus 16 kolom.");
            }
            for (int x = 0; x < HubAvatarArt.GRID_SIZE; x++) {
                int argb = colorFor(row.charAt(x));
                if ((argb >>> 24) != 0) {
                    opaqueCount++;
                }
                int px = x * HubAvatarArt.SCALE;
                int py = y * HubAvatarArt.SCALE;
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
}
