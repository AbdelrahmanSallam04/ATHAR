package com.nonprofit.controller;

import com.nonprofit.service.LookupService;
import com.nonprofit.service.VolunteerService;
import com.nonprofit.view.AvailabilityGrid;
import com.nonprofit.view.ChipGroup;
import com.nonprofit.view.LoadingState;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Controller for volunteer-setup.fxml: three short steps shown once, right after a volunteer
 * signs up. Each step can be left for later; the profile page has the same fields.
 */
public class VolunteerSetupController {

    private record Step(String title, String hint, Node editor, Supplier<Collection<?>> chosen) {
    }

    @FXML private Label stepLabel;
    @FXML private Label titleLabel;
    @FXML private Label hintLabel;
    @FXML private Label errorLabel;
    @FXML private StackPane editorPane;
    @FXML private Button laterButton;
    @FXML private Button continueButton;

    private final VolunteerService volunteerService = new VolunteerService();
    private final ChipGroup skills = new ChipGroup(List.of());
    private final LoadingState skillsLoading = new LoadingState("Loading skills…");
    private final StackPane skillsStep = new StackPane(skillsLoading);
    private final ChipGroup preferences = new ChipGroup(VolunteerService.EVENT_TYPES);
    private final AvailabilityGrid availability = new AvailabilityGrid();
    private final List<Step> steps = List.of(
            new Step("What can you help with?", "Choose your skills. We use them to suggest tasks that suit you.", skillsStep,
                    skills::getSelected),
            new Step("Which events do you enjoy?", "You can still apply to any event you like.", preferences,
                    preferences::getSelected),
            new Step("When are you usually free?", "Tick the times that suit you in a normal week.", availability,
                    availability::getSelected));
    private int current;

    @FXML
    private void initialize() {
        skills.onChange(this::updateContinue);
        preferences.onChange(this::updateContinue);
        availability.onChange(this::updateContinue);
        showStep();
        Background.run(new LookupService()::getSkillNames, names -> {
            skills.setOptions(names);
            skillsStep.getChildren().setAll(skills);
        }, "Skills could not be loaded. You can set them up later on your profile page.", skillsLoading::fail);
    }

    private void showStep() {
        Step step = steps.get(current);
        stepLabel.setText("STEP " + (current + 1) + " OF " + steps.size());
        titleLabel.setText(step.title());
        hintLabel.setText(step.hint());
        editorPane.getChildren().setAll(step.editor());
        continueButton.setText(current == steps.size() - 1 ? "Finish" : "Continue");
        errorLabel.setText("");
        updateContinue();
    }

    /** Continue needs a choice; "Set up later" is the way to skip a step. */
    private void updateContinue() {
        continueButton.setDisable(steps.get(current).chosen().get().isEmpty());
    }

    /** Leaves this step empty and moves on. */
    @FXML
    private void onLater() {
        switch (current) {
            case 0 -> skills.setSelected(List.of());
            case 1 -> preferences.setSelected(List.of());
            default -> availability.setSelected(Set.of());
        }
        next();
    }

    /** Saves what was chosen so far, so closing the app half way loses nothing. */
    @FXML
    private void onContinue() {
        setBusy(true);
        List<String> chosenSkills = skills.getSelected();
        List<String> chosenPreferences = preferences.getSelected();
        var chosenAvailability = availability.getSelected();
        Background.run(() -> volunteerService.updateProfile(chosenSkills, chosenPreferences, chosenAvailability),
                saved -> {
                    setBusy(false);
                    next();
                }, "Your answers could not be saved. Check your connection and try again.",
                message -> {
                    setBusy(false);
                    errorLabel.setText(message);
                });
    }

    private void next() {
        if (current < steps.size() - 1) {
            current++;
            showStep();
            return;
        }
        try {
            editorPane.getScene().setRoot(FXMLLoader.load(getClass().getResource("/com/nonprofit/view/shell.fxml")));
        } catch (IOException e) {
            e.printStackTrace();
            errorLabel.setText("Could not open the dashboard: " + e.getMessage());
        }
    }

    private void setBusy(boolean busy) {
        editorPane.setDisable(busy);
        laterButton.setDisable(busy);
        if (busy) {
            continueButton.setDisable(true);
        } else {
            updateContinue();
        }
    }
}
