package com.nonprofit.controller;

import com.nonprofit.pattern.template.donation.Donation;
import com.nonprofit.service.ProfileService;
import com.nonprofit.service.ProfileService.DonorSummary;
import com.nonprofit.view.LoadingState;
import com.nonprofit.view.Toast;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** Controller for donors.fxml (beneficiary manager): searchable, read-only list of donors and their donations. */
public class DonorsController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);

    @FXML private TextField searchField;
    @FXML private Label countLabel;
    @FXML private TableView<DonorSummary> donorTable;
    @FXML private TableColumn<DonorSummary, String> nameColumn;
    @FXML private TableColumn<DonorSummary, String> contactColumn;
    @FXML private TableColumn<DonorSummary, Double> moneyColumn;
    @FXML private TableColumn<DonorSummary, Integer> countColumn;
    @FXML private TableColumn<DonorSummary, LocalDateTime> lastColumn;
    @FXML private Label historyTitle;
    @FXML private TableView<Donation> historyTable;
    @FXML private TableColumn<Donation, LocalDateTime> dateColumn;
    @FXML private TableColumn<Donation, String> typeColumn;
    @FXML private TableColumn<Donation, String> detailsColumn;
    @FXML private TableColumn<Donation, String> methodColumn;
    @FXML private TableColumn<Donation, String> statusColumn;

    private final ProfileService profileService = new ProfileService();
    private final ObservableList<DonorSummary> donors = FXCollections.observableArrayList();
    private final FilteredList<DonorSummary> shown = new FilteredList<>(donors);

    @FXML
    private void initialize() {
        show(nameColumn, row -> row.donor().getName(), name -> name);
        show(contactColumn, row -> row.donor().getContactInfo(), contact -> contact);
        show(moneyColumn, row -> row.stats().totalMoney(), money -> String.format("%,.2f", money));
        show(countColumn, row -> row.stats().donationCount(), String::valueOf);
        show(lastColumn, row -> row.donations().isEmpty() ? null : row.donations().get(0).getDonatedAt(), DATE::format);
        show(dateColumn, Donation::getDonatedAt, DATE::format);
        show(typeColumn, Donation::getTypeLabel, type -> type);
        show(detailsColumn, Donation::getSummary, details -> details);
        show(methodColumn, Donation::getMethodLabel, method -> method);
        show(statusColumn, donation -> donation.getStatus().getDisplayName(), status -> status);

        SortedList<DonorSummary> sorted = new SortedList<>(shown);
        sorted.comparatorProperty().bind(donorTable.comparatorProperty());
        donorTable.setItems(sorted);
        donorTable.getSelectionModel().selectedItemProperty().addListener((obs, was, is) -> showDonations(is));
        searchField.textProperty().addListener((obs, was, is) -> filter());
        showDonations(null);

        LoadingState loading = new LoadingState("Loading donors…");
        donorTable.setPlaceholder(loading);
        Background.run(profileService::getDonorSummaries, loaded -> {
            donorTable.setPlaceholder(new Label("No donors found."));
            donors.setAll(loaded);
            filter();
        }, "Donors could not be loaded. Check your connection and try again.", message -> {
            loading.fail(message);
            Toast.error(donorTable, message);
        });
    }

    private void filter() {
        String text = searchField.getText().trim().toLowerCase(Locale.ENGLISH);
        shown.setPredicate(row -> (row.donor().getName() + " " + row.donor().getContactInfo())
                .toLowerCase(Locale.ENGLISH).contains(text));
        double money = shown.stream().mapToDouble(row -> row.stats().totalMoney()).sum();
        countLabel.setText(String.format("%d of %d donors · EGP %,.2f given", shown.size(), donors.size(), money));
    }

    private void showDonations(DonorSummary row) {
        historyTitle.setText(row == null ? "Donations" : "Donations by " + row.donor().getName());
        historyTable.setPlaceholder(new Label(row == null
                ? "Select a donor above to see their donations." : "This donor has not donated yet."));
        historyTable.getItems().setAll(row == null ? List.of() : row.donations());
    }

    /** Sorts by the value and shows it as text, with a tooltip because long texts are cut off. */
    private static <R, T> void show(TableColumn<R, T> column, Function<R, T> value, Function<T, String> text) {
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        column.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                String shownText = empty ? null : item == null ? "—" : text.apply(item);
                setText(shownText);
                setTooltip(empty || item == null ? null : new Tooltip(shownText));
            }
        });
    }
}
