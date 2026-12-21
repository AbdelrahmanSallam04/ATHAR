package com.nonprofit.pattern.facade;

import com.nonprofit.model.Event;
import com.nonprofit.model.Ticket;
import com.nonprofit.model.User;
import com.nonprofit.pattern.factory.event.EventCreator;
import com.nonprofit.pattern.factory.payment.PaymentCreator;
import com.nonprofit.pattern.observer.AnnouncementPostObserver;
import com.nonprofit.repository.EventRepository;

import java.util.Date;

/**
 * Facade of the Events module: one simple call per event use case. Behind each call it
 * coordinates the subsystems a screen would otherwise have to put together itself:
 *  - EventScheduler: is the location free at that time? book / release the slot
 *  - EventCreator (Factory Method): builds the concrete event
 *  - the event's current state (State pattern): decides and performs lifecycle steps and registration
 *  - AnnouncementPostObserver (Observer): announces the event to its audience
 *  - EventRepository: saves the result (stands in for IDatabase until the Proxy is added)
 *
 * Used by EventManager (create / publish / start / complete / cancel) and by donors and
 * beneficiaries (registerForEvent).
 */
public class EventFacade {

    private final EventRepository eventRepository;
    private final EventScheduler scheduler;
    /** One announcer for every event: its audience follows each event's state. */
    private final AnnouncementPostObserver announcer;

    public EventFacade() {
        this(new EventRepository());
    }

    public EventFacade(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
        this.scheduler = new EventScheduler(eventRepository);
        this.announcer = new AnnouncementPostObserver();
    }

    /**
     * Creates an event as a draft: the creator builds it (Factory Method, starts in
     * DraftState), the scheduler checks the slot, the announcer is attached, then it is
     * saved and booked.
     *
     * @throws IllegalArgumentException if a field is invalid or the location is taken at that time
     */
    public Event createEvent(EventCreator creator, String name, Date date, String location, int capacity) {
        if (creator == null) {
            throw new IllegalArgumentException("Choose the event type.");
        }
        Event event = creator.planEvent(name, date, location, capacity); // checks the fields
        if (!scheduler.isAvailable(event.getDate(), event.getLocation())) {
            throw new IllegalArgumentException("Another event is already booked at "
                    + event.getLocation() + " at that time. Choose another time or location.");
        }
        event.addPostObserver(announcer);
        eventRepository.save(event);
        scheduler.book(event);
        return event;
    }

    /** Draft -> Open: registration opens and volunteers and donors are told. */
    public void publishEvent(Event event) {
        eventRepository.applyAndSave(event, () -> {
            event.publish();
            return null;
        });
    }

    /**
     * Registers the user: the event's state decides (ticket when Open, waiting list when
     * Full, refusal otherwise), the event type issues its ticket and a paid ticket is charged.
     *
     * @return the ticket, or null if the user joined the waiting list
     */
    public Ticket registerForEvent(User user, Event event, PaymentCreator paymentCreator) {
        return eventRepository.applyAndSave(event, () -> event.registerUser(user, paymentCreator));
    }

    /** Open / Full -> Ongoing: registration closes and attendees are welcomed. */
    public void startEvent(Event event) {
        eventRepository.applyAndSave(event, () -> {
            event.start();
            return null;
        });
    }

    /** Ongoing -> Completed: attendees and volunteers are thanked. */
    public void completeEvent(Event event) {
        eventRepository.applyAndSave(event, () -> {
            event.complete();
            return null;
        });
    }

    /** Cancels the event (the state tells everyone, with the reason) and frees its slot. */
    public void cancelEvent(Event event, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Give a reason for the cancellation.");
        }
        eventRepository.applyAndSave(event, () -> {
            event.cancel(reason.trim());
            return null;
        });
        scheduler.release(event);
    }
}
