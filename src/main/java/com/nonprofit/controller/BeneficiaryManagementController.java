package com.nonprofit.controller;

import com.nonprofit.model.Beneficiary;
import com.nonprofit.model.ClothingItem;
import com.nonprofit.model.ClothingNeed;
import com.nonprofit.model.FinancialNeed;
import com.nonprofit.model.FoodItem;
import com.nonprofit.model.FoodNeed;
import com.nonprofit.model.Need;
import com.nonprofit.model.ClothingCategory;
import com.nonprofit.model.enums.ClothingSize;
import com.nonprofit.model.FoodType;
import com.nonprofit.model.enums.GenderCategory;
import com.nonprofit.model.enums.NeedStatus;
import com.nonprofit.pattern.template.donation.Donation;
import com.nonprofit.service.BeneficiaryService;
import com.nonprofit.service.LookupService;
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
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Controller for beneficiary-management.fxml.
 * Tabbed workspace with search on all lists, flexible need status transitions + fulfillment (Command),
 * In-Kind donation intake, and Single + All-Beneficiaries Impact Reports (Decorator).
 */
public class BeneficiaryManagementController {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String ALL_FILTER = "All";

    @FXML private Label availableFundsLabel;
    @FXML private Label incomingDonationsLabel;
    @FXML private Label openNeedsLabel;
    @FXML private Label totalCoveredLabel;
    @FXML private Node page;
    @FXML private Label feedbackLabel;

    // Section tabs & panes
    @FXML private ToggleGroup sectionTabs;
    @FXML private ToggleButton requestsTab;
    @FXML private ToggleButton beneficiariesTab;
    @FXML private ToggleButton incomingTab;
    @FXML private ToggleButton reportsTab;
    @FXML private HBox requestsPane;
    @FXML private VBox beneficiariesPane;
    @FXML private VBox incomingPane;
    @FXML private HBox reportsPane;

    // Tab 1: Requests & Fulfillment
    @FXML private TextField requestSearchField;
    @FXML private ComboBox<String> requestStatusFilter;
    @FXML private ComboBox<NeedStatus> changeStatusCombo;
    @FXML private Button updateStatusBtn;
    @FXML private TableView<Need> needsTable;
    @FXML private TableColumn<Need, String> needBenCol;
    @FXML private TableColumn<Need, String> needCatCol;
    @FXML private TableColumn<Need, String> needDescCol;
    @FXML private TableColumn<Need, String> needStatusCol;
    @FXML private TableColumn<Need, String> needFulfillmentCol;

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

    // Tab 2: Beneficiaries Directory
    @FXML private Label selectedSummaryLabel;
    @FXML private TextField beneficiarySearchField;
    @FXML private TableView<Beneficiary> beneficiariesTable;
    @FXML private TableColumn<Beneficiary, String> benNameCol;
    @FXML private TableColumn<Beneficiary, String> benContactCol;
    @FXML private TableColumn<Beneficiary, String> benNeedsCol;
    @FXML private TableColumn<Beneficiary, String> benFulfilledCol;
    @FXML private TableColumn<Beneficiary, String> benCoverageCol;

    @FXML private TableView<Need> receivedTable;
    @FXML private TableColumn<Need, String> recCatCol;
    @FXML private TableColumn<Need, String> recDetailsCol;
    @FXML private TableColumn<Need, String> recDateCol;

    // Tab 3: Incoming Donations
    @FXML private TextField incomingSearchField;
    @FXML private Button markReceivedBtn;
    @FXML private Button cancelDonationBtn;
    @FXML private TableView<Donation> incomingDonationsTable;
    @FXML private TableColumn<Donation, String> donTypeCol;
    @FXML private TableColumn<Donation, String> donDonorCol;
    @FXML private TableColumn<Donation, String> donSummaryCol;
    @FXML private TableColumn<Donation, String> donMethodCol;
    @FXML private TableColumn<Donation, String> donStatusCol;

    // Tab 4: Impact Reports (Single + All Beneficiaries)
    @FXML private ComboBox<Beneficiary> reportBeneficiaryCombo;
    @FXML private CheckBox singleNeedsCheck;
    @FXML private CheckBox singleReceivedCheck;
    @FXML private CheckBox singleSummaryCheck;
    @FXML private Button generateSingleReportBtn;
    @FXML private TextArea singleReportOutputArea;

