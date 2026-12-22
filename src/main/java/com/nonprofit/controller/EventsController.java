package com.nonprofit.controller;

import com.nonprofit.model.Certificate;
import com.nonprofit.model.Event;
import com.nonprofit.model.EventManager;
import com.nonprofit.model.Fundraiser;
import com.nonprofit.model.OutreachProgram;
import com.nonprofit.model.Ticket;
import com.nonprofit.model.User;
import com.nonprofit.model.Volunteer;
import com.nonprofit.model.VolunteerApplication;
import com.nonprofit.model.VolunteerTicket;
import com.nonprofit.model.Workshop;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.pattern.factory.event.EventCreator;
import com.nonprofit.pattern.factory.event.FundraiserCreator;
import com.nonprofit.pattern.factory.event.OutreachProgramCreator;
import com.nonprofit.pattern.factory.event.WorkshopCreator;
import com.nonprofit.pattern.strategy.matching.AvailabilityMatchingStrategy;
import com.nonprofit.pattern.strategy.matching.BestOverallStrategy;
import com.nonprofit.pattern.strategy.matching.IMatchingStrategy;
import com.nonprofit.pattern.strategy.matching.PreferenceMatchingStrategy;
import com.nonprofit.pattern.strategy.matching.SkillMatchingStrategy;
import com.nonprofit.pattern.strategy.matching.VolunteerMatch;
import com.nonprofit.service.EventService;
import com.nonprofit.service.LookupService;
import com.nonprofit.util.UserSession;
import com.nonprofit.view.ChipGroup;
import com.nonprofit.view.DialogSize;
import com.nonprofit.view.LoadingState;
import com.nonprofit.view.Toast;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.WindowEvent;
import org.kordamp.ikonli.javafx.FontIcon;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Controller for events.fxml (event manager): create, publish and cancel events.
 * Acts as the "Application" of the event Factory Method: it is the only place that
 * picks a concrete EventCreator, based on the event type the manager chose.
 */
public class EventsController {

    private static final String SHOW_ALL = "All events";
    private static final String SHOW_DRAFTS = "Drafts";
    private static final String SHOW_OPEN = "Open / full";
    private static final String SHOW_ONGOING = "Ongoing";
    private static final String SHOW_COMPLETED = "Completed";
    private static final String SHOW_CANCELLED = "Cancelled";

    private static final String TYPE_FUNDRAISER = "Fundraiser";
    private static final String TYPE_WORKSHOP = "Workshop";
    private static final String TYPE_OUTREACH = "Outreach program";

    @FXML private Label totalLabel;
    @FXML private Label draftLabel;
    @FXML private Label publishedLabel;
    @FXML private ComboBox<String> statusFilter;
    @FXML private VBox eventList;
    @FXML private LoadingState loadingState;
    @FXML private VBox emptyState;
    @FXML private Label emptyLabel;
    @FXML private Button undoButton;

    private final EventService eventService = new EventService();
    // Client of the Command pattern: approve / reject / undo go through its CommandInvoker
    private final EventManager manager =
            UserSession.getCurrentUser() instanceof EventManager em ? em : null;

    /** Events last loaded from the database; the status filter only re-renders these. */
    private List<Event> loadedEvents = List.of();
    /** Skills a task can require, loaded with the events. */
    private volatile List<String> skillNames = List.of();

    @FXML
    private void initialize() {
        statusFilter.setItems(FXCollections.observableArrayList(
                SHOW_ALL, SHOW_DRAFTS, SHOW_OPEN, SHOW_ONGOING, SHOW_COMPLETED, SHOW_CANCELLED));
        statusFilter.getSelectionModel().select(SHOW_ALL);
        statusFilter.valueProperty().addListener((obs, was, is) -> renderEvents());
        showEvents();
    }

    /** Enables the undo button only when there is a command to undo, and names it. */
    private void refreshUndo() {
        String last = manager == null ? null : eventService.getLastAction(manager);
        undoButton.setDisable(last == null);
        undoButton.setTooltip(new Tooltip(last == null ? "Nothing to undo" : "Undo: " + last));
    }

    @FXML
    private void onUndo() {
        if (manager == null) {
            return;
        }
        undoButton.setDisable(true);
        runInBackground(() -> eventService.undoLastAction(manager),
                undone -> {
                    showEvents();
                    Toast.success(eventList, "Undone: " + undone);
                }, "The last action could not be undone. Please try again.");
    }

    // ---------- List ----------

    /** Reloads the events from the database (off the UI thread), then shows them. */
    private void showEvents() {
        Task<List<Event>> task = new Task<>() {
            @Override
            protected List<Event> call() {
                if (skillNames.isEmpty()) {
                    skillNames = new LookupService().getSkillNames();
                }
                return eventService.getEvents();
            }
        };
        task.setOnSucceeded(e -> {
            loadedEvents = task.getValue();
            loadingState.hide();
            statusFilter.setDisable(false);
            renderEvents();
        });
        task.setOnFailed(e -> {
            task.getException().printStackTrace();
            String message = "Events could not be loaded. Check your connection and try again.";
            loadingState.fail(message);
            Toast.error(eventList, message);
        });
        Thread worker = new Thread(task, "events-loader");
        worker.setDaemon(true);
        worker.start();
    }

    private void renderEvents() {
        List<Event> events = loadedEvents;
        totalLabel.setText(String.valueOf(events.size()));
        draftLabel.setText(String.valueOf(events.stream().filter(e -> e.getStatus() == EventStatus.DRAFT).count()));
        publishedLabel.setText(String.valueOf(events.stream().filter(e -> e.getStatus().isPublished()).count()));

        String filter = statusFilter.getValue();
        eventList.getChildren().clear();
        for (Event event : events) {
            EventStatus status = event.getStatus();
            boolean show = SHOW_ALL.equals(filter)
                    || (SHOW_DRAFTS.equals(filter) && status == EventStatus.DRAFT)
                    || (SHOW_OPEN.equals(filter) && status.isPublished())
                    || (SHOW_ONGOING.equals(filter) && status == EventStatus.ONGOING)
                    || (SHOW_COMPLETED.equals(filter) && status == EventStatus.COMPLETED)
                    || (SHOW_CANCELLED.equals(filter) && status == EventStatus.CANCELLED);
            if (show) {
                eventList.getChildren().add(eventRow(event, status));
            }
        }
        boolean empty = eventList.getChildren().isEmpty();
        emptyState.setVisible(empty);
        emptyState.setManaged(empty);
        emptyLabel.setText(events.isEmpty()
                ? "No events yet. Click “Create event” to add your first one."
                : "No events with this status.");
        refreshUndo();
    }

