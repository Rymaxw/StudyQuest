package com.studyquest.ui;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;
import com.studyquest.MainApp;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.stage.PopupWindow;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ThemeControlsIT {
    private static final String THEME_CSS = Objects.requireNonNull(
            MainApp.class.getResource("/styles/theme.css")).toExternalForm();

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
    void allGlobalControlsPopupsTablesAndDialogsRenderWithMeasuredContrastAndNoFocusShift() throws Exception {
        List<String> auditRows = new ArrayList<>();
        auditRows.add("selector\tstate\tfg\tbg\tratio\tmin\tresult");
        Path evidenceDir = resolveEvidenceDir();

        Stage stage = fx(Stage::new);
        try {
            fx(() -> {
                Button primaryBtn = new Button("Simpan Jurnal");
                Button secondaryBtn = new Button("Batal");
                secondaryBtn.getStyleClass().add("secondary-button");
                Button disabledBtn = new Button("Terkunci");
                disabledBtn.setDisable(true);

                ToggleButton toggleNormal = new ToggleButton("Semua");
                ToggleButton toggleSelected = new ToggleButton("Aktif");
                toggleSelected.setSelected(true);

                ToggleGroup radioGroup = new ToggleGroup();
                RadioButton radioWarrior = new RadioButton("Warrior");
                radioWarrior.setToggleGroup(radioGroup);
                radioWarrior.setSelected(true);
                RadioButton radioMage = new RadioButton("Mage");
                radioMage.setToggleGroup(radioGroup);

                CheckBox checkUnchecked = new CheckBox("Belum selesai");
                CheckBox checkChecked = new CheckBox("Urutkan Deadline");
                checkChecked.setSelected(true);

                TextField textField = new TextField("Arka_2026");
                textField.setPromptText("Masukkan username");
                PasswordField passwordField = new PasswordField();
                passwordField.setText("secret123");
                TextField disabledField = new TextField("Teks nonaktif");
                disabledField.setDisable(true);
                TextArea textArea = new TextArea("Catatan tugas panjang untuk verifikasi tampilan TextArea.");
                textArea.setPrefRowCount(2);

                ComboBox<String> comboBox = new ComboBox<>(
                        FXCollections.observableArrayList("Daily", "Weekly", "Boss"));
                comboBox.getSelectionModel().selectFirst();

                DatePicker datePicker = new DatePicker(LocalDate.of(2026, 12, 21));

                TabPane tabPane = new TabPane();
                Tab tab1 = new Tab("Tas", new Label("Isi tas"));
                Tab tab2 = new Tab("Toko", new Label("Isi toko"));
                tab1.setClosable(false);
                tab2.setClosable(false);
                tabPane.getTabs().addAll(tab1, tab2);

                TableView<RowItem> questTable = new TableView<>();
                questTable.setId("quest-table");
                questTable.setPrefHeight(160);
                TableColumn<RowItem, String> titleCol = new TableColumn<>("Judul");
                titleCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().title));
                TableColumn<RowItem, String> statusCol = new TableColumn<>("Status");
                statusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().status));
                questTable.getColumns().addAll(titleCol, statusCol);
                questTable.setItems(FXCollections.observableArrayList(
                        new RowItem("Latihan PBO", "ACTIVE", false),
                        new RowItem("Tugas Mingguan", "ACTIVE", false),
                        new RowItem("Boss Terlambat", "OVERDUE", true)));
                questTable.setRowFactory(tv -> new TableRow<>() {
                    @Override
                    protected void updateItem(RowItem item, boolean empty) {
                        super.updateItem(item, empty);
                        if (empty || item == null) {
                            setStyle("");
                        } else if (item.overdue) {
                            setStyle("-fx-background-color: #ffe0b2;");
                        } else {
                            setStyle("");
                        }
                    }
                });

                VBox scrollInner = new VBox(8);
                for (int i = 0; i < 12; i++) {
                    scrollInner.getChildren().add(new Label("Baris catatan panjang ke-" + i + " dengan konten lebar horizontal untuk memunculkan scrollbar."));
                }
                ScrollPane scrollPane = new ScrollPane(scrollInner);
                scrollPane.setPrefViewportHeight(80);
                scrollPane.setPrefViewportWidth(260);
                scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.ALWAYS);
                scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.ALWAYS);

                HBox battleBox = new HBox(12);
                battleBox.getStyleClass().add("battle-panel");
                ProgressBar playerHp = new ProgressBar(0.75);
                playerHp.setId("battle-player-hp");
                ProgressBar monsterHp = new ProgressBar(0.5);
                monsterHp.setId("battle-monster-hp");
                battleBox.getChildren().addAll(playerHp, monsterHp);

                VBox card = new VBox(10,
                        new HBox(10, primaryBtn, secondaryBtn, disabledBtn, toggleNormal, toggleSelected),
                        new HBox(12, radioWarrior, radioMage, checkUnchecked, checkChecked),
                        new HBox(10, textField, passwordField, disabledField),
                        textArea,
                        new HBox(10, comboBox, datePicker, battleBox),
                        tabPane,
                        new HBox(12, questTable, scrollPane));
                card.getStyleClass().add("paper");
                card.setPadding(new Insets(16));

                StackPane root = new StackPane(card);
                root.setPadding(new Insets(16));
                Scene scene = new Scene(root, 1280, 720);
                scene.getStylesheets().add(THEME_CSS);
                stage.setScene(scene);
                stage.setX(-2000);
                stage.setY(-2000);
                stage.show();
                root.applyCss();
                root.layout();

                Bounds btnBefore = primaryBtn.getBoundsInParent();
                primaryBtn.requestFocus();
                root.applyCss();
                root.layout();
                Bounds btnAfter = primaryBtn.getBoundsInParent();
                assertEquals(btnBefore.getWidth(), btnAfter.getWidth(), 0.5, "Button width must not shift on focus");
                assertEquals(btnBefore.getHeight(), btnAfter.getHeight(), 0.5, "Button height must not shift on focus");

                Bounds tfBefore = textField.getBoundsInParent();
                textField.requestFocus();
                root.applyCss();
                root.layout();
                Bounds tfAfter = textField.getBoundsInParent();
                assertEquals(tfBefore.getWidth(), tfAfter.getWidth(), 0.5, "TextField width must not shift on focus");
                assertEquals(tfBefore.getHeight(), tfAfter.getHeight(), 0.5, "TextField height must not shift on focus");

                checkLabeledContrast(auditRows, ".button", "normal", primaryBtn, 4.5);
                checkLabeledContrast(auditRows, ".button.secondary-button", "normal", secondaryBtn, 4.5);
                checkLabeledContrast(auditRows, ".toggle-button", "normal", toggleNormal, 4.5);
                checkLabeledContrast(auditRows, ".toggle-button", "selected", toggleSelected, 4.5);
                checkLabeledContrast(auditRows, ".radio-button", "selected", radioWarrior, 4.5);
                checkLabeledContrast(auditRows, ".check-box", "selected", checkChecked, 4.5);

                Color tfBg = effectiveBackground(textField);
                Color tfFg = Color.web("#30251c");
                recordAndAssert(auditRows, ".text-field", "normal", tfFg, tfBg, 4.5);
                Region textAreaContent = (Region) textArea.lookup(".content");
                assertNotNull(textAreaContent, "TextArea .content must exist");
                recordAndAssert(auditRows, ".text-area .content", "normal", tfFg, effectiveBackground(textAreaContent), 4.5);

                ScrollBar vBar = (ScrollBar) scrollPane.lookup(".scroll-bar:vertical");
                assertNotNull(vBar, "Vertical ScrollBar must exist");
                Region track = (Region) vBar.lookup(".track");
                Region thumb = (Region) vBar.lookup(".thumb");
                assertNotNull(track);
                assertNotNull(thumb);
                recordAndAssert(auditRows, ".scroll-bar .thumb/.track", "vertical",
                        effectiveBackground(thumb), effectiveBackground(track), 3.0);

                questTable.getSelectionModel().select(2);
                root.applyCss();
                root.layout();
                for (Node headerNode : questTable.lookupAll(".column-header .label")) {
                    if (headerNode instanceof Labeled lbl && !lbl.getText().isBlank()) {
                        checkLabeledContrast(auditRows, "#quest-table .column-header", "normal", lbl, 4.5);
                        break;
                    }
                }
                boolean checkedOverdueSelected = false;
                for (Node rowNode : questTable.lookupAll(".table-row-cell")) {
                    if (rowNode instanceof TableRow<?> row && !row.isEmpty() && row.isSelected()) {
                        for (Node cellNode : row.lookupAll(".table-cell")) {
                            if (cellNode instanceof TableCell<?, ?> cell && cell.getText() != null && !cell.getText().isBlank()) {
                                checkLabeledContrast(auditRows, "#quest-table .table-row-cell(overdue)", "selected", cell, 4.5);
                                checkedOverdueSelected = true;
                                break;
                            }
                        }
                    }
                }
                assertTrue(checkedOverdueSelected, "Selected overdue TableRow must be checked for readable contrast over #ffe0b2");

                Region playerBar = (Region) playerHp.lookup(".bar");
                Region monsterBar = (Region) monsterHp.lookup(".bar");
                assertNotNull(playerBar);
                assertNotNull(monsterBar);
                Color playerBarColor = effectiveBackground(playerBar);
                Color monsterBarColor = effectiveBackground(monsterBar);
                assertNotEquals(playerBarColor, monsterBarColor, "S10 player bar and monster bar must remain distinct");

                if (evidenceDir != null) {
                    saveSnapshot(scene, evidenceDir.resolve("3A_controls_gallery.png"));
                }

                long comboStart = System.nanoTime();
                comboBox.show();
                PopupWindow comboPopup = findShowingPopup();
                assertNotNull(comboPopup, "ComboBox popup Window must open");
                long comboMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - comboStart);
                Parent comboPopupRoot = comboPopup.getScene().getRoot();
                comboPopupRoot.applyCss();
                comboPopupRoot.layout();
                boolean checkedPopupCell = false;
                for (Node cellNode : comboPopupRoot.lookupAll(".list-cell")) {
                    if (cellNode instanceof ListCell<?> cell && !cell.isEmpty()) {
                        String state = cell.isSelected() ? "selected" : "normal";
                        checkLabeledContrast(auditRows, ".combo-box-popup .list-cell", state, cell, 4.5);
                        checkedPopupCell = true;
                    }
                }
                assertTrue(checkedPopupCell, "ComboBox popup list-cells must be inspected in popup Window");
                if (evidenceDir != null) {
                    saveSnapshot(comboPopup.getScene(), evidenceDir.resolve("3A_combo_popup.png"));
                }
                comboBox.getSelectionModel().selectNext();
                assertEquals("Weekly", comboBox.getValue());
                comboBox.hide();
                auditRows.add("# combo_popup_open_ms=" + comboMs);

                long dateStart = System.nanoTime();
                datePicker.show();
                PopupWindow datePopup = findShowingPopup();
                assertNotNull(datePopup, "DatePicker popup Window must open");
                long dateMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - dateStart);
                Parent datePopupRoot = datePopup.getScene().getRoot();
                datePopupRoot.applyCss();
                datePopupRoot.layout();
                Node monthLabel = datePopupRoot.lookup(".month-year-pane .label");
                assertNotNull(monthLabel, "DatePicker month-year-pane label must exist");
                checkLabeledContrast(auditRows, ".date-picker-popup .month-year-pane", "header", (Labeled) monthLabel, 4.5);
                Node selectedDay = datePopupRoot.lookup(".day-cell.selected");
                assertNotNull(selectedDay, "DatePicker selected day-cell must exist");
                checkLabeledContrast(auditRows, ".date-picker-popup .day-cell", "selected", (Labeled) selectedDay, 4.5);
                if (evidenceDir != null) {
                    saveSnapshot(datePopup.getScene(), evidenceDir.resolve("3A_datepicker_popup.png"));
                }
                datePicker.hide();
                auditRows.add("# datepicker_popup_open_ms=" + dateMs);

                Alert bareAlert = new Alert(Alert.AlertType.INFORMATION, "Pesan dialog sistem untuk verifikasi tema.");
                bareAlert.initOwner(stage);
                bareAlert.setHeaderText(null);
                bareAlert.setX(-2000);
                bareAlert.setY(-2000);
                bareAlert.show();
                DialogPane barePane = bareAlert.getDialogPane();
                barePane.applyCss();
                barePane.layout();
                boolean inheritedCss = barePane.getStylesheets().contains(THEME_CSS)
                        || (barePane.getScene() != null && barePane.getScene().getStylesheets().contains(THEME_CSS));
                auditRows.add("# alert_initOwner_only_inherits_theme_css=" + inheritedCss);
                assertTrue(inheritedCss, "Alert with initOwner(stage) must inherit theme.css from owner Scene");
                Color dialogBg = effectiveBackground(barePane);
                Node contentLabel = barePane.lookup(".content.label");
                if (contentLabel instanceof Labeled lbl) {
                    checkLabeledContrast(auditRows, ".dialog-pane .content", "themed", lbl, 4.5);
                } else {
                    recordAndAssert(auditRows, ".dialog-pane", "themed", Color.web("#30251c"), dialogBg, 4.5);
                }
                Node okBtn = barePane.lookupButton(ButtonType.OK);
                if (okBtn instanceof Labeled lbl) {
                    checkLabeledContrast(auditRows, ".dialog-pane .button", "ok", lbl, 4.5);
                }
                if (evidenceDir != null && barePane.getScene() != null) {
                    saveSnapshot(barePane.getScene(), evidenceDir.resolve("3A_dialog_themed.png"));
                }
                bareAlert.hide();

                return null;
            });

            if (evidenceDir != null) {
                Files.createDirectories(evidenceDir);
                Files.write(evidenceDir.resolve("theme-controls-audit.tsv"), auditRows, StandardCharsets.UTF_8);
            }
        } finally {
            fx(() -> {
                stage.hide();
                return null;
            });
        }
    }

    private static PopupWindow findShowingPopup() {
        for (Window w : Window.getWindows()) {
            if (w.isShowing() && w instanceof PopupWindow popup) {
                return popup;
            }
        }
        return null;
    }

    private static void checkLabeledContrast(List<String> rows, String selector, String state, Labeled node, double minRatio) {
        Color bg = effectiveBackground(node);
        Color fg = compositeOver(toWorstCaseColor(node.getTextFill(), bg), bg);
        recordAndAssert(rows, selector, state, fg, bg, minRatio);
    }

    private static void recordAndAssert(List<String> rows, String selector, String state, Color fg, Color bg, double minRatio) {
        double ratio = contrast(fg, bg);
        boolean pass = ratio >= minRatio;
        rows.add(String.format(Locale.ROOT, "%s\t%s\t%s\t%s\t%.2f\t%.1f\t%s",
                selector, state, toHex(fg), toHex(bg), ratio, minRatio, pass ? "PASS" : "FAIL"));
        assertTrue(pass, String.format(Locale.ROOT,
                "%s [%s] contrast %.2f < %.1f (fg=%s, bg=%s)", selector, state, ratio, minRatio, toHex(fg), toHex(bg)));
    }

    private static Color effectiveBackground(Node node) {
        List<Node> chain = new ArrayList<>();
        for (Node cur = node; cur != null; cur = cur.getParent()) {
            chain.add(cur);
        }
        Color result = Color.web("#eee2cb");
        for (int i = chain.size() - 1; i >= 0; i--) {
            Node cur = chain.get(i);
            if (cur instanceof Region region) {
                Background bg = region.getBackground();
                if (bg != null && !bg.getFills().isEmpty()) {
                    for (BackgroundFill fill : bg.getFills()) {
                        Color c = toWorstCaseColor(fill.getFill(), result);
                        result = compositeOver(c, result);
                    }
                }
            }
        }
        return result;
    }

    private static Color toWorstCaseColor(Paint paint, Color against) {
        if (paint instanceof Color c) {
            return c;
        }
        if (paint instanceof LinearGradient lg && !lg.getStops().isEmpty()) {
            return worstStop(lg.getStops(), against);
        }
        if (paint instanceof RadialGradient rg && !rg.getStops().isEmpty()) {
            return worstStop(rg.getStops(), against);
        }
        return Color.TRANSPARENT;
    }

    private static Color worstStop(List<Stop> stops, Color against) {
        Color worst = stops.getFirst().getColor();
        double min = contrast(compositeOver(worst, against), against);
        for (Stop s : stops) {
            double r = contrast(compositeOver(s.getColor(), against), against);
            if (r < min) {
                min = r;
                worst = s.getColor();
            }
        }
        return worst;
    }

    private static Color compositeOver(Color fg, Color bg) {
        double a = fg.getOpacity();
        if (a >= 0.999) {
            return Color.color(fg.getRed(), fg.getGreen(), fg.getBlue());
        }
        double r = fg.getRed() * a + bg.getRed() * (1 - a);
        double g = fg.getGreen() * a + bg.getGreen() * (1 - a);
        double b = fg.getBlue() * a + bg.getBlue() * (1 - a);
        return Color.color(r, g, b);
    }

    private static double luminance(Color c) {
        return 0.2126 * linear(c.getRed()) + 0.7152 * linear(c.getGreen()) + 0.0722 * linear(c.getBlue());
    }

    private static double linear(double channel) {
        return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }

    private static double contrast(Color a, Color b) {
        double l1 = luminance(a);
        double l2 = luminance(b);
        return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
    }

    private static String toHex(Color c) {
        return String.format(Locale.ROOT, "#%02x%02x%02x",
                (int) Math.round(c.getRed() * 255),
                (int) Math.round(c.getGreen() * 255),
                (int) Math.round(c.getBlue() * 255));
    }

    private static Path resolveEvidenceDir() {
        String dir = System.getProperty("studyquest.theme.evidenceDir");
        return (dir == null || dir.isBlank()) ? null : Path.of(dir);
    }

    private static void saveSnapshot(Scene scene, Path output) throws IOException {
        WritableImage image = scene.snapshot(null);
        int width = (int) image.getWidth();
        int height = (int) image.getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        Files.createDirectories(output.getParent());
        PixelReader reader = image.getPixelReader();
        ByteArrayOutputStream raw = new ByteArrayOutputStream(height * (1 + width * 4));
        for (int y = 0; y < height; y++) {
            raw.write(0);
            for (int x = 0; x < width; x++) {
                int argb = reader.getArgb(x, y);
                raw.write((argb >> 16) & 0xFF);
                raw.write((argb >> 8) & 0xFF);
                raw.write(argb & 0xFF);
                raw.write((argb >> 24) & 0xFF);
            }
        }
        ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        try (DeflaterOutputStream deflater = new DeflaterOutputStream(compressed)) {
            deflater.write(raw.toByteArray());
        }
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(output))) {
            out.write(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});
            ByteArrayOutputStream ihdr = new ByteArrayOutputStream(13);
            try (DataOutputStream ihdrOut = new DataOutputStream(ihdr)) {
                ihdrOut.writeInt(width);
                ihdrOut.writeInt(height);
                ihdrOut.writeByte(8);
                ihdrOut.writeByte(6);
                ihdrOut.writeByte(0);
                ihdrOut.writeByte(0);
                ihdrOut.writeByte(0);
            }
            writeChunk(out, "IHDR", ihdr.toByteArray());
            writeChunk(out, "IDAT", compressed.toByteArray());
            writeChunk(out, "IEND", new byte[0]);
        }
    }

    private static void writeChunk(DataOutputStream out, String type, byte[] data) throws IOException {
        out.writeInt(data.length);
        byte[] typeBytes = type.getBytes(StandardCharsets.US_ASCII);
        out.write(typeBytes);
        out.write(data);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(data);
        out.writeInt((int) crc.getValue());
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(15, TimeUnit.SECONDS);
    }

    private record RowItem(String title, String status, boolean overdue) {}
}
