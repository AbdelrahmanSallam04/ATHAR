package com.nonprofit.pattern.command;

import com.nonprofit.model.ClothingItem;
import com.nonprofit.model.ClothingNeed;
import com.nonprofit.model.FinancialNeed;
import com.nonprofit.model.FoodItem;
import com.nonprofit.model.FoodNeed;
import com.nonprofit.model.Need;
import com.nonprofit.model.enums.NeedStatus;
import com.nonprofit.model.OrganizationFund;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * ConcreteCommand that fulfills an APPROVED {@link Need} directly using:
 * - {@link OrganizationFund} for {@link FinancialNeed}
 * - AVAILABLE {@link FoodItem}s for {@link FoodNeed}
 * - AVAILABLE {@link ClothingItem}s for {@link ClothingNeed}
 * Fully reverses all mutations on {@link #undo()}.
 */
public class FulfillNeedCommand implements IManagerCommand {

    private final Need need;
    private final OrganizationFund fund;
    private final Double amount;
    private final List<FoodItem> foodItems;
    private final List<ClothingItem> clothingItems;
    private NeedStatus previousStatus;

    public static FulfillNeedCommand forFinancial(FinancialNeed need, OrganizationFund fund, double amount) {
        return new FulfillNeedCommand(need, fund, amount, null, null);
    }

    public static FulfillNeedCommand forFood(FoodNeed need, List<FoodItem> foodItems) {
        return new FulfillNeedCommand(need, null, null, foodItems, null);
    }

    public static FulfillNeedCommand forClothing(ClothingNeed need, List<ClothingItem> clothingItems) {
        return new FulfillNeedCommand(need, null, null, null, clothingItems);
    }

    private FulfillNeedCommand(Need need, OrganizationFund fund, Double amount,
                               List<FoodItem> foodItems, List<ClothingItem> clothingItems) {
        this.need = need;
        this.fund = fund;
        this.amount = amount;
        this.foodItems = foodItems != null ? new ArrayList<>(foodItems) : new ArrayList<>();
        this.clothingItems = clothingItems != null ? new ArrayList<>(clothingItems) : new ArrayList<>();
    }

    @Override
    public void execute() {
        if (need == null) {
            throw new IllegalStateException("Need is required.");
        }
        if (need.getStatus() != NeedStatus.APPROVED) {
            throw new IllegalStateException("Only APPROVED needs can be fulfilled (current status: " + need.getStatus() + ").");
        }

        this.previousStatus = need.getStatus();

        if (need instanceof FinancialNeed fn) {
            if (fund == null) {
                throw new IllegalStateException("OrganizationFund is required to fulfill a financial need.");
            }
            if (amount == null || amount <= 0) {
                throw new IllegalArgumentException("Disbursement amount must be greater than 0 EGP.");
            }
            fund.withdraw(amount);
            fn.markFulfilled(amount);
        } else if (need instanceof FoodNeed foodNeed) {
            if (foodItems.isEmpty()) {
                throw new IllegalArgumentException("Select at least one AVAILABLE food item.");
            }
            for (FoodItem item : foodItems) {
                if (!item.isAvailable()) {
                    throw new IllegalStateException("Food item is not AVAILABLE (" + item.getStatus() + "): " + item.getSummary());
                }
            }
            for (FoodItem item : foodItems) {
                item.markGivenAway();
            }
            foodNeed.markFulfilled(foodItems);
        } else if (need instanceof ClothingNeed clothingNeed) {
            if (clothingItems.isEmpty()) {
                throw new IllegalArgumentException("Select at least one AVAILABLE clothing item.");
            }
            for (ClothingItem item : clothingItems) {
                if (!item.isAvailable()) {
                    throw new IllegalStateException("Clothing item is not AVAILABLE (" + item.getStatus() + "): " + item.getSummary());
                }
            }
            for (ClothingItem item : clothingItems) {
                item.markGivenAway();
            }
            clothingNeed.markFulfilled(clothingItems);
        } else {
            throw new IllegalStateException("Unsupported need type: " + need.getClass().getSimpleName());
        }
    }

    @Override
    public void undo() {
        if (need == null) {
            return;
        }
        need.clearFulfillment();
        if (previousStatus != null) {
            need.setStatus(previousStatus);
        }
        if (fund != null && amount != null && amount > 0) {
            fund.deposit(amount);
        }
        for (FoodItem item : foodItems) {
            item.markAvailable();
        }
        for (ClothingItem item : clothingItems) {
            item.markAvailable();
        }
    }

    @Override
    public String getDescription() {
        if (need == null) {
            return "Fulfill need";
        }
        String beneficiaryName = need.getBeneficiary() != null ? need.getBeneficiary().getName() : "beneficiary";
        return "Fulfilled " + need.getCategory().getDisplayName() + " need for " + beneficiaryName
                + ": " + need.getFulfillmentSummary();
    }

    public Need getNeed() {
        return need;
    }

    public OrganizationFund getFund() {
        return fund;
    }

    public Double getAmount() {
        return amount;
    }

    public List<FoodItem> getFoodItems() {
        return Collections.unmodifiableList(foodItems);
    }

    public List<ClothingItem> getClothingItems() {
        return Collections.unmodifiableList(clothingItems);
    }
}
