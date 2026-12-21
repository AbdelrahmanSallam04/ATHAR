package com.nonprofit.service;

import com.nonprofit.model.Event;
import com.nonprofit.model.Fundraiser;
import com.nonprofit.model.OutreachProgram;
import com.nonprofit.model.Workshop;
import com.nonprofit.pattern.observer.AnnouncementPostObserver;
import com.nonprofit.service.CommunicationService.Audience;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Event manager's actions: create, publish and cancel events.
 *
 * Temporary, in memory only: events are not saved to the database yet and are lost when
 * the app closes. The Events module will replace this with the database mapping, the
 * Factory Method creators and the State pattern (which will own the status below).
 *
 * Observer: every new event gets an AnnouncementPostObserver as its post observer.
 * Creating an event announces it to volunteers; publishing announces it to volunteers
 * and donors. Managers never receive these announcements.
 */
public class EventService {

    public static final String TYPE_FUNDRAISER = "Fundraiser";
    public static final String TYPE_WORKSHOP = "Workshop";
    public static final String TYPE_OUTREACH = "Outreach program";

    /** Simple status until the State pattern is added. */
    public enum Status { DRAFT, PUBLISHED, CANCELLED }

    // Shared by every screen while the app runs
    private static final List<Event> EVENTS = new ArrayList<>();
    private static final Map<Event, Status> STATUS = new IdentityHashMap<>();

    /** Fields from the create-event form; only the ones for the chosen type are used. */
    public record EventForm(String type, String name, Date date, String location, int capacity,
                            Double targetAmount, String instructor, String materials, String targetArea) {
    }

    public synchronized List<Event> getEvents() {
        List<Event> sorted = new ArrayList<>(EVENTS);
        sorted.sort((a, b) -> a.getDate().compareTo(b.getDate()));
        return Collections.unmodifiableList(sorted);
    }

    public synchronized Status getStatus(Event event) {
        return STATUS.getOrDefault(event, Status.DRAFT);
    }

    /**
     * Creates the event as a draft and attaches the announcer (Observer).
     *
     * @throws IllegalArgumentException if a required field is missing or invalid
     */
    public synchronized Event createEvent(EventForm form) {
        String name = required(form.name(), "Event name is required.");
        String location = required(form.location(), "Location is required.");
        if (form.date() == null) {
            throw new IllegalArgumentException("Choose the event date and time.");
        }
        if (form.date().before(new Date())) {
            throw new IllegalArgumentException("The event date must be in the future.");
        }
        if (form.capacity() < 1) {
            throw new IllegalArgumentException("Capacity must be at least 1.");
        }

        Event event = switch (form.type() == null ? "" : form.type()) {
            case TYPE_FUNDRAISER -> {
                if (form.targetAmount() == null || form.targetAmount() <= 0) {
                    throw new IllegalArgumentException("Enter a target amount greater than 0.");
                }
                yield new Fundraiser(name, form.date(), location, form.capacity(), form.targetAmount());
            }
            case TYPE_WORKSHOP -> new Workshop(name, form.date(), location, form.capacity(),
                    required(form.instructor(), "Instructor is required for a workshop."),
                    form.materials() == null ? "" : form.materials().trim());
            case TYPE_OUTREACH -> new OutreachProgram(name, form.date(), location, form.capacity(),
                    required(form.targetArea(), "Target area is required for an outreach program."));
            default -> throw new IllegalArgumentException("Choose the event type.");
        };

        // Observer: while the event is a draft, its announcements go to volunteers only
        event.setPostObservers(new AnnouncementPostObserver(Audience.VOLUNTEERS));
        EVENTS.add(event);
        STATUS.put(event, Status.DRAFT);
        return event;
    }

    /**
     * Automatic announcement right after an event is created: volunteers hear about it
     * first so they can sign up to help. Called by the screen straight after createEvent().
     */
    public void announceNewEvent(Event event) {
        event.notifyPostObservers("New " + event.getTypeLabel().toLowerCase()
                + " coming up, and we need volunteers!");
    }

    /** Publishes a draft: from now on its announcements reach volunteers and donors. */
    public void publish(Event event) {
        synchronized (this) {
            if (getStatus(event) != Status.DRAFT) {
                throw new IllegalStateException("Only draft events can be published.");
            }
            STATUS.put(event, Status.PUBLISHED);
            event.setPostObservers(new AnnouncementPostObserver(Audience.VOLUNTEERS_AND_DONORS));
        }
        event.notifyPostObservers("Registration is now open!");
    }

    /**
     * Cancels an event and tells the same audience that heard about it: volunteers for a
     * draft, volunteers and donors for a published event.
     */
    public void cancel(Event event, String reason) {
        String why = required(reason, "Give a reason for the cancellation.");
        synchronized (this) {
            if (getStatus(event) == Status.CANCELLED) {
                throw new IllegalStateException("This event is already cancelled.");
            }
            STATUS.put(event, Status.CANCELLED);
        }
        event.notifyPostObservers("This event has been cancelled. " + why);
    }

    private static String required(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }
}
