package com.nonprofit.controller;

import com.nonprofit.model.*;
import com.nonprofit.model.enums.*;
import com.nonprofit.service.InKindDonationService;
import com.nonprofit.service.LookupService;
import com.nonprofit.util.UserSession;
import com.nonprofit.view.ReceiptDialog;
import com.nonprofit.view.Toast;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.ArrayList;
import java.util.List;

/**
 * Controller for in-kind-donation.fxml.
 * Manages combined Clothes & Food donations, donor profile reuse,
 * and normalized address persistence with drop-down selection.
 */
public class InKindDonationController {

    private static final String ADD_NEW_ADDRESS_OPTION = "+ Add New Address...";

    // Header Donor Profile
    @FXML
    private Label activeDonorName;
    @FXML
    private Label activeDonorContact;

    // Tab Bar
    @FXML
    private ToggleButton clothesTab;
    @FXML
    private ToggleButton foodTab;
    private ToggleGroup categoryGroup;

    // Clothes Controls
    @FXML
    private VBox clothesInputBox;
    @FXML
    private ComboBox<ClothingCategory> clothingTypeCombo;
    @FXML
    private ComboBox<GenderCategory> clothingGenderCombo;
    @FXML
    private ComboBox<ClothingSize> clothingSizeCombo;
    @FXML
    private Spinner<Integer> clothingQuantitySpinner;
    @FXML
    private TextField clothingDescField;
    @FXML
    private Button addClothingBtn;

    // Food Controls
    @FXML
    private VBox foodInputBox;
    @FXML
    private ComboBox<FoodType> foodTypeCombo;
    @FXML
    private Spinner<Integer> foodQuantitySpinner;
    @FXML
    private Label foodStorageBadge;
    @FXML
    private TextField foodDescField;
    @FXML
    private Button addFoodBtn;

    // Dynamic Items Table
    @FXML
    private Label itemsCardTitle;
    @FXML
    private Label itemInputError;
    @FXML
    private Label tableError;
    @FXML
    private TableView<ItemEntry> itemsTable;
    @FXML
    private TableColumn<ItemEntry, String> itemCategoryCol;
    @FXML
    private TableColumn<ItemEntry, String> itemDescriptionCol;
    @FXML
    private TableColumn<ItemEntry, Integer> itemQuantityCol;
    @FXML
    private TableColumn<ItemEntry, Void> itemActionCol;

    // Fulfillment
    @FXML
    private ToggleButton officeDropoffOption;
    @FXML
    private ToggleButton courierPickupOption;
    private ToggleGroup fulfillmentGroup;
    @FXML
    private VBox officeNoticeBox;
    @FXML
    private VBox courierAddressBox;

    // Saved & New Address Controls
    @FXML
    private ComboBox<String> savedAddressCombo;
    @FXML
    private Label addressesLoading;
    @FXML
    private VBox newAddressForm;
    @FXML
    private RadioButton homeTypeRadio;
    @FXML
    private RadioButton officeTypeRadio;
    @FXML
    private RadioButton otherTypeRadio;
    private ToggleGroup locationTypeGroup;
    @FXML
    private TextField streetField;
    @FXML
    private ComboBox<String> cityCombo;
    @FXML
    private TextField buildingField;
    @FXML
    private VBox floorContainer;
    @FXML
    private TextField floorField;
    @FXML
    private VBox apartmentContainer;
    @FXML
    private TextField apartmentField;
    @FXML
    private TextField notesField;
    @FXML
    private Label streetError;
    @FXML
    private Label buildingError;
    @FXML
    private Label floorError;
    @FXML
    private Label apartmentError;

    // Summary Card
    @FXML
    private Label summaryDonor;
    @FXML
    private Label summaryFulfillment;
    @FXML
    private Label summaryAddress;
    @FXML
    private VBox summaryItemsBox;
    @FXML
    private Label summaryTotalCount;
    @FXML
    private Button submitButton;
    @FXML
    private Label generalErrorBanner;

    // State
    private Donor currentDonor;
    private final ObservableList<ItemEntry> currentItems = FXCollections.observableArrayList();
    private final InKindDonationService donationService = new InKindDonationService();

    @FXML
    private void initialize() {
        loadDonorProfile();
        setupTabs();
        setupInputData();
        setupTable();
        setupFulfillment();
        setupLiveSummaryAndValidation();
    }

