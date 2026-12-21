package com.nonprofit.pattern.command;

import com.nonprofit.model.ClothingItem;
import com.nonprofit.model.FoodItem;
import com.nonprofit.model.enums.DonationStatus;
import com.nonprofit.model.enums.ItemStatus;
import com.nonprofit.pattern.template.donation.ClothesDonation;
import com.nonprofit.pattern.template.donation.Donation;
import com.nonprofit.pattern.template.donation.FoodDonation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * ConcreteCommand that marks an incoming in-kind {@link Donation} as RECEIVED
 * and transitions its STILL_PENDING {@link FoodItem}/{@link ClothingItem} items to AVAILABLE.
 * Remembers the previous status and activated items so {@link #undo()} reverses the change.
 */
public class ReceiveDonationCommand implements IManagerCommand {

    private final Donation donation;
    private DonationStatus previousStatus;
    private final List<FoodItem> activatedFoodItems = new ArrayList<>();
    private final List<ClothingItem> activatedClothingItems = new ArrayList<>();

    public ReceiveDonationCommand(Donation donation) {
        this.donation = donation;
    }

    @Override
    public void execute() {
        if (donation == null) {
            throw new IllegalStateException("Cannot receive a null donation.");
        }
        DonationStatus current = donation.getStatus();
        if (current != DonationStatus.PENDING && current != DonationStatus.AWAITING_DROPOFF) {
            throw new IllegalStateException(
                    "Only PENDING or AWAITING_DROPOFF donations can be marked received (current status: " + current + ").");
        }

        this.previousStatus = current;
        this.activatedFoodItems.clear();
        this.activatedClothingItems.clear();

        donation.setStatus(DonationStatus.RECEIVED);

        if (donation instanceof FoodDonation fd && fd.getItems() != null) {
            for (FoodItem item : fd.getItems()) {
                if (item.getStatus() == ItemStatus.STILL_PENDING) {
                    item.markAvailable();
                    activatedFoodItems.add(item);
                }
            }
        } else if (donation instanceof ClothesDonation cd && cd.getItems() != null) {
            for (ClothingItem item : cd.getItems()) {
                if (item.getStatus() == ItemStatus.STILL_PENDING) {
                    item.markAvailable();
                    activatedClothingItems.add(item);
                }
            }
        }
    }

    @Override
    public void undo() {
        if (donation == null || previousStatus == null) {
            return;
        }
        donation.setStatus(previousStatus);
        for (FoodItem item : activatedFoodItems) {
            item.setStatus(ItemStatus.STILL_PENDING);
        }
        for (ClothingItem item : activatedClothingItems) {
            item.setStatus(ItemStatus.STILL_PENDING);
        }
    }

    @Override
    public String getDescription() {
        if (donation == null) {
            return "Receive donation";
        }
        return "Received " + donation.getTypeLabel() + " donation"
                + (donation.getDonationId() != null ? " #" + donation.getDonationId() : "")
                + " — " + donation.getSummary();
    }

    public Donation getDonation() {
        return donation;
    }

    public DonationStatus getPreviousStatus() {
        return previousStatus;
    }

    public List<FoodItem> getActivatedFoodItems() {
        return Collections.unmodifiableList(activatedFoodItems);
    }

    public List<ClothingItem> getActivatedClothingItems() {
        return Collections.unmodifiableList(activatedClothingItems);
    }
}
