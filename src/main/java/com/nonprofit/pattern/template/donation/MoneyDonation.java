package com.nonprofit.pattern.template.donation;

import com.nonprofit.model.Receipt;
import com.nonprofit.pattern.factory.payment.Payment;
import com.nonprofit.pattern.factory.payment.PaymentCreator;
import jakarta.persistence.*;

/**
 * Concrete class of the Template Method pattern: a money donation.
 * Also the client of the payment Factory Method: it only knows the abstract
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

    // ----- Template Method steps -----

    @Override
    protected boolean validate() {
        if (paymentCreator == null) {
            return reject("Choose a payment method first.");
        }
        if (amount <= 0) {
            return reject("Amount must be greater than 0.");
        }
        return true;
    }

    /** Charges the payment. Throws PaymentException if it is rejected. */
    @Override
    protected void collect() {
        Payment payment = paymentCreator.processPayment(amount);
        paymentMethod = payment.getMethodName();
    }

    /** Money is received as soon as the payment succeeds: nothing to deliver. */
    @Override
    protected boolean requiresFulfillment() {
        return false;
    }

    @Override
    protected Receipt buildReceipt() {
        return new Receipt(donor.getName(), amount, paymentMethod, "Money donation");
    }

    // ----- Self-description -----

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
