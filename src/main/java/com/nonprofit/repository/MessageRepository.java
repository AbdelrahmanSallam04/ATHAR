package com.nonprofit.repository;

import com.nonprofit.model.Message;
import com.nonprofit.util.DatabaseConnection;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.util.List;

/**
 * Repository for messages sent to users (their inbox).
 */
public class MessageRepository {

    /** Saves all messages in one transaction (one per recipient for an announcement). */
    public void saveAll(List<Message> messages) {
        Transaction tx = null;
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            tx = session.beginTransaction();
            for (Message message : messages) {
                session.persist(message);
            }
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                tx.rollback();
            }
            throw e;
        }
    }

    /**
     * Recent announcement copies (one per recipient), newest first.
     * Each row: content, audience, sentAt.
     */
    public List<Object[]> findRecentAnnouncementCopies(int limit) {
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            return session.createQuery(
                            "SELECT m.content, m.audience, m.sentAt FROM Message m "
                                    + "WHERE m.kind = :kind ORDER BY m.sentAt DESC", Object[].class)
                    .setParameter("kind", Message.ANNOUNCEMENT)
                    .setMaxResults(limit)
                    .getResultList();
        }
    }

    /** The user's inbox, newest first. */
    public List<Message> findByRecipient(Long userId) {
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            return session.createQuery(
                            "FROM Message m WHERE m.recipient.id = :userId ORDER BY m.sentAt DESC, m.id DESC",
                            Message.class)
                    .setParameter("userId", userId)
                    .getResultList();
        }
    }
}
