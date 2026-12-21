package com.nonprofit.model;

import com.nonprofit.pattern.template.donation.MoneyDonation;
import jakarta.persistence.*;
import org.hibernate.Hibernate;

import java.util.ArrayList;
import java.util.List;

/**
 * Fundraiser event (UML: Fundraiser extends Event): raises money towards a target.
 * Product of the Factory Method: created by FundraiserCreator.
 * Money donations can be made towards it; each one raises {@link #amountRaised}.
 */
@Entity
@Table(name = "fundraiser")
public class Fundraiser extends Event {

    @Column(name = "target_amount", nullable = false)
    private double targetAmount;

    @Column(name = "amount_raised", nullable = false)
    private double amountRaised;

    /** Money donations made towards this fundraiser (owned by MoneyDonation.fundraiser). */
    @OneToMany(mappedBy = "fundraiser")
    private List<MoneyDonation> donations = new ArrayList<>();

    /** For Hibernate only. */
    protected Fundraiser() {
    }

    public Fundraiser(double targetAmount) {
        this.targetAmount = targetAmount;
    }

    /**
     * Counts a money donation towards this fundraiser. The database total is raised by
     * MoneyDonationRepository in the same transaction that saves the donation.
     */
    public void addDonation(MoneyDonation donation) {
        amountRaised += donation.getAmount();
        // The list is loaded lazily; only add to it if it has been loaded
        if (Hibernate.isInitialized(donations)) {
            donations.add(donation);
        }
    }

    @Override
    public String getTypeLabel() {
        return "Fundraiser";
    }

    @Override
    public String getDetails() {
        return String.format("Target EGP %,.0f · raised EGP %,.0f", targetAmount, amountRaised);
    }

    public double getTargetAmount() {
        return targetAmount;
    }

    public void setTargetAmount(double targetAmount) {
        this.targetAmount = targetAmount;
    }

    public double getAmountRaised() {
        return amountRaised;
    }

    public void setAmountRaised(double amountRaised) {
        this.amountRaised = amountRaised;
    }

    public List<MoneyDonation> getDonations() {
        return donations;
    }
}
