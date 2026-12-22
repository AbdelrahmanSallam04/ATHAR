package com.nonprofit.controller;

import com.nonprofit.model.Message;
import com.nonprofit.model.User;
import com.nonprofit.pattern.strategy.EmailCommunication;
import com.nonprofit.pattern.strategy.ICommunication;
import com.nonprofit.pattern.strategy.SMSCommunication;
import com.nonprofit.pattern.strategy.SocialMediaCommunication;
import com.nonprofit.service.CommunicationService;
import com.nonprofit.util.UserSession;
import com.nonprofit.view.LoadingState;
import com.nonprofit.view.Toast;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Controller for communications.fxml. Users only receive messages here:
 * they choose their channel (Strategy), read their inbox, and staff can send
 * one announcement to every user.
 */
public class CommunicationsController {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("MMM d, yyyy  HH:mm");
    private static final String SHOW_ALL = "All messages";
    private static final String SHOW_PERSONAL = "Personal";
    private static final String SHOW_ANNOUNCEMENTS = "Announcements";
    private static final int MAX_ANNOUNCEMENT = 1000;

    /** One option card per strategy; the key is the value saved in the database. */
    private record ChannelOption(String code, ICommunication strategy, String icon, String description) {
    }

    private static final List<ChannelOption> CHANNELS = List.of(
            new ChannelOption(User.COMM_EMAIL, new EmailCommunication(), "mdi2e-email-outline",
                    "Sent to your email inbox."),
            new ChannelOption(User.COMM_SMS, new SMSCommunication(), "mdi2c-cellphone-message",
                    "A text message to your phone."),
            new ChannelOption(User.COMM_SOCIAL_MEDIA, new SocialMediaCommunication(), "mdi2a-account-group-outline",
                    "A mention or direct message on our social media."));

    @FXML private VBox signedOutBox;
    @FXML private VBox pageContent;

    @FXML private HBox channelOptions;
    @FXML private Label destinationLabel;
    @FXML private Button savePreferenceButton;

    @FXML private VBox announcementCard;
    @FXML private TextArea announcementField;
    @FXML private Label announcementCount;
    @FXML private Button sendAnnouncementButton;

    @FXML private ComboBox<String> inboxFilter;
    @FXML private VBox messageList;
    @FXML private LoadingState loadingState;
    @FXML private VBox emptyInbox;
    @FXML private Label emptyInboxLabel;

    private final CommunicationService communicationService = new CommunicationService();
    private final ToggleGroup channelGroup = new ToggleGroup();
    private final Map<String, ToggleButton> optionButtons = new LinkedHashMap<>();
    private final List<Message> inbox = new ArrayList<>();

    private User user;

    @FXML
    private void initialize() {
        User sessionUser = UserSession.getCurrentUser();
        if (sessionUser == null || sessionUser.getId() == null) {
            signedOutBox.setVisible(true);
            signedOutBox.setManaged(true);
            pageContent.setVisible(false);
            pageContent.setManaged(false);
            return;
        }

        buildChannelOptions();
        selectChannel(sessionUser.getCommunicationPreference());
        showDestination();

        // Event managers post from their own Announcements page; admins (no admin pages yet) post here
        boolean staff = "ADMIN".equalsIgnoreCase(sessionUser.getRole());
        announcementCard.setVisible(staff);
        announcementCard.setManaged(staff);
        announcementField.textProperty().addListener((obs, was, text) -> updateAnnouncementState());
        updateAnnouncementState();

        inboxFilter.setItems(FXCollections.observableArrayList(SHOW_ALL, SHOW_PERSONAL, SHOW_ANNOUNCEMENTS));
        inboxFilter.getSelectionModel().select(SHOW_ALL);
        inboxFilter.valueProperty().addListener((obs, was, is) -> showInbox());

        // Load the saved user (with their preference) and their inbox from the database
        Background.run(communicationService::getCurrentUser, loaded -> {
            if (loaded == null) {
                showLoadError("Your account could not be loaded.");
                return;
            }
            user = loaded;
            selectChannel(user.getCommunicationPreference());
            updateSaveState();
            loadInbox();
        }, "Your messages could not be loaded. Check your connection and try again.", this::showLoadError);
    }

