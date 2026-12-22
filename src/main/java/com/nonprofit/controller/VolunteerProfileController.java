package com.nonprofit.controller;

import com.nonprofit.model.Volunteer;
import com.nonprofit.model.VolunteerTicket;
import com.nonprofit.service.LookupService;
import com.nonprofit.service.VolunteerService;
import com.nonprofit.view.AvailabilityGrid;
import com.nonprofit.view.ChipGroup;
import com.nonprofit.view.LoadingState;
import com.nonprofit.view.Toast;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

/**
 * Controller for volunteer-profile.fxml: the logged-in volunteer edits their skills,
 * preferences and availability, and sees the hours they gave.
 */
public class VolunteerProfileController {

    @FXML private Label nameLabel;
    @FXML private Label contactLabel;
    @FXML private Label hoursLabel;
    @FXML private StackPane skillsPane;
    @FXML private StackPane preferencesPane;
    @FXML private StackPane availabilityPane;
    @FXML private VBox hoursList;
    @FXML private VBox profileForm;
    @FXML private LoadingState profileLoading;
    @FXML private LoadingState hoursLoading;
    @FXML private Button saveButton;

    private final VolunteerService volunteerService = new VolunteerService();
    private final ChipGroup skills = new ChipGroup(List.of());
    private final ChipGroup preferences = new ChipGroup(VolunteerService.EVENT_TYPES);
    private final AvailabilityGrid availability = new AvailabilityGrid();

    private volatile List<String> skillNames = List.of();

    @FXML
    private void initialize() {
        skillsPane.getChildren().setAll(skills);
        preferencesPane.getChildren().setAll(preferences);
        availabilityPane.getChildren().setAll(availability);
        // The form appears once the saved profile is loaded, so it can't be overwritten with blanks
        Background.run(() -> {
                    skillNames = new LookupService().getSkillNames();
                    return volunteerService.reloadSessionVolunteer();
                }, this::showProfile,
                "Your profile could not be loaded. Check your connection and try again.", message -> {
                    nameLabel.setText("");
                    profileLoading.fail(message);
                    Toast.error(nameLabel, message);
                });
        Background.run(volunteerService::getLoggedHours, this::showHours,
                "Your hours could not be loaded. Check your connection and try again.",
                hoursLoading::fail);
    }

    private void showProfile(Volunteer volunteer) {
        nameLabel.setText(volunteer.getName());
        contactLabel.setText(volunteer.getContactInfo());
        hoursLabel.setText(String.valueOf(volunteer.getVolunteerHours()));
        skills.setOptions(skillNames);
        skills.setSelected(volunteer.getSkills());
        preferences.setSelected(volunteer.getPreferences());
        availability.setSelected(volunteer.getAvailability());
        profileLoading.hide();
        profileForm.setVisible(true);
        profileForm.setManaged(true);
    }

    private void showHours(List<VolunteerTicket> tickets) {
        hoursLoading.hide();
        hoursList.getChildren().clear();
        if (tickets.isEmpty()) {
            Label none = new Label("No hours yet. After an event you attended, log them from the Volunteer page.");
            none.getStyleClass().add("caption");
            none.setWrapText(true);
            hoursList.getChildren().add(none);
        }
        SimpleDateFormat format = new SimpleDateFormat("MMM d, yyyy", Locale.ENGLISH);
        for (VolunteerTicket ticket : tickets) {
            Label event = new Label(ticket.getEvent().getName());
            event.getStyleClass().add("event-name");
            Label date = new Label(format.format(ticket.getEvent().getDate()));
            date.getStyleClass().add("caption");
            VBox info = new VBox(4, event, date);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label hours = new Label(ticket.getHoursLogged() + " h");
            hours.getStyleClass().addAll("badge", "badge-gold");
            HBox row = new HBox(info, hours);
            row.getStyleClass().add("event-row");
            hoursList.getChildren().add(row);
        }
    }

    @FXML
    private void onSave() {
        saveButton.setDisable(true);
        List<String> chosenSkills = skills.getSelected();
        List<String> chosenPreferences = preferences.getSelected();
        var chosenAvailability = availability.getSelected();
        Background.run(() -> volunteerService.updateProfile(chosenSkills, chosenPreferences, chosenAvailability),
                saved -> {
                    saveButton.setDisable(false);
                    Toast.success(saveButton, "Your profile was saved.");
                }, "Your profile could not be saved. Check your connection and try again.",
                message -> {
                    saveButton.setDisable(false);
                    Toast.error(saveButton, message);
                });
    }
}
