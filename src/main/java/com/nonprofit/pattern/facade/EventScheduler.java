package com.nonprofit.pattern.facade;

import com.nonprofit.model.Event;
import com.nonprofit.repository.EventRepository;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Subsystem of the EventFacade: keeps the venue schedule so two events are never booked
 * at the same location at the same time on the same day.
 *
 * The booked events are the ones not cancelled or completed. They are reloaded from the
 * database before each check, so events created by other managers are seen too.
 */
public class EventScheduler {

    private static final long MINUTE = 60_000L;

    private final EventRepository eventRepository;
    private final List<Event> scheduledEvents = new ArrayList<>();

    public EventScheduler(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    /** True if no booked event is at this location at the same time (to the minute) on that day. */
    public boolean isAvailable(Date date, String location) {
        return isAvailable(date, location, null);
    }

    /** Like isAvailable, but the given event's own booking does not count (it is being moved). */
    public boolean isAvailable(Date date, String location, Event moving) {
        refresh();
        for (Event booked : scheduledEvents) {
            boolean own = moving != null && booked.getEventId().equals(moving.getEventId());
            if (!own && sameLocation(booked.getLocation(), location) && sameTime(booked.getDate(), date)) {
                return false;
            }
        }
        return true;
    }

    /** Adds a newly created event to the schedule. */
    public void book(Event event) {
        if (event != null && !scheduledEvents.contains(event)) {
            scheduledEvents.add(event);
        }
    }

    /** Frees the event's slot, e.g. when it is cancelled. */
    public void release(Event event) {
        if (event != null) {
            scheduledEvents.removeIf(e -> e == event
                    || (e.getEventId() != null && e.getEventId().equals(event.getEventId())));
        }
    }

    public List<Event> getScheduledEvents() {
        return List.copyOf(scheduledEvents);
    }

    private void refresh() {
        scheduledEvents.clear();
        scheduledEvents.addAll(eventRepository.findScheduled());
    }

    private static boolean sameLocation(String a, String b) {
        return a != null && b != null && a.trim().equalsIgnoreCase(b.trim());
    }

    private static boolean sameTime(Date a, Date b) {
        return a != null && b != null && a.getTime() / MINUTE == b.getTime() / MINUTE;
    }
}
