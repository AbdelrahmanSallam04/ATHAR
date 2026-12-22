package com.nonprofit.controller;

import com.nonprofit.service.CommunicationService;
import com.nonprofit.service.CommunicationService.Audience;
import com.nonprofit.service.CommunicationService.SentAnnouncement;
import com.nonprofit.util.UserSession;
import com.nonprofit.view.LoadingState;
import com.nonprofit.view.Toast;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Controller for announcements.fxml, shared by the managers: an event manager posts to
 * volunteers (or volunteers and donors), a beneficiary manager posts to beneficiaries.
 * Each sees what their role has sent. Managers never receive posts.
 */
public class AnnouncementsController {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("MMM d, yyyy  HH:mm");
    private static final int MAX_LENGTH = 1000;

    @FXML private HBox audienceOptions;
    @FXML private TextArea postField;
    @FXML private Label postCount;
    @FXML private Button clearButton;
    @FXML private Button postButton;
    @FXML private VBox postList;
    @FXML private VBox emptyState;
    @FXML private LoadingState loadingState;

    private final CommunicationService communicationService = new CommunicationService();
    private final ToggleGroup audienceGroup = new ToggleGroup();

    @FXML
    private void initialize() {
        buildAudienceOptions();
        postField.textProperty().addListener((obs, was, text) -> updatePostState());
        updatePostState();
        loadPosts();
    }

    // ---------- Audience ----------

    /** Event managers: volunteers / volunteers & donors. Beneficiary managers: beneficiaries. */
    private void buildAudienceOptions() {
        for (Audience audience : communicationService.allowedAudiences(UserSession.getCurrentUser())) {
            switch (audience) {
                case VOLUNTEERS -> addAudienceOption(audience, "Volunteers only", "mdi2h-hand-heart-outline");
                case VOLUNTEERS_AND_DONORS -> addAudienceOption(audience, "Volunteers & donors", "mdi2a-account-group-outline");
                case BENEFICIARIES -> addAudienceOption(audience, "Beneficiaries", "mdi2a-account-heart-outline");
            }
        }
        if (audienceGroup.getToggles().isEmpty()) {
            postField.setDisable(true); // this role cannot post
            return;
        }
        audienceGroup.getToggles().get(0).setSelected(true);
        audienceGroup.selectedToggleProperty().addListener((obs, was, now) -> {
            if (now == null && was != null) {
                was.setSelected(true); // one audience is always chosen
                return;
            }
            updatePostState();
        });
    }

    private void addAudienceOption(Audience audience, String text, String icon) {
        ToggleButton option = new ToggleButton(text);
        option.setGraphic(new FontIcon(icon));
        option.getStyleClass().setAll("audience-option");
        option.setUserData(audience);
        option.setToggleGroup(audienceGroup);
        audienceOptions.getChildren().add(option);
    }

    private Audience selectedAudience() {
        Toggle selected = audienceGroup.getSelectedToggle();
        return selected == null ? Audience.VOLUNTEERS : (Audience) selected.getUserData();
    }

    // ---------- Posting ----------

    private void updatePostState() {
        String text = postField.getText() == null ? "" : postField.getText().trim();
        postCount.setText(text.length() + " / " + MAX_LENGTH);
        postButton.setText("Post to " + selectedAudience().getLabel().toLowerCase());
        postButton.setDisable(text.isEmpty() || text.length() > MAX_LENGTH || audienceGroup.getSelectedToggle() == null);
        clearButton.setDisable(postField.getText() == null || postField.getText().isEmpty());
    }

    @FXML
    private void onClear() {
        postField.clear();
    }

    @FXML
    private void onPost() {
        String text = postField.getText().trim();
        Audience audience = selectedAudience();
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.initOwner(postField.getScene().getWindow());
        confirm.getDialogPane().getStylesheets().addAll(postField.getScene().getStylesheets());
        confirm.setTitle("Post announcement");
        confirm.setHeaderText("Send this post to " + audience.getLabel().toLowerCase() + "?");
        confirm.setContentText(text);
        ButtonType send = new ButtonType("Post", ButtonBar.ButtonData.OK_DONE);
        confirm.getButtonTypes().setAll(ButtonType.CANCEL, send);
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != send) {
            return;
        }

        postButton.setDisable(true);
        runInBackground(() -> communicationService.sendAnnouncement(UserSession.getCurrentUser(), text, audience),
                count -> {
                    postField.clear();
                    Toast.success(postButton, count == 0
                            ? "Posted, but there are no " + audience.getLabel().toLowerCase() + " yet."
                            : "Posted to " + count + " " + (count == 1 ? "person." : "people."));
                    loadPosts();
                }, "The post could not be sent. Please try again.");
    }

    // ---------- Sent list ----------

    private void loadPosts() {
        Background.run(() -> communicationService.getSentAnnouncements(UserSession.getCurrentUser()),
                this::showPosts, "Announcements could not be loaded. Check your connection and try again.", message -> {
                    loadingState.fail(message);
                    Toast.error(postList, message);
                });
    }

    private void showPosts(List<SentAnnouncement> posts) {
        loadingState.hide();
        postList.getChildren().clear();
        for (SentAnnouncement post : posts) {
            postList.getChildren().add(postRow(post));
        }
        boolean empty = posts.isEmpty();
        emptyState.setVisible(empty);
        emptyState.setManaged(empty);
    }

    private Node postRow(SentAnnouncement post) {
        FontIcon icon = new FontIcon("mdi2b-bullhorn-outline");
        icon.setIconSize(22);

        Label audience = new Label(post.audienceLabel());
        audience.getStyleClass().addAll("badge", "badge-gold");
        Label reach = new Label("Reached " + post.recipients() + (post.recipients() == 1 ? " person" : " people"));
        reach.getStyleClass().add("caption");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label time = new Label(post.sentAt().format(TIME_FORMAT));
        time.getStyleClass().add("caption");
        HBox top = new HBox(10, audience, reach, spacer, time);
        top.setAlignment(Pos.CENTER_LEFT);

        Label text = new Label(post.content());
        text.getStyleClass().add("post-text");
        text.setWrapText(true);

        VBox body = new VBox(6, top, text);
        HBox.setHgrow(body, Priority.ALWAYS);
        HBox row = new HBox(icon, body);
        row.getStyleClass().add("post-row");
        return row;
    }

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
            updatePostState();
            Toast.error(postList, userError ? error.getMessage() : fallbackError);
        });
        Thread worker = new Thread(task, "announcements-worker");
        worker.setDaemon(true);
        worker.start();
    }
}
