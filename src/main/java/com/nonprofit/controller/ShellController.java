package com.nonprofit.controller;

import com.nonprofit.model.Admin;
import com.nonprofit.model.User;
import com.nonprofit.service.EventReminders;
import com.nonprofit.util.UserSession;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.IOException;
import java.net.URL;
import java.util.Map;

/**
 * Controller for shell.fxml: manages sidebar navigation and swaps views into the content area.
 * Also displays the logged-in donor's name from {@link UserSession}.
 */
public class ShellController {

    public static final String LOGO_PATH = "/com/nonprofit/images/athar-mark.png";

    // Navigation key -> FXML file
    private static final Map<String, String> SCREENS = Map.ofEntries(
            Map.entry("dashboard", "/com/nonprofit/view/dashboard.fxml"),
            Map.entry("donations", "/com/nonprofit/view/donation-types.fxml"),
            Map.entry("beneficiary-portal", "/com/nonprofit/view/beneficiary-portal.fxml"),
            Map.entry("beneficiary-management", "/com/nonprofit/view/beneficiary-management.fxml"),
            Map.entry("communications", "/com/nonprofit/view/communications.fxml"),
            Map.entry("events", "/com/nonprofit/view/events.fxml"),
            Map.entry("volunteer-events", "/com/nonprofit/view/volunteer-events.fxml"),
            Map.entry("event-registration", "/com/nonprofit/view/event-registration.fxml"),
            Map.entry("announcements", "/com/nonprofit/view/announcements.fxml"),
            Map.entry("profile", "/com/nonprofit/view/profile.fxml"),
            Map.entry("volunteer-profile", "/com/nonprofit/view/volunteer-profile.fxml"),
            Map.entry("volunteer-directory", "/com/nonprofit/view/volunteer-directory.fxml"),
            Map.entry("donors", "/com/nonprofit/view/donors.fxml"),
            Map.entry("admin", "/com/nonprofit/view/admin.fxml"),
            Map.entry("skills", "/com/nonprofit/view/lookup-list.fxml"),
            Map.entry("food-types", "/com/nonprofit/view/lookup-list.fxml"),
            Map.entry("clothing-types", "/com/nonprofit/view/lookup-list.fxml"));

    @FXML private ToggleGroup navGroup;
    @FXML private ToggleButton dashboardNav;
    @FXML private ToggleButton donationsNav;
    @FXML private ToggleButton beneficiaryPortalNav;
    @FXML private ToggleButton beneficiaryMgmtNav;
    @FXML private ToggleButton communicationsNav;
    @FXML private ToggleButton eventsNav;
    @FXML private ToggleButton volunteerNav;
    @FXML private ToggleButton eventRegistrationNav;
    @FXML private ToggleButton announcementsNav;
    @FXML private ToggleButton profileNav;
    @FXML private ToggleButton volunteerProfileNav;
    @FXML private ToggleButton volunteerDirectoryNav;
    @FXML private ToggleButton donorsNav;
    @FXML private ToggleButton skillsNav;
    @FXML private ToggleButton foodTypesNav;
    @FXML private ToggleButton clothingTypesNav;
    @FXML private ToggleButton adminNav;
    @FXML private Label pageTitle;
    @FXML private VBox contentArea;
    @FXML private ImageView logoImage;
    @FXML private Label brandMark;
    @FXML private ImageView watermark;

    // Sidebar user info
    @FXML private Label avatarLabel;
    @FXML private Label sidebarUserName;
    @FXML private Label sidebarUserRole;
    @FXML private Label topbarAvatar;
    @FXML private Button logoutButton;

    @FXML
    private void initialize() {
        loadLogo();
        populateUserInfo();
        configureNavigationForRole();

        navGroup.selectedToggleProperty().addListener((obs, oldToggle, newToggle) -> {
            if (newToggle == null) {
                // Keep one item always selected
                navGroup.selectToggle(oldToggle);
            } else {
                showScreen(newToggle);
            }
        });
        navGroup.selectToggle(dashboardNav);
        EventReminders.start();
    }

    /** Selects the sidebar item with the given key (its userData), e.g. "donations". */
    public void navigateTo(String key) {
        for (Toggle toggle : navGroup.getToggles()) {
            if (key.equals(toggle.getUserData())) {
                navGroup.selectToggle(toggle);
                return;
            }
        }
    }

    /** Re-reads the logged-in user, e.g. after the profile was edited. */
    public void refreshUserInfo() {
        populateUserInfo();
    }

