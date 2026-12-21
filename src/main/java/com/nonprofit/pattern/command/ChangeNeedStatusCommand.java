package com.nonprofit.pattern.command;

import com.nonprofit.model.ClothingItem;
import com.nonprofit.model.ClothingNeed;
import com.nonprofit.model.FinancialNeed;
import com.nonprofit.model.FoodItem;
import com.nonprofit.model.FoodNeed;
import com.nonprofit.model.Need;
import com.nonprofit.model.OrganizationFund;
import com.nonprofit.model.enums.NeedStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * ConcreteCommand that transitions a beneficiary {@link Need} to a new non-COVERED
 * {@link NeedStatus} (PENDING, APPROVED, or REJECTED).
 * If the need was previously COVERED, it cleanly refunds allocated EGP funds or
 * returns allocated Food/Clothing items back to AVAILABLE inventory, and remembers
 * all prior state so {@link #undo()} can restore it cleanly.
 */
public class ChangeNeedStatusCommand implements IManagerCommand {

    private final Need need;
    private final NeedStatus targetStatus;
    private final OrganizationFund fund;

    private NeedStatus previousStatus;
    private LocalDateTime previousFulfilledAt;
    private Double refundedAmount;
    private List<FoodItem> releasedFoodItems = new ArrayList<>();
    private List<ClothingItem> releasedClothingItems = new ArrayList<>();

    public ChangeNeedStatusCommand(Need need, NeedStatus targetStatus, OrganizationFund fund) {
        this.need = need;
        this.targetStatus = targetStatus;
        this.fund = fund;
    }

    @Override
    public void execute() {
        if (need == null) {
            throw new IllegalStateException("Cannot change status of a null need.");
        }
        if (targetStatus == null) {
            throw new IllegalArgumentException("Target status is required.");
        }
        if (targetStatus == NeedStatus.COVERED) {
            throw new IllegalStateException("To mark a need COVERED, approve it first and fulfill it with funds or inventory.");
        }
        if (need.getStatus() == targetStatus) {
            throw new IllegalStateException("Need is already " + targetStatus + ".");
        }

        this.previousStatus = need.getStatus();
        this.previousFulfilledAt = need.getFulfilledAt();
        this.refundedAmount = null;
        this.releasedFoodItems = new ArrayList<>();
        this.releasedClothingItems = new ArrayList<>();

        if (previousStatus == NeedStatus.COVERED) {
            if (need instanceof FinancialNeed fn) {
                Double allocated = fn.getAllocatedAmount();
                if (allocated != null && allocated > 0) {
                    this.refundedAmount = allocated;
                    if (fund != null) {
                        fund.deposit(allocated);
                    }
                }
            } else if (need instanceof FoodNeed fn) {
                this.releasedFoodItems = new ArrayList<>(fn.getAllocatedItems());
                for (FoodItem item : releasedFoodItems) {
                    item.markAvailable();
                }
            } else if (need instanceof ClothingNeed cn) {
                this.releasedClothingItems = new ArrayList<>(cn.getAllocatedItems());
                for (ClothingItem item : releasedClothingItems) {
                    item.markAvailable();
                }
            }
            need.clearFulfillment();
        }

        need.setStatus(targetStatus);
    }

    @Override
    public void undo() {
        if (need == null || previousStatus == null) {
            return;
        }
        if (previousStatus == NeedStatus.COVERED) {
            if (need instanceof FinancialNeed fn && refundedAmount != null && refundedAmount > 0) {
                if (fund != null) {
                    fund.withdraw(refundedAmount);
                }
                fn.setAllocatedAmount(refundedAmount);
            } else if (need instanceof FoodNeed fn && !releasedFoodItems.isEmpty()) {
                for (FoodItem item : releasedFoodItems) {
                    item.markGivenAway();
                }
                fn.getAllocatedItems().clear();
                fn.getAllocatedItems().addAll(releasedFoodItems);
            } else if (need instanceof ClothingNeed cn && !releasedClothingItems.isEmpty()) {
                for (ClothingItem item : releasedClothingItems) {
                    item.markGivenAway();
                }
                cn.getAllocatedItems().clear();
                cn.getAllocatedItems().addAll(releasedClothingItems);
            }
            need.setFulfilledAt(previousFulfilledAt);
        }
        need.setStatus(previousStatus);
    }

    @Override
    public String getDescription() {
        if (need == null) {
            return "Change need status";
        }
        return "Changed need status (" + previousStatus + " -> " + targetStatus + "): "
                + need.getCategory().getDisplayName() + " — " + need.getSummary();
    }

    public Need getNeed() {
        return need;
    }

    public NeedStatus getTargetStatus() {
        return targetStatus;
    }

    public NeedStatus getPreviousStatus() {
        return previousStatus;
    }

    public boolean wasCovered() {
        return previousStatus == NeedStatus.COVERED;
    }

    public Double getRefundedAmount() {
        return refundedAmount;
    }

    public List<FoodItem> getReleasedFoodItems() {
        return Collections.unmodifiableList(releasedFoodItems);
    }

    public List<ClothingItem> getReleasedClothingItems() {
        return Collections.unmodifiableList(releasedClothingItems);
    }
}
