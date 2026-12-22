package com.nonprofit.controller;

import com.nonprofit.model.Beneficiary;
import com.nonprofit.model.Donor;
import com.nonprofit.model.Event;
import com.nonprofit.model.Ticket;
import com.nonprofit.model.User;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.pattern.facade.EventFacade;
import com.nonprofit.pattern.factory.payment.CashPaymentCreator;
import com.nonprofit.pattern.factory.payment.CheckPaymentCreator;
import com.nonprofit.pattern.factory.payment.FawryPaymentCreator;
import com.nonprofit.pattern.factory.payment.InstaPayPaymentCreator;
import com.nonprofit.pattern.factory.payment.OnlinePaymentCreator;
import com.nonprofit.pattern.factory.payment.PaymentCreator;
import com.nonprofit.pattern.factory.payment.PaymentException;
import com.nonprofit.service.EventService;
import com.nonprofit.util.UserSession;
import com.nonprofit.view.DialogSize;
import com.nonprofit.view.LoadingState;
import com.nonprofit.view.Toast;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Controller for event-registration.fxml: donors register for fundraisers (paid tickets)
 * and beneficiaries for workshops (free tickets).
 *
 * The screen never decides who may register or what a ticket costs: it asks the event
 * (Factory Method createTicket, through EventService). Registering goes through the
 * EventFacade; registering, cancelling and the waiting list are handled by the event's
 * current state (State pattern).
 */
public class EventRegistrationController {

    private static final String CASH = "Cash";
    private static final String CHECK = "Check";
    private static final String CARD = "Online card";
    private static final String INSTAPAY = "InstaPay";
    private static final String FAWRY = "Fawry";

    @FXML private Label headerTitle;
    @FXML private Label headerCaption;
    @FXML private Label availableLabel;
    @FXML private Label ticketsLabel;
    @FXML private Label waitingLabel;
    @FXML private VBox ticketList;
    @FXML private LoadingState ticketsLoading;
    @FXML private LoadingState eventsLoading;
    @FXML private VBox noTicketsState;
    @FXML private VBox eventList;
    @FXML private VBox emptyState;

    private final EventService eventService = new EventService();
    /** Registering goes through the Events facade (UML: User ..> EventFacade). */
    private final EventFacade eventFacade = new EventFacade();
    private final User user = UserSession.getCurrentUser();

    @FXML
    private void initialize() {
        if (user instanceof Donor) {
            headerTitle.setText("Fundraising events");
            headerCaption.setText("Buy a ticket to attend one of our fundraisers. Ticket prices include 14% tax. "
                    + "If an event is full, join the waiting list and you will be told when a place becomes free.");
        } else if (user instanceof Beneficiary) {
            headerTitle.setText("Workshops");
            headerCaption.setText("Register for a free workshop so we can keep a place for you. "
                    + "If a workshop is full, join the waiting list and you get the next free place automatically.");
        } else {
            headerCaption.setText("Event registration is for donors and beneficiaries.");
        }
        showEvents();
    }

    // ---------- Loading ----------

    private void showEvents() {
        // Not runInBackground: that reloads the events after an error, which would repeat forever here
        Background.run(eventService::getEvents, this::renderEvents,
                "Events could not be loaded. Check your connection and try again.", message -> {
                    ticketsLoading.fail(message);
                    eventsLoading.fail(message);
                    Toast.error(eventList, message);
                });
    }

