package com.nonprofit.model.enums;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Stores EventStatus as its name in a plain text column.
 * Events saved before the State pattern have the status "PUBLISHED", which is read as OPEN
 * (nobody could register then, so none of them can be full). The next save writes "OPEN".
 */
@Converter
public class EventStatusConverter implements AttributeConverter<EventStatus, String> {

    private static final String LEGACY_PUBLISHED = "PUBLISHED";

    @Override
    public String convertToDatabaseColumn(EventStatus status) {
        return status == null ? null : status.name();
    }

    @Override
    public EventStatus convertToEntityAttribute(String value) {
        if (value == null) {
            return EventStatus.DRAFT;
        }
        if (LEGACY_PUBLISHED.equals(value)) {
            return EventStatus.OPEN;
        }
        return EventStatus.valueOf(value);
    }
}
