package com.nonprofit.controller;

import com.nonprofit.model.Admin;
import com.nonprofit.model.User;
import com.nonprofit.pattern.proxy.AdminService;
import com.nonprofit.pattern.proxy.AdminServiceProxy;
import com.nonprofit.pattern.proxy.IAdminService;
import com.nonprofit.view.LoadingState;
import com.nonprofit.view.Toast;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

/**
 * Controller for admin.fxml. It only holds an IAdminService, and is given the protection
 * proxy, so it never reaches the real AdminService without the admin check.
 */
public class AdminController {

    private static final String EVENT_MANAGER = "Event Manager";
    private static final String BENEFICIARY_MANAGER = "Beneficiary Manager";

    @FXML private VBox form;
    @FXML private TextField nameField;
    @FXML private TextField contactField;
    @FXML private PasswordField passwordField;
    @FXML private ComboBox<String> roleCombo;
    @FXML private Label errorLabel;
    @FXML private Button createButton;
    @FXML private TextField searchField;
    @FXML private Label countLabel;
    @FXML private TableView<User> userTable;
    @FXML private TableColumn<User, String> nameColumn;
    @FXML private TableColumn<User, String> contactColumn;
    @FXML private TableColumn<User, String> roleColumn;
    @FXML private TableColumn<User, Boolean> statusColumn;
    @FXML private TableColumn<User, User> actionColumn;

    private final IAdminService adminService = new AdminServiceProxy(new AdminService());
    private final ObservableList<User> users = FXCollections.observableArrayList();
    private final FilteredList<User> shown = new FilteredList<>(users);

    @FXML
    private void initialize() {
        roleCombo.getItems().setAll(EVENT_MANAGER, BENEFICIARY_MANAGER);
        roleCombo.getSelectionModel().selectFirst();

        text(nameColumn, User::getName);
        text(contactColumn, User::getContactInfo);
        text(roleColumn, user -> roleLabel(user.getRole()));
        statusColumn.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().isActive()));
        statusColumn.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Boolean active, boolean empty) {
                super.updateItem(active, empty);
                if (empty || active == null) {
                    setGraphic(null);
                    return;
                }
                Label badge = new Label(active ? "Active" : "Deactivated");
                badge.getStyleClass().addAll("badge", active ? "badge-success" : "badge-neutral");
                setGraphic(badge);
            }
        });
        actionColumn.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue()));
        actionColumn.setCellFactory(c -> new ActionCell());

        SortedList<User> sorted = new SortedList<>(shown);
        sorted.comparatorProperty().bind(userTable.comparatorProperty());
        userTable.setItems(sorted);
        searchField.textProperty().addListener((obs, was, is) -> filter());

        LoadingState loading = new LoadingState("Loading users…");
        userTable.setPlaceholder(loading);
        Background.run(adminService::listUsers, loaded -> {
            userTable.setPlaceholder(new Label("No users found."));
            users.setAll(loaded);
            filter();
        }, "Users could not be loaded. Check your connection and try again.", message -> {
            loading.fail(message);
            Toast.error(userTable, message);
        });
    }

    @FXML
    private void onCreate() {
        errorLabel.setText("");
        String name = nameField.getText().trim();
        String contact = contactField.getText().trim();
        String password = passwordField.getText();
        boolean eventManager = EVENT_MANAGER.equals(roleCombo.getValue());
        if (name.isEmpty() || contact.isEmpty() || password.isEmpty()) {
            errorLabel.setText("Fill in the name, contact and starting password.");
            return;
        }
        Background.save(form, createButton,
                () -> eventManager
                        ? adminService.createEventManager(name, contact, password)
                        : adminService.createBeneficiaryManager(name, contact, password),
                created -> {
                    users.add(created);
                    filter();
                    nameField.clear();
                    contactField.clear();
                    passwordField.clear();
                    Toast.success(userTable, roleCombo.getValue() + " account created for " + created.getName() + ".");
                },
                "The account could not be created. Check your connection and try again.",
                errorLabel::setText);
    }

    private void changeActive(User user, Button button) {
        boolean deactivate = user.isActive();
        Background.save(button, button,
                () -> deactivate ? adminService.deactivateUser(user.getId()) : adminService.reactivateUser(user.getId()),
                saved -> {
                    replace(saved);
                    Toast.success(userTable, saved.getName() + (deactivate
                            ? " can no longer sign in." : " can sign in again."));
                },
                "The account could not be changed. Check your connection and try again.",
                message -> Toast.error(userTable, message));
    }

    private void replace(User saved) {
        for (int i = 0; i < users.size(); i++) {
            if (Objects.equals(users.get(i).getId(), saved.getId())) {
                users.set(i, saved);
                break;
            }
        }
        filter();
    }

    private void filter() {
        String text = searchField.getText().trim().toLowerCase(Locale.ENGLISH);
        shown.setPredicate(user -> (user.getName() + " " + user.getContactInfo() + " " + roleLabel(user.getRole()))
                .toLowerCase(Locale.ENGLISH).contains(text));
        long inactive = users.stream().filter(user -> !user.isActive()).count();
        countLabel.setText(String.format("%d of %d users · %d deactivated", shown.size(), users.size(), inactive));
    }

    /** Deactivate or Reactivate; admin accounts have no button because they stay active. */
    private final class ActionCell extends TableCell<User, User> {
        private final Button button = new Button();

        ActionCell() {
            button.setOnAction(e -> changeActive(getItem(), button));
        }

        @Override
        protected void updateItem(User user, boolean empty) {
            super.updateItem(user, empty);
            if (empty || user == null || user instanceof Admin) {
                setGraphic(null);
                return;
            }
            button.setText(user.isActive() ? "Deactivate" : "Reactivate");
            button.getStyleClass().setAll("button", user.isActive() ? "btn-danger" : "btn-secondary");
            setGraphic(button);
        }
    }

    /** "BENEFICIARY_MANAGER" -> "Beneficiary Manager". */
    private static String roleLabel(String role) {
        if (role == null || role.isBlank()) {
            return "—";
        }
        StringBuilder label = new StringBuilder();
        for (String part : role.toLowerCase(Locale.ENGLISH).split("_")) {
            if (!label.isEmpty()) label.append(' ');
            label.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return label.toString();
    }

    private static void text(TableColumn<User, String> column, Function<User, String> value) {
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
    }
}
