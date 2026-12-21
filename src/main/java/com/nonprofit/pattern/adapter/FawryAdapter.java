package com.nonprofit.pattern.adapter;

import com.nonprofit.pattern.factory.payment.Payment;
import com.nonprofit.pattern.factory.payment.PaymentException;

/**
 * Adapter of the Adapter pattern: makes {@link FawryAPI} usable wherever
 * a {@link Payment} is expected, by translating pay(amount) into Fawry's
 * two-step flow (create reference number, then confirm it).
 */
public class FawryAdapter implements Payment {

    private final FawryAPI fawry;
    private final String customerMobile;

    public FawryAdapter(FawryAPI fawry, String customerMobile) {
        this.fawry = fawry;
        this.customerMobile = customerMobile == null ? "" : customerMobile.replaceAll("[\\s-]", "");
    }

    @Override
    public void pay(double amount) {
        if (amount <= 0) {
            throw new PaymentException("Amount must be greater than 0.");
        }
        if (!customerMobile.matches("01[0125]\\d{8}")) {
            throw new PaymentException("Mobile number must be a valid Egyptian number, e.g. 01012345678.");
        }
        String reference = fawry.createReferenceNumber(customerMobile, amount);
        if (!fawry.confirmPayment(reference)) {
            throw new PaymentException("Fawry payment could not be confirmed.");
        }
    }

    @Override
    public String getMethodName() {
        return "Fawry";
    }
}