    // ---------- Preference (Strategy) ----------

    private void buildChannelOptions() {
        for (ChannelOption option : CHANNELS) {
            FontIcon icon = new FontIcon(option.icon());
            icon.setIconSize(22);
            StackPane iconBox = new StackPane(icon);
            iconBox.getStyleClass().add("channel-icon");

            FontIcon check = new FontIcon("mdi2c-check-circle");
            check.setIconSize(20);
            check.getStyleClass().add("channel-check");

            Label name = new Label(option.strategy().getChannelName());
            name.getStyleClass().add("channel-name");
            // No wrapping: a wrapped label inside a button makes JavaFX over-estimate its height
            Label description = new Label(option.description());
            description.getStyleClass().add("caption");
            description.setTextOverrun(OverrunStyle.ELLIPSIS);
            description.setMinWidth(0);

            VBox text = new VBox(2, name, description);
            text.setMinWidth(0);
            HBox.setHgrow(text, Priority.ALWAYS);

            // Compact row: icon | name + description | check mark
            HBox content = new HBox(12, iconBox, text, check);
            content.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            content.setMinWidth(0);

            ToggleButton button = new ToggleButton();
            button.setGraphic(content);
            button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            button.getStyleClass().setAll("channel-option");
            button.setMinWidth(0);
            button.setMaxWidth(Double.MAX_VALUE);
            button.setMaxHeight(Region.USE_PREF_SIZE);
            content.prefWidthProperty().bind(button.widthProperty().subtract(34));
            button.setAccessibleText(option.strategy().getChannelName());
            button.setUserData(option);
            button.setToggleGroup(channelGroup);
            check.visibleProperty().bind(button.selectedProperty());
            HBox.setHgrow(button, Priority.ALWAYS);

            optionButtons.put(option.code(), button);
            channelOptions.getChildren().add(button);
        }

        channelGroup.selectedToggleProperty().addListener((obs, was, now) -> {
            if (now == null && was != null) {
                was.setSelected(true); // one channel is always chosen
                return;
            }
            showDestination();
            updateSaveState();
        });
    }

    private void selectChannel(String code) {
        ToggleButton button = optionButtons.getOrDefault(code, optionButtons.get(User.COMM_EMAIL));
        button.setSelected(true);
    }

    private ChannelOption selectedChannel() {
        Toggle selected = channelGroup.getSelectedToggle();
        return selected == null ? CHANNELS.get(0) : (ChannelOption) selected.getUserData();
    }

    /** Shows where the selected strategy would deliver, e.g. "Messages go to: sara@mail.com". */
    private void showDestination() {
        User target = user != null ? user : UserSession.getCurrentUser();
        destinationLabel.setText("Messages go to: " + selectedChannel().strategy().getDestination(target));
    }

    private void updateSaveState() {
        boolean changed = user != null && !selectedChannel().code().equals(user.getCommunicationPreference());
        savePreferenceButton.setDisable(!changed);
    }

    @FXML
    private void onSavePreference() {
        String code = selectedChannel().code();
        savePreferenceButton.setDisable(true);
        runInBackground(() -> communicationService.updatePreference(user, code), updated -> {
            user = updated;
            updateSaveState();
            Toast.success(savePreferenceButton,
                    "We'll contact you by " + updated.getCommunicationStrategy().getChannelName() + ".");
            loadInbox(); // shows the confirmation sent through the new channel
        }, "Your preference could not be saved. Please try again.");
    }

    // ---------- Announcement (staff only) ----------

    private void updateAnnouncementState() {
        int length = announcementField.getText() == null ? 0 : announcementField.getText().trim().length();
        announcementCount.setText(length + " / " + MAX_ANNOUNCEMENT);
        sendAnnouncementButton.setDisable(length == 0 || length > MAX_ANNOUNCEMENT);
    }

