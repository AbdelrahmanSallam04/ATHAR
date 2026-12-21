package com.nonprofit.model;

import java.util.Date;

/**
 * Fundraiser event (UML: Fundraiser extends Event): raises money towards a target.
 */
public class Fundraiser extends Event {

    private double targetAmount;
    private double amountRaised;

    public Fundraiser(String name, Date date, String location, int capacity, double targetAmount) {
        super(name, date, location, capacity);
        this.targetAmount = targetAmount;
    }

    @Override
    public String getTypeLabel() {
        return "Fundraiser";
    }

    @Override
    public String getDetails() {
        return String.format("Target EGP %,.0f · raised EGP %,.0f", targetAmount, amountRaised);
    }

    public double getTargetAmount() {
        return targetAmount;
    }

    public void setTargetAmount(double targetAmount) {
        this.targetAmount = targetAmount;
    }

    public double getAmountRaised() {
        return amountRaised;
    }

    public void setAmountRaised(double amountRaised) {
        this.amountRaised = amountRaised;
    }
}
