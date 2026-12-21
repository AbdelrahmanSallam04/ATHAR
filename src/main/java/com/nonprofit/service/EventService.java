package com.nonprofit.service;

import com.nonprofit.model.Event;
import com.nonprofit.model.Fundraiser;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.pattern.factory.event.EventCreator;
import com.nonprofit.pattern.observer.AnnouncementPostObserver;
import com.nonprofit.repository.EventRepository;
import com.nonprofit.service.CommunicationService.Audience;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

/**
 * Event manager's actions: create, publish and cancel events.
 *
 * Events and their status are saved in the database through {@link EventRepository}.
 * The status is a simple enum until the State pattern takes it over.
 *
 * Factory Method: this class never names a concrete event type. The screen passes an
 * EventCreator (Fundraiser / Workshop / OutreachProgram creator), which builds the event.
 *
 * Observer: every event gets an AnnouncementPostObserver as its post observer.
 * Observers are not saved, so they are attached again whenever events are loaded.
 * Creating an event announces it to volunteers; publishing announces it to volunteers
 * and donors. Managers never receive these announcements.
 */
public class EventService {

    private final EventRepository eventRepository = new EventRepository();

    /** All events from the database, soonest first, each with its announcer attached. */
    public List<Event> getEvents() {
        List<Event> events = new ArrayList<>(eventRepository.findAll());
        events.sort(Comparator.comparing(Event::getDate));
        for (Event event : events) {
            attachAnnouncer(event);
        }
        return events;
    }

    /** Published fundraisers, soonest first: the ones donors can give money towards. */
    public List<Fundraiser> getOpenFundraisers() {
        List<Fundraiser> open = new ArrayList<>();
        for (Event event : getEvents()) {
            if (event instanceof Fundraiser fundraiser && event.getStatus() == EventStatus.PUBLISHED) {
                open.add(fundraiser);
            }
        }
        return open;
    }

    /**
     * Creates the event as a draft, attaches the announcer (Observer) and saves it.
     * The creator decides which concrete event is built (Factory Method).
     *
     * @throws IllegalArgumentException if a required field is missing or invalid
     */
    public Event createEvent(EventCreator creator, String name, Date date, String location, int capacity) {
        if (creator == null) {
            throw new IllegalArgumentException("Choose the event type.");
        }
        Event event = creator.planEvent(name, date, location, capacity);
        event.setStatus(EventStatus.DRAFT);
        attachAnnouncer(event);
        return eventRepository.save(event);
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
        if (event.getStatus() != EventStatus.DRAFT) {
            throw new IllegalStateException("Only draft events can be published.");
        }
        changeStatus(event, EventStatus.PUBLISHED);
        attachAnnouncer(event);
        event.notifyPostObservers("Registration is now open!");
    }

    /**
     * Cancels an event and tells the same audience that heard about it: volunteers for a
     * draft, volunteers and donors for a published event.
     */
    public void cancel(Event event, String reason) {
        String why = required(reason, "Give a reason for the cancellation.");
        if (event.getStatus() == EventStatus.CANCELLED) {
            throw new IllegalStateException("This event is already cancelled.");
        }
        changeStatus(event, EventStatus.CANCELLED);
        event.notifyPostObservers("This event has been cancelled. " + why);
    }

    /** Saves the new status; if saving fails the event keeps its old status and nobody is notified. */
    private void changeStatus(Event event, EventStatus newStatus) {
        EventStatus oldStatus = event.getStatus();
        event.setStatus(newStatus);
        try {
            eventRepository.update(event);
        } catch (RuntimeException e) {
            event.setStatus(oldStatus);
            throw e;
        }
    }

    /**
     * Observer: drafts are announced to volunteers only; published events (and the
     * cancellation of a published event) to volunteers and donors.
     */
    private static void attachAnnouncer(Event event) {
        Audience audience = event.getStatus() == EventStatus.DRAFT
                ? Audience.VOLUNTEERS : Audience.VOLUNTEERS_AND_DONORS;
        event.setPostObservers(new AnnouncementPostObserver(audience));
    }

    private static String required(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }
}
