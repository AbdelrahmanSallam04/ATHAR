package com.nonprofit.view;

import javafx.scene.control.ToggleButton;
import javafx.scene.layout.FlowPane;

import java.util.Collection;
import java.util.List;

/** A wrapping row of on/off chips to pick any number of options, e.g. skills. */
public class ChipGroup extends FlowPane {

    public ChipGroup(Collection<String> options) {
        super(8, 8);
        for (String option : options) {
            ToggleButton chip = new ToggleButton(option);
            chip.getStyleClass().add("chip-toggle");
            getChildren().add(chip);
        }
    }

    public List<String> getSelected() {
        return chips().stream().filter(ToggleButton::isSelected).map(ToggleButton::getText).toList();
    }

    public void setSelected(Collection<String> selected) {
        chips().forEach(chip -> chip.setSelected(selected.stream().anyMatch(chip.getText()::equalsIgnoreCase)));
    }

    private List<ToggleButton> chips() {
        return getChildren().stream().map(ToggleButton.class::cast).toList();
    }
}
