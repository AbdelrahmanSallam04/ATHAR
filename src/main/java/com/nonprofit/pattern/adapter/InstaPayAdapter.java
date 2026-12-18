package com.nonprofit.pattern.adapter;

import com.nonprofit.pattern.factory.payment.Payment;
import com.nonprofit.pattern.factory.payment.PaymentException;

/**
 * Adapter of the Adapter pattern: makes {@link InstaPayAPI} usable wherever
 * a {@link Payment} is expected, by translating pay(amount) into
 * sendTransfer(sender, organization, amount).
 */
public class InstaPayAdapter implements Payment {

    /** The organization's InstaPay address that receives every donation. */
    private static final String ORG_IPA = "athar@instapay";

    private final InstaPayAPI instaPay;
    private final String senderIpa;

    public InstaPayAdapter(InstaPayAPI instaPay, String senderIpa) {
        this.instaPay = instaPay;
        this.senderIpa = senderIpa == null ? "" : senderIpa.trim().toLowerCase();
    }

    @Override
    public void pay(double amount) {
        if (amount <= 0) {
            throw new PaymentException("Amount must be greater than 0.");
        }
        if (!senderIpa.matches("[a-z0-9._-]+@instapay")) {
            throw new PaymentException("InstaPay address must look like name@instapay.");
        }
        if (!instaPay.sendTransfer(senderIpa, ORG_IPA, amount)) {
            throw new PaymentException("InstaPay transfer was declined.");
        }
    }

    @Override
    public String getMethodName() {
        return "InstaPay";
    }
}
