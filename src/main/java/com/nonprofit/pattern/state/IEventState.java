package com.nonprofit.pattern.state;

import com.nonprofit.model.Event;
import com.nonprofit.model.Ticket;
import com.nonprofit.model.User;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.pattern.factory.payment.PaymentCreator;

/**
 * State of the State pattern: what an event can do depends on its current state.
 *
 * Event (the Context) passes every request to its current state, e.g.
 * publish() { currentState.publish(); }. Each concrete state implements all methods:
 * the allowed ones do the work and, when needed, move the event to its next state with
 * event.setState(...); the others refuse with an IllegalStateException whose message
 * can be shown to the user.
 *
 * Lifecycle: Draft -> Open <-> Full -> Ongoing -> Completed, and Draft / Open / Full -> Cancelled.
 */
public interface IEventState {

    /** Changes the event's details to those of the given newly planned event, until the event starts. */
    void edit(Event changes);

    /** Opens registration and announces the event to volunteers and donors. */
    void publish();

    /**
     * Registers the user. Returns the issued ticket, or null if the user was put on the
     * waiting list because the event is full.
     *
     * @param paymentCreator how to pay for a paid ticket (fundraisers); may be null for free tickets
     */
    Ticket registerUser(User user, PaymentCreator paymentCreator);

    /** Gives the ticket's place back (and offers it to the waiting list when the event was full). */
    void cancelRegistration(Ticket ticket);

    /** The event begins; registration closes. */
    void start();

    /** Records that the ticket holder came to the event. */
    void markAttendance(Ticket ticket);

    /** The event is over; attendees and volunteers are thanked. */
    void complete();

    /** Cancels the event and tells everyone involved, with the reason. */
    void cancel(String reason);

    /** The status saved in the database for this state. */
    EventStatus getStatus();
}
