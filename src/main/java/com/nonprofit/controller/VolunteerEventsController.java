package com.nonprofit.controller;

import com.nonprofit.model.Certificate;
import com.nonprofit.model.Event;
import com.nonprofit.model.Task;
import com.nonprofit.model.Volunteer;
import com.nonprofit.model.VolunteerApplication;
import com.nonprofit.model.VolunteerTicket;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.service.EventService;
import com.nonprofit.util.UserSession;
import com.nonprofit.view.CertificateDialog;
import com.nonprofit.view.LoadingState;
import com.nonprofit.view.Toast;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;

/**
 * Controller for volunteer-events.fxml (volunteer): see upcoming events, apply to help
 * (Volunteer.applyForEvent), follow each application, withdraw or drop tasks before the event
 * starts, and log hours and see the certificate afterwards.
 */
public class VolunteerEventsController {

    @FXML private Label openLabel;
    @FXML private Label appliedLabel;
    @FXML private Label approvedLabel;
    @FXML private VBox eventList;
    @FXML private VBox emptyState;
    @FXML private LoadingState loadingState;
    @FXML private VBox applicationsCard;
    @FXML private VBox applicationList;

    private final EventService eventService = new EventService();
    private final Volunteer volunteer =
            UserSession.getCurrentUser() instanceof Volunteer v ? v : null;

    @FXML
    private void initialize() {
        showEvents();
    }

    /** Loads the events from the database in the background, then shows them. */
    private void showEvents() {
        Background.run(() -> eventService.getVolunteerEvents(volunteer == null ? null : volunteer.getId()),
                this::renderEvents, "Events could not be loaded. Check your connection and try again.",
                message -> {
                    loadingState.fail(message);
                    Toast.error(eventList, message);
                });
    }

    /** Events the volunteer applied to go to "My applications", whatever the answer; the rest can be applied to. */
    private void renderEvents(List<Event> events) {
        Long myId = volunteer == null ? null : volunteer.getId();
        int approved = 0;

        eventList.getChildren().clear();
        applicationList.getChildren().clear();
        for (Event event : events) {
            VolunteerApplication application = eventService.findApplication(event, myId);
            Node row = eventRow(event, application);
            if (application == null) {
                eventList.getChildren().add(row);
                continue;
            }
            applicationList.getChildren().add(0, row); // latest first
            if (VolunteerApplication.APPROVED.equals(application.getStatus())) {
                approved++;
            }
        }
        int open = eventList.getChildren().size();
        int applied = applicationList.getChildren().size();
        openLabel.setText(String.valueOf(open));
        appliedLabel.setText(String.valueOf(applied));
        approvedLabel.setText(String.valueOf(approved));

        loadingState.hide();
        setShown(emptyState, open == 0);
        setShown(applicationsCard, applied > 0);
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
        } else if (event.getStatus() == EventStatus.ONGOING) {
            titleRow.getChildren().add(badge("Ongoing", "badge-info"));
        } else if (event.getStatus() == EventStatus.COMPLETED) {
            titleRow.getChildren().add(badge("Completed", "badge-neutral"));
        } else if (event.getStatus() == EventStatus.CANCELLED) {
            titleRow.getChildren().add(badge("Cancelled", "badge-danger"));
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
        if (application == null || VolunteerApplication.WITHDRAWN.equals(application.getStatus())) {
            if (application != null) {
                actions.getChildren().add(badge("Withdrawn", "badge-neutral"));
            }
            if (eventService.isOpenToVolunteers(event)) {
                Button apply = button(application == null ? "Apply to volunteer" : "Apply again",
                        "mdi2h-hand-heart-outline", "btn-primary");
                apply.setDisable(volunteer == null);
                apply.setOnAction(e -> run(apply, () -> eventService.apply(volunteer, event),
                        "You applied to volunteer at “" + event.getName() + "”. You will be told when it is reviewed."));
                actions.getChildren().add(apply);
            }
        } else {
            if (eventService.canLeave(application)) {
                Button withdraw = button("Withdraw", null, "btn-ghost");
                withdraw.setOnAction(e -> confirmWithdraw(application, withdraw));
                actions.getChildren().add(withdraw);
            }
            actions.getChildren().add(switch (application.getStatus()) {
                case VolunteerApplication.APPROVED -> badge("Approved", "badge-success");
                case VolunteerApplication.REJECTED -> badge("Not accepted", "badge-danger");
                // A pending application can no longer be accepted once the event started or was cancelled
                default -> eventService.canLeave(application)
                        ? badge("Waiting for review", "badge-warning") : badge("Not reviewed", "badge-neutral");
            });
            if (VolunteerApplication.APPROVED.equals(application.getStatus())) {
                addTasks(info, application);
                if (event.getStatus() == EventStatus.COMPLETED) {
                    addHoursAndCertificate(info, actions, application);
                }
            }
        }

        HBox row = new HBox(dateBox, info, actions);
        row.getStyleClass().add("event-row");
        return row;
    }

