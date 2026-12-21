package com.nonprofit.pattern.factory.event;

import com.nonprofit.model.Event;
import com.nonprofit.model.Fundraiser;

/**
 * Concrete creator that produces Fundraiser events.
 * Holds the fundraiser's target amount and ticket price and passes them to the event it creates.
 */
public class FundraiserCreator extends EventCreator {

    private final Double targetAmount;
    private final Double ticketPrice;

    public FundraiserCreator(Double targetAmount, Double ticketPrice) {
        this.targetAmount = targetAmount;
        this.ticketPrice = ticketPrice;
    }

    @Override
    protected Event createEvent() {
        if (targetAmount == null || targetAmount <= 0) {
            throw new IllegalArgumentException("Enter a target amount greater than 0.");
        }
        if (ticketPrice == null || ticketPrice <= 0) {
            throw new IllegalArgumentException("Enter a ticket price greater than 0.");
        }
        return new Fundraiser(targetAmount, ticketPrice);
    }
}
