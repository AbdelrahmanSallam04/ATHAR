package com.nonprofit.repository;

import com.nonprofit.model.Event;
import com.nonprofit.model.Ticket;
import com.nonprofit.model.User;
import com.nonprofit.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.util.List;
import java.util.function.Consumer;

/**
 * Data Access Object for Event entities (Fundraiser, Workshop, OutreachProgram).
 */
public class EventRepository {

    /** Inserts a new event; afterwards it has its generated id. */
    public Event save(Event event) {
        inTransaction(session -> session.persist(event));
        return event;
    }

    /**
     * Saves the event's new status. Only the status column is written, so this never
     * overwrites tickets, applications or tasks that other users added in the meantime.
     */
    public void updateStatus(Event event) {
        inTransaction(session -> writeStatus(session, event));
    }

    /**
     * Saves what a State pattern action changed, all in one transaction: the status, the
     * tickets issued, cancelled or marked attended, and the waiting list (rewritten in order).
     */
    public void saveStateChanges(Event event, List<Ticket> issued, List<Ticket> cancelled, List<Ticket> attended) {
        inTransaction(session -> {
            writeStatus(session, event);
            for (Ticket ticket : issued) {
                session.persist(ticket);
            }
            for (Ticket ticket : cancelled) {
                Ticket managed = ticket.getTicketId() == null ? null : session.find(Ticket.class, ticket.getTicketId());
                if (managed != null) {
                    session.remove(managed);
                }
            }
            for (Ticket ticket : attended) {
                session.createMutationQuery("update Ticket t set t.attended = true where t.ticketId = :id")
                        .setParameter("id", ticket.getTicketId())
                        .executeUpdate();
            }
            session.createNativeMutationQuery("delete from event_waiting_list where event_id = :id")
                    .setParameter("id", event.getEventId())
                    .executeUpdate();
            List<User> waiting = event.getWaitingList();
            for (int position = 0; position < waiting.size(); position++) {
                session.createNativeMutationQuery(
                                "insert into event_waiting_list (event_id, position, user_id) values (:event, :position, :user)")
                        .setParameter("event", event.getEventId())
                        .setParameter("position", position)
                        .setParameter("user", waiting.get(position).getId())
                        .executeUpdate();
            }
        });
    }

    private static void writeStatus(Session session, Event event) {
        session.createNativeMutationQuery("update event set status = :status where event_id = :id")
                .setParameter("status", event.getStatus().name())
                .setParameter("id", event.getEventId())
                .executeUpdate();
    }

    /**
     * All events, in no particular order (callers sort them), with their tickets, waiting
     * list, volunteer applications, tasks and certificates loaded so they can be used after
     * the session closes. One query per collection (fetching several lists in one query
     * is not allowed by Hibernate).
     */
    public List<Event> findAll() {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            List<Event> events = session.createQuery(
                    "select distinct e from Event e left join fetch e.tickets", Event.class).getResultList();
            if (!events.isEmpty()) {
                // Second query fills the waiting lists of the same (already loaded) events
                for (String collection : List.of("waitingList", "applications", "tasks", "certificates")) {
                    session.createQuery("select distinct e from Event e left join fetch e." + collection
                                    + " where e in :events", Event.class)
                            .setParameter("events", events)
                            .getResultList();
                }
            }
            return events;
        }
    }

    private static void inTransaction(Consumer<Session> work) {
        Transaction tx = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            tx = session.beginTransaction();
            work.accept(session);
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                try {
                    tx.rollback();
                } catch (Exception ignored) {
                }
            }
            throw e;
        }
    }
}
