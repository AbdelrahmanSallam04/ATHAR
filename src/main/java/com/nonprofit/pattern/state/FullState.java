package com.nonprofit.pattern.state;

import com.nonprofit.model.Event;
import com.nonprofit.model.Ticket;
import com.nonprofit.model.User;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.pattern.factory.payment.PaymentCreator;

/**
 * Full: every place is taken. New registrations join the waiting list; when someone
 * cancels, the first person waiting is offered the place.
 */
public class FullState implements IEventState {

    private final Event event;

    public FullState(Event event) {
        this.event = event;
    }

    @Override
    public void edit(Event changes) {
        event.copyDetails(changes);
        // A higher capacity frees places: they are offered to the people waiting first
        for (int places = event.getPlacesLeft(); places > 0 && !event.getWaitingList().isEmpty(); places--) {
            TicketDesk.offerFreedPlace(event);
        }
        event.setState(event.isFull() ? event.getFullState() : event.getOpenState());
    }

    @Override
    public void publish() {
        throw new IllegalStateException("This event is already published.");
    }

    @Override
    public Ticket registerUser(User user, PaymentCreator paymentCreator) {
        TicketDesk.joinWaitingList(event, user);
        return null;
    }

    @Override
    public void cancelRegistration(Ticket ticket) {
        TicketDesk.removeRegistration(event, ticket);
        TicketDesk.offerFreedPlace(event);
    }

    @Override
    public void start() {
        TicketDesk.closeWaitingList(event, "The event has started, so no place became free for you this time.");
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
        TicketDesk.closeWaitingList(event, "This event has been cancelled. " + reason);
        event.setState(event.getCancelledState());
    }

    @Override
    public EventStatus getStatus() {
        return EventStatus.FULL;
    }
}
