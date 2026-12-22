package com.nonprofit.pattern.state;

import com.nonprofit.model.Event;
import com.nonprofit.model.Ticket;
import com.nonprofit.model.User;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.pattern.factory.payment.PaymentCreator;

/**
 * Draft: the event was created and only volunteers have heard about it.
 * It can be published or cancelled; nobody can register yet.
 */
public class DraftState implements IEventState {

    private final Event event;

    public DraftState(Event event) {
        this.event = event;
    }

    @Override
    public void edit(Event changes) {
        event.copyDetails(changes);
    }

    @Override
    public void publish() {
        event.setState(event.getOpenState());
        event.notifyPostObservers("Registration is now open!");
    }

    @Override
    public Ticket registerUser(User user, PaymentCreator paymentCreator) {
        throw new IllegalStateException("Registration has not opened yet.");
    }

    @Override
    public void cancelRegistration(Ticket ticket) {
        throw new IllegalStateException("Registration has not opened yet.");
    }

    @Override
    public void start() {
        throw new IllegalStateException("Publish the event before starting it.");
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
        // Told before the state changes, so the announcement still goes to volunteers only
        event.notifyAll("This event has been cancelled. " + reason);
        event.setState(event.getCancelledState());
    }

    @Override
    public EventStatus getStatus() {
        return EventStatus.DRAFT;
    }
}
