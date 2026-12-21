package com.nonprofit.pattern.factory.event;

import com.nonprofit.model.Event;
import com.nonprofit.model.Workshop;

/**
 * Concrete creator that produces Workshop events.
 * Holds the instructor and materials and passes them to the event it creates.
 */
public class WorkshopCreator extends EventCreator {

    private final String instructor;
    private final String materials;

    public WorkshopCreator(String instructor, String materials) {
        this.instructor = instructor;
        this.materials = materials;
    }

    @Override
    protected Event createEvent() {
        return new Workshop(
                required(instructor, "Instructor is required for a workshop."),
                materials == null ? "" : materials.trim());
    }
}
