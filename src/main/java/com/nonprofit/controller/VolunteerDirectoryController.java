package com.nonprofit.controller;

import com.nonprofit.model.Availability;
import com.nonprofit.model.Volunteer;
import com.nonprofit.service.VolunteerService;
import com.nonprofit.view.LoadingState;
import com.nonprofit.view.Toast;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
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

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Controller for volunteer-directory.fxml (event manager): searchable, read-only list of all volunteers. */
public class VolunteerDirectoryController {

    @FXML private TextField searchField;
    @FXML private Label countLabel;
    @FXML private TableView<Volunteer> table;
    @FXML private TableColumn<Volunteer, String> nameColumn;
    @FXML private TableColumn<Volunteer, String> contactColumn;
    @FXML private TableColumn<Volunteer, String> skillsColumn;
    @FXML private TableColumn<Volunteer, String> preferencesColumn;
    @FXML private TableColumn<Volunteer, String> availabilityColumn;
    @FXML private TableColumn<Volunteer, Number> hoursColumn;

    private final VolunteerService volunteerService = new VolunteerService();
    private final ObservableList<Volunteer> volunteers = FXCollections.observableArrayList();
    private final FilteredList<Volunteer> shown = new FilteredList<>(volunteers);

    @FXML
    private void initialize() {
        showText(nameColumn, Volunteer::getName);
        showText(contactColumn, Volunteer::getContactInfo);
        showText(skillsColumn, v -> String.join(", ", v.getSkills()));
        showText(preferencesColumn, v -> String.join(", ", v.getPreferences()));
        showText(availabilityColumn, VolunteerDirectoryController::describeAvailability);
        hoursColumn.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getVolunteerHours()));

        SortedList<Volunteer> sorted = new SortedList<>(shown);
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sorted);
        searchField.textProperty().addListener((obs, was, is) -> filter());

        LoadingState loading = new LoadingState("Loading volunteers…");
        table.setPlaceholder(loading);
        Background.run(volunteerService::getVolunteers, this::showVolunteers,
                "Volunteers could not be loaded. Check your connection and try again.", message -> {
                    loading.fail(message);
                    Toast.error(table, message);
                });
    }

    private void showVolunteers(List<Volunteer> loaded) {
        table.setPlaceholder(new Label("No volunteers found."));
        volunteers.setAll(loaded);
        filter();
    }

    /** Matches any column, so managers can search a name, a skill or a day such as "Fri". */
    private void filter() {
        String text = searchField.getText().trim().toLowerCase(Locale.ENGLISH);
        shown.setPredicate(v -> String.join(" ", v.getName(), v.getContactInfo(), String.join(" ", v.getSkills()),
                String.join(" ", v.getPreferences()), describeAvailability(v)).toLowerCase(Locale.ENGLISH).contains(text));
        countLabel.setText(shown.size() + " of " + volunteers.size() + " volunteers");
    }

    private static String describeAvailability(Volunteer volunteer) {
        return volunteer.getAvailability().stream()
                .sorted(Comparator.comparing(Availability::day).thenComparing(Availability::part))
                .map(Availability::getLabel)
                .collect(Collectors.joining(", "));
    }

    /** Text column whose full value shows in a tooltip, since long lists are cut off. */
    private static void showText(TableColumn<Volunteer, String> column, Function<Volunteer, String> value) {
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        column.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                boolean blank = empty || item == null || item.isEmpty();
                setText(empty ? null : blank ? "—" : item);
                setTooltip(blank ? null : new Tooltip(item));
            }
        });
    }
}
