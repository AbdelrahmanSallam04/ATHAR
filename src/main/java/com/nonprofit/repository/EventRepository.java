package com.nonprofit.repository;

import com.nonprofit.model.Event;
import com.nonprofit.model.Ticket;
import com.nonprofit.model.User;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.util.DatabaseConnection;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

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
     * Runs a State pattern action on the event (publish, register, cancel, ...), then saves
     * what it changed in one transaction: the status, new / removed / attended tickets and the
     * waiting list. If saving fails the error reaches the screen, which reloads the events.
     */
    public <T> T applyAndSave(Event event, Supplier<T> action) {
        return applyAndSave(event, action, false);
    }

    /** Like applyAndSave, and also saves the event's edited details. */
    public void editAndSave(Event event, Event changes) {
        applyAndSave(event, () -> {
            event.edit(changes);
            return null;
        }, true);
    }

    private <T> T applyAndSave(Event event, Supplier<T> action, boolean details) {
        List<Ticket> before = new ArrayList<>(event.getTickets());
        Set<Ticket> attendedBefore = Collections.newSetFromMap(new IdentityHashMap<>());
        before.stream().filter(Ticket::isAttended).forEach(attendedBefore::add);

        T result = action.get();

        List<Ticket> after = event.getTickets();
        List<Ticket> issued = after.stream().filter(t -> !containsSame(before, t)).toList();
        List<Ticket> cancelled = before.stream().filter(t -> !containsSame(after, t)).toList();
        List<Ticket> attended = after.stream()
                .filter(t -> t.isAttended() && !attendedBefore.contains(t) && t.getTicketId() != null).toList();
        saveStateChanges(event, issued, cancelled, attended, details);
        return result;
    }

    private static boolean containsSame(List<Ticket> tickets, Ticket ticket) {
        return tickets.stream().anyMatch(t -> t == ticket);
    }

    /**
     * Events that still hold a slot in the schedule: not cancelled and not completed.
     * Loaded without their collections (the scheduler only needs date and location).
     */
    public List<Event> findScheduled() {
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            return session.createQuery("from Event e where e.status in :active", Event.class)
                    .setParameter("active", List.of(EventStatus.DRAFT, EventStatus.OPEN, EventStatus.FULL, EventStatus.ONGOING))
                    .getResultList();
        }
    }

    /** Published events between these times that have not had their reminder yet. */
    public List<Long> findDueForReminder(Date from, Date to) {
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            return session.createQuery("select e.eventId from Event e where e.status in :published "
                            + "and e.date > :from and e.date <= :to and coalesce(e.reminderSent, false) = false", Long.class)
                    .setParameter("published", List.of(EventStatus.OPEN, EventStatus.FULL))
                    .setParameter("from", from)
                    .setParameter("to", to)
                    .getResultList();
        }
    }

    /** Marks the reminder as sent. False if another open copy of the app was first. */
    public boolean claimReminder(Event event) {
        int[] changed = new int[1];
        inTransaction(session -> changed[0] = session.createNativeMutationQuery(
                        "update event set reminder_sent = true where event_id = :id and coalesce(reminder_sent, false) = false")
                .setParameter("id", event.getEventId())
                .executeUpdate());
        return changed[0] == 1;
    }

    /**
     * Saves what a State pattern action changed, all in one transaction: the status, the
     * tickets issued, cancelled or marked attended, and the waiting list (rewritten in order).
     */
    private void saveStateChanges(Event event, List<Ticket> issued, List<Ticket> cancelled, List<Ticket> attended,
                                  boolean details) {
        inTransaction(session -> {
            if (details) {
                // Checked again against the saved tickets: someone may have registered in the meantime
                session.find(Event.class, event.getEventId()).copyDetails(event);
                session.flush();
            }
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
        try (Session session = DatabaseConnection.getInstance().openSession()) {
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
        try (Session session = DatabaseConnection.getInstance().openSession()) {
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

    /** Number of events of every type and status. */
    public long countAll() {
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            return session.createQuery("select count(e) from Event e", Long.class).getSingleResult();
        }
    }

    /** Number of events currently in the given status, e.g. OPEN. */
    public long countByStatus(EventStatus status) {
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            return session.createQuery("select count(e) from Event e where e.status = :status", Long.class)
                    .setParameter("status", status).getSingleResult();
        }
    }
}
