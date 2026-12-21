package com.nonprofit.pattern.state;

import com.nonprofit.model.DonorTicket;
import com.nonprofit.model.Event;
import com.nonprofit.model.Ticket;
import com.nonprofit.model.User;
import com.nonprofit.model.VolunteerTicket;
import com.nonprofit.pattern.factory.payment.Payment;
import com.nonprofit.pattern.factory.payment.PaymentCreator;

import java.util.List;

/**
 * Registration work shared by the states that allow it (Open, Full), so each rule is
 * written once. The states decide WHEN these steps are allowed; this class only does them.
 */
final class TicketDesk {

    private TicketDesk() {
    }

    /**
     * Issues the event type's ticket for the user (Factory Method: event.createTicket),
     * takes the payment if the ticket has a price, and adds the user as an attendee.
     */
    static Ticket issueTicket(Event event, User user, PaymentCreator paymentCreator) {
        requireNotRegistered(event, user);
        Ticket ticket = event.createTicket(user);
        if (ticket.getPrice() > 0) {
            if (paymentCreator == null) {
                throw new IllegalArgumentException("Choose how to pay for the ticket.");
            }
            Payment payment = paymentCreator.processPayment(ticket.getPrice());
            if (ticket instanceof DonorTicket donorTicket) {
                donorTicket.setPaymentMethod(payment.getMethodName());
            }
        }
        event.removeFromWaitingList(user);
        event.addTicket(ticket);
        event.addAttendee(user);
        user.update(event, "You are registered! Your " + ticket.getTypeLabel().toLowerCase()
                + " ticket is ready" + (ticket.getPrice() > 0
                ? String.format(" (paid EGP %,.2f).", ticket.getPrice()) : "."));
        return ticket;
    }

    /** Puts the user on the waiting list of a full event; no ticket is issued. */
    static void joinWaitingList(Event event, User user) {
        requireNotRegistered(event, user);
        event.createTicket(user); // only checks that this kind of user may register for this event type
        if (event.isWaiting(user)) {
            throw new IllegalStateException("You are already on the waiting list for this event.");
        }
        event.addToWaitingList(user);
        user.update(event, "This event is full, so you are on the waiting list (position "
                + event.getWaitingList().size() + "). We will tell you when a place becomes free.");
    }

    /** Removes an attendee's ticket. Volunteer tickets follow the volunteer application instead. */
    static void removeRegistration(Event event, Ticket ticket) {
        requireTicketOf(event, ticket);
        if (ticket instanceof VolunteerTicket) {
            throw new IllegalStateException(
                    "Volunteer places are managed through the volunteer's application, not here.");
        }
        User holder = ticket.getHolder();
        event.removeTicket(ticket);
        event.removeAttendee(holder);
        holder.update(event, "Your registration was cancelled."
                + (ticket.getPrice() > 0 ? " Please contact us about your ticket payment." : ""));
    }

    /**
     * A place became free in a full event: the first person waiting gets it. A free ticket
     * is issued straight away (the event stays full); a paid ticket needs that person's
     * payment, so they are told to register and the event opens again.
     */
    static void offerFreedPlace(Event event) {
        User next = event.pollWaitingList();
        if (next == null) {
            event.setState(event.getOpenState());
            return;
        }
        Ticket ticket = event.createTicket(next);
        if (ticket.getPrice() == 0) {
            event.addTicket(ticket);
            event.addAttendee(next);
            next.update(event, "Good news! A place became free and you are now registered.");
            if (!event.isFull()) {
                event.setState(event.getOpenState());
            }
        } else {
            event.setState(event.getOpenState());
            next.update(event, "Good news! A place became free. Register and pay now before someone else takes it.");
        }
    }

    /** Tells everyone still waiting why they will not get a place, then empties the list. */
    static void closeWaitingList(Event event, String message) {
        List<User> waiting = List.copyOf(event.getWaitingList());
        event.clearWaitingList();
        for (User user : waiting) {
            user.update(event, message);
        }
    }

    static void requireTicketOf(Event event, Ticket ticket) {
        if (ticket == null || !event.getTickets().contains(ticket)) {
            throw new IllegalArgumentException("This ticket is not for this event.");
        }
    }

    private static void requireNotRegistered(Event event, User user) {
        if (user == null) {
            throw new IllegalArgumentException("Log in to register for this event.");
        }
        if (event.findTicketOf(user) != null) {
            throw new IllegalStateException("You are already registered for this event.");
        }
    }
}
