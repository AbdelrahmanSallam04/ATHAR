package com.nonprofit.pattern.adapter;

import java.util.Random;

/**
 * Adaptee of the Adapter pattern: a simulated third-party InstaPay SDK.
 * Its interface does not match {@code Payment}, so it is wrapped by
 * {@link InstaPayAdapter}. No real money is transferred.
 */
public class InstaPayAPI {

    private final Random random = new Random();

    /**
     * Sends an instant transfer between two InstaPay addresses.
     *
     * @return true if the transfer was accepted
     */
    public boolean sendTransfer(String senderIpa, String receiverIpa, double amountEGP) {
        System.out.println("[InstaPay] Transfer of EGP " + amountEGP
                + " from " + senderIpa + " to " + receiverIpa
                + " (txn " + (100000 + random.nextInt(900000)) + ")");
        return true;
    }
}
