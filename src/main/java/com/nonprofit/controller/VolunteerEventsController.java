package com.nonprofit.controller;

import com.nonprofit.model.Certificate;
import com.nonprofit.model.Event;
import com.nonprofit.model.Task;
import com.nonprofit.model.Volunteer;
import com.nonprofit.model.VolunteerApplication;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.service.EventService;
import com.nonprofit.util.UserSession;
import com.nonprofit.view.Toast;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

/**
 * Controller for volunteer-events.fxml (volunteer): see upcoming events, apply to help
 * (Volunteer.applyForEvent) and follow the status of each application.
 */
public class VolunteerEventsController {

    @FXML private Label openLabel;
    @FXML private Label appliedLabel;
    @FXML private Label approvedLabel;
    @FXML private VBox eventList;
    @FXML private VBox emptyState;

    private final EventService eventService = new EventService();
    private final Volunteer volunteer =
            UserSession.getCurrentUser() instanceof Volunteer v ? v : null;

    @FXML
    private void initialize() {
        showEvents();
    }

    /** Loads the events from the database in the background, then shows them. */
    private void showEvents() {
        javafx.concurrent.Task<List<Event>> load = new javafx.concurrent.Task<>() {
            @Override
            protected List<Event> call() {
                return eventService.getOpenEvents();
            }
        };
        load.setOnSucceeded(e -> renderEvents(load.getValue()));
        load.setOnFailed(e -> {
            load.getException().printStackTrace();
            Toast.error(eventList, "Events could not be loaded. Check your connection and try again.");
        });
        Thread worker = new Thread(load, "volunteer-events-loader");
        worker.setDaemon(true);
        worker.start();
    }

    private void renderEvents(List<Event> events) {
        Long myId = volunteer == null ? null : volunteer.getId();
        int applied = 0;
        int approved = 0;

        eventList.getChildren().clear();
        for (Event event : events) {
            VolunteerApplication application = eventService.findApplication(event, myId);
            if (application != null) {
                applied++;
                if (VolunteerApplication.APPROVED.equals(application.getStatus())) {
                    approved++;
                }
            }
            eventList.getChildren().add(eventRow(event, application));
        }
        openLabel.setText(String.valueOf(events.size()));
        appliedLabel.setText(String.valueOf(applied));
        approvedLabel.setText(String.valueOf(approved));

        boolean empty = events.isEmpty();
        emptyState.setVisible(empty);
        emptyState.setManaged(empty);
    }

    private Node eventRow(Event event, VolunteerApplication application) {
        Label month = new Label(new SimpleDateFormat("MMM", Locale.ENGLISH).format(event.getDate()).toUpperCase());
        month.getStyleClass().add("event-date-month");
        Label day = new Label(new SimpleDateFormat("d").format(event.getDate()));
        day.getStyleClass().add("event-date-day");
        VBox dateBox = new VBox(0, month, day);
        dateBox.getStyleClass().add("event-date");

        Label name = new Label(event.getName());
        name.getStyleClass().add("event-name");
        HBox titleRow = new HBox(10, name, badge(event.getTypeLabel(), "badge-info"));
        if (event.getStatus() == EventStatus.OPEN) {
            titleRow.getChildren().add(badge("Registration open", "badge-success"));
        } else if (event.getStatus() == EventStatus.FULL) {
            titleRow.getChildren().add(badge("Full", "badge-gold"));
        }
        titleRow.setAlignment(Pos.CENTER_LEFT);

        Label when = meta("mdi2c-clock-outline",
                new SimpleDateFormat("EEE, MMM d, yyyy · HH:mm", Locale.ENGLISH).format(event.getDate()));
        Label where = meta("mdi2m-map-marker-outline", event.getLocation());
        HBox metaRow = new HBox(18, when, where);

        Label details = new Label(event.getDetails());
        details.getStyleClass().add("caption");
        details.setWrapText(true);

        VBox info = new VBox(6, titleRow, metaRow, details);
        HBox.setHgrow(info, Priority.ALWAYS);

        HBox actions = new HBox(8);
        actions.setAlignment(Pos.CENTER_RIGHT);
        if (application == null) {
            Button apply = new Button("Apply to volunteer");
            apply.setGraphic(new FontIcon("mdi2h-hand-heart-outline"));
            apply.getStyleClass().add("btn-primary");
            apply.setDisable(volunteer == null);
            apply.setOnAction(e -> apply(event));
            actions.getChildren().add(apply);
        } else {
            actions.getChildren().add(switch (application.getStatus()) {
                case VolunteerApplication.APPROVED -> badge("Approved", "badge-success");
                case VolunteerApplication.REJECTED -> badge("Not accepted", "badge-danger");
                default -> badge("Waiting for review", "badge-warning");
            });
            if (VolunteerApplication.APPROVED.equals(application.getStatus())) {
                List<Task> tasks = eventService.getAssignedTasks(application);
                info.getChildren().add(meta("mdi2c-checkbox-marked-circle-outline", tasks.isEmpty()
                        ? "Your tasks will appear here once the event manager assigns them."
                        : "Your tasks: " + String.join(", ", tasks.stream().map(Task::getDescription).toList())));
                Certificate certificate = eventService.getCertificate(application);
                if (certificate != null) {
                    Button view = new Button("View certificate");
                    view.setGraphic(new FontIcon("mdi2c-certificate-outline"));
                    view.getStyleClass().add("btn-secondary");
                    view.setOnAction(e -> showCertificate(certificate));
                    actions.getChildren().add(0, view);
                }
            }
        }

        HBox row = new HBox(dateBox, info, actions);
        row.getStyleClass().add("event-row");
        return row;
    }

    private void apply(Event event) {
        try {
            eventService.apply(volunteer, event);
            showEvents();
            Toast.success(eventList, "You applied to volunteer at “" + event.getName()
                    + "”. You will be told when it is reviewed.");
        } catch (IllegalStateException | IllegalArgumentException ex) {
            showEvents();
            Toast.error(eventList, ex.getMessage());
        } catch (RuntimeException ex) {
            ex.printStackTrace();
            Toast.error(eventList, "Your application could not be saved. Check your connection and try again.");
        }
    }

    private void showCertificate(Certificate certificate) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(eventList.getScene().getWindow());
        alert.getDialogPane().getStylesheets().addAll(eventList.getScene().getStylesheets());
        alert.setTitle("Certificate");
        alert.setHeaderText("Certificate of volunteering");
        alert.setGraphic(new FontIcon("mdi2c-certificate-outline"));
        Label text = new Label(certificate.getText());
        text.setWrapText(true);
        text.setMaxWidth(420);
        alert.getDialogPane().setContent(text);
        alert.showAndWait();
    }

    private static Label meta(String icon, String text) {
        Label label = new Label(text);
        label.setGraphic(new FontIcon(icon));
        label.getStyleClass().add("event-meta");
        return label;
    }

    private static Label badge(String text, String style) {
        Label badge = new Label(text);
        badge.getStyleClass().addAll("badge", style);
        return badge;
    }
}
