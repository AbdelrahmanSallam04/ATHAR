package com.nonprofit.repository;

import com.nonprofit.model.OrganizationFund;
import com.nonprofit.util.DatabaseConnection;
import org.hibernate.Session;
import org.hibernate.Transaction;

/**
 * Repository for the single-row {@link OrganizationFund} holding total available monetary funds.
 * Automatically initializes the balance from existing MoneyDonation and fulfilled FinancialNeed rows.
 */
public class OrganizationFundRepository {

    public OrganizationFund getFund() {
        Transaction tx = null;
        try (Session session = DatabaseConnection.getInstance().openSession()) {
            tx = session.beginTransaction();
            OrganizationFund fund = getOrInitialize(session);
            tx.commit();
            return fund;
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
     * Loads or creates the single {@link OrganizationFund} row inside an active Hibernate session.
     * Call BEFORE persisting a new MoneyDonation so it is never double-counted.
     */
    public static OrganizationFund getOrInitialize(Session session) {
        OrganizationFund fund = session.get(OrganizationFund.class, OrganizationFund.DEFAULT_ID);
        if (fund == null) {
            Double totalDonated = session.createQuery(
                    "select coalesce(sum(m.amount), 0.0) from MoneyDonation m", Double.class
            ).getSingleResult();
            Double totalAllocated = session.createQuery(
                    "select coalesce(sum(fn.allocatedAmount), 0.0) from FinancialNeed fn where fn.allocatedAmount is not null",
                    Double.class
            ).getSingleResult();
            double initial = Math.max(0.0, (totalDonated != null ? totalDonated : 0.0)
                    - (totalAllocated != null ? totalAllocated : 0.0));
            fund = new OrganizationFund(initial);
            session.persist(fund);
        }
        return fund;
    }
}
