package com.nonprofit.pattern.state;

import com.nonprofit.model.Event;
import com.nonprofit.model.Ticket;
import com.nonprofit.model.User;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.pattern.factory.payment.PaymentCreator;

/**
 * Open: registration is open and there are places left.
 * Registering issues a ticket; the last place moves the event to Full.
 */
public class OpenState implements IEventState {

    private final Event event;

    public OpenState(Event event) {
        this.event = event;
    }

    @Override
    public void edit(Event changes) {
        event.copyDetails(changes);
        event.setState(event.isFull() ? event.getFullState() : event.getOpenState());
    }

    @Override
    public void publish() {
        throw new IllegalStateException("This event is already published.");
    }

    @Override
    public Ticket registerUser(User user, PaymentCreator paymentCreator) {
        Ticket ticket = TicketDesk.issueTicket(event, user, paymentCreator);
        if (event.isFull()) {
            event.setState(event.getFullState());
        }
        return ticket;
    }

    @Override
    public void cancelRegistration(Ticket ticket) {
        TicketDesk.removeRegistration(event, ticket);
    }

    @Override
    public void start() {
        event.setState(event.getOngoingState());
        event.notifyAttendees("The event has started. Welcome!");
        event.notifyAcceptedVolunteers("The event has started. Thank you for helping!");
    }

    @Override
    public void markAttendance(Ticket ticket) {
        throw new IllegalStateException("Attendance can only be marked while the event is running.");
    }

    @Override
    public void complete() {
        throw new IllegalStateException("This event has not started.");
    }

    @Override
    public void cancel(String reason) {
        event.notifyAll("This event has been cancelled. " + reason);
        event.setState(event.getCancelledState());
    }

    @Override
    public EventStatus getStatus() {
        return EventStatus.OPEN;
    }
}