    /** Clears the active user session and returns to the Login / Signup screen. */
    @FXML
    private void onLogout() {
        UserSession.clear();
        try {
            Parent loginRoot = FXMLLoader.load(getClass().getResource("/com/nonprofit/view/login.fxml"));
            Scene scene = logoutButton.getScene();
            if (scene != null) {
                scene.setRoot(loginRoot);
                if (scene.getWindow() instanceof Stage stage) {
                    stage.setTitle("ATHAR – Sign In");
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
            contentArea.getChildren().setAll(new Label("Could not return to sign-in screen: " + e.getMessage()));
        }
    }

    private void configureNavigationForRole() {
        User user = UserSession.getCurrentUser();
        String role = user != null && user.getRole() != null ? user.getRole().toUpperCase() : "DONOR";

        boolean isDonor = "DONOR".equals(role);
        boolean isBeneficiary = "BENEFICIARY".equals(role);
        boolean isBeneficiaryManager = "BENEFICIARY_MANAGER".equals(role);
        boolean isEventManager = "EVENT_MANAGER".equals(role);

        setNavVisible(donationsNav, isDonor);
        setNavVisible(beneficiaryPortalNav, isBeneficiary);
        setNavVisible(beneficiaryMgmtNav, isBeneficiaryManager);
        // Only volunteers, donors and beneficiaries receive communications (admins post from there)
        setNavVisible(communicationsNav,
                isDonor || isBeneficiary || "VOLUNTEER".equals(role) || "ADMIN".equals(role));
        setNavVisible(eventsNav, isEventManager);
        setNavVisible(volunteerDirectoryNav, isEventManager);
        setNavVisible(donorsNav, isBeneficiaryManager);
        // The managers keep their own lists; the admin can open all three
        boolean isAdmin = user instanceof Admin;
        setNavVisible(skillsNav, isEventManager || isAdmin);
        setNavVisible(foodTypesNav, isBeneficiaryManager || isAdmin);
        setNavVisible(clothingTypesNav, isBeneficiaryManager || isAdmin);
        setNavVisible(volunteerNav, "VOLUNTEER".equals(role));
        // Donors buy fundraiser tickets, beneficiaries register for workshops
        setNavVisible(eventRegistrationNav, isDonor || isBeneficiary);
        // Managers post announcements to their audience: volunteers/donors or beneficiaries
        setNavVisible(announcementsNav, isEventManager || isBeneficiaryManager);
        setNavVisible(profileNav, isDonor);
        setNavVisible(volunteerProfileNav, "VOLUNTEER".equals(role));
        // Only a real admin account (not just an ADMIN role string) sees the admin page
        setNavVisible(adminNav, isAdmin);
    }

    private static void setNavVisible(ToggleButton button, boolean visible) {
        if (button != null) {
            button.setVisible(visible);
            button.setManaged(visible);
        }
    }

    /**
     * Fills the sidebar / topbar with the name of the currently logged-in user.
     */
    private void populateUserInfo() {
        User user = UserSession.getCurrentUser();
        if (user != null) {
            String name = user.getName() != null ? user.getName() : "User";
            String initial = name.isBlank() ? "?" : String.valueOf(name.charAt(0)).toUpperCase();
            String role = user.getRole() != null ? formatRole(user.getRole()) : "User";

            sidebarUserName.setText(name);
            sidebarUserRole.setText(role);
            avatarLabel.setText(initial);
            topbarAvatar.setText(initial);
        } else {
            sidebarUserName.setText("Guest");
            sidebarUserRole.setText("Not signed in");
            avatarLabel.setText("?");
            topbarAvatar.setText("?");
        }
    }

    private static String formatRole(String rawRole) {
        String[] parts = rawRole.toLowerCase().split("_");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append(" ");
            sb.append(capitalize(parts[i]));
        }
        return sb.toString();
    }

    private void showScreen(Toggle toggle) {
        ToggleButton item = (ToggleButton) toggle;
        String key = (String) item.getUserData();
        pageTitle.setText(item.getText());

        String fxml = SCREENS.get(key);
        if (fxml == null) {
            contentArea.getChildren().setAll(comingSoon(item.getText()));
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxml));
            Node screen = loader.load();
            if (loader.getController() instanceof ShellAware screenController) {
                screenController.setShell(this);
            }
            if (loader.getController() instanceof LookupListController list) {
                list.show(LookupListController.Kind.valueOf(key.toUpperCase().replace('-', '_')));
            }
            contentArea.getChildren().setAll(screen);
        } catch (IOException e) {
            e.printStackTrace();
            contentArea.getChildren().setAll(new Label("Could not load screen: " + e.getMessage()));
        }
    }

    private Node comingSoon(String moduleName) {
        FontIcon icon = new FontIcon("mdi2t-tools");
        icon.setIconSize(44);
        Label title = new Label(moduleName + " is coming soon");
        title.getStyleClass().add("h3");
        Label caption = new Label("This module is still being developed by the ATHAR team.");
        caption.getStyleClass().add("caption");

        VBox box = new VBox(icon, title, caption);
        box.getStyleClass().addAll("card", "empty-state");
        return box;
    }

    /**
     * Shows the logo if athar-logo.png has been added to resources; otherwise keeps
     * the text mark.
     */
    private void loadLogo() {
        URL logoUrl = getClass().getResource(LOGO_PATH);
        if (logoUrl == null) {
            return;
        }
        try {
            Image logo = new Image(logoUrl.toExternalForm());
            logoImage.setImage(logo);
            Rectangle roundedCorners = new Rectangle(52, 52);
            roundedCorners.setArcWidth(24);
            roundedCorners.setArcHeight(24);
            logoImage.setClip(roundedCorners);
            logoImage.setVisible(true);
            logoImage.setManaged(true);
            brandMark.setVisible(false);
            brandMark.setManaged(false);

            watermark.setImage(logo);
            watermark.setVisible(true);
            watermark.setManaged(true);
        } catch (Exception ignored) {
        }
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
