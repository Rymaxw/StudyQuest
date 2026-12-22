package com.studyquest.ui;

import static org.junit.jupiter.api.Assertions.*;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class ThemeTest {
    private static final Pattern IMPORT_PATTERN = Pattern.compile("^\\s*@import\\s+\"([^\"]+)\"\\s*;\\s*$");

    private double luminance(String hex) {
        double[] weights = {0.2126, 0.7152, 0.0722};
        double value = 0;
        for (int i = 0; i < 3; i++) {
            double channel = Integer.parseInt(hex.substring(1 + i * 2, 3 + i * 2), 16) / 255.0;
            value += weights[i] * (channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4));
        }
        return value;
    }

    private double contrast(String a, String b) {
        double l1 = luminance(a), l2 = luminance(b);
        return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
    }

    private String readResource(String resourcePath) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(resourcePath)) {
            assertNotNull(in, "Resource " + resourcePath + " harus tersedia");
            String content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertFalse(content.isBlank(), "Resource " + resourcePath + " tidak boleh kosong");
            return content;
        }
    }

    private String loadExpandedStylesheet(String resourcePath) throws IOException {
        return loadExpandedStylesheet(resourcePath, new HashSet<>());
    }

    private String loadExpandedStylesheet(String resourcePath, Set<String> visited) throws IOException {
        assertTrue(visited.add(resourcePath), "Siklus @import CSS terdeteksi pada " + resourcePath);
        String raw = readResource(resourcePath);
        String baseDir = resourcePath.substring(0, resourcePath.lastIndexOf('/') + 1);
        StringBuilder expanded = new StringBuilder();
        for (String line : raw.split("\\R")) {
            Matcher matcher = IMPORT_PATTERN.matcher(line);
            if (matcher.matches()) {
                String target = matcher.group(1);
                String childPath = target.startsWith("/") ? target : baseDir + target;
                expanded.append(loadExpandedStylesheet(childPath, visited)).append('\n');
            } else {
                expanded.append(line).append('\n');
            }
        }
        return expanded.toString();
    }

    @Test
    void modularStylesheetImportsResolveInCascadeOrder() throws Exception {
        String entry = readResource("/styles/theme.css");
        List<String> imports = new ArrayList<>();
        for (String line : entry.split("\\R")) {
            if (line.isBlank()) {
                continue;
            }
            Matcher matcher = IMPORT_PATTERN.matcher(line);
            assertTrue(matcher.matches(), "theme.css harus hanya berisi deklarasi @import terurut: " + line);
            imports.add(matcher.group(1));
        }
        assertEquals(List.of(
                "base-controls.css",
                "battle-progress.css",
                "items.css",
                "hub.css",
                "account-profile.css",
                "scenes.css"
        ), imports, "Urutan cascade @import di theme.css harus terjaga");

        String expanded = loadExpandedStylesheet("/styles/theme.css");
        assertTrue(expanded.contains(".root {"), "base-controls.css harus termuat");
        assertTrue(expanded.contains(".study-progress {"), "battle-progress.css harus termuat");
        assertTrue(expanded.contains(".item-panel {"), "items.css harus termuat");
        assertTrue(expanded.contains(".hub {"), "hub.css harus termuat");
        assertTrue(expanded.contains(".account-form {"), "account-profile.css harus termuat");
        assertTrue(expanded.contains(".profile-panel {"), "account-profile.css harus memuat profile-panel");
        assertTrue(expanded.contains(".scene-backdrop-host {"), "scenes.css harus termuat");
        assertFalse(expanded.contains(".hub-fallback"), "Aturan CSS mati .hub-fallback seharusnya sudah dihapus");
    }

    @Test
    void textAndControlColorsMeetTheirContrastThresholds() throws Exception {
        assertTrue(contrast("#777777", "#ffffff") < 4.5, "Known failing control must fail");
        String css = loadExpandedStylesheet("/styles/theme.css");
        String[][] textPairs = {{"#30251c", "#eee2cb"}, {"#30251c", "#fff8e8"}, {"#30251c", "#ffffff"},
                {"#ffffff", "#245a50"}, {"#ffffff", "#173e37"}, {"#ffffff", "#102f29"}, {"#30251c", "#c9a575"},
                {"#30251c", "#d9c4a0"}};
        for (String[] pair : textPairs) {
            assertTrue(css.contains(pair[0]) && css.contains(pair[1]), "Pair must exist in current stylesheet");
            double ratio = contrast(pair[0], pair[1]);
            assertTrue(ratio >= 4.5, java.util.Arrays.toString(pair) + ": " + ratio);
            System.out.printf(java.util.Locale.ROOT, "Contrast %s / %s = %.2f PASS%n", pair[0], pair[1], ratio);
        }
        assertTrue(contrast("#245a50", "#c9a575") >= 3);
        assertTrue(contrast("#6c5037", "#ffffff") >= 3);
        assertTrue(contrast("#a04b17", "#eee2cb") >= 3);

        String[][] hubTextPairs = {
                {"#30251c", "#f7ecd6"},
                {"#6c5037", "#f7ecd6"},
                {"#6c5037", "#eee2cb"},
                {"#30251c", "#fffdf6"},
                {"#30251c", "#e7d5b5"},
                {"#30251c", "#f2f8f5"},
                {"#9b1c1c", "#fff8e8"}};
        for (String[] pair : hubTextPairs) {
            assertTrue(css.contains(pair[0]) && css.contains(pair[1]),
                    "Hub text pair must exist in stylesheet: " + java.util.Arrays.toString(pair));
            double ratio = contrast(pair[0], pair[1]);
            assertTrue(ratio >= 4.5, "Hub text contrast " + java.util.Arrays.toString(pair) + ": " + ratio);
        }
        String[][] hubControlPairs = {
                {"#a63a2b", "#e5d7be"},
                {"#265c8f", "#e5d7be"},
                {"#2d6a4f", "#e5d7be"},
                {"#a04b17", "#fff8e8"},
                {"#245a50", "#f2f8f5"},
                {"#e05a4f", "#3b3048"},
                {"#5ea2de", "#3b3048"},
                {"#68b578", "#3b3048"}};
        for (String[] pair : hubControlPairs) {
            assertTrue(css.contains(pair[0]) && css.contains(pair[1]),
                    "Hub control pair must exist in stylesheet: " + java.util.Arrays.toString(pair));
            double ratio = contrast(pair[0], pair[1]);
            assertTrue(ratio >= 3.0, "Hub control contrast " + java.util.Arrays.toString(pair) + ": " + ratio);
        }
        String[][] hub2fTextPairs = {
                {"#f6ebd0", "#262033"},
                {"#f0cf7d", "#262033"},
                {"#d8c5a3", "#262033"},
                {"#f6ebd0", "#6c4434"},
                {"#f6ebd0", "#1a423c"},
                {"#261b29", "#e9b754"}};
        for (String[] pair : hub2fTextPairs) {
            assertTrue(css.contains(pair[0]) && css.contains(pair[1]),
                    "Hub 2F text pair must exist in stylesheet: " + java.util.Arrays.toString(pair));
            double ratio = contrast(pair[0], pair[1]);
            assertTrue(ratio >= 4.5, "Hub 2F text contrast " + java.util.Arrays.toString(pair) + ": " + ratio);
        }
    }

    @Test
    void battlePanelStylesheetDefinesS10Rules() throws Exception {
        String css = loadExpandedStylesheet("/styles/theme.css");
        assertTrue(css.contains("-theme-teal: #245a50;"), "Token warna teal harus ada di stylesheet");
        assertTrue(css.contains(".battle-panel .list-view"), "Aturan log S10 harus ada di stylesheet");
        assertTrue(css.contains(".battle-panel .status"), "Aturan status S10 harus ada di stylesheet");
        assertTrue(css.contains(".battle-panel .progress-bar#battle-monster-hp"),
                "Aturan aksen HP monster S10 harus ada di stylesheet");
    }
}
