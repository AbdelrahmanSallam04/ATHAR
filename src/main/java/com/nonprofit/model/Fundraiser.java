package com.nonprofit.model;

import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.pattern.template.donation.MoneyDonation;
import jakarta.persistence.*;
import org.hibernate.Hibernate;
import org.hibernate.annotations.DynamicUpdate;

import java.util.ArrayList;
import java.util.List;

/**
 * Fundraiser event (UML: Fundraiser extends Event): raises money towards a target.
 * Product of the Factory Method: created by FundraiserCreator.
 * Money donations can be made towards it; each one raises {@link #amountRaised}.
 * Donors attend with a paid DonorTicket priced at {@link #ticketPrice} plus tax.
 */
@Entity
@DynamicUpdate // editing writes only what changed, never a status or total another user just saved
@Table(name = "fundraiser")
public class Fundraiser extends Event {

    @Column(name = "target_amount", nullable = false)
    private double targetAmount;

    /** Price of one attendee ticket, before tax. */
    @Column(name = "ticket_price", nullable = false)
    private double ticketPrice;

    @Column(name = "amount_raised", nullable = false)
    private double amountRaised;

    /** Money donations made towards this fundraiser (owned by MoneyDonation.fundraiser). */
    @OneToMany(mappedBy = "fundraiser")
    private List<MoneyDonation> donations = new ArrayList<>();

    /** For Hibernate only. */
    protected Fundraiser() {
    }

    public Fundraiser(double targetAmount, double ticketPrice) {
        this.targetAmount = targetAmount;
        this.ticketPrice = ticketPrice;
    }

    /** Only donors attend fundraisers, with a paid ticket. */
    @Override
    public Ticket createTicket(User user) {
        if (!(user instanceof Donor donor)) {
            throw new IllegalArgumentException("Only donors can register for a fundraiser.");
        }
        return new DonorTicket(this, donor, ticketPrice);
    }

    /** Donations are taken from publishing until the fundraiser ends (Open, Full or Ongoing). */
    public boolean isAcceptingDonations() {
        EventStatus status = getStatus();
        return status == EventStatus.OPEN || status == EventStatus.FULL || status == EventStatus.ONGOING;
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
    public void copyDetails(Event changes) {
        super.copyDetails(changes);
        targetAmount = ((Fundraiser) changes).targetAmount;
        ticketPrice = ((Fundraiser) changes).ticketPrice;
    }

    @Override
    public String getTypeLabel() {
        return "Fundraiser";
    }

    @Override
    public String getDetails() {
        return String.format("Target EGP %,.0f · raised EGP %,.0f · ticket EGP %,.0f",
                targetAmount, amountRaised, ticketPrice);
    }

    public double getTargetAmount() {
        return targetAmount;
    }

    public void setTargetAmount(double targetAmount) {
        this.targetAmount = targetAmount;
    }

    public double getTicketPrice() {
        return ticketPrice;
    }

    public void setTicketPrice(double ticketPrice) {
        this.ticketPrice = ticketPrice;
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
