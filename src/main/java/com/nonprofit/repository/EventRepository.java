package com.nonprofit.repository;

import com.nonprofit.model.Event;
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

    /** Saves changes to an event that is already in the database, e.g. a new status. */
    public void update(Event event) {
        inTransaction(session -> session.merge(event));
    }

    /**
     * All events, in no particular order (callers sort them), with their tickets and
     * waiting list loaded so they can be used after the session closes.
     */
    public List<Event> findAll() {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            List<Event> events = session.createQuery(
                    "select distinct e from Event e left join fetch e.tickets", Event.class).getResultList();
            if (!events.isEmpty()) {
                // Second query fills the waiting lists of the same (already loaded) events
                session.createQuery(
                        "select distinct e from Event e left join fetch e.waitingList where e in :events", Event.class)
                        .setParameter("events", events)
                        .getResultList();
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
