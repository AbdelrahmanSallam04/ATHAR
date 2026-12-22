package com.nonprofit.view;

import com.nonprofit.model.Availability;
import com.nonprofit.model.enums.PartOfDay;
import javafx.geometry.HPos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;

import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Weekly grid of check boxes: one row per day, one column per part of the day. */
public class AvailabilityGrid extends GridPane {

    private final Map<Availability, CheckBox> boxes = new HashMap<>();

    public AvailabilityGrid() {
        setHgap(28);
        setVgap(10);
        for (PartOfDay part : PartOfDay.values()) {
            Label header = new Label(part.getLabel());
            header.getStyleClass().add("field-label");
            add(header, part.ordinal() + 1, 0);
        }
        for (DayOfWeek day : DayOfWeek.values()) {
            String dayName = day.getDisplayName(TextStyle.FULL, Locale.ENGLISH);
            add(new Label(dayName), 0, day.getValue());
            for (PartOfDay part : PartOfDay.values()) {
                CheckBox box = new CheckBox();
                box.setAccessibleText(dayName + " " + part.getLabel());
                GridPane.setHalignment(box, HPos.CENTER);
                boxes.put(new Availability(day, part), box);
                add(box, part.ordinal() + 1, day.getValue());
            }
        }
    }

    public Set<Availability> getSelected() {
        Set<Availability> selected = new HashSet<>();
        boxes.forEach((slot, box) -> {
            if (box.isSelected()) {
                selected.add(slot);
            }
        });
        return selected;
    }

    /** Runs the action whenever a box is ticked or cleared. */
    public void onChange(Runnable action) {
        boxes.values().forEach(box -> box.selectedProperty().addListener((obs, was, is) -> action.run()));
    }

    public void setSelected(Set<Availability> selected) {
        boxes.forEach((slot, box) -> box.setSelected(selected.contains(slot)));
    }
}
