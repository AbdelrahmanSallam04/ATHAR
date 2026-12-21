package com.nonprofit.model.enums;

/**
 * Lifecycle status of an event, saved in the event table.
 * Temporary: the State pattern will take over these transitions later.
 */
public enum EventStatus {
    DRAFT,
    PUBLISHED,
    CANCELLED
}
