package com.nonprofit.repository;

import com.nonprofit.model.Donor;
import com.nonprofit.model.OrganizationFund;
import com.nonprofit.pattern.template.donation.Donation;
import com.nonprofit.pattern.template.donation.MoneyDonation;
import com.nonprofit.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for MoneyDonation entities.
 */
public class MoneyDonationRepository {

    /**
     * Persists a MoneyDonation (and cascades its donor if new) in one transaction.
     */
    public MoneyDonation save(MoneyDonation donation) {
        Transaction tx = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            tx = session.beginTransaction();
            OrganizationFund fund = OrganizationFundRepository.getOrInitialize(session);
            session.persist(donation);
            if (donation.getAmount() > 0) {
                fund.deposit(donation.getAmount());
            }
            tx.commit();
            return donation;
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

    /**
     * Saves a MoneyDonation linked to an already-persisted donor.
     * Uses {@code merge} to re-attach the donor without inserting a duplicate row,
     * then persists only the new donation record.
     */
    public MoneyDonation saveWithExistingDonor(MoneyDonation donation, Donor donor) {
        Transaction tx = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            tx = session.beginTransaction();
            OrganizationFund fund = OrganizationFundRepository.getOrInitialize(session);
            // Re-attach the existing donor to this session (no INSERT, just a SELECT)
            Donor managedDonor = session.merge(donor);
            donation.setDonor(managedDonor);
            // Persist only the donation row and update the organization fund
            session.persist(donation);
            if (donation.getAmount() > 0) {
                fund.deposit(donation.getAmount());
            }
            tx.commit();
            return donation;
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

    /**
     * Persists any Donation subclass.
     */
    public Donation saveDonation(Donation donation) {
        Transaction tx = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            tx = session.beginTransaction();
            OrganizationFund fund = null;
            if (donation instanceof MoneyDonation) {
                fund = OrganizationFundRepository.getOrInitialize(session);
            }
            session.persist(donation);
            if (fund != null && donation instanceof MoneyDonation md && md.getAmount() > 0) {
                fund.deposit(md.getAmount());
            }
            tx.commit();
            return donation;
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

    /**
     * Finds a MoneyDonation by ID.
     */
    public Optional<MoneyDonation> findById(Long id) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return Optional.ofNullable(session.get(MoneyDonation.class, id));
        }
    }

    /**
     * Retrieves all money donations ordered by donation date descending.
     */
    public List<MoneyDonation> findAll() {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery(
                    "from MoneyDonation m order by m.donatedAt desc",
                    MoneyDonation.class
            ).getResultList();
        }
    }
}

