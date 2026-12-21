package com.nonprofit.controller;

import com.nonprofit.model.Beneficiary;
import com.nonprofit.model.enums.ClothingCategory;
import com.nonprofit.model.ClothingItem;
import com.nonprofit.model.ClothingNeed;
import com.nonprofit.model.enums.ClothingSize;
import com.nonprofit.model.FinancialNeed;
import com.nonprofit.model.FoodItem;
import com.nonprofit.model.FoodNeed;
import com.nonprofit.model.enums.FoodType;
import com.nonprofit.model.enums.GenderCategory;
import com.nonprofit.model.Need;
import com.nonprofit.model.enums.NeedStatus;
import com.nonprofit.model.OrganizationFund;
import com.nonprofit.pattern.command.IManagerCommand;
import com.nonprofit.pattern.template.donation.Donation;
import com.nonprofit.service.BeneficiaryService;
import com.nonprofit.view.Toast;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Controller for beneficiary-management.fxml.
 * Runs the complete two-step Beneficiary Management & In-Kind Intake pipeline
 * using polymorphic Need subclasses (FinancialNeed, FoodNeed, ClothingNeed),
 * Command + Undo, and Decorator impact reports.
 */
public class BeneficiaryManagementController {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String ALL_FILTER = "All";

    @FXML private Button undoBtn;
    @FXML private Label availableFundsLabel;
    @FXML private Label incomingDonationsLabel;
    @FXML private Label openNeedsLabel;
    @FXML private Label totalCoveredLabel;
    @FXML private Label feedbackLabel;

    // Incoming donations intake
    @FXML private Button markReceivedBtn;
    @FXML private Button cancelDonationBtn;
    @FXML private TableView<Donation> incomingDonationsTable;
    @FXML private TableColumn<Donation, String> donTypeCol;
    @FXML private TableColumn<Donation, String> donDonorCol;
    @FXML private TableColumn<Donation, String> donSummaryCol;
    @FXML private TableColumn<Donation, String> donMethodCol;
    @FXML private TableColumn<Donation, String> donStatusCol;

    // Beneficiaries table
    @FXML private Label selectedSummaryLabel;
    @FXML private TableView<Beneficiary> beneficiariesTable;
    @FXML private TableColumn<Beneficiary, String> benNameCol;
    @FXML private TableColumn<Beneficiary, String> benContactCol;
    @FXML private TableColumn<Beneficiary, String> benNeedsCol;
    @FXML private TableColumn<Beneficiary, String> benFulfilledCol;
    @FXML private TableColumn<Beneficiary, String> benCoverageCol;

    // Needs table & actions
    @FXML private Button approveNeedBtn;
    @FXML private Button rejectNeedBtn;
    @FXML private TableView<Need> needsTable;
    @FXML private TableColumn<Need, String> needCatCol;
    @FXML private TableColumn<Need, String> needDescCol;
    @FXML private TableColumn<Need, String> needStatusCol;
    @FXML private TableColumn<Need, String> needFulfillmentCol;

    // Step 2: Fulfill APPROVED need
    @FXML private Label fulfillNeedHint;
    @FXML private VBox financialFulfillBox;
    @FXML private Label fundBalanceHint;
    @FXML private TextField financialAmountField;

    @FXML private VBox foodFulfillBox;
    @FXML private ComboBox<String> foodTypeFilterCombo;
    @FXML private ListView<FoodItem> availableFoodList;

    @FXML private VBox clothingFulfillBox;
    @FXML private ComboBox<String> clothingCatFilterCombo;
    @FXML private ComboBox<String> clothingGenderFilterCombo;
    @FXML private ComboBox<String> clothingSizeFilterCombo;
    @FXML private ListView<ClothingItem> availableClothingList;

    @FXML private Button fulfillBtn;

    // Received aid table (directly from fulfilled Needs)
    @FXML private TableView<Need> receivedTable;
    @FXML private TableColumn<Need, String> recCatCol;
    @FXML private TableColumn<Need, String> recDetailsCol;
    @FXML private TableColumn<Need, String> recDateCol;

    // Report builder (Decorator)
    @FXML private CheckBox includeNeedsCheck;
    @FXML private CheckBox includeReceivedCheck;
    @FXML private CheckBox includeSummaryCheck;
    @FXML private Button generateReportBtn;
    @FXML private TextArea reportOutputArea;

    // Command history (Command)
    @FXML private ListView<String> commandHistoryList;

    private final BeneficiaryService service = new BeneficiaryService();
    private List<Beneficiary> beneficiaries = new ArrayList<>();
    private Beneficiary selectedBeneficiary;
    private Need selectedNeed;

