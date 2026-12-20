package com.nonprofit.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Holds the organization's total available monetary funds (in EGP).
 * Money donations deposit into this fund while financial resource allocations withdraw from it.
 * Stored as a single-row entity (id = 1).
 */
@Entity
@Table(name = "organization_fund")
public class OrganizationFund {

    public static final Long DEFAULT_ID = 1L;

    @Id
    @Column(name = "fund_id")
    private Long id = DEFAULT_ID;

    @Column(name = "total_available", nullable = false)
    private double totalAvailable = 0.0;

    @Column(name = "last_updated", nullable = false)
    private LocalDateTime lastUpdated = LocalDateTime.now();

    public OrganizationFund() {
    }

    public OrganizationFund(double initialBalance) {
        this.id = DEFAULT_ID;
        this.totalAvailable = Math.max(0.0, initialBalance);
        this.lastUpdated = LocalDateTime.now();
    }

    /** Deposits money into the organization fund (e.g., on MoneyDonation or Undo of financial allocation). */
    public void deposit(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Deposit amount must be greater than 0.");
        }
        this.totalAvailable += amount;
        this.lastUpdated = LocalDateTime.now();
    }

    /** Withdraws money from the organization fund for a beneficiary allocation. */
    public void withdraw(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Withdrawal amount must be greater than 0.");
        }
        if (!hasSufficientFunds(amount)) {
            throw new IllegalStateException(String.format(
                    "Insufficient funds: requested EGP %,.2f, but only EGP %,.2f is available.",
                    amount, totalAvailable));
        }
        this.totalAvailable -= amount;
        this.lastUpdated = LocalDateTime.now();
    }

    public boolean hasSufficientFunds(double amount) {
        return amount > 0 && totalAvailable + 1e-9 >= amount;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public double getTotalAvailable() {
        return totalAvailable;
    }

    public void setTotalAvailable(double totalAvailable) {
        this.totalAvailable = totalAvailable;
        this.lastUpdated = LocalDateTime.now();
    }

    public LocalDateTime getLastUpdated() {
        return lastUpdated;
    }

    public void setLastUpdated(LocalDateTime lastUpdated) {
        this.lastUpdated = lastUpdated;
    }
}
