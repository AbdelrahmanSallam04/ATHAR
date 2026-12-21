package com.nonprofit.model.enums;

/**
 * Lifecycle status of an event, saved in the event table (column "status").
 * Each value has a matching State object (pattern/state), which decides what the event
 * can do in that status and which status comes next.
 */
public enum EventStatus {
    DRAFT,
    OPEN,
    FULL,
    ONGOING,
    COMPLETED,
    CANCELLED;

    /** Registration is possible (or the waiting list is) and the event has not started. */
    public boolean isPublished() {
        return this == OPEN || this == FULL;
    }
}
