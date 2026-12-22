package com.nonprofit.controller;

import com.nonprofit.model.User;
import com.nonprofit.model.Volunteer;
import com.nonprofit.util.UserSession;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;

/**
 * Controller for dashboard.fxml: role-aware home screen with shortcut cards.
 * Each card opens the matching sidebar item through the shell.
 */
public class DashboardController implements ShellAware {

    @FXML private Label welcomeTitle;
    @FXML private FontIcon primaryCardIcon;
    @FXML private Label primaryCardTitle;
    @FXML private Label primaryCardDesc;
    @FXML private Button primaryCardBtn;
    @FXML private VBox profileCard;
    @FXML private HBox profileReminder;
    @FXML private VBox communicationsCard;
    @FXML private VBox eventsCard;
    @FXML private Label eventsCardTitle;
    @FXML private Label eventsCardDesc;
    @FXML private Button eventsCardBtn;
    @FXML private VBox announcementsCard;
    @FXML private Label announcementsCardDesc;

    private ShellController shell;
    private String primaryTarget = "donations";

    @FXML
    private void initialize() {
        User user = UserSession.getCurrentUser();
        if (user != null && user.getName() != null && !user.getName().isBlank()) {
            welcomeTitle.setText("Welcome back, " + user.getName());
        } else {
            welcomeTitle.setText("Welcome to ATHAR");
        }

        String role = user != null && user.getRole() != null ? user.getRole().toUpperCase() : "DONOR";
        // Only volunteers, donors and beneficiaries receive communications (admins post from that page)
        setCardVisible(communicationsCard, "DONOR".equals(role) || "VOLUNTEER".equals(role)
                || "BENEFICIARY".equals(role) || "ADMIN".equals(role));
        switch (role) {
            case "BENEFICIARY" -> {
                primaryTarget = "beneficiary-portal";
                primaryCardIcon.setIconLiteral("mdi2a-account-heart-outline");
                primaryCardTitle.setText("My Needs & Aid");
                primaryCardDesc.setText("Request assistance, track the status of your needs, and view received resources.");
                primaryCardBtn.setText("Open my needs");
                setCardVisible(profileCard, false);
                eventsCardTitle.setText("Workshops");
                eventsCardDesc.setText("Register for free workshops and see the ones you have a place in.");
                eventsCardBtn.setText("See workshops");
                setCardVisible(eventsCard, true);
            }
            case "BENEFICIARY_MANAGER" -> {
                primaryTarget = "beneficiary-management";
                primaryCardIcon.setIconLiteral("mdi2a-account-group-outline");
                primaryCardTitle.setText("Beneficiary Management");
                primaryCardDesc.setText("Review needs, allocate resources with undo support, and generate impact reports.");
                primaryCardBtn.setText("Manage beneficiaries");
                setCardVisible(profileCard, false);
                announcementsCardDesc.setText("Send a post to all beneficiaries through their preferred channel.");
                setCardVisible(announcementsCard, true);
            }
            case "EVENT_MANAGER" -> {
                primaryTarget = "events";
                primaryCardIcon.setIconLiteral("mdi2c-calendar-star");
                primaryCardTitle.setText("Event Management");
                primaryCardDesc.setText("Create fundraisers, workshops and outreach programs. Volunteers are notified right away; publish to tell donors too.");
                primaryCardBtn.setText("Manage events");
                setCardVisible(profileCard, false);
                announcementsCardDesc.setText("Send a post to volunteers only, or to volunteers and donors.");
                setCardVisible(announcementsCard, true);
            }
            case "ADMIN" -> {
                primaryTarget = "admin";
                primaryCardIcon.setIconLiteral("mdi2s-shield-account-outline");
                primaryCardTitle.setText("Administration");
                primaryCardDesc.setText("Create event and beneficiary manager accounts, and deactivate accounts that should no longer sign in.");
                primaryCardBtn.setText("Manage accounts");
                setCardVisible(profileCard, false);
            }
            case "VOLUNTEER" -> {
                primaryTarget = "volunteer-events";
                primaryCardIcon.setIconLiteral("mdi2h-hand-heart-outline");
                primaryCardTitle.setText("Volunteer at Events");
                primaryCardDesc.setText("Apply to help at upcoming events and follow the status of your applications.");
                primaryCardBtn.setText("See events");
                setCardVisible(profileCard, false);
                boolean incomplete = user instanceof Volunteer volunteer && !volunteer.isProfileComplete();
                profileReminder.setVisible(incomplete);
                profileReminder.setManaged(incomplete);
            }
            default -> {
                primaryTarget = "donations";
                setCardVisible(profileCard, "DONOR".equals(role));
                if ("DONOR".equals(role)) {
                    eventsCardTitle.setText("Fundraising Events");
                    eventsCardDesc.setText("Buy a ticket to attend our fundraisers and see your tickets.");
                    eventsCardBtn.setText("See events");
                    setCardVisible(eventsCard, true);
                }
            }
        }
    }

    private static void setCardVisible(VBox card, boolean visible) {
        if (card != null) {
            card.setVisible(visible);
            card.setManaged(visible);
        }
    }

    @Override
    public void setShell(ShellController shell) {
        this.shell = shell;
    }

    @FXML
    private void onPrimaryAction() {
        shell.navigateTo(primaryTarget);
    }

    @FXML
    private void onOpenProfile() {
        shell.navigateTo("profile");
    }

    @FXML
    private void onFinishProfile() {
        shell.navigateTo("volunteer-profile");
    }

    @FXML
    private void onOpenAnnouncements() {
        shell.navigateTo("announcements");
    }

    @FXML
    private void onOpenEvents() {
        shell.navigateTo("event-registration");
    }

    @FXML
    private void onOpenCommunications() {
        shell.navigateTo("communications");
    }
}