    private void loadDonorProfile() {
        // Show the signed-in donor right away; their saved addresses are refreshed in the background
        currentDonor = UserSession.getCurrentDonor();
        showDonor();
        savedAddressCombo.setDisable(true);
        Background.run(donationService::getActiveDonor, donor -> {
            currentDonor = donor;
            showDonor();
            updateSummaryAddressFromSelection();
            finishAddressLoading();
        }, "Your saved addresses could not be refreshed. Check your connection.", message -> {
            finishAddressLoading();
            Toast.error(savedAddressCombo, message);
        });
    }

    private void finishAddressLoading() {
        showWhen(addressesLoading, false);
        savedAddressCombo.setDisable(false);
    }

    private void showDonor() {
        if (currentDonor != null) {
            activeDonorName.setText("Donor: " + currentDonor.getName());
            activeDonorContact.setText(currentDonor.getContactInfo() != null ? currentDonor.getContactInfo() : "");
            summaryDonor.setText(currentDonor.getName());
        }
        refreshSavedAddresses();
    }

    private void refreshSavedAddresses() {
        savedAddressCombo.getItems().clear();
        List<Address> saved = currentDonor != null ? currentDonor.getSavedAddresses() : List.of();

        for (Address addr : saved) {
            savedAddressCombo.getItems().add(addr.getFormattedAddress());
        }
        savedAddressCombo.getItems().add(ADD_NEW_ADDRESS_OPTION);

        if (!saved.isEmpty()) {
            savedAddressCombo.getSelectionModel().selectFirst();
            showWhen(newAddressForm, false);
            summaryAddress.setText(saved.get(0).getFormattedAddress());
        } else {
            savedAddressCombo.getSelectionModel().select(ADD_NEW_ADDRESS_OPTION);
            showWhen(newAddressForm, true);
            summaryAddress.setText("New pickup address");
        }
    }

    // ---------- Initialization Setups ----------