    @FXML
    private void onSendAnnouncement() {
        String text = announcementField.getText();
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.initOwner(announcementField.getScene().getWindow());
        confirm.getDialogPane().getStylesheets().addAll(announcementField.getScene().getStylesheets());
        confirm.setTitle("Send announcement");
        confirm.setHeaderText("Send this announcement to every ATHAR user?");
        confirm.setContentText(text.trim());
        ButtonType send = new ButtonType("Send to all users", ButtonBar.ButtonData.OK_DONE);
        confirm.getButtonTypes().setAll(ButtonType.CANCEL, send);
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != send) {
            return;
        }

        sendAnnouncementButton.setDisable(true);
        runInBackground(() -> communicationService.sendAnnouncement(UserSession.getCurrentUser(), text,
                CommunicationService.Audience.VOLUNTEERS_AND_DONORS), count -> {
            announcementField.clear();
            Toast.success(sendAnnouncementButton, "Announcement sent to " + count + " users.");
            loadInbox(); // staff receive it too
        }, "The announcement could not be sent. Please try again.");
    }

    // ---------- Inbox ----------

    private void loadInbox() {
        Background.run(() -> communicationService.getInbox(user), messages -> {
            loadingState.hide();
            inboxFilter.setDisable(false);
            inbox.clear();
            inbox.addAll(messages);
            showInbox();
        }, "Your messages could not be loaded. Check your connection and try again.", this::showLoadError);
    }

    private void showLoadError(String message) {
        loadingState.fail(message);
        Toast.error(channelOptions, message);
    }

    private void showInbox() {
        String filter = inboxFilter.getValue();
        messageList.getChildren().clear();
        for (Message message : inbox) {
            boolean show = SHOW_ALL.equals(filter)
                    || (SHOW_ANNOUNCEMENTS.equals(filter) && message.isAnnouncement())
                    || (SHOW_PERSONAL.equals(filter) && !message.isAnnouncement());
            if (show) {
                messageList.getChildren().add(messageRow(message));
            }
        }
        boolean empty = messageList.getChildren().isEmpty();
        emptyInbox.setVisible(empty);
        emptyInbox.setManaged(empty);
        emptyInboxLabel.setText(inbox.isEmpty()
                ? "No messages yet. Thank-you notes and event announcements will appear here."
                : "No messages of this kind.");
    }

    private Node messageRow(Message message) {
        FontIcon icon = new FontIcon(message.isAnnouncement() ? "mdi2b-bullhorn-outline" : channelIcon(message));
        icon.setIconSize(22);
        StackPane iconBox = new StackPane(icon);
        iconBox.getStyleClass().add("message-icon");

        HBox badges = new HBox(8);
        badges.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        if (message.isAnnouncement()) {
            badges.getChildren().add(badge("Announcement", "badge-gold"));
        }
        badges.getChildren().add(badge(message.getChannel(), "badge-info"));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label time = new Label(message.getSentAt().format(TIME_FORMAT));
        time.getStyleClass().add("caption");
        badges.getChildren().addAll(spacer, time);

        Label text = new Label(message.getContent());
        text.getStyleClass().add("message-text");
        text.setWrapText(true);

        Label destination = new Label("Sent to " + message.getDestination());
        destination.getStyleClass().add("caption");

        VBox body = new VBox(6, badges, text, destination);
        HBox.setHgrow(body, Priority.ALWAYS);

        HBox row = new HBox(iconBox, body);
        row.getStyleClass().add("message-row");
        if (message.isAnnouncement()) {
            row.getStyleClass().add("announcement");
        }
        return row;
    }

    private static String channelIcon(Message message) {
        for (ChannelOption option : CHANNELS) {
            if (option.strategy().getChannelName().equals(message.getChannel())) {
                return option.icon();
            }
        }
        return "mdi2m-message-text-outline";
    }

    private static Label badge(String text, String style) {
        Label badge = new Label(text);
        badge.getStyleClass().addAll("badge", style);
        return badge;
    }

    // ---------- Helpers ----------

    /** Runs database work off the UI thread; user-facing errors are shown as a toast. */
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
            updateSaveState();
            updateAnnouncementState();
            Toast.error(channelOptions, userError ? error.getMessage() : fallbackError);
        });
        Thread worker = new Thread(task, "communications-worker");
        worker.setDaemon(true);
        worker.start();
    }
}