    private void renderEvents(List<Event> events) {
        List<Event> mine = new ArrayList<>();
        List<Event> available = new ArrayList<>();
        for (Event event : events) {
            if (event.findTicketOf(user) != null) {
                mine.add(event);
            } else if (event.getStatus().isPublished() && eventService.canRegister(event, user)) {
                available.add(event);
            }
        }

        ticketList.getChildren().clear();
        for (Event event : mine) {
            ticketList.getChildren().add(ticketRow(event, event.findTicketOf(user)));
        }
        eventList.getChildren().clear();
        for (Event event : available) {
            eventList.getChildren().add(eventRow(event));
        }

        availableLabel.setText(String.valueOf(available.size()));
        ticketsLabel.setText(String.valueOf(mine.size()));
        waitingLabel.setText(String.valueOf(available.stream().filter(e -> e.isWaiting(user)).count()));
        ticketsLoading.hide();
        eventsLoading.hide();
        setShown(noTicketsState, mine.isEmpty());
        setShown(emptyState, available.isEmpty());
    }

    // ---------- Rows ----------

    /** An event the user can register for (or is waiting for). */
    private Node eventRow(Event event) {
        double price = eventService.getTicketPrice(event, user);
        VBox info = eventInfo(event);
        info.getChildren().add(meta("mdi2t-ticket-outline", (price > 0
                ? String.format("Ticket EGP %,.2f (incl. tax)", price) : "Free")
                + " · " + event.getPlacesLeft() + " of " + event.getCapacity() + " places left"));

        HBox actions = actions();
        if (event.isWaiting(user)) {
            int position = event.getWaitingList().stream().map(User::getId).toList().indexOf(user.getId()) + 1;
            actions.getChildren().add(badge("Waiting list #" + position, "badge-gold"));
            Button leave = new Button("Leave waiting list");
            leave.getStyleClass().add("btn-ghost");
            leave.setOnAction(e -> run(leave, () -> eventService.leaveWaitingList(event, user),
                    "You left the waiting list for “" + event.getName() + "”."));
            actions.getChildren().add(leave);
        } else if (event.getStatus() == EventStatus.FULL) {
            Button join = new Button("Join waiting list");
            join.setGraphic(new FontIcon("mdi2a-account-clock-outline"));
            join.getStyleClass().add("btn-secondary");
            join.setOnAction(e -> register(event, null, join));
            actions.getChildren().add(join);
        } else {
            Button register = new Button(price > 0 ? "Buy ticket" : "Register");
            register.setGraphic(new FontIcon("mdi2t-ticket-outline"));
            register.getStyleClass().add("btn-primary");
            register.setOnAction(e -> {
                if (price > 0) {
                    choosePayment(event, price).ifPresent(creator -> register(event, creator, register));
                } else {
                    register(event, null, register);
                }
            });
            actions.getChildren().add(register);
        }
        return row(event, info, actions);
    }

    /** An event the user holds a ticket for, in any state. */
    private Node ticketRow(Event event, Ticket ticket) {
        VBox info = eventInfo(event);
        info.getChildren().add(meta("mdi2t-ticket-outline", ticket.getTypeLabel() + " ticket"
                + (ticket.getPrice() > 0 ? String.format(" · paid EGP %,.2f", ticket.getPrice()) : " · Free")));

        HBox actions = actions();
        if (ticket.isAttended()) {
            actions.getChildren().add(badge("Attended", "badge-success"));
        }
        if (event.getStatus().isPublished()) {
            Button cancel = new Button("Cancel registration");
            cancel.getStyleClass().add("btn-ghost");
            cancel.setOnAction(e -> confirmCancel(event, ticket, cancel));
            actions.getChildren().add(cancel);
        }
        return row(event, info, actions);
    }

    private VBox eventInfo(Event event) {
        Label name = new Label(event.getName());
        name.getStyleClass().add("event-name");
        HBox titleRow = new HBox(10, name, badge(event.getTypeLabel(), "badge-info"), statusBadge(event.getStatus()));
        titleRow.setAlignment(Pos.CENTER_LEFT);

        Label when = meta("mdi2c-clock-outline",
                new SimpleDateFormat("EEE, MMM d, yyyy · HH:mm", Locale.ENGLISH).format(event.getDate()));
        Label where = meta("mdi2m-map-marker-outline", event.getLocation());

        Label details = new Label(event.getDetails());
        details.getStyleClass().add("caption");
        details.setWrapText(true);

        VBox info = new VBox(6, titleRow, new HBox(18, when, where), details);
        HBox.setHgrow(info, Priority.ALWAYS);
        return info;
    }