    private void setupTabs() {
        categoryGroup = new ToggleGroup();
        clothesTab.setToggleGroup(categoryGroup);
        foodTab.setToggleGroup(categoryGroup);

        categoryGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal == null) {
                categoryGroup.selectToggle(oldVal);
                return;
            }
            boolean isClothes = newVal == clothesTab;
            showWhen(clothesInputBox, isClothes);
            showWhen(foodInputBox, !isClothes);
            itemsCardTitle.setText(isClothes ? "Clothing Items" : "Food Items");
            // DO NOT clear currentItems! Items remain preserved across tabs until
            // submitted.
        });

        showWhen(clothesInputBox, true);
        showWhen(foodInputBox, false);
    }

    private void setupInputData() {
        // Clothing types come from the lookup list
        clothingTypeCombo.setPromptText("Loading clothing types…");
        Background.run(new LookupService()::getClothingCategories, types -> {
            clothingTypeCombo.getItems().setAll(types);
            clothingTypeCombo.setValue(types.get(0));
        }, "Clothing types could not be loaded. Check your connection and open this page again.", itemInputError::setText);

        clothingGenderCombo.getItems().setAll(GenderCategory.values());
        clothingGenderCombo.setValue(GenderCategory.UNISEX);

        clothingSizeCombo.getItems().setAll(ClothingSize.values());
        clothingSizeCombo.setValue(ClothingSize.M);

        clothingQuantitySpinner.setValueFactory(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 100, 1));

        // Food types come from the lookup list; storage follows the chosen type
        foodTypeCombo.setPromptText("Loading food types…");
        Background.run(new LookupService()::getFoodTypes, types -> {
            foodTypeCombo.getItems().setAll(types);
            foodTypeCombo.setValue(types.get(0));
        }, "Food types could not be loaded. Check your connection and open this page again.", itemInputError::setText);
        foodTypeCombo.valueProperty().addListener((obs, oldVal, newVal) -> updateFoodStorageBadge(newVal));

        foodQuantitySpinner.setValueFactory(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 500, 1));

        // Cities
        cityCombo.getItems().addAll(
                "Cairo", "Giza", "Heliopolis", "Nasr City", "New Cairo / 5th Settlement",
                "Maadi", "6th of October", "Sheikh Zayed", "Alexandria");
        cityCombo.getSelectionModel().select("Cairo");
    }

    private void setupTable() {
        itemsTable.setItems(currentItems);

        itemCategoryCol.setCellValueFactory(cell -> cell.getValue().categoryProperty());
        itemDescriptionCol.setCellValueFactory(cell -> cell.getValue().descriptionProperty());
        itemQuantityCol.setCellValueFactory(cell -> cell.getValue().quantityProperty().asObject());

        itemActionCol.setCellFactory(col -> new TableCell<>() {
            private final Button removeBtn = new Button();

            {
                FontIcon icon = new FontIcon("mdi2d-delete-outline");
                icon.setIconSize(16);
                icon.getStyleClass().add("error-text");
                removeBtn.setGraphic(icon);
                removeBtn.getStyleClass().addAll("icon-button", "btn-ghost");
                removeBtn.setOnAction(e -> {
                    ItemEntry item = getTableView().getItems().get(getIndex());
                    currentItems.remove(item);
                    updateSummaryItems();
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : removeBtn);
                setAlignment(Pos.CENTER);
            }
        });
    }

    private void setupFulfillment() {
        fulfillmentGroup = new ToggleGroup();
        officeDropoffOption.setToggleGroup(fulfillmentGroup);
        courierPickupOption.setToggleGroup(fulfillmentGroup);

        fulfillmentGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal == null) {
                fulfillmentGroup.selectToggle(oldVal);
                return;
            }
            boolean isPickup = newVal == courierPickupOption;
            showWhen(courierAddressBox, isPickup);
            showWhen(officeNoticeBox, !isPickup);
            summaryFulfillment.setText(isPickup ? "Courier Pickup" : "Office Drop-off");

            if (isPickup) {
                updateSummaryAddressFromSelection();
            } else {
                summaryAddress.setText("ATHAR HQ, Heliopolis");
            }
        });

        showWhen(courierAddressBox, false);
        showWhen(officeNoticeBox, true);

        // Address Combobox listener
        savedAddressCombo.valueProperty().addListener((obs, oldVal, newVal) -> {
            boolean isNew = ADD_NEW_ADDRESS_OPTION.equals(newVal);
            showWhen(newAddressForm, isNew);
            updateSummaryAddressFromSelection();
        });

        // Location Types
        locationTypeGroup = new ToggleGroup();
        homeTypeRadio.setToggleGroup(locationTypeGroup);
        officeTypeRadio.setToggleGroup(locationTypeGroup);
        otherTypeRadio.setToggleGroup(locationTypeGroup);

        locationTypeGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
            boolean isHome = newVal == homeTypeRadio;
            showWhen(floorContainer, isHome);
            showWhen(apartmentContainer, isHome);
        });
    }

    private void updateSummaryAddressFromSelection() {
        if (!courierPickupOption.isSelected()) {
            summaryAddress.setText("ATHAR HQ, Heliopolis");
            return;
        }

        String selected = savedAddressCombo.getValue();
        if (selected == null || ADD_NEW_ADDRESS_OPTION.equals(selected)) {
            String street = streetField.getText().trim();
            summaryAddress.setText(street.isEmpty() ? "New pickup address" : street + ", " + cityCombo.getValue());
        } else {
            summaryAddress.setText(selected);
        }
    }

    private void setupLiveSummaryAndValidation() {
        for (Label label : new Label[] { itemInputError, tableError, streetError,
                buildingError, floorError, apartmentError, generalErrorBanner }) {
            label.managedProperty().bind(label.textProperty().isNotEmpty());
            label.visibleProperty().bind(label.managedProperty());
        }

        streetField.textProperty().addListener((obs, was, is) -> updateSummaryAddressFromSelection());
    }

    // ---------- Actions ----------

    @FXML
    private void onAddClothingItem(ActionEvent event) {
        itemInputError.setText("");
        tableError.setText("");

        ClothingCategory category = clothingTypeCombo.getValue();
        GenderCategory gender = clothingGenderCombo.getValue();
        ClothingSize size = clothingSizeCombo.getValue();
        String note = clothingDescField.getText() != null ? clothingDescField.getText().trim() : "";
        int count = clothingQuantitySpinner.getValue();

        if (category == null || gender == null || size == null) {
            itemInputError.setText("Please select category, gender, and size.");
            return;
        }

        // Merge identical rows in the batch table for display; expanded to individual rows on submit
        ItemEntry existingEntry = null;
        for (ItemEntry entry : currentItems) {
            if ("Clothes".equals(entry.getCategory()) && entry.getRawItem() instanceof ClothingItem existingItem) {
                if (category.equals(existingItem.getCategory())
                        && gender == existingItem.getGender()
                        && size == existingItem.getSize()
                        && note.equalsIgnoreCase(existingItem.getDescription() != null ? existingItem.getDescription() : "")) {
                    existingEntry = entry;
                    break;
                }
            }
        }

        if (existingEntry != null) {
            int newTotal = existingEntry.getQuantity() + count;
            existingEntry.setQuantity(newTotal);
            itemsTable.refresh();
            Toast.success(addClothingBtn, "Updated to " + newTotal + "x " + existingEntry.getDescription());
        } else {
            ClothingItem template = new ClothingItem(category, gender, size, note);
            currentItems.add(new ItemEntry("Clothes", template.getSummary(), count, template));
            Toast.success(addClothingBtn, "Added " + count + "x " + template.getSummary());
        }

        clothingDescField.clear();
        updateSummaryItems();
    }

    private void updateFoodStorageBadge(FoodType foodType) {
        if (foodStorageBadge == null || foodType == null) return;
        foodStorageBadge.getStyleClass().removeAll("badge-info", "badge-neutral");
        if (foodType.isPerishable()) {
            foodStorageBadge.setText("Refrigerated");
            foodStorageBadge.getStyleClass().add("badge-info");
        } else {
            foodStorageBadge.setText("Shelf-stable");
            foodStorageBadge.getStyleClass().add("badge-neutral");
        }
    }

    @FXML
    private void onAddFoodItem(ActionEvent event) {
        itemInputError.setText("");
        tableError.setText("");

        FoodType foodType = foodTypeCombo.getValue();
        int count = foodQuantitySpinner.getValue();
        String note = foodDescField.getText() != null ? foodDescField.getText().trim() : "";

        if (foodType == null) {
            itemInputError.setText("Please select a food type.");
            return;
        }

        // Merge identical rows in the batch table for display; expanded to individual rows on submit
        ItemEntry existingEntry = null;
        for (ItemEntry entry : currentItems) {
            if ("Food".equals(entry.getCategory()) && entry.getRawItem() instanceof FoodItem existingItem) {
                if (foodType.equals(existingItem.getFoodType())
                        && note.equalsIgnoreCase(existingItem.getDescription() != null ? existingItem.getDescription() : "")) {
                    existingEntry = entry;
                    break;
                }
            }
        }

        if (existingEntry != null) {
            int newTotal = existingEntry.getQuantity() + count;
            existingEntry.setQuantity(newTotal);
            itemsTable.refresh();
            Toast.success(addFoodBtn, "Updated to " + newTotal + "x " + existingEntry.getDescription());
        } else {
            FoodItem template = new FoodItem(foodType, note);
            currentItems.add(new ItemEntry("Food", template.getSummary(), count, template));
            Toast.success(addFoodBtn, "Added " + count + "x " + template.getSummary());
        }

        foodDescField.clear();
        updateSummaryItems();
    }

    @FXML
    private void onSubmitDonation() {
        generalErrorBanner.setText("");

        if (currentItems.isEmpty()) {
            tableError.setText("Please add at least one item before proceeding.");
            return;
        }

        boolean isPickup = courierPickupOption.isSelected();
        Address selectedAddress = null;

        if (isPickup) {
            String chosen = savedAddressCombo.getValue();
            if (chosen != null && !ADD_NEW_ADDRESS_OPTION.equals(chosen)) {
                // Find matching saved address
                for (Address a : currentDonor.getSavedAddresses()) {
                    if (a.getFormattedAddress().equals(chosen)) {
                        selectedAddress = a;
                        break;
                    }
                }
            } else {
                // New address validation
                if (!validateNewAddress()) {
                    return;
                }
                RadioButton selectedRadio = (RadioButton) locationTypeGroup.getSelectedToggle();
                String locationType = selectedRadio != null ? selectedRadio.getText() : "Home";

                selectedAddress = new Address(
                        locationType,
                        cityCombo.getValue(),
                        streetField.getText().trim(),
                        buildingField.getText().trim(),
                        floorField.getText().trim(),
                        apartmentField.getText().trim(),
                        notesField.getText().trim());
            }
        }

        FulfillmentMethod method = isPickup
                ? FulfillmentMethod.COURIER_PICKUP
                : FulfillmentMethod.OFFICE_DROPOFF;

        // Expand each batch entry into individual standard-unit FoodItem / ClothingItem rows
        List<ClothingItem> clothingList = new ArrayList<>();
        List<FoodItem> foodList = new ArrayList<>();
        for (ItemEntry entry : currentItems) {
            if ("Clothes".equals(entry.getCategory()) && entry.getRawItem() instanceof ClothingItem tpl) {
                for (int i = 0; i < entry.getQuantity(); i++) {
                    clothingList.add(new ClothingItem(tpl.getCategory(), tpl.getGender(), tpl.getSize(), tpl.getDescription()));
                }
            } else if ("Food".equals(entry.getCategory()) && entry.getRawItem() instanceof FoodItem tpl) {
                for (int i = 0; i < entry.getQuantity(); i++) {
                    foodList.add(new FoodItem(tpl.getFoodType(), tpl.getDescription()));
                }
            }
        }

        final Address finalAddress = selectedAddress;

        // Async execution
        Task<Receipt> task = new Task<>() {
            @Override
            protected Receipt call() {
                return donationService.submitInKindDonations(
                        currentDonor, clothingList, foodList, method, finalAddress);
            }
        };

        task.setOnSucceeded(e -> {
            setBusy(false);
            Receipt receipt = task.getValue();
            receipt.printReceipt();
            Toast.success(submitButton, "Donation request recorded successfully!");
            ReceiptDialog.show(submitButton, receipt, "Your in-kind donation request has been recorded.", "Fulfillment method");

            // Clear data ONLY AFTER PROCEEDING!
            clearForm();
        });

        task.setOnFailed(e -> {
            setBusy(false);
            Throwable error = task.getException();
            error.printStackTrace();
            generalErrorBanner.setText("Failed to save donation: " + error.getMessage());
            Toast.error(submitButton, "Could not save donation. Please try again.");
        });

        setBusy(true);
        Thread worker = new Thread(task, "in-kind-donation-worker");
        worker.setDaemon(true);
        worker.start();
    }

    // ---------- Validation ----------

    private boolean validateNewAddress() {
        boolean ok = true;

        if (streetField.getText().isBlank()) {
            markField(streetField, streetError, "Street address is required.");
            ok = false;
        } else {
            markField(streetField, streetError, "");
        }

        if (buildingField.getText().isBlank()) {
            markField(buildingField, buildingError, "Building is required.");
            ok = false;
        } else {
            markField(buildingField, buildingError, "");
        }

        if (homeTypeRadio.isSelected()) {
            if (floorField.getText().isBlank()) {
                markField(floorField, floorError, "Floor is required for home.");
                ok = false;
            } else {
                markField(floorField, floorError, "");
            }

            if (apartmentField.getText().isBlank()) {
                markField(apartmentField, apartmentError, "Apartment is required.");
                ok = false;
            } else {
                markField(apartmentField, apartmentError, "");
            }
        }

        return ok;
    }

    private void markField(Control field, Label errorLabel, String message) {
        errorLabel.setText(message);
        field.getStyleClass().remove("invalid");
        if (!message.isEmpty()) {
            field.getStyleClass().add("invalid");
        }
    }

    // ---------- UI Helpers ----------

    private void updateSummaryItems() {
        summaryItemsBox.getChildren().clear();

        if (currentItems.isEmpty()) {
            Label placeholder = new Label("No items added");
            placeholder.getStyleClass().add("caption");
            summaryItemsBox.getChildren().add(placeholder);
            summaryTotalCount.setText("0 Items");
            return;
        }

        int totalCount = 0;
        for (ItemEntry entry : currentItems) {
            totalCount += entry.getQuantity();
            Label itemLabel = new Label("• [" + entry.getCategory() + "] " + entry.getQuantity() + "x " + entry.getDescription());
            itemLabel.getStyleClass().add("body-text");
            itemLabel.setWrapText(true);
            summaryItemsBox.getChildren().add(itemLabel);
        }

        summaryTotalCount.setText(totalCount + " Items");
    }

    private void setBusy(boolean busy) {
        submitButton.setDisable(busy);
        submitButton.setText(busy ? "Processing Request…" : "Submit Donation");
    }

    private void clearForm() {
        streetField.clear();
        buildingField.clear();
        floorField.clear();
        apartmentField.clear();
        notesField.clear();
        currentItems.clear();
        updateSummaryItems();
        officeDropoffOption.setSelected(true);
        loadDonorProfile(); // Reloads saved addresses including any newly added one
    }

    private static void showWhen(Node node, boolean show) {
        node.setVisible(show);
        node.setManaged(show);
    }

    // ---------- Table Row Model ----------

    public static class ItemEntry {
        private final SimpleStringProperty category;
        private final SimpleStringProperty description;
        private final SimpleIntegerProperty quantity;
        private final Object rawItem;

        public ItemEntry(String category, String description, int quantity, Object rawItem) {
            this.category = new SimpleStringProperty(category);
            this.description = new SimpleStringProperty(description);
            this.quantity = new SimpleIntegerProperty(quantity);
            this.rawItem = rawItem;
        }

        public SimpleStringProperty categoryProperty() {
            return category;
        }

        public String getCategory() {
            return category.get();
        }

        public SimpleStringProperty descriptionProperty() {
            return description;
        }

        public String getDescription() {
            return description.get();
        }

        public void setDescription(String desc) {
            this.description.set(desc);
        }

        public SimpleIntegerProperty quantityProperty() {
            return quantity;
        }

        public int getQuantity() {
            return quantity.get();
        }

        public void setQuantity(int qty) {
            this.quantity.set(qty);
        }

        public Object getRawItem() {
            return rawItem;
        }
    }
}
