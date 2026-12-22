package com.nonprofit.controller;

import com.nonprofit.model.BeneficiaryManager;
import com.nonprofit.model.FoodType;
import com.nonprofit.model.Skill;
import com.nonprofit.service.LookupService;
import com.nonprofit.util.UserSession;
import com.nonprofit.view.LoadingState;
import com.nonprofit.view.Toast;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.concurrent.Callable;

/**
 * Controller for lookup-list.fxml: add, edit and delete the entries of a lookup list.
 * Beneficiary managers edit the food types, event managers the skills.
 */
public class LookupListController {

    /** One table row; skill or foodType is the entry it shows. */
    private record Row(Skill skill, FoodType foodType) {
        String name() {
            return skill != null ? skill.getName() : foodType.getDisplayName();
        }
    }

    @FXML private Label titleLabel;
    @FXML private Label hintLabel;
    @FXML private VBox form;
    @FXML private Label formTitle;
    @FXML private TextField nameField;
    @FXML private VBox unitBox;
    @FXML private TextField unitField;
    @FXML private CheckBox perishableCheck;
    @FXML private Label errorLabel;
    @FXML private Button saveButton;
    @FXML private Button deleteButton;
    @FXML private Button newButton;
    @FXML private Label countLabel;
    @FXML private TableView<Row> table;
    @FXML private TableColumn<Row, String> nameColumn;
    @FXML private TableColumn<Row, String> unitColumn;
    @FXML private TableColumn<Row, String> storageColumn;

    private final LookupService lookupService = new LookupService();
    private final boolean food = UserSession.getCurrentUser() instanceof BeneficiaryManager;

    @FXML
    private void initialize() {
        titleLabel.setText(food ? "Food types" : "Skills list");
        hintLabel.setText(food
                ? "What donors can give and beneficiaries can ask for. Select a row to edit it."
                : "What volunteers can offer and tasks can need. Select a row to edit it. A new name also changes in profiles and tasks.");
        for (Node node : List.of(unitBox, perishableCheck)) {
            show(node, food);
        }
        unitColumn.setVisible(food);
        storageColumn.setVisible(food);
        errorLabel.managedProperty().bind(errorLabel.textProperty().isNotEmpty());

        nameColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().name()));
        unitColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                food ? cell.getValue().foodType().getStandardUnit() : ""));
        storageColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                food && cell.getValue().foodType().isPerishable() ? "Refrigerated" : "Shelf-stable"));
        table.getSelectionModel().selectedItemProperty().addListener((obs, was, is) -> fillForm(is));
        fillForm(null);
        load();
    }

    private void load() {
        LoadingState loading = new LoadingState("Loading the list…");
        table.setPlaceholder(loading);
        table.getItems().clear();
        form.setDisable(true);
        Background.run(() -> food
                ? lookupService.getFoodTypes().stream().map(type -> new Row(null, type)).toList()
                : lookupService.getSkills().stream().map(skill -> new Row(skill, null)).toList(), rows -> {
            table.getItems().setAll(rows);
            countLabel.setText(rows.size() + (food ? " food types" : " skills"));
            form.setDisable(false);
        }, "The list could not be loaded. Check your connection and try again.", loading::fail);
    }

    /** Shows the selected entry for editing, or an empty form to add one. */
    private void fillForm(Row row) {
        String kind = food ? "food type" : "skill";
        formTitle.setText(row == null ? "Add a " + kind : "Edit “" + row.name() + "”");
        nameField.setText(row == null ? "" : row.name());
        unitField.setText(row == null || !food ? "" : row.foodType().getStandardUnit());
        perishableCheck.setSelected(row != null && food && row.foodType().isPerishable());
        saveButton.setText(row == null ? "Add " + kind : "Save changes");
        show(deleteButton, row != null);
        show(newButton, row != null);
        errorLabel.setText("");
    }

    @FXML
    private void onSave() {
        Row row = table.getSelectionModel().getSelectedItem();
        String name = nameField.getText();
        String unit = unitField.getText();
        boolean perishable = perishableCheck.isSelected();
        change(saveButton, () -> {
            if (food) {
                lookupService.saveFoodType(row == null ? null : row.foodType(), name, unit, perishable);
            } else {
                lookupService.saveSkill(row == null ? null : row.skill(), name);
            }
            return null;
        }, "“" + name.trim() + "” was saved.");
    }

    @FXML
    private void onDelete() {
        Row row = table.getSelectionModel().getSelectedItem();
        change(deleteButton, () -> {
            if (food) {
                lookupService.deleteFoodType(row.foodType());
            } else {
                lookupService.deleteSkill(row.skill());
            }
            return null;
        }, "“" + row.name() + "” was deleted.");
    }

    @FXML
    private void onCancel() {
        table.getSelectionModel().clearSelection();
    }

    private void change(Button button, Callable<Void> work, String done) {
        errorLabel.setText("");
        table.setDisable(true); // the selection must not change while it is being saved
        Background.save(form, button, work, ignored -> {
            table.setDisable(false);
            table.getSelectionModel().clearSelection();
            fillForm(null);
            load();
            Toast.success(table, done);
        }, "The change could not be saved. Check your connection and try again.", message -> {
            table.setDisable(false);
            errorLabel.setText(message);
        });
    }

    private static void show(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }
}
