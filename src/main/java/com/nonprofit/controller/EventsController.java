package com.nonprofit.controller;

import com.nonprofit.model.Event;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.pattern.factory.event.EventCreator;
import com.nonprofit.pattern.factory.event.FundraiserCreator;
import com.nonprofit.pattern.factory.event.OutreachProgramCreator;
import com.nonprofit.pattern.factory.event.WorkshopCreator;
import com.nonprofit.service.EventService;
import com.nonprofit.view.Toast;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;

import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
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
    private static final String SHOW_PUBLISHED = "Published";
    private static final String SHOW_CANCELLED = "Cancelled";

    private static final String TYPE_FUNDRAISER = "Fundraiser";
    private static final String TYPE_WORKSHOP = "Workshop";
    private static final String TYPE_OUTREACH = "Outreach program";

    @FXML private Label totalLabel;
    @FXML private Label draftLabel;
    @FXML private Label publishedLabel;
    @FXML private ComboBox<String> statusFilter;
    @FXML private VBox eventList;
    @FXML private VBox emptyState;
    @FXML private Label emptyLabel;

    private final EventService eventService = new EventService();

    /** Events last loaded from the database; the status filter only re-renders these. */
    private List<Event> loadedEvents = List.of();

    @FXML
    private void initialize() {
        statusFilter.setItems(FXCollections.observableArrayList(SHOW_ALL, SHOW_DRAFTS, SHOW_PUBLISHED, SHOW_CANCELLED));
        statusFilter.getSelectionModel().select(SHOW_ALL);
        statusFilter.valueProperty().addListener((obs, was, is) -> renderEvents());
        showEvents();
    }

    // ---------- List ----------

    /** Reloads the events from the database (off the UI thread), then shows them. */
    private void showEvents() {
        Task<List<Event>> task = new Task<>() {
            @Override
            protected List<Event> call() {
                return eventService.getEvents();
            }
        };
        task.setOnSucceeded(e -> {
            loadedEvents = task.getValue();
            renderEvents();
        });
        task.setOnFailed(e -> {
            task.getException().printStackTrace();
            Toast.error(eventList, "Events could not be loaded. Check your connection and try again.");
        });
        Thread worker = new Thread(task, "events-loader");
        worker.setDaemon(true);
        worker.start();
    }

    private void renderEvents() {
        List<Event> events = loadedEvents;
        totalLabel.setText(String.valueOf(events.size()));
        draftLabel.setText(String.valueOf(events.stream().filter(e -> e.getStatus() == EventStatus.DRAFT).count()));
        publishedLabel.setText(String.valueOf(events.stream().filter(e -> e.getStatus() == EventStatus.PUBLISHED).count()));

        String filter = statusFilter.getValue();
        eventList.getChildren().clear();
        for (Event event : events) {
            EventStatus status = event.getStatus();
            boolean show = SHOW_ALL.equals(filter)
                    || (SHOW_DRAFTS.equals(filter) && status == EventStatus.DRAFT)
                    || (SHOW_PUBLISHED.equals(filter) && status == EventStatus.PUBLISHED)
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
        Label capacity = meta("mdi2a-account-group-outline", event.getCapacity() + " places");
        HBox metaRow = new HBox(18, when, where, capacity);

        Label details = new Label(event.getDetails());
        details.getStyleClass().add("caption");
        details.setWrapText(true);

        VBox info = new VBox(6, titleRow, metaRow, details);
        HBox.setHgrow(info, Priority.ALWAYS);

        HBox actions = new HBox(8);
        actions.setAlignment(Pos.CENTER_RIGHT);
        if (status == EventStatus.DRAFT) {
            Button publish = new Button("Publish");
            publish.setGraphic(new FontIcon("mdi2b-bullhorn-outline"));
            publish.getStyleClass().add("btn-primary");
            publish.setOnAction(e -> confirmPublish(event, publish));
            actions.getChildren().add(publish);
        }
        if (status != EventStatus.CANCELLED) {
            Button cancel = new Button("Cancel event");
            cancel.getStyleClass().add("btn-ghost");
            cancel.setOnAction(e -> confirmCancel(event, status, cancel));
            actions.getChildren().add(cancel);
        }

        HBox row = new HBox(dateBox, info, actions);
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
        return label;
    }

    private static Label statusBadge(EventStatus status) {
        return switch (status) {
            case DRAFT -> badge("Draft", "badge-warning");
            case PUBLISHED -> badge("Published", "badge-success");
            case CANCELLED -> badge("Cancelled", "badge-danger");
        };
    }

    private static Label badge(String text, String style) {
        Label badge = new Label(text);
        badge.getStyleClass().addAll("badge", style);
        return badge;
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
            eventService.publish(event);
            return null;
        }, ignored -> {
            showEvents();
            Toast.success(eventList, "“" + event.getName() + "” is published and announced to volunteers and donors.");
        }, "The event could not be published. Please try again.");
    }

    private void confirmCancel(Event event, EventStatus status, Button source) {
        TextField reason = new TextField();
        reason.setPromptText("e.g. Bad weather forecast");
        Label error = new Label();
        error.getStyleClass().add("error-text");
        error.setWrapText(true);
        Label hint = new Label(status == EventStatus.PUBLISHED
                ? "Volunteers and donors will be told that this event is cancelled, with your reason."
                : "Volunteers were told about this event, so they will be told it is cancelled, with your reason.");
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

        dialog.showAndWait().ifPresent(why -> {
            source.setDisable(true);
            runInBackground(() -> {
                eventService.cancel(event, why);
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
        Label note = new Label("Volunteers are notified as soon as you create the event. Publish it later to announce it to donors too.");
        note.getStyleClass().add("caption");
        note.setWrapText(true);

        VBox content = new VBox(12, form, note, error);
        content.setPrefWidth(560);
        content.setStyle("-fx-padding: 8 8 0 8;");

        Dialog<Event> dialog = new Dialog<>();
        dialog.initOwner(eventList.getScene().getWindow());
        dialog.getDialogPane().getStylesheets().addAll(eventList.getScene().getStylesheets());
        dialog.setTitle("Create event");
        dialog.setHeaderText("New event");
        dialog.getDialogPane().setContent(content);
        ButtonType createType = new ButtonType("Create and notify volunteers", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, createType);

        Event[] created = new Event[1];
        // Keep the dialog open until the service accepts the form
        dialog.getDialogPane().lookupButton(createType).addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            try {
                capacity.commitValue();
                Date when = toDate(date.getValue(), time.getText());
                EventCreator creator = createEventCreator(type.getValue(), targetAmount.getText(),
                        ticketPrice.getText(), instructor.getText(), materials.getText(), targetArea.getText());
                created[0] = eventService.createEvent(creator, name.getText(), when,
                        location.getText(), capacity.getValue());
            } catch (IllegalArgumentException ex) {
                error.setText(ex.getMessage());
                e.consume();
            } catch (RuntimeException ex) {
                // Saving to the database failed: keep the dialog open so nothing typed is lost
                ex.printStackTrace();
                error.setText("The event could not be saved. Check your connection and try again.");
                e.consume();
            }
        });
        dialog.setResultConverter(button -> button == createType ? created[0] : null);

        dialog.showAndWait().ifPresent(event -> {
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
