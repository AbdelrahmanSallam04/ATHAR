package com.nonprofit.model;

import com.nonprofit.model.enums.NeedCategory;
import com.nonprofit.model.enums.NeedStatus;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Concrete Need subclass for food assistance.
 * Holds only food-specific fields and directly stores the {@link FoodItem}s given to satisfy it
 * via a join table ({@code food_need_items}), keeping {@code food_item} completely free of need FKs.
 */
@Entity
@Table(name = "food_needs")
public class FoodNeed extends Need {

    @ManyToOne(optional = false)
    @JoinColumn(name = "food_type", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private FoodType foodType;

    @Column(name = "requested_units", nullable = false)
    private int requestedUnits = 1;

    @OneToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "food_need_items",
            joinColumns = @JoinColumn(name = "need_id"),
            inverseJoinColumns = @JoinColumn(name = "item_id")
    )
    private List<FoodItem> allocatedItems = new ArrayList<>();

    public FoodNeed() {
    }

    public FoodNeed(FoodType foodType, int requestedUnits, String description) {
        super(description);
        this.foodType = foodType;
        this.requestedUnits = requestedUnits;
    }

    /** Assigns the given FoodItems to this need and marks it COVERED. */
    public void markFulfilled(List<FoodItem> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("At least one food item is required to fulfill a food need.");
        }
        this.allocatedItems.clear();
        this.allocatedItems.addAll(items);
        this.status = NeedStatus.COVERED;
        this.fulfilledAt = LocalDateTime.now();
    }

    @Override
    public void clearFulfillment() {
        this.allocatedItems.clear();
        this.fulfilledAt = null;
        if (this.status == NeedStatus.COVERED) {
            this.status = NeedStatus.APPROVED;
        }
    }

    @Override
    public NeedCategory getCategory() {
        return NeedCategory.FOOD;
    }

    @Override
    public String getSummary() {
        String base = requestedUnits + "x " + (foodType != null ? foodType.getLabel() : "Food");
        String note = (description != null && !description.isBlank()) ? " — " + description : "";
        return base + note;
    }

    @Override
    public String getFulfillmentSummary() {
        if (allocatedItems == null || allocatedItems.isEmpty()) {
            return "—";
        }
        return allocatedItems.size() + " unit(s): "
                + allocatedItems.stream().map(FoodItem::getSummary).collect(Collectors.joining("; "));
    }

    public FoodType getFoodType() {
        return foodType;
    }

    public void setFoodType(FoodType foodType) {
        this.foodType = foodType;
    }

    public int getRequestedUnits() {
        return requestedUnits;
    }

    public void setRequestedUnits(int requestedUnits) {
        this.requestedUnits = requestedUnits;
    }

    public List<FoodItem> getAllocatedItems() {
        return allocatedItems;
    }

    public void setAllocatedItems(List<FoodItem> allocatedItems) {
        this.allocatedItems = allocatedItems != null ? allocatedItems : new ArrayList<>();
    }
}
