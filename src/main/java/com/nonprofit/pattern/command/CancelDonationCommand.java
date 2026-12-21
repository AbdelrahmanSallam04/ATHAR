package com.nonprofit.pattern.command;

import com.nonprofit.model.enums.DonationStatus;
import com.nonprofit.pattern.template.donation.Donation;

/**
 * ConcreteCommand that cancels an incoming in-kind {@link Donation}
 * and remembers its previous status so {@link #undo()} can restore it.
 */
public class CancelDonationCommand implements IManagerCommand {

    private final Donation donation;
    private DonationStatus previousStatus;

    public CancelDonationCommand(Donation donation) {
        this.donation = donation;
    }

    @Override
    public void execute() {
        if (donation == null) {
            throw new IllegalStateException("Cannot cancel a null donation.");
        }
        DonationStatus current = donation.getStatus();
        if (current != DonationStatus.PENDING && current != DonationStatus.AWAITING_DROPOFF) {
            throw new IllegalStateException(
                    "Only PENDING or AWAITING_DROPOFF donations can be cancelled (current status: " + current + ").");
        }
        this.previousStatus = current;
        donation.setStatus(DonationStatus.CANCELLED);
    }

    @Override
    public void undo() {
        if (donation != null && previousStatus != null) {
            donation.setStatus(previousStatus);
        }
    }

    @Override
    public String getDescription() {
        if (donation == null) {
            return "Cancel donation";
        }
        return "Cancelled " + donation.getTypeLabel() + " donation"
                + (donation.getDonationId() != null ? " #" + donation.getDonationId() : "")
                + " — " + donation.getSummary();
    }

    public Donation getDonation() {
        return donation;
    }

    public DonationStatus getPreviousStatus() {
        return previousStatus;
    }
}
