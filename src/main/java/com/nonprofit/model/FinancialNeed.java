package com.nonprofit.model;

import com.nonprofit.model.enums.NeedCategory;
import com.nonprofit.model.enums.NeedStatus;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Concrete Need subclass for financial assistance (in EGP),
 * fulfilled directly from {@link OrganizationFund}.
 */
@Entity
@Table(name = "financial_needs")
public class FinancialNeed extends Need {

    @Column(name = "requested_amount", nullable = false)
    private double requestedAmount;

    @Column(name = "allocated_amount")
    private Double allocatedAmount;

    public FinancialNeed() {
    }

    public FinancialNeed(double requestedAmount, String description) {
        super(description);
        this.requestedAmount = requestedAmount;
    }

    /** Records the disbursed EGP amount and marks this need COVERED. */
    public void markFulfilled(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Allocated amount must be greater than 0.");
        }
        this.allocatedAmount = amount;
        this.status = NeedStatus.COVERED;
        this.fulfilledAt = LocalDateTime.now();
    }

    @Override
    public void clearFulfillment() {
        this.allocatedAmount = null;
        this.fulfilledAt = null;
        if (this.status == NeedStatus.COVERED) {
            this.status = NeedStatus.APPROVED;
        }
    }

    @Override
    public NeedCategory getCategory() {
        return NeedCategory.FINANCIAL;
    }

    @Override
    public String getSummary() {
        String note = (description != null && !description.isBlank()) ? " — " + description : "";
        return String.format("EGP %,.2f", requestedAmount) + note;
    }

    @Override
    public String getFulfillmentSummary() {
        if (allocatedAmount == null) {
            return "—";
        }
        return String.format("EGP %,.2f disbursed", allocatedAmount);
    }

    public double getRequestedAmount() {
        return requestedAmount;
    }

    public void setRequestedAmount(double requestedAmount) {
        this.requestedAmount = requestedAmount;
    }

    public Double getAllocatedAmount() {
        return allocatedAmount;
    }

    public void setAllocatedAmount(Double allocatedAmount) {
        this.allocatedAmount = allocatedAmount;
    }
}
