package com.nonprofit.model;

import com.nonprofit.model.enums.ClothingSize;
import com.nonprofit.model.enums.GenderCategory;
import com.nonprofit.model.enums.ItemStatus;
import com.nonprofit.pattern.template.donation.ClothesDonation;
import jakarta.persistence.*;

/**
 * Represents a single clothing item donated to the organization.
 * Pure donation item entity: stores no reference to any Need.
 * Lifecycle: STILL_PENDING -> AVAILABLE -> GIVEN_AWAY.
 */
@Entity
@Table(name = "clothing_item")
public class ClothingItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "item_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "donation_id", nullable = false)
    private ClothesDonation donation;

    @ManyToOne(optional = false)
    @JoinColumn(name = "clothing_type", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private ClothingCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender_category", nullable = false)
    private GenderCategory gender = GenderCategory.UNISEX;

    @Enumerated(EnumType.STRING)
    @Column(name = "size", nullable = false)
    private ClothingSize size = ClothingSize.M;

    @Column(name = "description")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_status", nullable = false)
    private ItemStatus status = ItemStatus.STILL_PENDING;

    public ClothingItem() {
    }

    public ClothingItem(ClothingCategory category, GenderCategory gender, ClothingSize size, String description) {
        this.category = category;
        this.gender = gender != null ? gender : GenderCategory.UNISEX;
        this.size = size != null ? size : ClothingSize.M;
        this.description = description != null ? description.trim() : "";
        this.status = ItemStatus.STILL_PENDING;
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
        String cat = category != null ? category.getDisplayName() : "Clothing";
        String gen = gender != null ? gender.getDisplayName() : "Unisex";
        String sz = size != null ? size.getDisplayName() : "M";
        String note = (description != null && !description.isBlank()) ? " — " + description : "";
        return cat + " (" + gen + ", Size " + sz + ")" + note;
    }

    public Long getId() {
        return id;
    }

    public ClothesDonation getDonation() {
        return donation;
    }

    public void setDonation(ClothesDonation donation) {
        this.donation = donation;
    }

    public ClothingCategory getCategory() {
        return category;
    }

    public void setCategory(ClothingCategory category) {
        this.category = category;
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
