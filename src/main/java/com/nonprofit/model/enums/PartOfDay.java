package com.nonprofit.model.enums;

import java.time.LocalTime;

/** The part of the day a volunteer is free, or an event starts in. */
public enum PartOfDay {
    MORNING("Morning"),
    AFTERNOON("Afternoon"),
    EVENING("Evening");

    private final String label;

    PartOfDay(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** Morning until 12:00, afternoon until 17:00, then evening. */
    public static PartOfDay of(LocalTime time) {
        if (time.getHour() < 12) {
            return MORNING;
        }
        return time.getHour() < 17 ? AFTERNOON : EVENING;
    }
}
