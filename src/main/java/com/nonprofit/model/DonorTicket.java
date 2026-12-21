package com.nonprofit.model;

import jakarta.persistence.*;

/**
 * Paid ticket for a Fundraiser, held by a donor.
 * Price = the fundraiser's ticket price (basePrice) plus tax.
 */
@Entity
@Table(name = "donor_ticket")
public class DonorTicket extends Ticket {

    /** Tax added to every paid ticket (14% VAT). */
    public static final double TAX_RATE = 0.14;

    @ManyToOne(optional = false)
    @JoinColumn(name = "donor_id", nullable = false)
    private Donor donor;

    @Column(name = "base_price", nullable = false)
    private double basePrice;

    @Column(name = "tax_amount", nullable = false)
    private double taxAmount;

    /** Set once the ticket is paid, e.g. "Cash" or "InstaPay". */
    @Column(name = "payment_method")
    private String paymentMethod;

    /** For Hibernate only. */
    protected DonorTicket() {
    }

    public DonorTicket(Event event, Donor donor, double basePrice) {
        super(event);
        this.donor = donor;
        this.basePrice = basePrice;
        this.taxAmount = Math.round(basePrice * TAX_RATE * 100) / 100.0;
    }

    @Override
    public double getPrice() {
        return basePrice + taxAmount;
    }

    @Override
    public User getHolder() {
        return donor;
    }

    @Override
    public String getTypeLabel() {
        return "Donor";
    }

    public Donor getDonor() {
        return donor;
    }

    public double getBasePrice() {
        return basePrice;
    }

    public double getTaxAmount() {
        return taxAmount;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }
}
