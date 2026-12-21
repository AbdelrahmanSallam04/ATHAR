package com.nonprofit.pattern.template.donation;

import com.nonprofit.model.Address;
import com.nonprofit.model.enums.DonationStatus;
import com.nonprofit.model.Donor;
import com.nonprofit.model.enums.FulfillmentMethod;
import com.nonprofit.model.Receipt;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Abstract class of the Template Method pattern.
 * {@link #processDonation()} is the template method: it fixes the order of the
 * steps every donation goes through, while subclasses (Money, Food, Clothes)
 * fill in the steps that differ.
 */
@Entity
@Table(name = "donation")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Donation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "donation_id")
    protected Long donationId;

    @ManyToOne(cascade = CascadeType.PERSIST, optional = false)
    @JoinColumn(name = "donor_id", nullable = false)
    protected Donor donor;

    @Column(name = "donated_at", nullable = false)
    protected LocalDateTime donatedAt = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    protected DonationStatus status = DonationStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "fulfillment_method")
    protected FulfillmentMethod fulfillmentMethod = FulfillmentMethod.OFFICE_DROPOFF;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "address_id")
    protected Address pickupAddress;

    /** Message set by {@link #reject(String)} when {@link #validate()} fails. */
    @Transient
    private String validationError;

    protected Donation() {
    }

    // =====================================================================
    //  Template method
    // =====================================================================

    /**
     * The template method. Final so subclasses cannot change the order of the steps.
     *
     * @throws IllegalStateException if the donation is invalid
     * @throws com.nonprofit.pattern.factory.payment.PaymentException if a money payment is rejected
     */
    public final Receipt processDonation() {
        if (donor == null) {
            throw new IllegalStateException("Donation must have an associated donor.");
        }
        validationError = null;
        if (!validate()) {
            throw new IllegalStateException(validationError != null ? validationError : "Donation is invalid.");
        }
        collect();
        if (requiresFulfillment()) {
            arrangeFulfillment();
        }
        updateStatus();
        return buildReceipt();
    }

    // =====================================================================
    //  Steps
    // =====================================================================

    /** Checks the donation's own data. Use {@link #reject(String)} to fail with a message. */
    protected abstract boolean validate();

    /** Takes in the donation: charges the payment, or registers the items. */
    protected abstract void collect();

    /** Hook: whether the donation must be physically delivered. In-kind donations do; money does not. */
    protected boolean requiresFulfillment() {
        return true;
    }

    /** Default step: a courier pickup needs a valid address; an office drop-off needs nothing. */
    protected void arrangeFulfillment() {
        if (fulfillmentMethod == FulfillmentMethod.COURIER_PICKUP
                && (pickupAddress == null || !pickupAddress.isValid())) {
            throw new IllegalStateException("Valid pickup address is required.");
        }
    }

    /** Default step: received at once if nothing must be delivered, otherwise waiting for pickup or drop-off. */
    protected void updateStatus() {
        if (!requiresFulfillment()) {
            status = DonationStatus.RECEIVED;
        } else if (fulfillmentMethod == FulfillmentMethod.COURIER_PICKUP) {
            status = DonationStatus.PENDING;
        } else {
            status = DonationStatus.AWAITING_DROPOFF;
        }
    }

    /** Builds the receipt shown to the donor. */
    protected abstract Receipt buildReceipt();

    /** For use in {@link #validate()}: records why the donation is invalid and returns false. */
    protected final boolean reject(String message) {
        validationError = message;
        return false;
    }

    /** Receipt "method" text for in-kind donations, e.g. "Courier Pickup". */
    protected String getFulfillmentTitle() {
        return fulfillmentMethod == FulfillmentMethod.COURIER_PICKUP ? "Courier Pickup" : "Office Drop-off";
    }

    // ----- Self-description used by lists such as the profile's donation history -----

    /** Short type name, e.g. "Money", "Food", "Clothes". */
    public abstract String getTypeLabel();

    /** One-line summary of what was donated, e.g. "EGP 500.00" or "12 units: Rice, Oil". */
    public abstract String getSummary();

    /** How the donation is delivered or paid. Money donations override this with the payment method. */
    public String getMethodLabel() {
        return fulfillmentMethod != null ? fulfillmentMethod.getDisplayName() : "â€”";
    }

    /** Money value of the donation; 0 for in-kind donations. */
    public double getMonetaryValue() {
        return 0;
    }

    /** Number of physical items; 0 for money donations. */
    public int getItemCount() {
        return 0;
    }

    public Long getDonationId() {
        return donationId;
    }

    public Donor getDonor() {
        return donor;
    }

    public void setDonor(Donor donor) {
        this.donor = donor;
    }

    public LocalDateTime getDonatedAt() {
        return donatedAt;
    }

    public DonationStatus getStatus() {
        return status;
    }

    public void setStatus(DonationStatus status) {
        this.status = status;
    }

    public FulfillmentMethod getFulfillmentMethod() {
        return fulfillmentMethod;
    }

    public void setFulfillmentMethod(FulfillmentMethod fulfillmentMethod) {
        this.fulfillmentMethod = fulfillmentMethod;
    }

    public Address getPickupAddress() {
        return pickupAddress;
    }

    public void setPickupAddress(Address pickupAddress) {
        this.pickupAddress = pickupAddress;
    }
}
