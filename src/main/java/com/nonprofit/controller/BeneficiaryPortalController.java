package com.nonprofit.controller;

import com.nonprofit.model.Beneficiary;
import com.nonprofit.model.enums.ClothingCategory;
import com.nonprofit.model.enums.ClothingSize;
import com.nonprofit.model.enums.FoodType;
import com.nonprofit.model.enums.GenderCategory;
import com.nonprofit.model.Need;
import com.nonprofit.model.enums.NeedCategory;
import com.nonprofit.model.enums.NeedStatus;
import com.nonprofit.service.BeneficiaryService;
import com.nonprofit.util.UserSession;
import com.nonprofit.view.Toast;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;

import java.time.format.DateTimeFormatter;
import java.util.List;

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

    @FXML private Button submitNeedBtn;
    @FXML private Label needFormError;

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
    private Beneficiary activeBeneficiary;

    @FXML
    private void initialize() {
        needCategoryCombo.getItems().setAll(NeedCategory.values());
        needCategoryCombo.setValue(NeedCategory.FOOD);
        needCategoryCombo.valueProperty().addListener((obs, o, n) -> updateNeedFormMode(n));

        foodTypeCombo.getItems().setAll(FoodType.values());
        foodTypeCombo.setValue(FoodType.OIL);
        foodUnitsSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 50, 1));

        clothingCatCombo.getItems().setAll(ClothingCategory.values());
        clothingCatCombo.setValue(ClothingCategory.T_SHIRT);
        clothingGenderCombo.getItems().setAll(GenderCategory.values());
        clothingGenderCombo.setValue(GenderCategory.UNISEX);
        clothingSizeCombo.getItems().setAll(ClothingSize.values());
        clothingSizeCombo.setValue(ClothingSize.M);
        clothingUnitsSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 20, 1));

        needFormError.managedProperty().bind(needFormError.textProperty().isNotEmpty());
        needFormError.visibleProperty().bind(needFormError.managedProperty());

        updateNeedFormMode(NeedCategory.FOOD);
        configureTables();
        loadBeneficiaryData();
    }

    private void updateNeedFormMode(NeedCategory category) {
        setVisibleManaged(financialNeedBox, category == NeedCategory.FINANCIAL);
        setVisibleManaged(foodNeedBox, category == NeedCategory.FOOD);
        setVisibleManaged(clothingNeedBox, category == NeedCategory.CLOTHING);
    }

    private void configureTables() {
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

        recCatCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategory().getDisplayName()));
        recDetailsCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFulfillmentSummary()));
        recDateCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getFulfilledAt() != null ? DATE_FMT.format(c.getValue().getFulfilledAt()) : "â€”"));
    }

    private void loadBeneficiaryData() {
        if (!(UserSession.getCurrentUser() instanceof Beneficiary sessionBeneficiary)) {
            needFormError.setText("Please sign in with a Beneficiary account to submit needs.");
            submitNeedBtn.setDisable(true);
            return;
        }
        try {
            activeBeneficiary = service.getBeneficiaryDetails(sessionBeneficiary.getId())
                    .orElse(sessionBeneficiary);
            UserSession.setCurrentUser(activeBeneficiary);
            refreshView();
        } catch (Exception e) {
            needFormError.setText("Could not load beneficiary data: " + e.getMessage());
        }
    }

    private void refreshView() {
        List<Need> needs = activeBeneficiary.getNeeds();
        List<Need> fulfilled = activeBeneficiary.getFulfilledNeeds();

        needsTable.setItems(FXCollections.observableArrayList(needs));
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

        NeedCategory category = needCategoryCombo.getValue();
        try {
            if (category == NeedCategory.FINANCIAL) {
                double amount;
                try {
                    amount = Double.parseDouble(financialAmountField.getText().trim());
                } catch (NumberFormatException e) {
                    needFormError.setText("Amount must be a valid number in EGP.");
                    return;
                }
                service.submitFinancialNeed(activeBeneficiary, amount, financialNoteField.getText());
                financialAmountField.clear();
                financialNoteField.clear();
            } else if (category == NeedCategory.FOOD) {
                service.submitFoodNeed(activeBeneficiary, foodTypeCombo.getValue(),
                        foodUnitsSpinner.getValue(), foodNoteField.getText());
                foodNoteField.clear();
                foodUnitsSpinner.getValueFactory().setValue(1);
            } else if (category == NeedCategory.CLOTHING) {
                service.submitClothingNeed(activeBeneficiary, clothingCatCombo.getValue(),
                        clothingGenderCombo.getValue(), clothingSizeCombo.getValue(),
                        clothingUnitsSpinner.getValue(), clothingNoteField.getText());
                clothingNoteField.clear();
                clothingUnitsSpinner.getValueFactory().setValue(1);
            }
            refreshView();
            Toast.success(submitNeedBtn, "Need request submitted successfully.");
        } catch (Exception e) {
            needFormError.setText(e.getMessage());
            Toast.error(submitNeedBtn, "Failed to submit need.");
        }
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