    private void addTasks(VBox info, VolunteerApplication application) {
        List<Task> tasks = eventService.getAssignedTasks(application);
        boolean canLeave = eventService.canLeave(application);
        if (tasks.isEmpty() && canLeave) {
            info.getChildren().add(meta("mdi2c-checkbox-marked-circle-outline",
                    "Your tasks will appear here once the event manager assigns them."));
        }
        for (Task task : tasks) {
            HBox line = new HBox(8, meta("mdi2c-checkbox-marked-circle-outline", "Your task: " + task.getDescription()));
            line.setAlignment(Pos.CENTER_LEFT);
            if (canLeave) {
                Button drop = button("Drop task", null, "btn-ghost");
                drop.setOnAction(e -> run(drop, () -> {
                    eventService.dropTask(application, task);
                    return null;
                }, "You dropped “" + task.getDescription() + "”. Someone else can take it now."));
                line.getChildren().add(drop);
            }
            info.getChildren().add(line);
        }
    }

    private void addHoursAndCertificate(VBox info, HBox actions, VolunteerApplication application) {
        VolunteerTicket ticket = eventService.getVolunteerTicket(application);
        if (ticket == null || !ticket.isAttended()) {
            info.getChildren().add(meta("mdi2c-clock-outline",
                    "You were not marked as attended, so hours can't be logged."));
            return;
        }
        Integer hours = ticket.getHoursLogged();
        if (hours != null) {
            info.getChildren().add(meta("mdi2c-clock-check-outline", "You logged " + hours + " h"));
        }
        Certificate certificate = eventService.getCertificate(application);
        if (certificate != null) {
            Button view = button("View certificate", "mdi2c-certificate-outline", "btn-secondary");
            view.setOnAction(e -> CertificateDialog.show(eventList, certificate));
            actions.getChildren().add(0, view);
        } else {
            Button log = button(hours == null ? "Log my hours" : "Change hours", "mdi2p-pencil-outline",
                    hours == null ? "btn-primary" : "btn-secondary");
            log.setOnAction(e -> chooseHours(application, hours, log));
            actions.getChildren().add(0, log);
        }
    }

    private void chooseHours(VolunteerApplication application, Integer current, Button source) {
        List<Integer> options = IntStream.rangeClosed(1, VolunteerTicket.MAX_HOURS).boxed().toList();
        ChoiceDialog<Integer> dialog = new ChoiceDialog<>(current == null ? 1 : current, options);
        dialog.initOwner(eventList.getScene().getWindow());
        dialog.getDialogPane().getStylesheets().addAll(eventList.getScene().getStylesheets());
        dialog.setTitle("Log my hours");
        dialog.setHeaderText("How many hours did you volunteer at “" + application.getEvent().getName() + "”?");
        dialog.setContentText("Hours:");
        dialog.showAndWait().ifPresent(hours -> run(source, () -> {
            eventService.logHours(application, hours);
            return null;
        }, "Thank you! Your " + hours + (hours == 1 ? " hour was" : " hours were") + " saved."));
    }

    private void confirmWithdraw(VolunteerApplication application, Button source) {
        String name = application.getEvent().getName();
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.initOwner(eventList.getScene().getWindow());
        confirm.getDialogPane().getStylesheets().addAll(eventList.getScene().getStylesheets());
        confirm.setTitle("Withdraw");
        confirm.setHeaderText("Withdraw from “" + name + "”?");
        confirm.setContentText("Your tasks for this event become free for others. You can apply again until it starts, "
                + "and the event manager will review it again.");
        ButtonType withdraw = new ButtonType("Withdraw", ButtonBar.ButtonData.OK_DONE);
        confirm.getButtonTypes().setAll(ButtonType.CANCEL, withdraw);
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) == withdraw) {
            run(source, () -> {
                eventService.withdraw(application);
                return null;
            }, "You withdrew from “" + name + "”.");
        }
    }

    /** Runs a change in the background, then reloads the page whether it worked or not. */
    private void run(Button source, Callable<?> work, String success) {
        source.setDisable(true);
        Background.run(work::call, done -> {
            showEvents();
            Toast.success(eventList, success);
        }, "Your change could not be saved. Check your connection and try again.", message -> {
            showEvents();
            Toast.error(eventList, message);
        });
    }

    private static Button button(String text, String icon, String style) {
        Button button = new Button(text);
        if (icon != null) {
            button.setGraphic(new FontIcon(icon));
        }
        button.getStyleClass().add(style);
        button.setMinWidth(Region.USE_PREF_SIZE);
        return button;
    }

    private static void setShown(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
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
