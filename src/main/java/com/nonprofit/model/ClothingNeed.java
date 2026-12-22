package com.nonprofit.model;

import com.nonprofit.model.enums.ClothingSize;
import com.nonprofit.model.enums.GenderCategory;
import com.nonprofit.model.enums.NeedCategory;
import com.nonprofit.model.enums.NeedStatus;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Concrete Need subclass for clothing assistance.
 * Holds only clothing-specific fields and directly stores the {@link ClothingItem}s given to satisfy it
 * via a join table ({@code clothing_need_items}), keeping {@code clothing_item} completely free of need FKs.
 */
@Entity
@Table(name = "clothing_needs")
public class ClothingNeed extends Need {

    @ManyToOne(optional = false)
    @JoinColumn(name = "clothing_category", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private ClothingCategory clothingCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender_category", nullable = false)
    private GenderCategory gender = GenderCategory.UNISEX;

    @Enumerated(EnumType.STRING)
    @Column(name = "clothing_size", nullable = false)
    private ClothingSize size = ClothingSize.M;

    @Column(name = "requested_units", nullable = false)
    private int requestedUnits = 1;

    @OneToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "clothing_need_items",
            joinColumns = @JoinColumn(name = "need_id"),
            inverseJoinColumns = @JoinColumn(name = "item_id")
    )
    private List<ClothingItem> allocatedItems = new ArrayList<>();

    public ClothingNeed() {
    }

    public ClothingNeed(ClothingCategory clothingCategory, GenderCategory gender,
                        ClothingSize size, int requestedUnits, String description) {
        super(description);
        this.clothingCategory = clothingCategory;
        this.gender = gender != null ? gender : GenderCategory.UNISEX;
        this.size = size != null ? size : ClothingSize.M;
        this.requestedUnits = requestedUnits;
    }

    /** Assigns the given ClothingItems to this need and marks it COVERED. */
    public void markFulfilled(List<ClothingItem> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("At least one clothing item is required to fulfill a clothing need.");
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
        return NeedCategory.CLOTHING;
    }

    @Override
    public String getSummary() {
        String cat = clothingCategory != null ? clothingCategory.getDisplayName() : "Clothing";
        String gen = gender != null ? gender.getDisplayName() : "Unisex";
        String sz = size != null ? size.getDisplayName() : "M";
        String note = (description != null && !description.isBlank()) ? " — " + description : "";
        return requestedUnits + "x " + cat + " (" + gen + ", Size " + sz + ")" + note;
    }

    @Override
    public String getFulfillmentSummary() {
        if (allocatedItems == null || allocatedItems.isEmpty()) {
            return "—";
        }
        return allocatedItems.size() + " item(s): "
                + allocatedItems.stream().map(ClothingItem::getSummary).collect(Collectors.joining("; "));
    }

    public ClothingCategory getClothingCategory() {
        return clothingCategory;
    }

    public void setClothingCategory(ClothingCategory clothingCategory) {
        this.clothingCategory = clothingCategory;
    }

    public GenderCategory getGender() {
        return gender;
    }

    public void setGender(GenderCategory gender) {
        this.gender = gender;
    }

    public ClothingSize getSize() {
        return size;
    }

    public void setSize(ClothingSize size) {
        this.size = size;
    }

    public int getRequestedUnits() {
        return requestedUnits;
    }

    public void setRequestedUnits(int requestedUnits) {
        this.requestedUnits = requestedUnits;
    }

    public List<ClothingItem> getAllocatedItems() {
        return allocatedItems;
    }

    public void setAllocatedItems(List<ClothingItem> allocatedItems) {
        this.allocatedItems = allocatedItems != null ? allocatedItems : new ArrayList<>();
    }
}
