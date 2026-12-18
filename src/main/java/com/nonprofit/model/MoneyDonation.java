package com.nonprofit.model;

import com.nonprofit.pattern.factory.payment.Payment;
import com.nonprofit.pattern.factory.payment.PaymentCreator;
import jakarta.persistence.*;

/**
 * Client of the payment Factory Method: it only knows the abstract
 * PaymentCreator and Payment, never the concrete payment classes.
 */
@Entity
@Table(name = "money_donation")
public class MoneyDonation extends Donation {

    @Column(name = "amount", nullable = false)
    private double amount;

    @Column(name = "payment_method", nullable = false)
    private String paymentMethod;

    @Transient
    private PaymentCreator paymentCreator;

    protected MoneyDonation() {
    }

    public MoneyDonation(double amount) {
        this.amount = amount;
    }

    public void setPaymentCreator(PaymentCreator creator) {
        this.paymentCreator = creator;
    }

    /**
     * @throws com.nonprofit.pattern.factory.payment.PaymentException if the payment is rejected
     */
    @Override
    public Receipt processDonation() {
        if (paymentCreator == null) {
            throw new IllegalStateException("Choose a payment method first.");
        }
        if (donor == null) {
            throw new IllegalStateException("Donation has no donor.");
        }

        Payment payment = paymentCreator.processPayment(amount);
        paymentMethod = payment.getMethodName();
        // Money is received as soon as the payment succeeds
        status = DonationStatus.RECEIVED;

        return new Receipt(donor.getName(), amount, paymentMethod, "Money donation");
    }

    @Override
    public String getTypeLabel() {
        return "Money";
    }

    @Override
    public String getSummary() {
        return String.format("EGP %,.2f", amount);
    }

    @Override
    public String getMethodLabel() {
        return paymentMethod != null ? paymentMethod : "—";
    }

    @Override
    public double getMonetaryValue() {
        return amount;
    }

    public double getAmount() {
        return amount;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }
}