    private Node eventRow(Event event, EventStatus status) {
        // Calendar-style date block
        Label month = new Label(new SimpleDateFormat("MMM", Locale.ENGLISH).format(event.getDate()).toUpperCase());
        month.getStyleClass().add("event-date-month");
        Label day = new Label(new SimpleDateFormat("d").format(event.getDate()));
        day.getStyleClass().add("event-date-day");
        VBox dateBox = new VBox(0, month, day);
        dateBox.getStyleClass().add("event-date");

        Label name = new Label(event.getName());
        name.getStyleClass().add("event-name");
        HBox titleRow = new HBox(10, name, badge(event.getTypeLabel(), "badge-info"), statusBadge(status));
        titleRow.setAlignment(Pos.CENTER_LEFT);

        Label when = meta("mdi2c-clock-outline",
                new SimpleDateFormat("EEE, MMM d, yyyy · HH:mm", Locale.ENGLISH).format(event.getDate()));
        Label where = meta("mdi2m-map-marker-outline", event.getLocation());
        Label capacity = meta("mdi2a-account-group-outline", event.getAttendeeCount() + " / "
                + event.getCapacity() + " registered"
                + (event.getWaitingList().isEmpty() ? "" : " · " + event.getWaitingList().size() + " waiting"));
        Label volunteers = meta("mdi2h-hand-heart-outline",
                event.getAcceptedVolunteers().size() + " volunteers accepted");
        FlowPane metaRow = new FlowPane(18, 6, when, where, capacity, volunteers);

        Label details = new Label(event.getDetails());
        details.getStyleClass().add("caption");
        details.setWrapText(true);

        // Below the details and wrapping, so up to five buttons stay readable in a small window
        FlowPane actions = new FlowPane(8, 8);
        VBox.setMargin(actions, new Insets(6, 0, 0, 0));
        VBox info = new VBox(6, titleRow, metaRow, details, actions);
        HBox.setHgrow(info, Priority.ALWAYS);

        long pending = eventService.countPending(event);
        Button review = new Button(pending > 0 ? "Applications (" + pending + " new)" : "Applications");
        review.setGraphic(new FontIcon("mdi2c-clipboard-account-outline"));
        review.getStyleClass().add(pending > 0 ? "btn-accent" : "btn-secondary");
        review.setOnAction(e -> showApplications(event));
        Button tasks = new Button("Tasks (" + eventService.getTasks(event).size() + ")");
        tasks.setGraphic(new FontIcon("mdi2c-checkbox-marked-circle-outline"));
        tasks.getStyleClass().add("btn-secondary");
        tasks.setOnAction(e -> showTasks(event,
                status == EventStatus.CANCELLED || status == EventStatus.COMPLETED));
        actions.getChildren().addAll(tasks, review);
        if (status != EventStatus.DRAFT) {
            Button attendees = new Button("Attendees (" + event.getAttendeeCount() + ")");
            attendees.setGraphic(new FontIcon("mdi2t-ticket-account"));
            attendees.getStyleClass().add("btn-secondary");
            attendees.setOnAction(e -> showAttendees(event));
            actions.getChildren().add(attendees);
        }
        // State pattern: each state offers only the actions it allows
        switch (status) {
            case DRAFT -> {
                Button publish = new Button("Publish");
                publish.setGraphic(new FontIcon("mdi2b-bullhorn-outline"));
                publish.getStyleClass().add("btn-primary");
                publish.setOnAction(e -> confirmPublish(event, publish));
                actions.getChildren().add(publish);
            }
            case OPEN, FULL -> {
                Button start = new Button("Start");
                start.setGraphic(new FontIcon("mdi2p-play-circle-outline"));
                start.getStyleClass().add("btn-primary");
                start.setOnAction(e -> confirmLifecycle(event, start, "Start event",
                        "Start “" + event.getName() + "”?",
                        "Registration closes and attendees and volunteers are welcomed."
                                + (event.getWaitingList().isEmpty() ? "" : " People on the waiting list are told no place became free."),
                        "Start", () -> requireManager().startEvent(event), "“" + event.getName() + "” has started."));
                actions.getChildren().add(start);
            }
            case ONGOING -> {
                Button complete = new Button("Complete");
                complete.setGraphic(new FontIcon("mdi2c-check-circle-outline"));
                complete.getStyleClass().add("btn-primary");
                complete.setOnAction(e -> confirmLifecycle(event, complete, "Complete event",
                        "Mark “" + event.getName() + "” as completed?",
                        "Attendees and volunteers are thanked. Mark attendance first: only volunteers marked as attended can log hours and get a certificate. The event can't be changed afterwards.",
                        "Complete", () -> requireManager().completeEvent(event), "“" + event.getName() + "” is completed."));
                actions.getChildren().add(complete);
            }
            default -> {
                // Completed and cancelled events have no further actions
            }
        }
        if (status == EventStatus.DRAFT || status.isPublished()) {
            Button edit = new Button("Edit");
            edit.setGraphic(new FontIcon("mdi2p-pencil-outline"));
            edit.getStyleClass().add("btn-secondary");
            edit.setOnAction(e -> showEventForm(event));
            actions.getChildren().add(edit);
            Button cancel = new Button("Cancel event");
            cancel.getStyleClass().add("btn-ghost");
            cancel.setOnAction(e -> confirmCancel(event, status, cancel));
            actions.getChildren().add(cancel);
        }

        HBox row = new HBox(dateBox, info);
        row.getStyleClass().add("event-row");
        if (status == EventStatus.CANCELLED) {
            row.getStyleClass().add("cancelled");
        }
        return row;
    }

