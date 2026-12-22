package com.nonprofit.view;

import javafx.scene.control.ToggleButton;
import javafx.scene.layout.FlowPane;

import java.util.Collection;
import java.util.List;

/** A wrapping row of on/off chips to pick any number of options, e.g. skills. */
public class ChipGroup extends FlowPane {

    private Runnable onChange = () -> { };

    public ChipGroup(Collection<String> options) {
        super(8, 8);
        setOptions(options);
    }

    /** Replaces the chips, e.g. once the list is loaded from the database. */
    public final void setOptions(Collection<String> options) {
        getChildren().clear();
        for (String option : options) {
            ToggleButton chip = new ToggleButton(option);
            chip.getStyleClass().add("chip-toggle");
            chip.selectedProperty().addListener((obs, was, is) -> onChange.run());
            getChildren().add(chip);
        }
    }

    public List<String> getSelected() {
        return chips().stream().filter(ToggleButton::isSelected).map(ToggleButton::getText).toList();
    }

    public void setSelected(Collection<String> selected) {
        chips().forEach(chip -> chip.setSelected(selected.stream().anyMatch(chip.getText()::equalsIgnoreCase)));
    }

    /** Runs the action whenever a chip is switched on or off. */
    public void onChange(Runnable action) {
        onChange = action;
    }

    private List<ToggleButton> chips() {
        return getChildren().stream().map(ToggleButton.class::cast).toList();
    }
}