    @FXML private CheckBox allOverallCoverageCheck;
    @FXML private CheckBox allFinancialCheck;
    @FXML private CheckBox allFoodCheck;
    @FXML private CheckBox allClothingCheck;
    @FXML private Button generateAllReportBtn;
    @FXML private TextArea allReportOutputArea;

    private final BeneficiaryService service = new BeneficiaryService();

    // Master + Filtered observable lists for live search
    private final ObservableList<Need> allNeedsMaster = FXCollections.observableArrayList();
    private final FilteredList<Need> filteredNeeds = new FilteredList<>(allNeedsMaster, n -> true);

    private final ObservableList<Beneficiary> allBeneficiariesMaster = FXCollections.observableArrayList();
    private final FilteredList<Beneficiary> filteredBeneficiaries = new FilteredList<>(allBeneficiariesMaster, b -> true);

    private final ObservableList<Donation> incomingMaster = FXCollections.observableArrayList();
    private final FilteredList<Donation> filteredIncoming = new FilteredList<>(incomingMaster, d -> true);

    private List<FoodType> foodTypes = List.of();
    private List<ClothingCategory> clothingTypes = List.of();
    private Need selectedNeed;
    /** True while the stock filters are set for a selected need, so the stock is loaded once, not per filter. */
    private boolean settingFilters;

    @FXML
    private void initialize() {
        feedbackLabel.managedProperty().bind(feedbackLabel.textProperty().isNotEmpty());
        feedbackLabel.visibleProperty().bind(feedbackLabel.managedProperty());

        configureTabs();
        configureFilterControls();
        configureTables();
        configureSelectionListeners();
        loadData();
    }

