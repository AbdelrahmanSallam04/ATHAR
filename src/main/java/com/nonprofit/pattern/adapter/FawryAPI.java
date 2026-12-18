package com.nonprofit.pattern.adapter;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Adaptee of the Adapter pattern: a simulated third-party Fawry SDK.
 * Fawry works in two steps (create a reference number, then confirm it),
 * which does not match {@code Payment}, so it is wrapped by {@link FawryAdapter}.
 */
public class FawryAPI {

    private final Random random = new Random();
    private final Map<String, Double> pendingReferences = new HashMap<>();

    /** Creates a payment reference number the customer pays at any Fawry outlet. */
    public String createReferenceNumber(String customerMobile, double amountEGP) {
        String reference = String.valueOf(100000000L + (long) (random.nextDouble() * 900000000L));
        pendingReferences.put(reference, amountEGP);
        System.out.println("[Fawry] Reference " + reference + " created for " + customerMobile
                + " (EGP " + amountEGP + ")");
        return reference;
    }

    /** @return true if the reference exists and was paid */
    public boolean confirmPayment(String referenceNumber) {
        boolean confirmed = pendingReferences.remove(referenceNumber) != null;
        System.out.println("[Fawry] Reference " + referenceNumber + (confirmed ? " confirmed." : " not found."));
        return confirmed;
    }
}
