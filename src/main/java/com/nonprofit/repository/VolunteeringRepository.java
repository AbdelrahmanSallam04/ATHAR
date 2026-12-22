package com.nonprofit.repository;

import com.nonprofit.model.Certificate;
import com.nonprofit.model.Event;
import com.nonprofit.model.Task;
import com.nonprofit.model.Volunteer;
import com.nonprofit.model.VolunteerApplication;
import com.nonprofit.model.VolunteerTicket;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.util.DatabaseConnection;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.util.List;
import java.util.Objects;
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

    /** Saves a withdrawn application as pending again. */
    public void saveReapplication(VolunteerApplication application) {
        inTransaction(session -> {
            requireNotStarted(session, application.getEvent());
            changeStatus(session, application, VolunteerApplication.WITHDRAWN);
        });
    }

    public void saveRejection(VolunteerApplication application) {
        inTransaction(session -> changeStatus(session, application, VolunteerApplication.PENDING));
    }

    public void undoRejection(VolunteerApplication application) {
        inTransaction(session -> changeStatus(session, application, VolunteerApplication.REJECTED));
    }

    /** Approval: the new status and the volunteer's ticket (may be null), saved together. */
    public void saveApproval(VolunteerApplication application, VolunteerTicket ticket) {
        inTransaction(session -> {
            changeStatus(session, application, VolunteerApplication.PENDING);
            if (ticket != null) {
                session.persist(ticket);
            }
        });
    }

    /** Undone approval: the old status back and the volunteer's ticket and tasks removed, together. */
    public void undoApproval(VolunteerApplication application) {
        inTransaction(session -> {
            changeStatus(session, application, VolunteerApplication.APPROVED);
            removeFromEvent(session, application);
        });
    }

    /** Withdrawal: the status, and the volunteer's ticket and tasks removed, together. */
    public void saveWithdrawal(VolunteerApplication application) {
        inTransaction(session -> {
            requireNotStarted(session, application.getEvent());
            changeStatus(session, application, VolunteerApplication.PENDING, VolunteerApplication.APPROVED);
            removeFromEvent(session, application);
        });
    }

    /**
     * Writes the new status only if the saved one is still what this action expects. Managers and
     * volunteers work at the same time, so e.g. a withdrawn application must not become approved.
     */
    private static void changeStatus(Session session, VolunteerApplication application, String... expected) {
        int changed = session.createMutationQuery("update VolunteerApplication a "
                        + "set a.status = :status, a.appliedAt = :appliedAt "
                        + "where a.applicationId = :id and a.status in (:expected)")
                .setParameter("status", application.getStatus())
                .setParameter("appliedAt", application.getAppliedAt())
                .setParameter("id", application.getApplicationId())
                .setParameterList("expected", List.of(expected))
                .executeUpdate();
        if (changed == 0) {
            throw new IllegalStateException("This application has changed in the meantime "
                    + "(the volunteer may have withdrawn). Reopen the page to see it.");
        }
    }

    private static void removeFromEvent(Session session, VolunteerApplication application) {
        Long eventId = application.getEvent().getEventId();
        Long volunteerId = application.getVolunteer().getId();
        List<VolunteerTicket> tickets = session.createQuery("from VolunteerTicket t "
                        + "where t.event.eventId = :event and t.volunteer.id = :volunteer", VolunteerTicket.class)
                .setParameter("event", eventId)
                .setParameter("volunteer", volunteerId)
                .getResultList();
        for (VolunteerTicket ticket : tickets) {
            if (ticket.isAttended()) {
                throw new IllegalStateException("This volunteer already attended the event.");
            }
            session.remove(ticket);
        }
        session.createNativeMutationQuery("delete from task_volunteer where volunteer_id = :volunteer "
                        + "and task_id in (select task_id from event_task where event_id = :event)")
                .setParameter("volunteer", volunteerId)
                .setParameter("event", eventId)
                .executeUpdate();
    }

    private static void requireNotStarted(Session session, Event event) {
        EventStatus status = session.createQuery("select e.status from Event e where e.eventId = :id", EventStatus.class)
                .setParameter("id", event.getEventId())
                .getSingleResult();
        if (status != EventStatus.DRAFT && !status.isPublished()) {
            throw new IllegalStateException("This event has already started or was cancelled.");
        }
    }

    public void saveTask(Task task) {
        inTransaction(session -> session.persist(task));
    }

    /** Gives the task to the volunteer. Only this row is written, so other assignments are untouched. */
    public void saveAssignment(Task task, Volunteer volunteer) {
        inTransaction(session -> {
            String status = session.createQuery("select a.status from VolunteerApplication a "
                            + "where a.event.eventId = :event and a.volunteer.id = :volunteer "
                            + "order by a.applicationId desc", String.class)
                    .setParameter("event", task.getEvent().getEventId())
                    .setParameter("volunteer", volunteer.getId())
                    .setMaxResults(1)
                    .uniqueResult();
            if (!VolunteerApplication.APPROVED.equals(status)) {
                throw new IllegalStateException(volunteer.getName() + " is no longer approved for this event.");
            }
            deleteAssignment(session, task, volunteer);
            session.createNativeMutationQuery(
                            "insert into task_volunteer (task_id, volunteer_id) values (:task, :volunteer)")
                    .setParameter("task", task.getTaskId())
                    .setParameter("volunteer", volunteer.getId())
                    .executeUpdate();
        });
    }

    /** Takes the task back from the volunteer (AssignTaskCommand.undo). */
    public void undoAssignment(Task task, Volunteer volunteer) {
        inTransaction(session -> deleteAssignment(session, task, volunteer));
    }

    /** The volunteer drops the task, which is only possible before the event starts. */
    public void saveDroppedTask(Task task, Volunteer volunteer) {
        inTransaction(session -> {
            requireNotStarted(session, task.getEvent());
            deleteAssignment(session, task, volunteer);
        });
    }

    private static void deleteAssignment(Session session, Task task, Volunteer volunteer) {
        session.createNativeMutationQuery(
                        "delete from task_volunteer where task_id = :task and volunteer_id = :volunteer")
                .setParameter("task", task.getTaskId())
                .setParameter("volunteer", volunteer.getId())
                .executeUpdate();
    }

    /**
     * Saves the hours the volunteer logged on their ticket and updates their total. The saved
     * ticket applies the rules (event completed, attended); a certificate locks the hours.
     */
    public void saveHours(VolunteerTicket ticket, int hours) {
        inTransaction(session -> {
            VolunteerTicket saved = findTicket(session, ticket);
            if (countCertificates(session, saved.getEvent(), saved.getVolunteer()) > 0) {
                throw new IllegalStateException("Your certificate was issued, so these hours are locked.");
            }
            saved.logHours(hours);
            Long total = session.createQuery("select sum(t.hoursLogged) from VolunteerTicket t "
                            + "where t.volunteer.id = :volunteer", Long.class)
                    .setParameter("volunteer", saved.getVolunteer().getId())
                    .getSingleResult();
            saved.getVolunteer().setVolunteerHours(total.intValue());
        });
    }

    /** Saves the certificate, unless the volunteer changed their hours in the meantime. */
    public void saveCertificate(Certificate certificate, VolunteerTicket ticket) {
        inTransaction(session -> {
            if (countCertificates(session, certificate.getEvent(), certificate.getVolunteer()) > 0) {
                throw new IllegalStateException("This volunteer already has a certificate for this event.");
            }
            if (!Objects.equals(findTicket(session, ticket).getHoursLogged(), certificate.getHours())) {
                throw new IllegalStateException("The volunteer just changed their hours. Reopen the page and try again.");
            }
            session.persist(certificate);
        });
    }

    private static VolunteerTicket findTicket(Session session, VolunteerTicket ticket) {
        VolunteerTicket saved = session.find(VolunteerTicket.class, ticket.getTicketId());
        if (saved == null) {
            throw new IllegalStateException("The volunteer's ticket no longer exists.");
        }
        return saved;
    }

    private static long countCertificates(Session session, Event event, Volunteer volunteer) {
        return session.createQuery("select count(c) from Certificate c "
                        + "where c.event.eventId = :event and c.volunteer.id = :volunteer", Long.class)
                .setParameter("event", event.getEventId())
                .setParameter("volunteer", volunteer.getId())
                .getSingleResult();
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
}
