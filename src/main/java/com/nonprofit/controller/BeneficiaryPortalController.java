package com.nonprofit.controller;

import com.nonprofit.model.Beneficiary;
import com.nonprofit.model.ClothingCategory;
import com.nonprofit.model.enums.ClothingSize;
import com.nonprofit.model.FoodType;
import com.nonprofit.model.enums.GenderCategory;
import com.nonprofit.model.Need;
import com.nonprofit.model.enums.NeedCategory;
import com.nonprofit.model.enums.NeedStatus;
import com.nonprofit.service.BeneficiaryService;
import com.nonprofit.service.LookupService;
import com.nonprofit.util.UserSession;
import com.nonprofit.view.LoadingState;
import com.nonprofit.view.Toast;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * Controller for beneficiary-portal.fxml.
 * Lets a logged-in {@link Beneficiary} submit polymorphic needs (FinancialNeed, FoodNeed, ClothingNeed)
 * using the exact same enums as donated items, and track what was given to satisfy them.
 */
public class BeneficiaryPortalController {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @FXML private Label totalNeedsLabel;
    @FXML private Label openNeedsLabel;
    @FXML private Label coveredNeedsLabel;

    @FXML private ComboBox<NeedCategory> needCategoryCombo;
    @FXML private HBox financialNeedBox;
    @FXML private TextField financialAmountField;
    @FXML private TextField financialNoteField;

    @FXML private HBox foodNeedBox;
    @FXML private ComboBox<FoodType> foodTypeCombo;
    @FXML private Spinner<Integer> foodUnitsSpinner;
    @FXML private TextField foodNoteField;

    @FXML private HBox clothingNeedBox;
    @FXML private ComboBox<ClothingCategory> clothingCatCombo;
    @FXML private ComboBox<GenderCategory> clothingGenderCombo;
    @FXML private ComboBox<ClothingSize> clothingSizeCombo;
    @FXML private Spinner<Integer> clothingUnitsSpinner;
    @FXML private TextField clothingNoteField;

    @FXML private Node page;
    @FXML private Button submitNeedBtn;
    @FXML private Label needFormError;

    @FXML private TextField needSearchField;
    @FXML private ComboBox<String> needStatusFilter;
    @FXML private TableView<Need> needsTable;
    @FXML private TableColumn<Need, String> needCatCol;
    @FXML private TableColumn<Need, String> needDescCol;
    @FXML private TableColumn<Need, String> needStatusCol;
    @FXML private TableColumn<Need, String> needFulfillmentCol;

    @FXML private TableView<Need> receivedTable;
    @FXML private TableColumn<Need, String> recCatCol;
    @FXML private TableColumn<Need, String> recDetailsCol;
    @FXML private TableColumn<Need, String> recDateCol;

    private final BeneficiaryService service = new BeneficiaryService();
    private final ObservableList<Need> needsMaster = FXCollections.observableArrayList();
    private final FilteredList<Need> filteredNeeds = new FilteredList<>(needsMaster, n -> true);
    private Beneficiary activeBeneficiary;

