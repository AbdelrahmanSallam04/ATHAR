package com.nonprofit.repository;

import com.nonprofit.model.Event;
import com.nonprofit.model.Ticket;
import com.nonprofit.model.User;
import com.nonprofit.util.DatabaseConnection;
import org.hibernate.Session;

import java.util.ArrayList;
import java.util.List;

/**
 * Read access to tickets. Tickets are saved and removed through their event
 * (Event.tickets cascades), so registering is EventRepository.update(event).
 */
public class TicketRepository {

    /** Every ticket issued for the event, oldest first. */
    public List<Ticket> findByEvent(Event event) {
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            return session.createQuery(
                            "from Ticket t where t.event.eventId = :id order by t.issuedAt", Ticket.class)
                    .setParameter("id", event.getEventId())
                    .getResultList();
        }
    }

    /** Every ticket the user holds (donor, beneficiary or volunteer tickets), newest first. */
    public List<Ticket> findByHolder(User user) {
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            List<Ticket> tickets = new ArrayList<>();
            for (String query : new String[]{
                    "select t from DonorTicket t join fetch t.event where t.donor.id = :id",
                    "select t from BeneficiaryTicket t join fetch t.event where t.beneficiary.id = :id",
                    "select t from VolunteerTicket t join fetch t.event where t.volunteer.id = :id"}) {
                tickets.addAll(session.createQuery(query, Ticket.class).setParameter("id", user.getId()).getResultList());
            }
            tickets.sort((a, b) -> b.getIssuedAt().compareTo(a.getIssuedAt()));
            return tickets;
        }
    }
}
