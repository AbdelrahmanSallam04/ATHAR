package com.nonprofit.controller;

import com.nonprofit.model.ClothingCategory;
import com.nonprofit.model.FoodType;
import com.nonprofit.model.Skill;
import com.nonprofit.service.LookupService;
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
 * The menu item decides which list: skills, food types or clothing types.
 */
public class LookupListController {

    public enum Kind {
        SKILLS("Skills list", "skill",
                "What volunteers can offer and tasks can need. Select a row to edit it. A new name also changes in profiles and tasks."),
        FOOD_TYPES("Food types", "food type",
                "What donors can give and beneficiaries can ask for. Select a row to edit it."),
        CLOTHING_TYPES("Clothing types", "clothing type",
                "What donors can give and beneficiaries can ask for. Select a row to edit it.");

        private final String title;
        private final String entryName;
        private final String hint;

        Kind(String title, String entryName, String hint) {
            this.title = title;
            this.entryName = entryName;
            this.hint = hint;
        }
    }

    /** One table row: the saved entry and its name. */
    private record Row(Object entry, String name) {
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
    private Kind kind;

    @FXML
    private void initialize() {
        errorLabel.managedProperty().bind(errorLabel.textProperty().isNotEmpty());
        nameColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().name()));
        unitColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().entry() instanceof FoodType type ? type.getStandardUnit() : ""));
        storageColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().entry() instanceof FoodType type && type.isPerishable() ? "Refrigerated" : "Shelf-stable"));
        table.getSelectionModel().selectedItemProperty().addListener((obs, was, is) -> fillForm(is));
    }

    /** Called right after the page opens, with the list it should edit. */
    public void show(Kind list) {
        kind = list;
        boolean food = kind == Kind.FOOD_TYPES;
        titleLabel.setText(kind.title);
        hintLabel.setText(kind.hint);
        show(unitBox, food);
        show(perishableCheck, food);
        unitColumn.setVisible(food);
        storageColumn.setVisible(food);
        fillForm(null);
        load();
    }

    private void load() {
        LoadingState loading = new LoadingState("Loading the list…");
        table.setPlaceholder(loading);
        table.getItems().clear();
        form.setDisable(true);
        Background.run(this::readRows, rows -> {
            table.getItems().setAll(rows);
            countLabel.setText(rows.size() + " " + kind.entryName + (rows.size() == 1 ? "" : "s"));
            form.setDisable(false);
        }, "The list could not be loaded. Check your connection and try again.", loading::fail);
    }

    private List<Row> readRows() {
        return switch (kind) {
            case SKILLS -> lookupService.getSkills().stream().map(s -> new Row(s, s.getName())).toList();
            case FOOD_TYPES -> lookupService.getFoodTypes().stream().map(f -> new Row(f, f.getDisplayName())).toList();
            case CLOTHING_TYPES -> lookupService.getClothingCategories().stream()
                    .map(c -> new Row(c, c.getDisplayName())).toList();
        };
    }

    /** Shows the selected entry for editing, or an empty form to add one. */
    private void fillForm(Row row) {
        FoodType food = row != null && row.entry() instanceof FoodType type ? type : null;
        formTitle.setText(row == null ? "Add a " + kind.entryName : "Edit “" + row.name() + "”");
        nameField.setText(row == null ? "" : row.name());
        unitField.setText(food == null ? "" : food.getStandardUnit());
        perishableCheck.setSelected(food != null && food.isPerishable());
        saveButton.setText(row == null ? "Add " + kind.entryName : "Save changes");
        show(deleteButton, row != null);
        show(newButton, row != null);
        errorLabel.setText("");
    }

    @FXML
    private void onSave() {
        Row row = table.getSelectionModel().getSelectedItem();
        Object entry = row == null ? null : row.entry();
        String name = nameField.getText();
        String unit = unitField.getText();
        boolean perishable = perishableCheck.isSelected();
        change(saveButton, () -> {
            switch (kind) {
                case SKILLS -> lookupService.saveSkill((Skill) entry, name);
                case FOOD_TYPES -> lookupService.saveFoodType((FoodType) entry, name, unit, perishable);
                case CLOTHING_TYPES -> lookupService.saveClothingCategory((ClothingCategory) entry, name);
            }
            return null;
        }, "“" + name.trim() + "” was saved.");
    }

    @FXML
    private void onDelete() {
        Row row = table.getSelectionModel().getSelectedItem();
        change(deleteButton, () -> {
            switch (kind) {
                case SKILLS -> lookupService.deleteSkill((Skill) row.entry());
                case FOOD_TYPES -> lookupService.deleteFoodType((FoodType) row.entry());
                case CLOTHING_TYPES -> lookupService.deleteClothingCategory((ClothingCategory) row.entry());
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