    private void configureTabs() {
        sectionTabs.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal == null) {
                sectionTabs.selectToggle(oldVal);
                return;
            }
            setVisibleManaged(requestsPane, newVal == requestsTab);
            setVisibleManaged(beneficiariesPane, newVal == beneficiariesTab);
            setVisibleManaged(incomingPane, newVal == incomingTab);
            setVisibleManaged(reportsPane, newVal == reportsTab);
        });
        setVisibleManaged(requestsPane, true);
        setVisibleManaged(beneficiariesPane, false);
        setVisibleManaged(incomingPane, false);
        setVisibleManaged(reportsPane, false);
    }

    private void configureFilterControls() {
        requestStatusFilter.getItems().setAll(ALL_FILTER, "PENDING", "APPROVED", "COVERED", "REJECTED");
        requestStatusFilter.setValue(ALL_FILTER);
        requestStatusFilter.valueProperty().addListener((obs, o, n) -> applyRequestFilter());
        requestSearchField.textProperty().addListener((obs, o, n) -> applyRequestFilter());

        changeStatusCombo.getItems().setAll(NeedStatus.PENDING, NeedStatus.APPROVED, NeedStatus.REJECTED);
        changeStatusCombo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(NeedStatus item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "Set status..." : item.name());
            }
        });
        changeStatusCombo.valueProperty().addListener((obs, o, n) -> updateStatusButtonState());

        beneficiarySearchField.textProperty().addListener((obs, o, n) -> applyBeneficiaryFilter());
        incomingSearchField.textProperty().addListener((obs, o, n) -> applyIncomingFilter());

        // Food filter
        foodTypeFilterCombo.getItems().add(ALL_FILTER);
        foodTypeFilterCombo.setValue(ALL_FILTER);
        Background.run(new LookupService()::getFoodTypes, types -> {
            foodTypes = types;
            types.forEach(type -> foodTypeFilterCombo.getItems().add(type.getDisplayName()));
        }, "Food types could not be loaded. Check your connection and open this page again.", feedbackLabel::setText);
        foodTypeFilterCombo.valueProperty().addListener((obs, o, n) -> refreshAvailableFood());
        availableFoodList.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);

        // Clothing filters
        clothingCatFilterCombo.getItems().add(ALL_FILTER);
        clothingCatFilterCombo.setValue(ALL_FILTER);
        Background.run(new LookupService()::getClothingCategories, types -> {
            clothingTypes = types;
            types.forEach(type -> clothingCatFilterCombo.getItems().add(type.getDisplayName()));
        }, "Clothing types could not be loaded. Check your connection and open this page again.", feedbackLabel::setText);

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

        // Report beneficiary selector display
        reportBeneficiaryCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Beneficiary b) {
                if (b == null) return "";
                return safe(b.getName()) + " (" + safe(b.getContactInfo()) + ")";
            }

            @Override
            public Beneficiary fromString(String s) {
                return null;
            }
        });
    }

    private void configureTables() {
        // Tab 1: Requests queue
        needsTable.setItems(filteredNeeds);
        needsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        needBenCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getBeneficiary() != null ? safe(c.getValue().getBeneficiary().getName()) : "—"));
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

        // Tab 2: Beneficiaries directory + Received aid
        beneficiariesTable.setItems(filteredBeneficiaries);
        beneficiariesTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        benNameCol.setCellValueFactory(c -> new SimpleStringProperty(safe(c.getValue().getName())));
        benContactCol.setCellValueFactory(c -> new SimpleStringProperty(safe(c.getValue().getContactInfo())));
        benNeedsCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getNeeds().size())));
        benFulfilledCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getFulfilledNeeds().size())));
        benCoverageCol.setCellValueFactory(c -> new SimpleStringProperty(formatCoverage(c.getValue())));

        receivedTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        recCatCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategory().getDisplayName()));
        recDetailsCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFulfillmentSummary()));
        recDateCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getFulfilledAt() != null ? DATE_FMT.format(c.getValue().getFulfilledAt()) : "—"));

        // Tab 3: Incoming donations
        incomingDonationsTable.setItems(filteredIncoming);
        incomingDonationsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        donTypeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTypeLabel()));
        donDonorCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getDonor() != null ? safe(c.getValue().getDonor().getName()) : "—"));
        donSummaryCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSummary()));
        donMethodCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMethodLabel()));
        donStatusCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getStatus() != null ? c.getValue().getStatus().getDisplayName() : "—"));
    }

    private void configureSelectionListeners() {
        needsTable.getSelectionModel().selectedItemProperty().addListener((obs, o, newVal) -> {
            selectedNeed = newVal;
            syncStatusControls();
            updateFulfillmentPane();
        });

        beneficiariesTable.getSelectionModel().selectedItemProperty().addListener((obs, o, newVal) -> {
            refreshSelectedBeneficiaryReceived(newVal);
            if (newVal != null) {
                reportBeneficiaryCombo.setValue(newVal);
            }
        });

        incomingDonationsTable.getSelectionModel().selectedItemProperty().addListener((obs, o, newVal) -> {
            boolean selected = newVal != null;
            markReceivedBtn.setDisable(!selected);
            cancelDonationBtn.setDisable(!selected);
        });
    }

    // ─── Data Loading ─────────────────────────────────────────────────────────

    /** Loads the fund, incoming donations and beneficiaries side by side, off the UI thread. */
    private void loadData() {
        feedbackLabel.setText("");
        generateSingleReportBtn.setDisable(true);
        generateAllReportBtn.setDisable(true);
        LoadingState needsLoading = new LoadingState("Loading requests…");
        LoadingState beneficiariesLoading = new LoadingState("Loading beneficiaries…");
        needsTable.setPlaceholder(needsLoading);
        beneficiariesTable.setPlaceholder(beneficiariesLoading);
        refreshIncomingDonations();
        refreshFundBalance();
        Background.run(service::getAllBeneficiaries, loaded -> {
            needsTable.setPlaceholder(new Label("No requests found."));
            beneficiariesTable.setPlaceholder(new Label("No beneficiaries found."));
            allBeneficiariesMaster.setAll(loaded);

            List<Need> flattenedNeeds = new ArrayList<>();
            for (Beneficiary b : loaded) {
                flattenedNeeds.addAll(b.getNeeds());
            }
            allNeedsMaster.setAll(flattenedNeeds);

            // Populate Single Beneficiary Report dropdown directly (no table click needed!)
            Beneficiary previousReportPick = reportBeneficiaryCombo.getValue();
            Long prevId = previousReportPick != null ? previousReportPick.getId() : null;
            reportBeneficiaryCombo.setItems(FXCollections.observableArrayList(loaded));
            if (prevId != null) {
                loaded.stream().filter(b -> prevId.equals(b.getId())).findFirst()
                        .ifPresentOrElse(reportBeneficiaryCombo::setValue,
                                () -> selectFirstReportBeneficiary(loaded));
            } else {
                selectFirstReportBeneficiary(loaded);
            }
            generateSingleReportBtn.setDisable(loaded.isEmpty());
            generateAllReportBtn.setDisable(loaded.isEmpty());

            refreshGlobalStats();
            syncStatusControls();
            updateFulfillmentPane();
        }, "Beneficiaries could not be loaded. Check your connection and try again.", message -> {
            needsLoading.fail(message);
            beneficiariesLoading.fail(message);
            feedbackLabel.setText(message);
        });
    }

    private void selectFirstReportBeneficiary(List<Beneficiary> loaded) {
        if (!loaded.isEmpty()) {
            reportBeneficiaryCombo.setValue(loaded.get(0));
        } else {
            reportBeneficiaryCombo.setValue(null);
        }
    }

    private void refreshIncomingDonations() {
        LoadingState loading = new LoadingState("Loading incoming donations…");
        incomingDonationsTable.setPlaceholder(loading);
        incomingMaster.clear(); // also clears the selection, so a donation can't be handled twice
        incomingDonationsLabel.setText("–");
        markReceivedBtn.setDisable(true);
        cancelDonationBtn.setDisable(true);
        Background.run(service::getIncomingInKindDonations, donations -> {
            incomingDonationsTable.setPlaceholder(new Label("No incoming donations."));
            incomingMaster.setAll(donations);
            incomingDonationsLabel.setText(String.valueOf(donations.size()));
        }, "Incoming donations could not be loaded. Check your connection and try again.", loading::fail);
    }

    private void refreshFundBalance() {
        Background.run(service::getOrganizationFund, fund -> {
            String formatted = String.format("EGP %,.2f", fund.getTotalAvailable());
            availableFundsLabel.setText(formatted);
            fundBalanceHint.setText("Available Organization Fund: " + formatted);
        }, "Could not load fund balance.", message -> {
            availableFundsLabel.setText("EGP —");
            fundBalanceHint.setText(message);
        });
    }

    private void refreshAvailableFood() {
        if (settingFilters) {
            return;
        }
        String raw = foodTypeFilterCombo.getValue();
        FoodType filter = foodTypes.stream().filter(type -> type.getDisplayName().equals(raw)).findFirst().orElse(null);
        loadStock(availableFoodList, () -> service.getAvailableFoodItems(filter), "food");
    }

    private void refreshAvailableClothing() {
        if (settingFilters) {
            return;
        }
        String catRaw = clothingCatFilterCombo.getValue();
        String genRaw = clothingGenderFilterCombo.getValue();
        String sizeRaw = clothingSizeFilterCombo.getValue();

        ClothingCategory cat = clothingTypes.stream().filter(type -> type.getDisplayName().equals(catRaw)).findFirst().orElse(null);
        GenderCategory gen = (genRaw == null || ALL_FILTER.equals(genRaw)) ? null : GenderCategory.valueOf(genRaw);
        ClothingSize size = (sizeRaw == null || ALL_FILTER.equals(sizeRaw)) ? null : ClothingSize.valueOf(sizeRaw);
        loadStock(availableClothingList, () -> service.getAvailableClothingItems(cat, gen, size), "clothing");
    }

    /** Fills a stock list. Its spinner marks the latest request, so a slow older answer is ignored. */
    private static <T> void loadStock(ListView<T> list, Callable<List<T>> work, String kind) {
        LoadingState loading = new LoadingState("Loading available " + kind + "…");
        list.setItems(FXCollections.observableArrayList());
        list.setPlaceholder(loading);
        Background.run(work, items -> {
            if (list.getPlaceholder() == loading) {
                list.setPlaceholder(new Label("No matching " + kind + " in stock."));
                list.setItems(FXCollections.observableArrayList(items));
            }
        }, "Available " + kind + " could not be loaded. Check your connection and try again.", loading::fail);
    }

    private void refreshGlobalStats() {
        long open = 0;
        long covered = 0;
        for (Need n : allNeedsMaster) {
            if (n.isCovered()) {
                covered++;
            } else if (n.getStatus() == NeedStatus.PENDING || n.getStatus() == NeedStatus.APPROVED) {
                open++;
            }
        }
        openNeedsLabel.setText(String.valueOf(open));
        totalCoveredLabel.setText(String.valueOf(covered));
    }

    private void refreshSelectedBeneficiaryReceived(Beneficiary b) {
        if (b != null) {
            selectedSummaryLabel.setText(b.getName() + " — " + formatCoverage(b));
            receivedTable.setItems(FXCollections.observableArrayList(b.getFulfilledNeeds()));
        } else {
            selectedSummaryLabel.setText("Select a beneficiary to view received aid");
            receivedTable.setItems(FXCollections.emptyObservableList());
        }
    }

    private void syncStatusControls() {
        if (selectedNeed == null) {
            changeStatusCombo.setValue(null);
            changeStatusCombo.setDisable(true);
            updateStatusBtn.setDisable(true);
            return;
        }
        changeStatusCombo.setDisable(false);
        if (selectedNeed.getStatus() != NeedStatus.COVERED) {
            changeStatusCombo.setValue(selectedNeed.getStatus());
        } else {
            changeStatusCombo.setValue(null);
        }
        updateStatusButtonState();
    }

    private void updateStatusButtonState() {
        NeedStatus picked = changeStatusCombo.getValue();
        boolean canApply = selectedNeed != null && picked != null && picked != selectedNeed.getStatus();
        updateStatusBtn.setDisable(!canApply);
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
            fulfillNeedHint.setText("Select an APPROVED request from the list to fulfill it with real stock or funds.");
            return;
        }

        if (selectedNeed instanceof FinancialNeed fn) {
            financialAmountField.setText(formatQty(fn.getRequestedAmount()));
        } else if (selectedNeed instanceof FoodNeed foodNeed) {
            settingFilters = true;
            foodTypeFilterCombo.setValue(foodNeed.getFoodType() != null ? foodNeed.getFoodType().getDisplayName() : ALL_FILTER);
            settingFilters = false;
            refreshAvailableFood();
        } else if (selectedNeed instanceof ClothingNeed cn) {
            settingFilters = true;
            clothingCatFilterCombo.setValue(cn.getClothingCategory() != null ? cn.getClothingCategory().getDisplayName() : ALL_FILTER);
            clothingGenderFilterCombo.setValue(cn.getGender() != null ? cn.getGender().name() : ALL_FILTER);
            clothingSizeFilterCombo.setValue(cn.getSize() != null ? cn.getSize().name() : ALL_FILTER);
            settingFilters = false;
            refreshAvailableClothing();
        }

        String benName = selectedNeed.getBeneficiary() != null ? selectedNeed.getBeneficiary().getName() + " — " : "";
        String statusNote = switch (selectedNeed.getStatus()) {
            case PENDING -> " (PENDING — change status to APPROVED first)";
            case APPROVED -> " (APPROVED — select stock/funds and click Fulfill Request)";
            case COVERED -> " (COVERED — change status above to reopen and return allocated aid)";
            case REJECTED -> " (REJECTED — change status above to reopen)";
        };
        fulfillNeedHint.setText(benName + selectedNeed.getSummary() + statusNote);
    }

    // ─── Search & Filter Handlers ─────────────────────────────────────────────

    @FXML
    private void onSearchRequests() {
        applyRequestFilter();
    }

    @FXML
    private void onClearRequestSearch() {
        requestSearchField.clear();
        requestStatusFilter.setValue(ALL_FILTER);
        applyRequestFilter();
    }

    private void applyRequestFilter() {
        String query = requestSearchField.getText() == null ? "" : requestSearchField.getText().trim().toLowerCase();
        String statusPick = requestStatusFilter.getValue();

        filteredNeeds.setPredicate(need -> {
            if (statusPick != null && !ALL_FILTER.equals(statusPick)) {
                if (need.getStatus() == null || !statusPick.equalsIgnoreCase(need.getStatus().name())) {
                    return false;
                }
            }
            if (query.isEmpty()) return true;
            String benName = need.getBeneficiary() != null && need.getBeneficiary().getName() != null
                    ? need.getBeneficiary().getName().toLowerCase() : "";
            String benContact = need.getBeneficiary() != null && need.getBeneficiary().getContactInfo() != null
                    ? need.getBeneficiary().getContactInfo().toLowerCase() : "";
            String cat = need.getCategory().getDisplayName().toLowerCase();
            String summary = need.getSummary().toLowerCase();
            String fulfillment = need.getFulfillmentSummary().toLowerCase();
            String status = need.getStatus() != null ? need.getStatus().name().toLowerCase() : "";

            return benName.contains(query) || benContact.contains(query)
                    || cat.contains(query) || summary.contains(query)
                    || fulfillment.contains(query) || status.contains(query);
        });
    }

    @FXML
    private void onSearchBeneficiaries() {
        applyBeneficiaryFilter();
    }

    @FXML
    private void onClearBeneficiarySearch() {
        beneficiarySearchField.clear();
        applyBeneficiaryFilter();
    }

    private void applyBeneficiaryFilter() {
        String query = beneficiarySearchField.getText() == null ? "" : beneficiarySearchField.getText().trim().toLowerCase();
        filteredBeneficiaries.setPredicate(b -> {
            if (query.isEmpty()) return true;
            String name = b.getName() != null ? b.getName().toLowerCase() : "";
            String contact = b.getContactInfo() != null ? b.getContactInfo().toLowerCase() : "";
            return name.contains(query) || contact.contains(query);
        });
    }

    @FXML
    private void onSearchIncoming() {
        applyIncomingFilter();
    }

    @FXML
    private void onClearIncomingSearch() {
        incomingSearchField.clear();
        applyIncomingFilter();
    }

    private void applyIncomingFilter() {
        String query = incomingSearchField.getText() == null ? "" : incomingSearchField.getText().trim().toLowerCase();
        filteredIncoming.setPredicate(d -> {
            if (query.isEmpty()) return true;
            String donor = d.getDonor() != null && d.getDonor().getName() != null
                    ? d.getDonor().getName().toLowerCase() : "";
            String type = d.getTypeLabel().toLowerCase();
            String summary = d.getSummary().toLowerCase();
            String method = d.getMethodLabel().toLowerCase();
            String status = d.getStatus() != null ? d.getStatus().getDisplayName().toLowerCase() : "";
            return donor.contains(query) || type.contains(query)
                    || summary.contains(query) || method.contains(query) || status.contains(query);
        });
    }

    // ─── Incoming Donation Actions ────────────────────────────────────────────

    @FXML
    private void onMarkDonationReceived() {
        feedbackLabel.setText("");
        Donation selected = incomingDonationsTable.getSelectionModel().getSelectedItem();
        if (selected == null) return;
        save(markReceivedBtn, () -> {
            service.markDonationReceived(selected);
            return null;
        }, done -> {
            refreshIncomingDonations();
            updateFulfillmentPane();
            Toast.success(markReceivedBtn, "Donation marked RECEIVED — items are now AVAILABLE.");
        }, "Action failed.");
    }

    @FXML
    private void onCancelDonation() {
        feedbackLabel.setText("");
        Donation selected = incomingDonationsTable.getSelectionModel().getSelectedItem();
        if (selected == null) return;
        save(cancelDonationBtn, () -> {
            service.cancelDonation(selected);
            return null;
        }, done -> {
            refreshIncomingDonations();
            Toast.success(cancelDonationBtn, "Donation cancelled.");
        }, "Action failed.");
    }

    // ─── Manager Actions (Command Pattern) ───────────────────────────────────

    @FXML
    private void onChangeNeedStatus() {
        feedbackLabel.setText("");
        if (selectedNeed == null) return;
        NeedStatus target = changeStatusCombo.getValue();
        if (target == null || target == selectedNeed.getStatus()) return;

        Need need = selectedNeed;
        save(updateStatusBtn, () -> service.changeNeedStatus(need.getBeneficiary(), need, target), revertedFulfillment -> {
            if (revertedFulfillment) {
                refreshFundBalance();
            }
            refreshAfterNeedChange();
            Toast.success(updateStatusBtn, revertedFulfillment
                    ? "Status changed to " + target + " (allocated aid returned to fund/stock)."
                    : "Request status changed to " + target + ".");
        }, "Could not update status.");
    }

    @FXML
    private void onFulfillNeed() {
        feedbackLabel.setText("");
        if (selectedNeed == null) return;
        Beneficiary owner = selectedNeed.getBeneficiary();

        if (selectedNeed instanceof FinancialNeed fn) {
            double amount;
            try {
                amount = Double.parseDouble(financialAmountField.getText().trim());
            } catch (NumberFormatException e) {
                feedbackLabel.setText("Amount must be a valid number in EGP.");
                return;
            }
            fulfill(() -> service.fulfillFinancialNeed(owner, fn, amount));
        } else if (selectedNeed instanceof FoodNeed foodNeed) {
            List<FoodItem> chosen = new ArrayList<>(availableFoodList.getSelectionModel().getSelectedItems());
            fulfill(() -> service.fulfillFoodNeed(owner, foodNeed, chosen));
        } else if (selectedNeed instanceof ClothingNeed clothingNeed) {
            List<ClothingItem> chosen = new ArrayList<>(availableClothingList.getSelectionModel().getSelectedItems());
            fulfill(() -> service.fulfillClothingNeed(owner, clothingNeed, chosen));
        }
    }

    private void fulfill(Runnable work) {
        save(fulfillBtn, () -> {
            work.run();
            return null;
        }, done -> {
            refreshFundBalance();
            refreshAfterNeedChange();
            Toast.success(fulfillBtn, "Request fulfilled successfully.");
        }, "Fulfillment failed.");
    }

    private void refreshAfterNeedChange() {
        needsTable.refresh();
        beneficiariesTable.refresh();
        refreshSelectedBeneficiaryReceived(beneficiariesTable.getSelectionModel().getSelectedItem());
        refreshGlobalStats();
        syncStatusControls();
        updateFulfillmentPane();
    }

    /** Saves in the background with the page locked, so nothing on it changes in the meantime. */
    private <T> void save(Button source, Callable<T> work, Consumer<T> onSuccess, String failedToast) {
        Background.save(page, source, work, onSuccess,
                "Your change could not be saved. Check your connection and try again.", message -> {
                    feedbackLabel.setText(message);
                    Toast.error(source, failedToast);
                });
    }

    // ─── Impact Reports (Decorator Pattern: Single & All Beneficiaries) ──────

    @FXML
    private void onGenerateSingleReport() {
        feedbackLabel.setText("");
        Beneficiary target = reportBeneficiaryCombo.getValue();
        if (target == null) {
            feedbackLabel.setText("Please choose a beneficiary from the dropdown first.");
            return;
        }
        String report = service.generateImpactReport(
                target,
                singleNeedsCheck.isSelected(),
                singleReceivedCheck.isSelected(),
                singleSummaryCheck.isSelected()
        );
        singleReportOutputArea.setText(report);
        Toast.success(generateSingleReportBtn, "Generated report for " + target.getName() + ".");
    }

    @FXML
    private void onGenerateAllReport() {
        feedbackLabel.setText("");
        if (allBeneficiariesMaster.isEmpty()) {
            feedbackLabel.setText("No beneficiaries available to report on.");
            return;
        }
        String report = service.generateAllBeneficiariesReport(
                allBeneficiariesMaster,
                allOverallCoverageCheck.isSelected(),
                allFinancialCheck.isSelected(),
                allFoodCheck.isSelected(),
                allClothingCheck.isSelected()
        );
        allReportOutputArea.setText(report);
        Toast.success(generateAllReportBtn, "Generated report for all " + allBeneficiariesMaster.size() + " beneficiaries.");
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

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
            return "—";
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
        return value != null ? value : "—";
    }
}
