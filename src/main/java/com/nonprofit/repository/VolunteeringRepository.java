package com.nonprofit.repository;

import com.nonprofit.model.Certificate;
import com.nonprofit.model.Task;
import com.nonprofit.model.VolunteerApplication;
import com.nonprofit.model.VolunteerTicket;
import com.nonprofit.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.util.function.Consumer;

/**
 * Saves the volunteering records of events: applications, tasks (with their assigned
 * volunteers), certificates and volunteer tickets. Each record is saved on its own, so
 * one user's change never overwrites another's.
 */
public class VolunteeringRepository {

    public void saveApplication(VolunteerApplication application) {
        inTransaction(session -> session.persist(application));
    }

    /** Saves a new status (approved / rejected / back to pending after an undo). */
    public void updateApplication(VolunteerApplication application) {
        inTransaction(session -> writeStatus(session, application));
    }

    /** Approval: the new status and the volunteer's ticket (may be null), saved together. */
    public void saveApproval(VolunteerApplication application, VolunteerTicket ticket) {
        inTransaction(session -> {
            writeStatus(session, application);
            if (ticket != null) {
                session.persist(ticket);
            }
        });
    }

    /** Undone approval: the old status back and the volunteer's ticket removed, together. */
    public void undoApproval(VolunteerApplication application, VolunteerTicket ticket) {
        inTransaction(session -> {
            writeStatus(session, application);
            if (ticket != null && ticket.getTicketId() != null) {
                VolunteerTicket managed = session.find(VolunteerTicket.class, ticket.getTicketId());
                if (managed != null) {
                    session.remove(managed);
                }
            }
        });
    }

    private static void writeStatus(Session session, VolunteerApplication application) {
        session.createMutationQuery(
                        "update VolunteerApplication a set a.status = :status where a.applicationId = :id")
                .setParameter("status", application.getStatus())
                .setParameter("id", application.getApplicationId())
                .executeUpdate();
    }

    public void saveTask(Task task) {
        inTransaction(session -> session.persist(task));
    }

    /** Saves the task's assigned volunteers. */
    public void updateTask(Task task) {
        inTransaction(session -> session.merge(task));
    }

    public void saveCertificate(Certificate certificate) {
        inTransaction(session -> session.persist(certificate));
    }

    /** Removes a certificate that was withdrawn (IssueCertificateCommand.undo). */
    public void deleteCertificate(Certificate certificate) {
        if (certificate == null || certificate.getId() == null) {
            return;
        }
        inTransaction(session -> session.createMutationQuery("delete from Certificate c where c.id = :id")
                .setParameter("id", certificate.getId())
                .executeUpdate());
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
