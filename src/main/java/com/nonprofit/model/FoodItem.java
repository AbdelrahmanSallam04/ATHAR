package com.nonprofit.model;

import com.nonprofit.model.enums.ItemStatus;
import com.nonprofit.pattern.template.donation.FoodDonation;
import jakarta.persistence.*;

/**
 * Represents a single standard-unit food item donated to the organization.
 * Pure donation item entity: stores no reference to any Need.
 * Lifecycle: STILL_PENDING -> AVAILABLE -> GIVEN_AWAY.
 */
@Entity
@Table(name = "food_item")
public class FoodItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "item_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "donation_id", nullable = false)
    private FoodDonation donation;

    @ManyToOne(optional = false)
    @JoinColumn(name = "food_type", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private FoodType foodType;

    @Column(name = "description")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_status", nullable = false)
    private ItemStatus status = ItemStatus.STILL_PENDING;

    public FoodItem() {
    }

    public FoodItem(FoodType foodType, String description) {
        this.foodType = foodType;
        this.description = description != null ? description.trim() : "";
        this.status = ItemStatus.STILL_PENDING;
    }

    /** Derived directly from {@link FoodType#isPerishable()}. */
    public boolean isPerishable() {
        return foodType != null && foodType.isPerishable();
    }

    public boolean isAvailable() {
        return status == ItemStatus.AVAILABLE;
    }

    /** Marks this item as physically received and ready for allocation (or restores it on undo). */
    public void markAvailable() {
        this.status = ItemStatus.AVAILABLE;
    }

    /** Marks this item as given away to fulfill a beneficiary need. */
    public void markGivenAway() {
        this.status = ItemStatus.GIVEN_AWAY;
    }

    public String getSummary() {
        String base = foodType != null ? foodType.getLabel() : "Food";
        String note = (description != null && !description.isBlank()) ? " — " + description : "";
        return base + note + (isPerishable() ? " [Refrigerated]" : "");
    }

    public Long getId() {
        return id;
    }

    public FoodDonation getDonation() {
        return donation;
    }

    public void setDonation(FoodDonation donation) {
        this.donation = donation;
    }

    public FoodType getFoodType() {
        return foodType;
    }

    public void setFoodType(FoodType foodType) {
        this.foodType = foodType;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public ItemStatus getStatus() {
        return status;
    }

    public void setStatus(ItemStatus status) {
        this.status = status;
    }

    @Override
    public String toString() {
        return (id != null ? "#" + id + " " : "") + getSummary();
    }
}