    @FXML
    private void initialize() {
        feedbackLabel.managedProperty().bind(feedbackLabel.textProperty().isNotEmpty());
        feedbackLabel.visibleProperty().bind(feedbackLabel.managedProperty());

        configureFilterControls();
        configureTables();
        configureSelectionListeners();
        loadData(null);
    }

    private void configureFilterControls() {
        foodTypeFilterCombo.getItems().add(ALL_FILTER);
        for (FoodType ft : FoodType.values()) {
            foodTypeFilterCombo.getItems().add(ft.name());
        }
        foodTypeFilterCombo.setValue(ALL_FILTER);
        foodTypeFilterCombo.valueProperty().addListener((obs, o, n) -> refreshAvailableFood());
        availableFoodList.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);

        clothingCatFilterCombo.getItems().add(ALL_FILTER);
        for (ClothingCategory cat : ClothingCategory.values()) {
            clothingCatFilterCombo.getItems().add(cat.name());
        }
        clothingCatFilterCombo.setValue(ALL_FILTER);

        clothingGenderFilterCombo.getItems().add(ALL_FILTER);
        for (GenderCategory g : GenderCategory.values()) {
            clothingGenderFilterCombo.getItems().add(g.name());
        }
        clothingGenderFilterCombo.setValue(ALL_FILTER);

        clothingSizeFilterCombo.getItems().add(ALL_FILTER);
        for (ClothingSize sz : ClothingSize.values()) {
            clothingSizeFilterCombo.getItems().add(sz.name());
        }
        clothingSizeFilterCombo.setValue(ALL_FILTER);

