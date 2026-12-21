package com.nonprofit.controller;

import com.nonprofit.model.User;
import com.nonprofit.util.UserSession;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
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
        switch (role) {
            case "BENEFICIARY" -> {
                primaryTarget = "beneficiary-portal";
                primaryCardIcon.setIconLiteral("mdi2a-account-heart-outline");
                primaryCardTitle.setText("My Needs & Aid");
                primaryCardDesc.setText("Request assistance, track the status of your needs, and view received resources.");
                primaryCardBtn.setText("Open my needs");
                setCardVisible(profileCard, false);
            }
            case "BENEFICIARY_MANAGER" -> {
                primaryTarget = "beneficiary-management";
                primaryCardIcon.setIconLiteral("mdi2a-account-group-outline");
                primaryCardTitle.setText("Beneficiary Management");
                primaryCardDesc.setText("Review needs, allocate resources with undo support, and generate impact reports.");
                primaryCardBtn.setText("Manage beneficiaries");
                setCardVisible(profileCard, false);
            }
            default -> {
                primaryTarget = "donations";
                setCardVisible(profileCard, "DONOR".equals(role));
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
    private void onOpenCommunications() {
        shell.navigateTo("communications");
    }
}
