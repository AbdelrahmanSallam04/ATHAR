package com.nonprofit.repository;

import com.nonprofit.model.User;
import com.nonprofit.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;
import org.hibernate.query.Query;

import java.util.List;
import java.util.Optional;

/**
 * Repository layer for User entity database CRUD operations using Hibernate ORM.
 */
public class UserRepository {

    public void save(User user) {
        Transaction tx = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            tx = session.beginTransaction();
            session.persist(user);
            tx.commit();
        } catch (Exception e) {
            if (tx != null && tx.isActive()) {
                tx.rollback();
            }
            throw new RuntimeException("Failed to save user: " + e.getMessage(), e);
        }
    }

    public Optional<User> findByContactInfo(String contactInfo) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<User> query = session.createQuery(
                    "FROM User u WHERE LOWER(u.contactInfo) = LOWER(:contactInfo)", User.class
            );
            query.setParameter("contactInfo", contactInfo.trim());
            return query.uniqueResultOptional();
        } catch (Exception e) {
            throw new RuntimeException("Failed to find user by contact info: " + e.getMessage(), e);
        }
    }

    public Optional<User> findById(Long id) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            User user = session.get(User.class, id);
            return Optional.ofNullable(user);
        } catch (Exception e) {
            throw new RuntimeException("Failed to find user by ID: " + e.getMessage(), e);
        }
    }

    /** Every registered user (all roles), e.g. to send an announcement to everyone. */
    public List<User> findAll() {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("FROM User u ORDER BY u.id", User.class).getResultList();
        } catch (Exception e) {
            throw new RuntimeException("Failed to load users: " + e.getMessage(), e);
        }
    }

    /**
     * Users of the given account types (e.g. Volunteer, Donor). An account whose role column is
     * empty (older accounts) is included by its type; one whose role says something else
     * (e.g. a donor account given the ADMIN role) is left out.
     */
    public List<User> findRecipients(java.util.Collection<Class<? extends User>> types,
                                     java.util.Collection<String> roles) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery(
                            "FROM User u WHERE TYPE(u) IN (:types) "
                                    + "AND (u.role IS NULL OR UPPER(u.role) IN (:roles)) ORDER BY u.id", User.class)
                    .setParameterList("types", types)
                    .setParameterList("roles", roles)
                    .getResultList();
        } catch (Exception e) {
            throw new RuntimeException("Failed to load users: " + e.getMessage(), e);
        }
    }

    /** Saves the user's communication preference (EMAIL / SMS / SOCIAL_MEDIA) and returns the user. */
    public User updateCommunicationPreference(Long userId, String preference) {
        Transaction tx = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            tx = session.beginTransaction();
            User user = session.get(User.class, userId);
            if (user == null) {
                throw new IllegalStateException("Your account could not be found.");
            }
            user.setCommunicationPreference(preference);
            tx.commit();
            return user;
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) {
                tx.rollback();
            }
            throw e;
        }
    }

    public boolean existsByContactInfo(String contactInfo) {
        return findByContactInfo(contactInfo).isPresent();
    }
}