        clothingCatFilterCombo.valueProperty().addListener((obs, o, n) -> refreshAvailableClothing());
        clothingGenderFilterCombo.valueProperty().addListener((obs, o, n) -> refreshAvailableClothing());
        clothingSizeFilterCombo.valueProperty().addListener((obs, o, n) -> refreshAvailableClothing());
        availableClothingList.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
    }

    private void configureTables() {
        // Incoming donations
        donTypeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTypeLabel()));
        donDonorCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getDonor() != null ? safe(c.getValue().getDonor().getName()) : "â€”"));
        donSummaryCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSummary()));
        donMethodCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMethodLabel()));
        donStatusCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getStatus() != null ? c.getValue().getStatus().getDisplayName() : "â€”"));

        // Beneficiaries
        benNameCol.setCellValueFactory(c -> new SimpleStringProperty(safe(c.getValue().getName())));
        benContactCol.setCellValueFactory(c -> new SimpleStringProperty(safe(c.getValue().getContactInfo())));
        benNeedsCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getNeeds().size())));
        benFulfilledCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getFulfilledNeeds().size())));
        benCoverageCol.setCellValueFactory(c -> new SimpleStringProperty(formatCoverage(c.getValue())));

        // Needs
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

        // Received aid
        recCatCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategory().getDisplayName()));
        recDetailsCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFulfillmentSummary()));
        recDateCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getFulfilledAt() != null ? DATE_FMT.format(c.getValue().getFulfilledAt()) : "â€”"));
    }

    private void configureSelectionListeners() {
        incomingDonationsTable.getSelectionModel().selectedItemProperty().addListener((obs, o, newVal) -> {
            boolean selected = newVal != null;
            markReceivedBtn.setDisable(!selected);
            cancelDonationBtn.setDisable(!selected);
        });

        beneficiariesTable.getSelectionModel().selectedItemProperty().addListener((obs, o, newVal) -> {
            selectedBeneficiary = newVal;
            selectedNeed = null;
            refreshDetailsPane();
        });

        needsTable.getSelectionModel().selectedItemProperty().addListener((obs, o, newVal) -> {
            selectedNeed = newVal;
            updateNeedActionButtons();
            updateFulfillmentPane();
        });
    }

    private void updateFulfillmentPane() {
        boolean isApproved = selectedNeed != null && selectedNeed.getStatus() == NeedStatus.APPROVED;
        fulfillBtn.setDisable(!isApproved);

        boolean showFinancial = selectedNeed instanceof FinancialNeed;
        boolean showFood = selectedNeed instanceof FoodNeed;
        boolean showClothing = selectedNeed instanceof ClothingNeed;

        setVisibleManaged(financialFulfillBox, showFinancial);
        setVisibleManaged(foodFulfillBox, showFood);
        setVisibleManaged(clothingFulfillBox, showClothing);

        if (selectedNeed == null) {
            fulfillNeedHint.setText("Select an APPROVED need above to choose matching available stock or funds.");
            return;
        }

        if (selectedNeed instanceof FinancialNeed fn) {
            financialAmountField.setText(formatQty(fn.getRequestedAmount()));
        } else if (selectedNeed instanceof FoodNeed foodNeed) {
            foodTypeFilterCombo.setValue(foodNeed.getFoodType() != null ? foodNeed.getFoodType().name() : ALL_FILTER);
            refreshAvailableFood();
        } else if (selectedNeed instanceof ClothingNeed cn) {
            clothingCatFilterCombo.setValue(cn.getClothingCategory() != null ? cn.getClothingCategory().name() : ALL_FILTER);
            clothingGenderFilterCombo.setValue(cn.getGender() != null ? cn.getGender().name() : ALL_FILTER);
            clothingSizeFilterCombo.setValue(cn.getSize() != null ? cn.getSize().name() : ALL_FILTER);
            refreshAvailableClothing();
        }

        String statusNote = switch (selectedNeed.getStatus()) {
            case PENDING -> " (PENDING â€” approve first in Step 1)";
            case APPROVED -> " (APPROVED â€” select stock/funds and click Fulfill Need)";
            case COVERED -> " (already COVERED)";
            case REJECTED -> " (REJECTED)";
        };
        fulfillNeedHint.setText(selectedNeed.getSummary() + statusNote);
    }

    private void loadData(Long reselectBeneficiaryId) {
        feedbackLabel.setText("");
        try {
            refreshIncomingDonations();
            beneficiaries = service.getAllBeneficiaries();
            beneficiariesTable.setItems(FXCollections.observableArrayList(beneficiaries));
            refreshFundBalance();
            refreshGlobalStats();

            Beneficiary toSelect = null;
            if (reselectBeneficiaryId != null) {
                toSelect = beneficiaries.stream()
                        .filter(b -> reselectBeneficiaryId.equals(b.getId()))
                        .findFirst()
                        .orElse(null);
            }
            if (toSelect == null && !beneficiaries.isEmpty()) {
                toSelect = beneficiaries.get(0);
            }

            if (toSelect != null) {
                beneficiariesTable.getSelectionModel().select(toSelect);
            } else {
                selectedBeneficiary = null;
                refreshDetailsPane();
            }
            refreshCommandHistory();
        } catch (Exception e) {
            feedbackLabel.setText("Failed to load data: " + e.getMessage());
        }
    }

    private void refreshIncomingDonations() {
        try {
            List<Donation> incoming = service.getIncomingInKindDonations();
            incomingDonationsTable.setItems(FXCollections.observableArrayList(incoming));
            incomingDonationsLabel.setText(String.valueOf(incoming.size()));
            markReceivedBtn.setDisable(true);
            cancelDonationBtn.setDisable(true);
        } catch (Exception e) {
            incomingDonationsTable.setItems(FXCollections.emptyObservableList());
            incomingDonationsLabel.setText("â€”");
        }
    }

    private void refreshFundBalance() {
        try {
            OrganizationFund fund = service.getOrganizationFund();
            String formatted = String.format("EGP %,.2f", fund.getTotalAvailable());
            availableFundsLabel.setText(formatted);
            fundBalanceHint.setText("Available Organization Fund: " + formatted);
        } catch (Exception e) {
            availableFundsLabel.setText("EGP â€”");
            fundBalanceHint.setText("Could not load fund balance.");
        }
    }

    private void refreshAvailableFood() {
        try {
            String raw = foodTypeFilterCombo.getValue();
            FoodType filter = (raw == null || ALL_FILTER.equals(raw)) ? null : FoodType.valueOf(raw);
            availableFoodList.setItems(FXCollections.observableArrayList(service.getAvailableFoodItems(filter)));
        } catch (Exception e) {
            availableFoodList.setItems(FXCollections.emptyObservableList());
            feedbackLabel.setText("Could not load available food items: " + e.getMessage());
        }
    }

    private void refreshAvailableClothing() {
        try {
            String catRaw = clothingCatFilterCombo.getValue();
            String genRaw = clothingGenderFilterCombo.getValue();
            String sizeRaw = clothingSizeFilterCombo.getValue();

            ClothingCategory cat = (catRaw == null || ALL_FILTER.equals(catRaw)) ? null : ClothingCategory.valueOf(catRaw);
            GenderCategory gen = (genRaw == null || ALL_FILTER.equals(genRaw)) ? null : GenderCategory.valueOf(genRaw);
            ClothingSize size = (sizeRaw == null || ALL_FILTER.equals(sizeRaw)) ? null : ClothingSize.valueOf(sizeRaw);

            availableClothingList.setItems(FXCollections.observableArrayList(
                    service.getAvailableClothingItems(cat, gen, size)));
        } catch (Exception e) {
            availableClothingList.setItems(FXCollections.emptyObservableList());
            feedbackLabel.setText("Could not load available clothing items: " + e.getMessage());
        }
    }

    private void refreshGlobalStats() {
        long open = 0;
        long covered = 0;
        for (Beneficiary b : beneficiaries) {
            for (Need n : b.getNeeds()) {
                if (n.isCovered()) {
                    covered++;
                } else if (n.getStatus() == NeedStatus.PENDING || n.getStatus() == NeedStatus.APPROVED) {
                    open++;
                }
            }
        }
        openNeedsLabel.setText(String.valueOf(open));
        totalCoveredLabel.setText(String.valueOf(covered));
    }

    private void refreshDetailsPane() {
        boolean hasBen = selectedBeneficiary != null;
        generateReportBtn.setDisable(!hasBen);

        if (hasBen) {
            selectedSummaryLabel.setText(selectedBeneficiary.getName() + " â€” " + formatCoverage(selectedBeneficiary));
            needsTable.setItems(FXCollections.observableArrayList(selectedBeneficiary.getNeeds()));
            receivedTable.setItems(FXCollections.observableArrayList(selectedBeneficiary.getFulfilledNeeds()));
        } else {
            selectedSummaryLabel.setText("No beneficiary selected");
            needsTable.setItems(FXCollections.emptyObservableList());
            receivedTable.setItems(FXCollections.emptyObservableList());
        }
        beneficiariesTable.refresh();
        needsTable.refresh();
        receivedTable.refresh();
        refreshGlobalStats();
        updateNeedActionButtons();
        updateFulfillmentPane();
    }

    private void updateNeedActionButtons() {
        boolean isPending = selectedNeed != null && selectedNeed.getStatus() == NeedStatus.PENDING;
        approveNeedBtn.setDisable(!isPending);
        rejectNeedBtn.setDisable(!isPending);
    }

    private void refreshCommandHistory() {
        List<IManagerCommand> history = service.getCommandHistory();
        List<String> descriptions = new ArrayList<>();
        for (IManagerCommand cmd : history) {
            descriptions.add(cmd.getDescription());
        }
        Collections.reverse(descriptions);
        commandHistoryList.setItems(FXCollections.observableArrayList(descriptions));
        undoBtn.setDisable(history.isEmpty());
    }

    // â”€â”€â”€ Incoming Donation Actions â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    @FXML
    private void onMarkDonationReceived() {
        feedbackLabel.setText("");
        Donation selected = incomingDonationsTable.getSelectionModel().getSelectedItem();
        if (selected == null) return;
        try {
            service.markDonationReceived(selected.getDonationId());
            refreshIncomingDonations();
            updateFulfillmentPane();
            Toast.success(markReceivedBtn, "Donation marked RECEIVED â€” items are now AVAILABLE.");
        } catch (Exception e) {
            feedbackLabel.setText("Failed to mark donation received: " + e.getMessage());
            Toast.error(markReceivedBtn, "Action failed.");
        }
    }

    @FXML
    private void onCancelDonation() {
        feedbackLabel.setText("");
        Donation selected = incomingDonationsTable.getSelectionModel().getSelectedItem();
        if (selected == null) return;
        try {
            service.cancelDonation(selected.getDonationId());
            refreshIncomingDonations();
            Toast.success(cancelDonationBtn, "Donation cancelled.");
        } catch (Exception e) {
            feedbackLabel.setText("Failed to cancel donation: " + e.getMessage());
            Toast.error(cancelDonationBtn, "Action failed.");
        }
    }

    // â”€â”€â”€ Manager Actions (Two-Step Command Pattern) â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    @FXML
    private void onApproveNeed() {
        feedbackLabel.setText("");
        if (selectedBeneficiary == null || selectedNeed == null) return;
        try {
            service.approveNeed(selectedBeneficiary, selectedNeed);
            refreshDetailsPane();
            refreshCommandHistory();
            Toast.success(approveNeedBtn, "Need approved â€” ready for Step 2 (Fulfill Need).");
        } catch (Exception e) {
            feedbackLabel.setText(e.getMessage());
            Toast.error(approveNeedBtn, "Could not approve need.");
        }
    }

    @FXML
    private void onRejectNeed() {
        feedbackLabel.setText("");
        if (selectedBeneficiary == null || selectedNeed == null) return;
        try {
            service.rejectNeed(selectedBeneficiary, selectedNeed);
            refreshDetailsPane();
            refreshCommandHistory();
            Toast.success(rejectNeedBtn, "Need rejected.");
        } catch (Exception e) {
            feedbackLabel.setText(e.getMessage());
            Toast.error(rejectNeedBtn, "Could not reject need.");
        }
    }

    @FXML
    private void onFulfillNeed() {
        feedbackLabel.setText("");
        if (selectedBeneficiary == null || selectedNeed == null) return;

        try {
            if (selectedNeed instanceof FinancialNeed fn) {
                double amount;
                try {
                    amount = Double.parseDouble(financialAmountField.getText().trim());
                } catch (NumberFormatException e) {
                    feedbackLabel.setText("Amount must be a valid number in EGP.");
                    return;
                }
                service.fulfillFinancialNeed(selectedBeneficiary, fn, amount);
            } else if (selectedNeed instanceof FoodNeed foodNeed) {
                List<FoodItem> chosen = new ArrayList<>(availableFoodList.getSelectionModel().getSelectedItems());
                service.fulfillFoodNeed(selectedBeneficiary, foodNeed, chosen);
            } else if (selectedNeed instanceof ClothingNeed clothingNeed) {
                List<ClothingItem> chosen = new ArrayList<>(availableClothingList.getSelectionModel().getSelectedItems());
                service.fulfillClothingNeed(selectedBeneficiary, clothingNeed, chosen);
            }

            refreshFundBalance();
            refreshDetailsPane();
            refreshCommandHistory();
            Toast.success(fulfillBtn, "Need fulfilled successfully.");
        } catch (Exception e) {
            feedbackLabel.setText(e.getMessage());
            Toast.error(fulfillBtn, "Fulfillment failed.");
        }
    }

    @FXML
    private void onUndo() {
        feedbackLabel.setText("");
        try {
            String undone = service.undoLastAction();
            if (undone == null) {
                Toast.error(undoBtn, "Nothing to undo.");
                return;
            }
            Long selectedId = selectedBeneficiary != null ? selectedBeneficiary.getId() : null;
            beneficiaries = service.getAllBeneficiaries();
            beneficiariesTable.setItems(FXCollections.observableArrayList(beneficiaries));
            if (selectedId != null) {
                beneficiaries.stream()
                        .filter(b -> selectedId.equals(b.getId()))
                        .findFirst()
                        .ifPresent(b -> beneficiariesTable.getSelectionModel().select(b));
            }
            refreshFundBalance();
            refreshDetailsPane();
            refreshCommandHistory();
            Toast.success(undoBtn, "Undid: " + undone);
        } catch (Exception e) {
            feedbackLabel.setText("Undo failed: " + e.getMessage());
            Toast.error(undoBtn, "Undo failed.");
        }
    }

    // â”€â”€â”€ Impact Report (Decorator Pattern) â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    @FXML
    private void onGenerateReport() {
        feedbackLabel.setText("");
        if (selectedBeneficiary == null) return;
        String report = service.generateImpactReport(
                selectedBeneficiary,
                includeNeedsCheck.isSelected(),
                includeReceivedCheck.isSelected(),
                includeSummaryCheck.isSelected()
        );
        reportOutputArea.setText(report);
        Toast.success(generateReportBtn, "Impact report generated.");
    }

    @FXML
    private void onRefresh() {
        Long id = selectedBeneficiary != null ? selectedBeneficiary.getId() : null;
        loadData(id);
    }

    // â”€â”€â”€ Helpers â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    private static void setVisibleManaged(Node node, boolean visible) {
        if (node != null) {
            node.setVisible(visible);
            node.setManaged(visible);
        }
    }

    private static String formatCoverage(Beneficiary b) {
        List<Need> needs = b.getNeeds();
        long active = needs.stream().filter(n -> n.getStatus() != NeedStatus.REJECTED).count();
        if (active == 0) {
            return "â€”";
        }
        long covered = needs.stream().filter(Need::isCovered).count();
        return String.format("%.0f%% (%d/%d)", (covered * 100.0) / active, covered, active);
    }

    private static String statusBadgeClass(String status) {
        return switch (status.toUpperCase()) {
            case "COVERED" -> "badge-success";
            case "APPROVED" -> "badge-info";
            case "REJECTED" -> "badge-danger";
            default -> "badge-warning";
        };
    }

    private static String formatQty(double qty) {
        return qty == Math.rint(qty) ? String.valueOf((long) qty) : String.format("%.1f", qty);
    }

    private static String safe(String value) {
        return value != null ? value : "â€”";
    }
}
