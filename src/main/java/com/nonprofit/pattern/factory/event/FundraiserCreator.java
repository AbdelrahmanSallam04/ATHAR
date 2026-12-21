package com.nonprofit.pattern.factory.event;

import com.nonprofit.model.Event;
import com.nonprofit.model.Fundraiser;

/**
 * Concrete creator that produces Fundraiser events.
 * Holds the fundraiser's target amount and passes it to the event it creates.
 */
public class FundraiserCreator extends EventCreator {

    private final Double targetAmount;

    public FundraiserCreator(Double targetAmount) {
        this.targetAmount = targetAmount;
    }

    @Override
    protected Event createEvent() {
        if (targetAmount == null || targetAmount <= 0) {
            throw new IllegalArgumentException("Enter a target amount greater than 0.");
        }
        return new Fundraiser(targetAmount);
    }
}
