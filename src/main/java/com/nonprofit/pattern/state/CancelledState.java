package com.nonprofit.pattern.state;

import com.nonprofit.model.Event;
import com.nonprofit.model.Ticket;
import com.nonprofit.model.User;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.pattern.factory.payment.PaymentCreator;

/**
 * Cancelled: the event will not take place. Every request is refused.
 */
public class CancelledState implements IEventState {

    private static final String REFUSAL = "This event was cancelled.";

    private final Event event;

    public CancelledState(Event event) {
        this.event = event;
    }

    @Override
    public void edit(Event changes) {
        throw new IllegalStateException("The event was cancelled, so its details can't be changed.");
    }

    @Override
    public void publish() {
        throw new IllegalStateException(REFUSAL);
    }

    @Override
    public Ticket registerUser(User user, PaymentCreator paymentCreator) {
        throw new IllegalStateException(REFUSAL);
    }

    @Override
    public void cancelRegistration(Ticket ticket) {
        throw new IllegalStateException(REFUSAL);
    }

    @Override
    public void start() {
        throw new IllegalStateException(REFUSAL);
    }

    @Override
    public void markAttendance(Ticket ticket) {
        throw new IllegalStateException(REFUSAL);
    }

    @Override
    public void complete() {
        throw new IllegalStateException(REFUSAL);
    }

    @Override
    public void cancel(String reason) {
        throw new IllegalStateException(REFUSAL);
    }

    @Override
    public EventStatus getStatus() {
        return EventStatus.CANCELLED;
    }
}