    private static Label meta(String icon, String text) {
        Label label = new Label(text);
        label.setGraphic(new FontIcon(icon));
        label.getStyleClass().add("event-meta");
        label.setWrapText(true);
        return label;
    }

    private static Label statusBadge(EventStatus status) {
        return switch (status) {
            case DRAFT -> badge("Draft", "badge-warning");
            case OPEN -> badge("Open", "badge-success");
            case FULL -> badge("Full", "badge-gold");
            case ONGOING -> badge("Ongoing", "badge-info");
            case COMPLETED -> badge("Completed", "badge-neutral");
            case CANCELLED -> badge("Cancelled", "badge-danger");
        };
    }

    private static Label badge(String text, String style) {
        Label badge = new Label(text);
        badge.getStyleClass().addAll("badge", style);
        return badge;
    }

    // ---------- Volunteer applications (Command pattern) ----------

    private void showApplications(Event event) {
        VBox list = new VBox(10);
        Label summary = new Label();
        summary.getStyleClass().add("caption");
        summary.setWrapText(true);

        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(380);
        scroll.setStyle("-fx-background-color: transparent;");
        VBox content = new VBox(12, summary, scroll);
        content.setPrefWidth(620);
        content.setStyle("-fx-padding: 8 8 0 8;");

        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(eventList.getScene().getWindow());
        dialog.getDialogPane().getStylesheets().addAll(eventList.getScene().getStylesheets());
        dialog.setTitle("Volunteer applications");
        dialog.setHeaderText("Applications for “" + event.getName() + "”");
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            List<VolunteerApplication> applications = manager == null
                    ? List.of() : eventService.getApplications(manager, event);
            long approved = applications.stream()
                    .filter(a -> VolunteerApplication.APPROVED.equals(a.getStatus())).count();
            summary.setText(applications.size() + " applications · " + approved + " approved · "
                    + eventService.countPending(event) + " waiting for review. "
                    + "Approved volunteers receive this event's updates. You can undo your last decision.");
            list.getChildren().clear();
            if (applications.isEmpty()) {
                Label none = new Label("No volunteers have applied yet. Volunteers were told about this event when you created it.");
                none.getStyleClass().add("caption");
                none.setWrapText(true);
                list.getChildren().add(none);
            }
            boolean cancelled = event.getStatus() == EventStatus.CANCELLED;
            for (VolunteerApplication application : applications) {
                list.getChildren().add(applicationRow(application, cancelled, fill[0]));
            }
        };
        fill[0].run();
        dialog.showAndWait();
        showEvents();
    }

    private Node applicationRow(VolunteerApplication application, boolean eventCancelled, Runnable refresh) {
        Volunteer volunteer = application.getVolunteer();
        Label name = new Label(volunteer.getName());
        name.getStyleClass().add("event-name");
        HBox titleRow = new HBox(10, name, applicationBadge(application.getStatus()));
        titleRow.setAlignment(Pos.CENTER_LEFT);

        String skills = volunteer.getSkills() == null || volunteer.getSkills().isEmpty()
                ? "No skills listed" : String.join(", ", volunteer.getSkills());
        Label contact = meta("mdi2e-email-outline", volunteer.getContactInfo());
        Label skillLabel = meta("mdi2s-star-outline", skills);
        Label applied = meta("mdi2c-clock-outline", "Applied "
                + new SimpleDateFormat("MMM d, HH:mm", Locale.ENGLISH).format(application.getAppliedAt()));
        VBox info = new VBox(6, titleRow, new FlowPane(18, 6, contact, applied), skillLabel);
        HBox.setHgrow(info, Priority.ALWAYS);

        // Approved volunteers: their tasks and certificate for this event
        if (VolunteerApplication.APPROVED.equals(application.getStatus())) {
            List<com.nonprofit.model.Task> assigned = eventService.getAssignedTasks(application);
            info.getChildren().add(meta("mdi2c-checkbox-marked-circle-outline", assigned.isEmpty()
                    ? "No tasks yet"
                    : "Tasks: " + String.join(", ", assigned.stream()
                            .map(com.nonprofit.model.Task::getDescription).toList())));
            Certificate certificate = eventService.getCertificate(application);
            if (certificate != null) {
                info.getChildren().add(meta("mdi2c-certificate-outline", "Certificate " + certificate.getCertificateId()));
            }
            VolunteerTicket ticket = eventService.getVolunteerTicket(application);
            if (application.getEvent().getStatus() == EventStatus.COMPLETED && ticket != null) {
                info.getChildren().add(meta("mdi2c-clock-check-outline", !ticket.isAttended()
                        ? "Not marked as attended, so no certificate"
                        : ticket.getHoursLogged() == null ? "Waiting for the volunteer to log their hours"
                        : "Logged " + ticket.getHoursLogged() + " h"));
            }
        }

        HBox actions = new HBox(8);
        actions.setAlignment(Pos.CENTER_RIGHT);
        if (VolunteerApplication.APPROVED.equals(application.getStatus()) && !eventCancelled) {
            Button assign = new Button("Assign task");
            assign.setGraphic(new FontIcon("mdi2c-clipboard-plus-outline"));
            assign.getStyleClass().add("btn-secondary");
            assign.setOnAction(e -> chooseTask(application, assign, refresh));
            Button certify = new Button("Issue certificate");
            certify.setGraphic(new FontIcon("mdi2c-certificate-outline"));
            certify.getStyleClass().add("btn-primary");
            certify.setDisable(!eventService.canIssueCertificate(application));
            certify.setOnAction(e -> issueCertificate(application, certify, refresh));
            actions.getChildren().add(application.getEvent().getStatus() == EventStatus.COMPLETED ? certify : assign);
        }
        if (application.isPending() && !eventCancelled) {
            Button approve = new Button("Approve");
            approve.setGraphic(new FontIcon("mdi2c-check"));
            approve.getStyleClass().add("btn-primary");
            Button reject = new Button("Reject");
            reject.getStyleClass().add("btn-ghost");
            approve.setOnAction(e -> decide(application, true, approve, reject, refresh));
            reject.setOnAction(e -> decide(application, false, approve, reject, refresh));
            actions.getChildren().addAll(reject, approve);
        }

        actions.setMinWidth(Region.USE_PREF_SIZE); // the text wraps instead of the buttons being cut off
        HBox row = new HBox(12, info, actions);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("event-row");
        return row;
    }

    private void decide(VolunteerApplication application, boolean approve,
                        Button approveButton, Button rejectButton, Runnable refresh) {
        approveButton.setDisable(true);
        rejectButton.setDisable(true);
        String who = application.getVolunteer().getName();
        runInBackground(() -> {
            if (approve) {
                eventService.approve(manager, application);
            } else {
                eventService.reject(manager, application);
            }
            return null;
        }, ignored -> {
            refresh.run();
            refreshUndo();
            Toast.success(eventList, approve
                    ? who + " was approved and notified."
                    : who + "'s application was rejected and they were notified.");
        }, "The application could not be updated. Please try again.");
    }

    private void chooseTask(VolunteerApplication application, Button source, Runnable refresh) {
        List<com.nonprofit.model.Task> choices = eventService.getAssignableTasks(application);
        String who = application.getVolunteer().getName();
        if (choices.isEmpty()) {
            Alert info = styledAlert(Alert.AlertType.INFORMATION, "Assign task");
            info.setHeaderText("No task to assign");
            info.setContentText(eventService.getTasks(application.getEvent()).isEmpty()
                    ? "This event has no tasks yet. Close this window and add one from the event's “Tasks” button."
                    : who + " already has every task of this event.");
            info.showAndWait();
            return;
        }
        ComboBox<com.nonprofit.model.Task> picker = new ComboBox<>(FXCollections.observableArrayList(choices));
        picker.setMaxWidth(Double.MAX_VALUE);
        picker.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(com.nonprofit.model.Task task) {
                if (task == null) return "";
                return task.getRequiredSkills().isEmpty() ? task.getDescription()
                        : task.getDescription() + " (needs " + String.join(", ", task.getRequiredSkills()) + ")";
            }

            @Override
            public com.nonprofit.model.Task fromString(String text) {
                return null;
            }
        });
        picker.getSelectionModel().selectFirst();
        Label skills = new Label("Skills of " + who + ": " + (application.getVolunteer().getSkills().isEmpty()
                ? "none listed" : String.join(", ", application.getVolunteer().getSkills())));
        skills.getStyleClass().add("caption");
        skills.setWrapText(true);
        VBox content = new VBox(10, picker, skills);
        content.setPrefWidth(420);
        content.setStyle("-fx-padding: 8 8 0 8;");

        Dialog<com.nonprofit.model.Task> dialog = new Dialog<>();
        dialog.initOwner(eventList.getScene().getWindow());
        dialog.getDialogPane().getStylesheets().addAll(eventList.getScene().getStylesheets());
        dialog.setTitle("Assign task");
        dialog.setHeaderText("Assign a task to " + who);
        dialog.getDialogPane().setContent(content);
        ButtonType assignType = new ButtonType("Assign", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, assignType);
        dialog.setResultConverter(button -> button == assignType ? picker.getValue() : null);

        dialog.showAndWait().ifPresent(task -> {
            source.setDisable(true);
            runInBackground(() -> {
                eventService.assignTask(manager, application, task);
                return null;
            }, ignored -> {
                refresh.run();
                refreshUndo();
                Toast.success(eventList, "“" + task.getDescription() + "” was assigned to " + who + ".");
            }, "The task could not be assigned. Please try again.");
        });
    }

    private void issueCertificate(VolunteerApplication application, Button source, Runnable refresh) {
        String who = application.getVolunteer().getName();
        Alert confirm = styledAlert(Alert.AlertType.CONFIRMATION, "Issue certificate");
        confirm.setHeaderText("Issue a certificate to " + who + "?");
        confirm.setContentText("It thanks them for volunteering at “" + application.getEvent().getName()
                + "”. They are notified and can view it on their Volunteer page.");
        ButtonType issue = new ButtonType("Issue certificate", ButtonBar.ButtonData.OK_DONE);
        confirm.getButtonTypes().setAll(ButtonType.CANCEL, issue);
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != issue) {
            return;
        }
        source.setDisable(true);
        runInBackground(() -> eventService.issueCertificate(manager, application),
                certificate -> {
                    refresh.run();
                    refreshUndo();
                    Toast.success(eventList, "Certificate " + certificate.getCertificateId() + " issued to " + who + ".");
                }, "The certificate could not be issued. Please try again.");
    }

    // ---------- Tasks ----------

    private void showTasks(Event event, boolean cancelled) {
        VBox list = new VBox(10);
        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(260);
        scroll.setStyle("-fx-background-color: transparent;");
        Dialog<Void> dialog = new Dialog<>();
        stayOpenWhileSaving(dialog);

        TextField description = new TextField();
        description.setPromptText("e.g. Welcome guests at the entrance");
        ChipGroup skills = new ChipGroup(skillNames);
        Label skillsLabel = new Label("Required skills (optional)");
        skillsLabel.getStyleClass().add("field-label");
        Label error = new Label();
        error.getStyleClass().add("error-text");
        error.setWrapText(true);
        Button add = new Button("Add task");
        add.setGraphic(new FontIcon("mdi2p-plus"));
        add.getStyleClass().add("btn-accent");
        VBox descriptionField = field("Task *", description);
        HBox.setHgrow(descriptionField, Priority.ALWAYS);
        HBox descriptionRow = new HBox(12, descriptionField, add);
        descriptionRow.setAlignment(Pos.BOTTOM_LEFT);
        VBox form = new VBox(8, descriptionRow, skillsLabel, skills);
        setShown(form, !cancelled);

        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            list.getChildren().clear();
            List<com.nonprofit.model.Task> tasks = eventService.getTasks(event);
            if (tasks.isEmpty()) {
                Label none = new Label("No tasks yet. Add the jobs volunteers will do at this event, then assign them from “Applications”.");
                none.getStyleClass().add("caption");
                none.setWrapText(true);
                list.getChildren().add(none);
            }
            for (com.nonprofit.model.Task task : tasks) {
                Label name = new Label(task.getDescription());
                name.getStyleClass().add("event-name");
                Label needs = meta("mdi2s-star-outline", task.getRequiredSkills().isEmpty()
                        ? "No special skills" : String.join(", ", task.getRequiredSkills()));
                Label who = meta("mdi2a-account-outline", task.getAssignedVolunteers().isEmpty()
                        ? "Nobody assigned yet"
                        : String.join(", ", task.getAssignedVolunteers().stream().map(v -> v.getName()).toList()));
                VBox info = new VBox(6, name, needs, who);
                HBox.setHgrow(info, Priority.ALWAYS);
                HBox row = new HBox(12, info);
                row.setAlignment(Pos.CENTER_LEFT);
                if (!cancelled && event.getStatus() != EventStatus.COMPLETED) {
                    Button find = new Button("Find volunteers");
                    find.setGraphic(new FontIcon("mdi2a-account-search-outline"));
                    find.getStyleClass().add("btn-secondary");
                    find.setMinWidth(Region.USE_PREF_SIZE);
                    find.setOnAction(e -> showMatches(task, fill[0]));
                    row.getChildren().add(find);
                }
                row.getStyleClass().add("event-row");
                list.getChildren().add(row);
            }
        };
        add.setOnAction(e -> {
            String task = description.getText();
            List<String> required = skills.getSelected();
            Background.save(dialog.getDialogPane(), add, () -> eventService.addTask(event, task, required), saved -> {
                description.clear();
                skills.setSelected(List.of());
                error.setText("");
                fill[0].run();
            }, "The task could not be saved. Check your connection and try again.", error::setText);
        });
        fill[0].run();

        VBox content = new VBox(12, form, error, scroll);
        content.setPrefWidth(640);
        content.setStyle("-fx-padding: 8 8 0 8;");
        dialog.initOwner(eventList.getScene().getWindow());
        dialog.getDialogPane().getStylesheets().addAll(eventList.getScene().getStylesheets());
        dialog.setTitle("Event tasks");
        dialog.setHeaderText("Tasks for “" + event.getName() + "”");
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.showAndWait();
        showEvents();
    }

    /** Ranks the approved volunteers for the task with the strategy the manager picks (Strategy pattern). */
    private void showMatches(com.nonprofit.model.Task task, Runnable refreshTasks) {
        ComboBox<IMatchingStrategy> strategy = new ComboBox<>(FXCollections.observableArrayList(
                new BestOverallStrategy(), new SkillMatchingStrategy(),
                new AvailabilityMatchingStrategy(), new PreferenceMatchingStrategy()));
        strategy.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(IMatchingStrategy option) {
                return option == null ? "" : option.getName();
            }

            @Override
            public IMatchingStrategy fromString(String text) {
                return null;
            }
        });
        strategy.getSelectionModel().selectFirst();

        VBox list = new VBox(10);
        Label error = new Label();
        error.getStyleClass().add("error-text");
        error.setWrapText(true);
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            list.getChildren().clear();
            List<VolunteerMatch> matches = eventService.rankVolunteers(task, strategy.getValue());
            if (matches.isEmpty()) {
                Label none = new Label("No approved volunteers are free for this task. Approve volunteers from “Applications” first.");
                none.getStyleClass().add("caption");
                none.setWrapText(true);
                list.getChildren().add(none);
            }
            for (VolunteerMatch match : matches) {
                list.getChildren().add(matchRow(match, task, error, () -> {
                    fill[0].run();
                    refreshTasks.run();
                }));
            }
        };
        strategy.valueProperty().addListener((obs, was, is) -> fill[0].run());
        fill[0].run();

        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(320);
        scroll.setStyle("-fx-background-color: transparent;");
        VBox content = new VBox(12, field("Rank by", strategy), error, scroll);
        content.setPrefWidth(560);
        content.setStyle("-fx-padding: 8 8 0 8;");
        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(eventList.getScene().getWindow());
        dialog.getDialogPane().getStylesheets().addAll(eventList.getScene().getStylesheets());
        dialog.setTitle("Find volunteers");
        dialog.setHeaderText("Volunteers for “" + task.getDescription() + "”");
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.showAndWait();
    }

    private Node matchRow(VolunteerMatch match, com.nonprofit.model.Task task, Label error, Runnable refresh) {
        Volunteer volunteer = match.volunteer();
        Label name = new Label(volunteer.getName());
        name.getStyleClass().add("event-name");
        long percent = Math.round(match.score() * 100);
        HBox titleRow = new HBox(10, name, badge(percent + "% match",
                percent >= 70 ? "badge-success" : percent >= 40 ? "badge-warning" : "badge-neutral"));
        titleRow.setAlignment(Pos.CENTER_LEFT);
        VBox info = new VBox(6, titleRow, meta("mdi2s-star-outline", volunteer.getSkills().isEmpty()
                ? "No skills listed" : String.join(", ", volunteer.getSkills())));
        for (String warning : match.warnings()) {
            info.getChildren().add(meta("mdi2a-alert-outline", warning));
        }
        HBox.setHgrow(info, Priority.ALWAYS);

        Button assign = new Button("Assign");
        assign.getStyleClass().add("btn-primary");
        assign.setMinWidth(Region.USE_PREF_SIZE);
        assign.setOnAction(e -> {
            assign.setDisable(true);
            Background.run(() -> {
                eventService.assignTask(requireManager(),
                        eventService.findApplication(task.getEvent(), volunteer.getId()), task);
                return null;
            }, ignored -> {
                error.setText("");
                refresh.run();
                refreshUndo();
            }, "The task could not be assigned. Please try again.", message -> {
                assign.setDisable(false);
                error.setText(message);
            });
        });
        HBox row = new HBox(12, info, assign);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("event-row");
        return row;
    }

    private static Label applicationBadge(String status) {
        return switch (status) {
            case VolunteerApplication.APPROVED -> badge("Approved", "badge-success");
            case VolunteerApplication.REJECTED -> badge("Rejected", "badge-danger");
            case VolunteerApplication.WITHDRAWN -> badge("Withdrawn", "badge-neutral");
            default -> badge("Pending", "badge-warning");
        };
    }

    // ---------- Publish / cancel ----------

    private void confirmPublish(Event event, Button source) {
        Alert confirm = styledAlert(Alert.AlertType.CONFIRMATION, "Publish event");
        confirm.setHeaderText("Publish “" + event.getName() + "”?");
        confirm.setContentText("It will be announced to all volunteers and donors through their preferred channel.");
        ButtonType publish = new ButtonType("Publish", ButtonBar.ButtonData.OK_DONE);
        confirm.getButtonTypes().setAll(ButtonType.CANCEL, publish);
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != publish) {
            return;
        }
        source.setDisable(true);
        runInBackground(() -> {
            requireManager().publishEvent(event);
            return null;
        }, ignored -> {
            showEvents();
            Toast.success(eventList, "“" + event.getName() + "” is published and announced to volunteers and donors.");
        }, "The event could not be published. Please try again.");
    }

    /** The logged-in event manager, who runs events through the EventFacade. */
    private EventManager requireManager() {
        if (manager == null) {
            throw new IllegalStateException("Only event managers can manage events.");
        }
        return manager;
    }

    /** Confirms a lifecycle step (start / complete), then runs it in the background. */
    private void confirmLifecycle(Event event, Button source, String title, String header, String content,
                                  String action, Runnable work, String success) {
        Alert confirm = styledAlert(Alert.AlertType.CONFIRMATION, title);
        confirm.setHeaderText(header);
        confirm.setContentText(content);
        ButtonType ok = new ButtonType(action, ButtonBar.ButtonData.OK_DONE);
        confirm.getButtonTypes().setAll(ButtonType.CANCEL, ok);
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ok) {
            return;
        }
        source.setDisable(true);
        runInBackground(() -> {
            work.run();
            return null;
        }, ignored -> {
            showEvents();
            Toast.success(eventList, success);
        }, "The event could not be updated. Please try again.");
    }

    // ---------- Attendees (tickets) ----------

    /** Ticket holders and the waiting list; attendance can be marked while the event is ongoing. */
    private void showAttendees(Event event) {
        VBox list = new VBox(10);
        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(320);
        scroll.setStyle("-fx-background-color: transparent;");
        Label summary = new Label();
        summary.getStyleClass().add("caption");
        Dialog<Void> dialog = new Dialog<>();
        stayOpenWhileSaving(dialog);
        Label error = new Label();
        error.getStyleClass().add("error-text");
        error.setWrapText(true);

        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            list.getChildren().clear();
            List<Ticket> tickets = event.getTickets();
            long attended = tickets.stream().filter(Ticket::isAttended).count();
            summary.setText(event.getAttendeeCount() + " of " + event.getCapacity() + " places taken · "
                    + attended + " attended · " + event.getWaitingList().size() + " waiting");
            if (tickets.isEmpty()) {
                Label none = new Label("Nobody has a ticket yet.");
                none.getStyleClass().add("caption");
                list.getChildren().add(none);
            }
            for (Ticket ticket : tickets) {
                Label name = new Label(ticket.getHolder().getName());
                name.getStyleClass().add("event-name");
                Label type = meta("mdi2t-ticket-outline", ticket.getTypeLabel()
                        + (ticket.getPrice() > 0 ? String.format(" · EGP %,.2f", ticket.getPrice()) : " · Free"));
                VBox info = new VBox(6, name, type);
                HBox.setHgrow(info, Priority.ALWAYS);
                HBox row = new HBox(12, info);
                row.setAlignment(Pos.CENTER_LEFT);
                if (ticket.isAttended()) {
                    row.getChildren().add(badge("Attended", "badge-success"));
                } else if (event.getStatus() == EventStatus.ONGOING) {
                    Button mark = new Button("Mark attended");
                    mark.getStyleClass().add("btn-accent");
                    mark.setMinWidth(Region.USE_PREF_SIZE);
                    mark.setOnAction(e -> {
                        Background.save(dialog.getDialogPane(), mark, () -> {
                            eventService.markAttendance(event, ticket);
                            return null;
                        }, done -> {
                            error.setText("");
                            fill[0].run();
                        }, "Attendance could not be saved. Check your connection and try again.", message -> {
                            dialog.close(); // reloads the events, so the ticket shows what is really saved
                            Toast.error(eventList, message);
                        });
                    });
                    row.getChildren().add(mark);
                }
                row.getStyleClass().add("event-row");
                list.getChildren().add(row);
            }
            if (!event.getWaitingList().isEmpty()) {
                Label waitingTitle = new Label("Waiting list");
                waitingTitle.getStyleClass().add("field-label");
                list.getChildren().add(waitingTitle);
                int position = 1;
                for (User user : event.getWaitingList()) {
                    list.getChildren().add(meta("mdi2a-account-clock-outline", position++ + ". " + user.getName()));
                }
            }
        };
        fill[0].run();

        VBox content = new VBox(12, summary, error, scroll);
        content.setPrefWidth(560);
        content.setStyle("-fx-padding: 8 8 0 8;");
        dialog.initOwner(eventList.getScene().getWindow());
        dialog.getDialogPane().getStylesheets().addAll(eventList.getScene().getStylesheets());
        dialog.setTitle("Attendees");
        dialog.setHeaderText("Attendees of “" + event.getName() + "”");
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.showAndWait();
        showEvents();
    }

    private void confirmCancel(Event event, EventStatus status, Button source) {
        TextField reason = new TextField();
        reason.setPromptText("e.g. Bad weather forecast");
        Label error = new Label();
        error.getStyleClass().add("error-text");
        error.setWrapText(true);
        Label hint = new Label((status.isPublished()
                ? "Volunteers and donors will be told that this event is cancelled, with your reason."
                : "Volunteers were told about this event, so they will be told it is cancelled, with your reason.")
                + " Approved volunteers also get a personal message.");
        hint.getStyleClass().add("caption");
        hint.setWrapText(true);

        Label fieldLabel = new Label("Reason *");
        fieldLabel.getStyleClass().add("field-label");
        VBox content = new VBox(10, hint, new VBox(6, fieldLabel, reason), error);
        content.setPrefWidth(420);
        content.setStyle("-fx-padding: 8 8 0 8;");

        Dialog<String> dialog = new Dialog<>();
        dialog.initOwner(eventList.getScene().getWindow());
        dialog.getDialogPane().getStylesheets().addAll(eventList.getScene().getStylesheets());
        dialog.setTitle("Cancel event");
        dialog.setHeaderText("Cancel “" + event.getName() + "”?");
        dialog.getDialogPane().setContent(content);
        ButtonType confirmType = new ButtonType("Cancel event", ButtonBar.ButtonData.OK_DONE);
        ButtonType keepType = new ButtonType("Keep event", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(keepType, confirmType);
        dialog.getDialogPane().lookupButton(confirmType).getStyleClass().add("btn-danger");
        dialog.getDialogPane().lookupButton(confirmType).addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            if (reason.getText().isBlank()) {
                error.setText("Give a reason for the cancellation.");
                e.consume();
            }
        });
        dialog.setResultConverter(button -> button == confirmType ? reason.getText() : null);
        DialogSize.fit(dialog, error.textProperty());

        dialog.showAndWait().ifPresent(why -> {
            source.setDisable(true);
            runInBackground(() -> {
                requireManager().cancelEvent(event, why);
                return null;
            }, ignored -> {
                showEvents();
                Toast.success(eventList, "“" + event.getName() + "” was cancelled.");
            }, "The event could not be cancelled. Please try again.");
        });
    }

    // ---------- Create ----------

    @FXML
    private void onCreateEvent() {
        showEventForm(null);
    }

    /** The form for a new event, or for changing the given one (everything except its type). */
    private void showEventForm(Event editing) {
        ComboBox<String> type = new ComboBox<>(FXCollections.observableArrayList(
                TYPE_FUNDRAISER, TYPE_WORKSHOP, TYPE_OUTREACH));
        type.getSelectionModel().select(TYPE_FUNDRAISER);
        type.setMaxWidth(Double.MAX_VALUE);
        TextField name = new TextField();
        name.setPromptText("e.g. Winter clothes drive");
        DatePicker date = new DatePicker(LocalDate.now().plusDays(7));
        date.setMaxWidth(Double.MAX_VALUE);
        TextField time = new TextField("10:00");
        time.setPromptText("HH:mm, e.g. 18:30");
        TextField location = new TextField();
        location.setPromptText("e.g. ATHAR main office, Cairo");
        Spinner<Integer> capacity = new Spinner<>(1, 100000, 50, 5);
        capacity.setEditable(true);
        capacity.setMaxWidth(Double.MAX_VALUE);

        // Type-specific fields (UML: Fundraiser / Workshop / OutreachProgram)
        TextField targetAmount = new TextField();
        targetAmount.setPromptText("e.g. 50000");
        TextField ticketPrice = new TextField();
        ticketPrice.setPromptText("e.g. 300 (tax added on top)");
        TextField instructor = new TextField();
        TextField materials = new TextField();
        materials.setPromptText("Optional");
        TextField targetArea = new TextField();
        targetArea.setPromptText("e.g. Imbaba, Giza");
        if (editing != null) {
            type.setValue(editing.getTypeLabel());
            type.setDisable(true);
            name.setText(editing.getName());
            LocalDateTime when = LocalDateTime.ofInstant(Instant.ofEpochMilli(editing.getDate().getTime()), ZoneId.systemDefault());
            date.setValue(when.toLocalDate());
            time.setText(when.toLocalTime().truncatedTo(ChronoUnit.MINUTES).toString());
            location.setText(editing.getLocation());
            capacity.getValueFactory().setValue(editing.getCapacity());
            if (editing instanceof Fundraiser fundraiser) {
                targetAmount.setText(plain(fundraiser.getTargetAmount()));
                ticketPrice.setText(plain(fundraiser.getTicketPrice()));
            } else if (editing instanceof Workshop workshop) {
                instructor.setText(workshop.getInstructor());
                materials.setText(workshop.getMaterials());
            } else if (editing instanceof OutreachProgram program) {
                targetArea.setText(program.getTargetArea());
            }
        }

        GridPane form = new GridPane();
        form.setHgap(16);
        form.setVgap(12);
        addField(form, 0, 0, "Event type *", type);
        addField(form, 0, 1, "Event name *", name);
        addField(form, 1, 0, "Date *", date);
        addField(form, 1, 1, "Time *", time);
        addField(form, 2, 0, "Location *", location);
        addField(form, 2, 1, "Capacity *", capacity);
        HBox fundraiserFields = new HBox(16, field("Target amount (EGP) *", targetAmount),
                field("Ticket price (EGP) *", ticketPrice));
        fundraiserFields.getChildren().forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));
        HBox workshopFields = new HBox(16, field("Instructor *", instructor), field("Materials", materials));
        workshopFields.getChildren().forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));
        VBox outreachFields = field("Target area *", targetArea);
        form.add(fundraiserFields, 0, 3, 2, 1);
        form.add(workshopFields, 0, 3, 2, 1);
        form.add(outreachFields, 0, 3, 2, 1);
        Runnable showTypeFields = () -> {
            setShown(fundraiserFields, TYPE_FUNDRAISER.equals(type.getValue()));
            setShown(workshopFields, TYPE_WORKSHOP.equals(type.getValue()));
            setShown(outreachFields, TYPE_OUTREACH.equals(type.getValue()));
        };
        type.valueProperty().addListener((obs, was, is) -> showTypeFields.run());
        showTypeFields.run();

        Label error = new Label();
        error.getStyleClass().add("error-text");
        error.setWrapText(true);
        Label note = new Label(editing == null
                ? "Volunteers are notified as soon as you create the event. Publish it later to announce it to donors too."
                : "Attendees and approved volunteers are told if the date, time or place changes."
                        + (editing instanceof Fundraiser ? " A new ticket price applies only to new tickets." : ""));
        note.getStyleClass().add("caption");
        note.setWrapText(true);

        VBox content = new VBox(12, form, note, error);
        content.setPrefWidth(560);
        content.setStyle("-fx-padding: 8 8 0 8;");

        Dialog<Event> dialog = new Dialog<>();
        dialog.initOwner(eventList.getScene().getWindow());
        dialog.getDialogPane().getStylesheets().addAll(eventList.getScene().getStylesheets());
        dialog.setTitle(editing == null ? "Create event" : "Edit event");
        dialog.setHeaderText(editing == null ? "New event" : "Edit “" + editing.getName() + "”");
        dialog.getDialogPane().setContent(content);
        ButtonType createType = new ButtonType(editing == null ? "Create and notify volunteers" : "Save changes",
                ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, createType);

        stayOpenWhileSaving(dialog);
        Button create = (Button) dialog.getDialogPane().lookupButton(createType);
        // The dialog closes only once the event is saved, so nothing typed is lost
        create.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            e.consume();
            error.setText("");
            try {
                capacity.commitValue();
                Date when = toDate(date.getValue(), time.getText());
                EventCreator creator = createEventCreator(type.getValue(), targetAmount.getText(),
                        ticketPrice.getText(), instructor.getText(), materials.getText(), targetArea.getText());
                String eventName = name.getText();
                String place = location.getText();
                int seats = capacity.getValue();
                Background.save(dialog.getDialogPane(), create,
                        () -> {
                            if (editing == null) {
                                return requireManager().createEvent(creator, eventName, when, place, seats);
                            }
                            requireManager().editEvent(editing, creator, eventName, when, place, seats);
                            return editing;
                        }, dialog::setResult,
                        "The event could not be saved. Check your connection and try again.", error::setText);
            } catch (IllegalArgumentException ex) {
                error.setText(ex.getMessage());
            } catch (RuntimeException ex) {
                ex.printStackTrace();
                error.setText("Check the form: one of the values is not valid.");
            }
        });
        dialog.setResultConverter(button -> null);
        DialogSize.fit(dialog, type.valueProperty(), error.textProperty());

        java.util.Optional<Event> saved = dialog.showAndWait();
        if (editing != null) {
            showEvents(); // also after a failed save, so the list shows what is really saved
            saved.ifPresent(event -> Toast.success(eventList, "“" + event.getName() + "” was updated."));
            return;
        }
        saved.ifPresent(event -> {
            statusFilter.getSelectionModel().select(SHOW_ALL);
            showEvents();
            // Automatic announcement to volunteers (Observer), off the UI thread
            runInBackground(() -> {
                eventService.announceNewEvent(event);
                return null;
            }, ignored -> Toast.success(eventList,
                    "“" + event.getName() + "” was created and announced to volunteers."),
                    "The event was created, but volunteers could not be notified.");
        });
    }

    /** 50000.0 as "50000", so it can be edited. */
    private static String plain(double amount) {
        return BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString();
    }

    /** Picks the concrete creator for the chosen event type (Factory Method). */
    private static EventCreator createEventCreator(String type, String targetAmount, String ticketPrice,
                                                   String instructor, String materials, String targetArea) {
        if (TYPE_FUNDRAISER.equals(type)) {
            return new FundraiserCreator(parseAmount(targetAmount, "Target amount"),
                    parseAmount(ticketPrice, "Ticket price"));
        } else if (TYPE_WORKSHOP.equals(type)) {
            return new WorkshopCreator(instructor, materials);
        } else if (TYPE_OUTREACH.equals(type)) {
            return new OutreachProgramCreator(targetArea);
        }
        return null;
    }

    private static Date toDate(LocalDate day, String time) {
        if (day == null) {
            throw new IllegalArgumentException("Choose the event date.");
        }
        LocalTime at;
        try {
            at = LocalTime.parse(time.trim());
        } catch (DateTimeParseException | NullPointerException e) {
            throw new IllegalArgumentException("Enter the time as HH:mm, e.g. 18:30.");
        }
        return Date.from(LocalDateTime.of(day, at).atZone(ZoneId.systemDefault()).toInstant());
    }

    private static Double parseAmount(String text, String fieldName) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Double.parseDouble(text.trim().replace(",", ""));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(fieldName + " must be a number.");
        }
    }

    private static void addField(GridPane form, int row, int column, String label, Control control) {
        VBox box = field(label, control);
        form.add(box, column, row);
    }

    private static VBox field(String label, Control control) {
        Label fieldLabel = new Label(label);
        fieldLabel.getStyleClass().add("field-label");
        control.setMaxWidth(Double.MAX_VALUE);
        VBox box = new VBox(6, fieldLabel, control);
        box.setMaxWidth(Double.MAX_VALUE);
        GridPane.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    private static void setShown(Region node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }

    /** Background.save locks the dialog; closing it before the answer would hide what happened. */
    private static void stayOpenWhileSaving(Dialog<?> dialog) {
        DialogPane pane = dialog.getDialogPane();
        dialog.setOnCloseRequest(e -> {
            if (pane.isDisable()) {
                e.consume();
            }
        });
        // The window's X hides the dialog even when the request above is refused
        pane.getScene().getWindow().addEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST, e -> {
            if (pane.isDisable()) {
                e.consume();
            }
        });
    }

    private Alert styledAlert(Alert.AlertType type, String title) {
        Alert alert = new Alert(type);
        alert.initOwner(eventList.getScene().getWindow());
        alert.getDialogPane().getStylesheets().addAll(eventList.getScene().getStylesheets());
        alert.setTitle(title);
        return alert;
    }

    /** Runs work off the UI thread (publishing sends messages to every user). */
    private <T> void runInBackground(Callable<T> work, Consumer<T> onSuccess, String fallbackError) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
        task.setOnSucceeded(e -> onSuccess.accept(task.getValue()));
        task.setOnFailed(e -> {
            Throwable error = task.getException();
            boolean userError = error instanceof IllegalArgumentException || error instanceof IllegalStateException;
            if (!userError) {
                error.printStackTrace();
            }
            showEvents();
            Toast.error(eventList, userError ? error.getMessage() : fallbackError);
        });
        Thread worker = new Thread(task, "events-worker");
        worker.setDaemon(true);
        worker.start();
    }
}
