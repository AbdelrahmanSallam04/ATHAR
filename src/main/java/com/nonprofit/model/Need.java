package com.nonprofit.model;

import com.nonprofit.model.enums.NeedCategory;
import com.nonprofit.model.enums.NeedStatus;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Abstract base entity for beneficiary needs using JOINED inheritance,
 * mirroring {@code Donation} -> {@code MoneyDonation}, {@code FoodDonation}, {@code ClothesDonation}.
 * Each concrete subclass ({@link FinancialNeed}, {@link FoodNeed}, {@link ClothingNeed})
 * holds only the fields relevant to its type and directly stores what was given to fulfill it.
 */
@Entity
@Table(name = "needs")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Need {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "need_id")
    protected Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "beneficiary_id", nullable = false)
    protected Beneficiary beneficiary;

    @Column(name = "description")
    protected String description = "";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    protected NeedStatus status = NeedStatus.PENDING;

    @Column(name = "requested_at", nullable = false)
    protected LocalDateTime requestedAt = LocalDateTime.now();

    @Column(name = "fulfilled_at")
    protected LocalDateTime fulfilledAt;

    protected Need() {
    }

    protected Need(String description) {
        this.description = description != null ? description.trim() : "";
        this.status = NeedStatus.PENDING;
        this.requestedAt = LocalDateTime.now();
    }

    /** Marks this need as approved (open and ready for fulfillment). */
    public void approve() {
        this.status = NeedStatus.APPROVED;
    }

    /** Marks this need as rejected. */
    public void reject() {
        this.status = NeedStatus.REJECTED;
    }

    public boolean isCovered() {
        return status == NeedStatus.COVERED;
    }

    /** Clears whatever was allocated to this need and reverts COVERED -> APPROVED. */
    public abstract void clearFulfillment();

    /** Returns the strict category of this need subclass. */
    public abstract NeedCategory getCategory();

    /** One-line description of what was requested. */
    public abstract String getSummary();

    /** One-line description of what was actually given to fulfill this need (or "—" if not yet covered). */
    public abstract String getFulfillmentSummary();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Beneficiary getBeneficiary() {
        return beneficiary;
    }

    public void setBeneficiary(Beneficiary beneficiary) {
        this.beneficiary = beneficiary;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description != null ? description.trim() : "";
    }

    public NeedStatus getStatus() {
        return status;
    }

    public void setStatus(NeedStatus status) {
        this.status = status;
    }

    public LocalDateTime getRequestedAt() {
        return requestedAt;
    }

    public void setRequestedAt(LocalDateTime requestedAt) {
        this.requestedAt = requestedAt;
    }

    public LocalDateTime getFulfilledAt() {
        return fulfilledAt;
    }

    public void setFulfilledAt(LocalDateTime fulfilledAt) {
        this.fulfilledAt = fulfilledAt;
    }

    @Override
    public String toString() {
        return getCategory().getDisplayName() + ": " + getSummary() + " [" + status + "]";
    }
}
