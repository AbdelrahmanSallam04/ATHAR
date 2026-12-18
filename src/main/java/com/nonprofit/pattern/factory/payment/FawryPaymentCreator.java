package com.nonprofit.pattern.factory.payment;

import com.nonprofit.pattern.adapter.FawryAPI;
import com.nonprofit.pattern.adapter.FawryAdapter;

/**
 * Concrete creator that produces Fawry payments.
 * The product is a {@link FawryAdapter} wrapping the third-party {@link FawryAPI}.
 */
public class FawryPaymentCreator extends PaymentCreator {

    private final String customerMobile;

    public FawryPaymentCreator(String customerMobile) {
        this.customerMobile = customerMobile;
    }

    @Override
    public Payment createPayment() {
        return new FawryAdapter(new FawryAPI(), customerMobile);
    }
}
