package com.nonprofit.pattern.factory.payment;

import com.nonprofit.pattern.adapter.InstaPayAPI;
import com.nonprofit.pattern.adapter.InstaPayAdapter;

/**
 * Concrete creator that produces InstaPay payments.
 * The product is an {@link InstaPayAdapter} wrapping the third-party {@link InstaPayAPI}.
 */
public class InstaPayPaymentCreator extends PaymentCreator {

    private final String senderIPA;

    public InstaPayPaymentCreator(String senderIPA) {
        this.senderIPA = senderIPA;
    }

    @Override
    public Payment createPayment() {
        return new InstaPayAdapter(new InstaPayAPI(), senderIPA);
    }
}