    private static Node row(Event event, VBox info, HBox actions) {
        Label month = new Label(new SimpleDateFormat("MMM", Locale.ENGLISH).format(event.getDate()).toUpperCase());
        month.getStyleClass().add("event-date-month");
        Label day = new Label(new SimpleDateFormat("d").format(event.getDate()));
        day.getStyleClass().add("event-date-day");
        VBox dateBox = new VBox(0, month, day);
        dateBox.getStyleClass().add("event-date");

        HBox row = new HBox(dateBox, info, actions);
        row.getStyleClass().add("event-row");
        if (event.getStatus() == EventStatus.CANCELLED) {
            row.getStyleClass().add("cancelled");
        }
        return row;
    }

    private static HBox actions() {
        HBox actions = new HBox(8);
        actions.setAlignment(Pos.CENTER_RIGHT);
        return actions;
    }

    // ---------- Actions ----------

    /** Registers through the event's current state: a ticket when Open, the waiting list when Full. */
    private void register(Event event, PaymentCreator paymentCreator, Button source) {
        source.setDisable(true);
        runInBackground(() -> eventFacade.registerForEvent(user, event, paymentCreator), ticket -> {
            showEvents();
            Toast.success(eventList, ticket != null
                    ? "You are registered for “" + event.getName() + "”. Your ticket is under My tickets."
                    : "“" + event.getName() + "” is full, so you joined the waiting list.");
        }, "Your registration could not be saved. Check your connection and try again.");
    }

    private void confirmCancel(Event event, Ticket ticket, Button source) {
        Alert confirm = styledAlert(Alert.AlertType.CONFIRMATION, "Cancel registration");
        confirm.setHeaderText("Cancel your registration for “" + event.getName() + "”?");
        confirm.setContentText("Your place is given to the next person waiting."
                + (ticket.getPrice() > 0 ? " Ticket payments are not refunded automatically; please contact us about yours." : ""));
        ButtonType yes = new ButtonType("Cancel registration", ButtonBar.ButtonData.OK_DONE);
        ButtonType keep = new ButtonType("Keep my ticket", ButtonBar.ButtonData.CANCEL_CLOSE);
        confirm.getButtonTypes().setAll(keep, yes);
        if (confirm.showAndWait().orElse(keep) != yes) {
            return;
        }
        run(source, () -> eventService.cancelRegistration(event, ticket),
                "Your registration for “" + event.getName() + "” was cancelled.");
    }

    private void run(Button source, Runnable work, String success) {
        source.setDisable(true);
        runInBackground(() -> {
            work.run();
            return null;
        }, ignored -> {
            showEvents();
            Toast.success(eventList, success);
        }, "Your change could not be saved. Check your connection and try again.");
    }

    // ---------- Payment (Factory Method: PaymentCreator) ----------

