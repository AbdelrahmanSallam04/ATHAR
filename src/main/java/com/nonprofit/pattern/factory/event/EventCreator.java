package com.nonprofit.pattern.factory.event;

import com.nonprofit.model.Event;

import java.util.Date;

/**
 * Creator of the Factory Method pattern for events.
 * Declares the factory method {@link #createEvent()}; subclasses decide which
 * concrete Event (Fundraiser, Workshop, OutreachProgram) is created.
 */
public abstract class EventCreator {

    /**
     * The factory method: creates the concrete event with its type-specific fields.
     *
     * @throws IllegalArgumentException if a type-specific field is missing or invalid
     */
    protected abstract Event createEvent();

    /**
     * Core logic that relies on the product returned by the factory method.
     * Checks the details every event shares, lets the subclass create the event,
     * then fills in those shared details. Works with any Event without knowing its type.
     *
     * @throws IllegalArgumentException if a field is missing or invalid
     */
    public Event planEvent(String name, Date date, String location, int capacity) {
        String eventName = required(name, "Event name is required.");
        String eventLocation = required(location, "Location is required.");
        if (date == null) {
            throw new IllegalArgumentException("Choose the event date and time.");
        }
        if (date.before(new Date())) {
            throw new IllegalArgumentException("The event date must be in the future.");
        }
        if (capacity < 1) {
            throw new IllegalArgumentException("Capacity must be at least 1.");
        }

        Event event = createEvent();
        event.setDetails(eventName, date, eventLocation, capacity);
        return event;
    }

    /** Returns the trimmed value, or throws with the given message if it is blank. */
    protected static String required(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }
}
