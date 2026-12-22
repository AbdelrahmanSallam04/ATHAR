package com.nonprofit.pattern.state;

import com.nonprofit.model.Event;
import com.nonprofit.model.Ticket;
import com.nonprofit.model.User;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.pattern.factory.payment.PaymentCreator;

/**
 * Ongoing: the event is happening. Attendance is marked here; registration is closed
 * and the event can no longer be cancelled, only completed.
 */
public class OngoingState implements IEventState {

    private final Event event;

    public OngoingState(Event event) {
        this.event = event;
    }

    @Override
    public void edit(Event changes) {
        throw new IllegalStateException("The event has started, so its details can't be changed.");
    }

    @Override
    public void publish() {
        throw new IllegalStateException("This event has already started.");
    }

    @Override
    public Ticket registerUser(User user, PaymentCreator paymentCreator) {
        throw new IllegalStateException("This event has already started.");
    }

    @Override
    public void cancelRegistration(Ticket ticket) {
        throw new IllegalStateException("This event has already started.");
    }

    @Override
    public void start() {
        throw new IllegalStateException("This event has already started.");
    }

    @Override
    public void markAttendance(Ticket ticket) {
        TicketDesk.requireTicketOf(event, ticket);
        if (ticket.isAttended()) {
            throw new IllegalStateException(ticket.getHolder().getName() + " is already marked as attended.");
        }
        ticket.markAttended();
    }

    @Override
    public void complete() {
        event.setState(event.getCompletedState());
        event.notifyAttendees("Thank you for attending!");
        event.notifyAcceptedVolunteers("Thank you for volunteering! Your certificate can be issued now.");
    }

    @Override
    public void cancel(String reason) {
        throw new IllegalStateException("This event has already started, so it can't be cancelled. Complete it instead.");
    }

    @Override
    public EventStatus getStatus() {
        return EventStatus.ONGOING;
    }
}
