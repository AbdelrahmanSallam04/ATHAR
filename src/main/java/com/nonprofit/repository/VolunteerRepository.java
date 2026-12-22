package com.nonprofit.repository;

import com.nonprofit.model.Availability;
import com.nonprofit.model.Volunteer;
import com.nonprofit.model.VolunteerTicket;
import com.nonprofit.util.DatabaseConnection;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/** Loads volunteers and saves their skills, preferences and availability. */
public class VolunteerRepository {

    public List<Volunteer> findAll() {
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            return session.createQuery("from Volunteer v order by v.name", Volunteer.class).getResultList();
        }
    }

    /** The volunteer, or null if the account no longer exists. */
    public Volunteer findById(Long id) {
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            return session.find(Volunteer.class, id);
        }
    }

    /** Tickets of the volunteer with logged hours, latest event first, with their events loaded. */
    public List<VolunteerTicket> findLoggedHours(Long volunteerId) {
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            return session.createQuery("select t from VolunteerTicket t join fetch t.event e "
                            + "where t.volunteer.id = :id and t.hoursLogged is not null order by e.date desc",
                            VolunteerTicket.class)
                    .setParameter("id", volunteerId)
                    .getResultList();
        }
    }

    public Volunteer updateProfile(Long id, Collection<String> skills, Collection<String> preferences,
                                   Set<Availability> availability) {
        Transaction tx = null;
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            tx = session.beginTransaction();
            Volunteer volunteer = session.find(Volunteer.class, id);
            if (volunteer == null) {
                throw new IllegalStateException("Your account could not be found.");
            }
            replace(volunteer.getSkills(), skills);
            replace(volunteer.getPreferences(), preferences);
            replace(volunteer.getAvailability(), availability);
            tx.commit();
            return volunteer;
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                tx.rollback();
            }
            throw e;
        }
    }

    private static <T> void replace(Collection<T> saved, Collection<T> chosen) {
        saved.clear();
        saved.addAll(chosen);
    }
}