    @FXML
    private void initialize() {
        needCategoryCombo.getItems().setAll(NeedCategory.values());
        needCategoryCombo.setValue(NeedCategory.FOOD);
        needCategoryCombo.valueProperty().addListener((obs, o, n) -> updateNeedFormMode(n));

        foodTypeCombo.setPromptText("Loading food types…");
        loadFoodTypes();
        foodUnitsSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 50, 1));

        clothingCatCombo.setPromptText("Loading clothing types…");
        loadClothingTypes();
        clothingGenderCombo.getItems().setAll(GenderCategory.values());
        clothingGenderCombo.setValue(GenderCategory.UNISEX);
        clothingSizeCombo.getItems().setAll(ClothingSize.values());
        clothingSizeCombo.setValue(ClothingSize.M);
        clothingUnitsSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 20, 1));

        needFormError.managedProperty().bind(needFormError.textProperty().isNotEmpty());
        needFormError.visibleProperty().bind(needFormError.managedProperty());

        needStatusFilter.getItems().setAll("All", "PENDING", "APPROVED", "COVERED", "REJECTED");
        needStatusFilter.setValue("All");
        needStatusFilter.valueProperty().addListener((obs, o, n) -> applyNeedFilter());
        needSearchField.textProperty().addListener((obs, o, n) -> applyNeedFilter());

        updateNeedFormMode(NeedCategory.FOOD);
        configureTables();
        loadBeneficiaryData();
    }

    private void loadFoodTypes() {
        Background.run(new LookupService()::getFoodTypes, types -> {
            foodTypeCombo.getItems().setAll(types);
            foodTypeCombo.setValue(types.get(0));
        }, "Food types could not be loaded. Check your connection and open this page again.", needFormError::setText);
    }

    private void loadClothingTypes() {
        Background.run(new LookupService()::getClothingCategories, types -> {
            clothingCatCombo.getItems().setAll(types);
            clothingCatCombo.setValue(types.get(0));
        }, "Clothing types could not be loaded. Check your connection and open this page again.", needFormError::setText);
    }

    private void updateNeedFormMode(NeedCategory category) {
        setVisibleManaged(financialNeedBox, category == NeedCategory.FINANCIAL);
        setVisibleManaged(foodNeedBox, category == NeedCategory.FOOD);
        setVisibleManaged(clothingNeedBox, category == NeedCategory.CLOTHING);
    }

    private void configureTables() {
        needsTable.setItems(filteredNeeds);
        needsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        needCatCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategory().getDisplayName()));
        needDescCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSummary()));
        needStatusCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getStatus() != null ? c.getValue().getStatus().name() : "PENDING"));
        needStatusCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Label badge = new Label(status);
                badge.getStyleClass().addAll("badge", statusBadgeClass(status));
                setGraphic(badge);
                setText(null);
            }
        });
        needFulfillmentCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFulfillmentSummary()));

        receivedTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        recCatCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategory().getDisplayName()));
        recDetailsCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFulfillmentSummary()));
        recDateCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getFulfilledAt() != null ? DATE_FMT.format(c.getValue().getFulfilledAt()) : "—"));
    }

    private void loadBeneficiaryData() {
        if (!(UserSession.getCurrentUser() instanceof Beneficiary sessionBeneficiary)) {
            needFormError.setText("Please sign in with a Beneficiary account to submit needs.");
            submitNeedBtn.setDisable(true);
            return;
        }
        LoadingState needsLoading = new LoadingState("Loading your requests…");
        LoadingState receivedLoading = new LoadingState("Loading received aid…");
        needsMaster.clear();
        needsTable.setPlaceholder(needsLoading);
        receivedTable.getItems().clear();
        receivedTable.setPlaceholder(receivedLoading);
        submitNeedBtn.setDisable(true);
        Background.run(() -> service.getBeneficiaryDetails(sessionBeneficiary.getId())
                .orElseThrow(() -> new IllegalStateException("Your account could not be found.")), loaded -> {
            if (UserSession.getCurrentUser() == sessionBeneficiary) { // not signed out in the meantime
                UserSession.setCurrentUser(loaded);
            }
            activeBeneficiary = loaded;
            submitNeedBtn.setDisable(false);
            needsTable.setPlaceholder(new Label("No requests found."));
            receivedTable.setPlaceholder(new Label("No aid received yet."));
            refreshView();
        }, "Your requests could not be loaded. Check your connection, then click Refresh.", message -> {
            needsLoading.fail(message);
            receivedLoading.fail(message);
            Toast.error(submitNeedBtn, message);
        });
    }

    private void refreshView() {
        List<Need> needs = activeBeneficiary.getNeeds();
        List<Need> fulfilled = activeBeneficiary.getFulfilledNeeds();

        needsMaster.setAll(needs);
        receivedTable.setItems(FXCollections.observableArrayList(fulfilled));

        long open = needs.stream()
                .filter(n -> n.getStatus() == NeedStatus.PENDING || n.getStatus() == NeedStatus.APPROVED)
                .count();

        totalNeedsLabel.setText(String.valueOf(needs.size()));
        openNeedsLabel.setText(String.valueOf(open));
        coveredNeedsLabel.setText(String.valueOf(fulfilled.size()));
    }

    @FXML
    private void onSubmitNeed() {
        needFormError.setText("");
        if (activeBeneficiary == null) {
            needFormError.setText("No active beneficiary session found.");
            return;
        }

        Beneficiary beneficiary = activeBeneficiary;
        NeedCategory category = needCategoryCombo.getValue();
        if (category == NeedCategory.FINANCIAL) {
            double amount;
            try {
                amount = Double.parseDouble(financialAmountField.getText().trim());
            } catch (NumberFormatException e) {
                needFormError.setText("Amount must be a valid number in EGP.");
                return;
            }
            String note = financialNoteField.getText();
            submitNeed(() -> service.submitFinancialNeed(beneficiary, amount, note), () -> {
                financialAmountField.clear();
                financialNoteField.clear();
            });
        } else if (category == NeedCategory.FOOD) {
            FoodType type = foodTypeCombo.getValue();
            int units = foodUnitsSpinner.getValue();
            String note = foodNoteField.getText();
            submitNeed(() -> service.submitFoodNeed(beneficiary, type, units, note), () -> {
                foodNoteField.clear();
                foodUnitsSpinner.getValueFactory().setValue(1);
            });
        } else if (category == NeedCategory.CLOTHING) {
            ClothingCategory type = clothingCatCombo.getValue();
            GenderCategory gender = clothingGenderCombo.getValue();
            ClothingSize size = clothingSizeCombo.getValue();
            int units = clothingUnitsSpinner.getValue();
            String note = clothingNoteField.getText();
            submitNeed(() -> service.submitClothingNeed(beneficiary, type, gender, size, units, note), () -> {
                clothingNoteField.clear();
                clothingUnitsSpinner.getValueFactory().setValue(1);
            });
        }
    }

    private void submitNeed(Callable<Need> work, Runnable clearForm) {
        Background.save(page, submitNeedBtn, work, saved -> {
            clearForm.run();
            refreshView();
            Toast.success(submitNeedBtn, "Need request submitted successfully.");
        }, "Your request could not be saved. Check your connection and try again.", message -> {
            needFormError.setText(message);
            Toast.error(submitNeedBtn, "Failed to submit need.");
        });
    }

    @FXML
    private void onSearchNeeds() {
        applyNeedFilter();
    }

    @FXML
    private void onClearNeedSearch() {
        needSearchField.clear();
        needStatusFilter.setValue("All");
        applyNeedFilter();
    }

    private void applyNeedFilter() {
        String query = needSearchField.getText() == null ? "" : needSearchField.getText().trim().toLowerCase();
        String statusPick = needStatusFilter.getValue();

        filteredNeeds.setPredicate(need -> {
            if (statusPick != null && !"All".equals(statusPick)) {
                if (need.getStatus() == null || !statusPick.equalsIgnoreCase(need.getStatus().name())) {
                    return false;
                }
            }
            if (query.isEmpty()) return true;
            String cat = need.getCategory().getDisplayName().toLowerCase();
            String summary = need.getSummary().toLowerCase();
            String fulfillment = need.getFulfillmentSummary().toLowerCase();
            String status = need.getStatus() != null ? need.getStatus().name().toLowerCase() : "";
            return cat.contains(query) || summary.contains(query)
                    || fulfillment.contains(query) || status.contains(query);
        });
    }

    @FXML
    private void onRefresh() {
        needFormError.setText("");
        loadBeneficiaryData();
    }

    private static void setVisibleManaged(Node node, boolean visible) {
        if (node != null) {
            node.setVisible(visible);
            node.setManaged(visible);
        }
    }

    private static String statusBadgeClass(String status) {
        return switch (status.toUpperCase()) {
            case "COVERED" -> "badge-success";
            case "APPROVED" -> "badge-info";
            case "REJECTED" -> "badge-danger";
            default -> "badge-warning";
        };
    }
}