    /** Asks how the donor pays for the ticket; returns the matching PaymentCreator. */
    private java.util.Optional<PaymentCreator> choosePayment(Event event, double price) {
        ComboBox<String> method = new ComboBox<>(FXCollections.observableArrayList(CASH, CHECK, CARD, INSTAPAY, FAWRY));
        method.getSelectionModel().select(CASH);
        method.setMaxWidth(Double.MAX_VALUE);

        TextField checkNumber = field("Check number");
        TextField bankName = field("Bank name");
        TextField cardHolder = field("Card holder name");
        TextField cardNumber = field("Card number (16 digits)");
        TextField expiry = field("Expiry MM/YY");
        TextField cvv = field("CVV");
        TextField instaPay = field("name@instapay");
        TextField mobile = field("Mobile number, e.g. 01012345678");

        VBox checkBox = new VBox(8, checkNumber, bankName);
        VBox cardBox = new VBox(8, cardHolder, cardNumber, new HBox(8, expiry, cvv));
        VBox instaPayBox = new VBox(8, instaPay);
        VBox fawryBox = new VBox(8, mobile);
        Runnable showFields = () -> {
            setShown(checkBox, CHECK.equals(method.getValue()));
            setShown(cardBox, CARD.equals(method.getValue()));
            setShown(instaPayBox, INSTAPAY.equals(method.getValue()));
            setShown(fawryBox, FAWRY.equals(method.getValue()));
        };
        method.valueProperty().addListener((obs, old, now) -> showFields.run());
        showFields.run();

        Label total = new Label(String.format("Total: EGP %,.2f (ticket + 14%% tax)", price));
        total.getStyleClass().add("event-name");
        Label methodLabel = new Label("Payment method *");
        methodLabel.getStyleClass().add("field-label");
        VBox content = new VBox(12, total, new VBox(6, methodLabel, method), checkBox, cardBox, instaPayBox, fawryBox);
        content.setPrefWidth(420);
        content.setStyle("-fx-padding: 8 8 0 8;");

        Dialog<PaymentCreator> dialog = new Dialog<>();
        dialog.initOwner(eventList.getScene().getWindow());
        dialog.getDialogPane().getStylesheets().addAll(eventList.getScene().getStylesheets());
        dialog.setTitle("Buy ticket");
        dialog.setHeaderText("Ticket for “" + event.getName() + "”");
        dialog.getDialogPane().setContent(content);
        ButtonType pay = new ButtonType("Pay and register", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, pay);
        // Payment details are checked by the payment itself (PaymentException), shown after paying
        dialog.setResultConverter(button -> button != pay ? null : switch (method.getValue()) {
            case CHECK -> new CheckPaymentCreator(checkNumber.getText(), bankName.getText());
            case CARD -> new OnlinePaymentCreator(cardHolder.getText(), cardNumber.getText(),
                    expiry.getText(), cvv.getText());
            case INSTAPAY -> new InstaPayPaymentCreator(instaPay.getText());
            case FAWRY -> new FawryPaymentCreator(mobile.getText());
            default -> new CashPaymentCreator();
        });
        DialogSize.fit(dialog, method.valueProperty());
        return dialog.showAndWait();
    }

    // ---------- Helpers ----------

    /**
     * Runs work off the UI thread. Rule errors (refusals from the event's state, rejected
     * payments) are shown as they are; anything else shows the fallback message.
     */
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
            String message;
            if (error instanceof PaymentException) {
                message = "Payment failed: " + error.getMessage();
            } else if (userError) {
                message = error.getMessage();
            } else {
                error.printStackTrace();
                message = fallbackError;
            }
            showEvents();
            Toast.error(eventList, message);
        });
        Thread worker = new Thread(task, "event-registration-worker");
        worker.setDaemon(true);
        worker.start();
    }

    private Alert styledAlert(Alert.AlertType type, String title) {
        Alert alert = new Alert(type);
        alert.initOwner(eventList.getScene().getWindow());
        alert.getDialogPane().getStylesheets().addAll(eventList.getScene().getStylesheets());
        alert.setTitle(title);
        return alert;
    }

    private static TextField field(String prompt) {
        TextField field = new TextField();
        field.setPromptText(prompt);
        HBox.setHgrow(field, Priority.ALWAYS);
        return field;
    }

    private static Label statusBadge(EventStatus status) {
        return switch (status) {
            case DRAFT -> badge("Draft", "badge-warning");
            case OPEN -> badge("Registration open", "badge-success");
            case FULL -> badge("Full", "badge-gold");
            case ONGOING -> badge("Happening now", "badge-info");
            case COMPLETED -> badge("Completed", "badge-neutral");
            case CANCELLED -> badge("Cancelled", "badge-danger");
        };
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

    private static void setShown(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }
}
