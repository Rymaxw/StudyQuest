package com.studyquest.ui.auth;

import java.util.concurrent.atomic.AtomicBoolean;
import com.studyquest.character.Archer;
import com.studyquest.character.Character;
import com.studyquest.character.Mage;
import com.studyquest.character.Warrior;
import com.studyquest.system.GameController;
import com.studyquest.ui.Panel;
import com.studyquest.ui.Router;
import com.studyquest.ui.common.SceneBackdrop;
import com.studyquest.ui.common.UiSupport;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public final class CharacterCreatePanel implements Panel {
    private final GameController controller;
    private final Router router;
    private final TextField name = new TextField();
    private final Label status = new Label();
    private final Label preview = new Label();
    private final ToggleGroup classes = new ToggleGroup();
    private final VBox choiceSection;
    private final VBox nameField;
    private final VBox generalStatusSlot = new VBox();
    private final VBox form = UiSupport.accountForm(600);
    private final StackPane view = new StackPane(form);
    private final AtomicBoolean submitEnterHeld = new AtomicBoolean();

    public CharacterCreatePanel(GameController controller, Router router) {
        this.controller = controller;
        this.router = router;
        name.setId("character-name");
        status.setId("character-status");
        status.getStyleClass().add("account-status");
        preview.setId("character-preview");
        preview.getStyleClass().add("character-preview");
        preview.setMaxWidth(Double.MAX_VALUE);
        preview.setWrapText(true);
        status.setWrapText(true);

        HBox choices = buildClassChoices();
        name.textProperty().addListener((obs, oldVal, newVal) -> UiSupport.clearErrorIfPresent(status));
        HBox actions = buildActionRow();

        VBox header = new VBox(4, UiSupport.title("Pilih teman petualanganmu"),
                UiSupport.subtitle("Tentukan class dan nama karakter untuk jurnal studimu."));
        header.getStyleClass().add("account-header");

        Label classLabel = new Label("Class karakter");
        classLabel.getStyleClass().add("field-label");
        choiceSection = new VBox(8, classLabel, choices, preview);

        nameField = UiSupport.fieldWithHint("Nama karakter", name, "2–20 karakter setelah spasi pinggir dihapus.");
        UiSupport.placeStatus(status, generalStatusSlot);

        form.getChildren().addAll(
                header,
                choiceSection,
                nameField,
                generalStatusSlot,
                actions);
        view.setAlignment(Pos.CENTER);
        view.getStyleClass().add("scene-account");
        SceneBackdrop.install(view, SceneBackdrop.Art.ACADEMY);
        classes.getToggles().getFirst().setSelected(true);
    }

    private HBox buildClassChoices() {
        HBox choices = new HBox(12);
        choices.getStyleClass().add("class-choices");
        for (String job : new String[]{"Warrior", "Mage", "Archer"}) {
            RadioButton choice = new RadioButton(job);
            choice.setId("class-" + job);
            choice.setUserData(job);
            choice.setToggleGroup(classes);
            choice.getStyleClass().add("class-choice");
            choice.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(choice, Priority.ALWAYS);
            choices.getChildren().add(choice);
        }
        classes.selectedToggleProperty().addListener((observable, old, selected) -> {
            UiSupport.clearErrorIfPresent(status);
            updatePreview();
        });
        return choices;
    }

    private HBox buildActionRow() {
        Button submitButton = UiSupport.button("Mulai petualangan", "character-submit", this::submit);
        Button logoutButton = UiSupport.secondaryButton("Keluar akun", "character-logout", () -> {
            UiSupport.placeStatus(status, generalStatusSlot);
            UiSupport.run(form, status, controller::logout, () -> router.show("S01"));
        });
        submitButton.setMaxWidth(Double.MAX_VALUE);
        logoutButton.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(submitButton, Priority.ALWAYS);
        HBox.setHgrow(logoutButton, Priority.ALWAYS);

        UiSupport.installSingleFireEnter(name, form, submitButton, submitEnterHeld);
        UiSupport.installSingleFireEnter(submitButton, form, submitButton, submitEnterHeld);

        HBox actions = new HBox(12, submitButton, logoutButton);
        actions.getStyleClass().add("account-actions");
        return actions;
    }

    private void submit() {
        if (form.isDisable()) {
            return;
        }
        if (classes.getSelectedToggle() == null) {
            UiSupport.placeStatus(status, choiceSection);
            UiSupport.showError(status, "Pilih class karakter.");
            return;
        }
        String job = classes.getSelectedToggle().getUserData().toString();
        String characterName = name.getText();
        String stripped = characterName == null ? "" : characterName.strip();
        if (stripped.length() < 2 || stripped.length() > 20) {
            UiSupport.placeStatus(status, nameField);
            UiSupport.showError(status, "Nama karakter harus 2 sampai 20 karakter.");
            return;
        }
        UiSupport.placeStatus(status, generalStatusSlot);
        UiSupport.run(form, status, () -> controller.createCharacter(job, characterName), () -> router.show("S04"));
    }

    private void updatePreview() {
        if (classes.getSelectedToggle() == null) {
            return;
        }
        Character character = switch (classes.getSelectedToggle().getUserData().toString()) {
            case "Mage" -> new Mage("Pratinjau");
            case "Archer" -> new Archer("Pratinjau");
            default -> new Warrior("Pratinjau");
        };
        var skill = character.getSkills().getFirst();
        preview.setText("HP " + character.getHp() + "   ATK " + character.getAttack() + "   INT " + character.getIntelligence()
                + "   MP " + character.getMp() + "\n" + skill.getName() + ": " + skill.getMpCost() + " MP, pengali " + skill.getMultiplier());
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        submitEnterHeld.set(false);
        name.clear();
        UiSupport.placeStatus(status, generalStatusSlot);
        UiSupport.clearStatus(status);
        UiSupport.focus(name);
    }
}
