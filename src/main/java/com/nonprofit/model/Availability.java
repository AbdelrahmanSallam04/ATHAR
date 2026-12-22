package com.nonprofit.model;

import com.nonprofit.model.enums.PartOfDay;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.Date;
import java.util.Locale;

/** A weekly slot in which a volunteer is free, e.g. Friday morning (UML: Availability). */
@Embeddable
public record Availability(
        @Enumerated(EnumType.STRING)
        @JdbcTypeCode(SqlTypes.VARCHAR)
        @Column(name = "day_of_week", nullable = false, length = 10)
        DayOfWeek day,

        @Enumerated(EnumType.STRING)
        @JdbcTypeCode(SqlTypes.VARCHAR)
        @Column(name = "part_of_day", nullable = false, length = 10)
        PartOfDay part) {

    /** The slot a date falls in, e.g. the start of an event. */
    public static Availability of(Date date) {
        LocalDateTime start = LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
        return new Availability(start.getDayOfWeek(), PartOfDay.of(start.toLocalTime()));
    }

    /** e.g. "Fri morning". */
    public String getLabel() {
        return day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + part.getLabel().toLowerCase(Locale.ENGLISH);
    }
}
