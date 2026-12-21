package com.nonprofit.pattern.template.donation;

import com.nonprofit.model.Fundraiser;
import com.nonprofit.model.Receipt;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.pattern.factory.payment.Payment;
import com.nonprofit.pattern.factory.payment.PaymentCreator;
import jakarta.persistence.*;

/**
 * Concrete class of the Template Method pattern: a money donation.
 * Also the client of the payment Factory Method: it only knows the abstract
 * PaymentCreator and Payment, never the concrete payment classes.
 * May be made towards a Fundraiser (UML: Fundraiser "0..1" <-- "*" MoneyDonation);
 * the money always goes into the organization fund as well.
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

    /** The fundraiser this donation contributes to, or null for a general donation. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fundraiser_id")
    private Fundraiser fundraiser;

    protected MoneyDonation() {
    }

    public MoneyDonation(double amount) {
        this.amount = amount;
    }

    public void setPaymentCreator(PaymentCreator creator) {
        this.paymentCreator = creator;
    }

    /** Null for a general donation. */
    public void setFundraiser(Fundraiser fundraiser) {
        this.fundraiser = fundraiser;
    }

    public Fundraiser getFundraiser() {
        return fundraiser;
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
        if (fundraiser != null && fundraiser.getStatus() != EventStatus.PUBLISHED) {
            return reject("This fundraiser is not accepting donations.");
        }
        return true;
    }

    /**
     * Charges the payment, then counts it towards the fundraiser (if any).
     * Throws PaymentException if the payment is rejected.
     */
    @Override
    protected void collect() {
        Payment payment = paymentCreator.processPayment(amount);
        paymentMethod = payment.getMethodName();
        if (fundraiser != null) {
            fundraiser.addDonation(this);
        }
    }

    /** Money is received as soon as the payment succeeds: nothing to deliver. */
    @Override
    protected boolean requiresFulfillment() {
        return false;
    }

    @Override
    protected Receipt buildReceipt() {
        String description = fundraiser != null
                ? "Donation to " + fundraiser.getName()
                : "Money donation";
        return new Receipt(donor.getName(), amount, paymentMethod, description);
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
