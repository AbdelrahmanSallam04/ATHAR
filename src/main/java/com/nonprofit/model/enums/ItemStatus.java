package com.nonprofit.model.enums;

/**
 * Lifecycle status of an individual donated {@link FoodItem} or {@link ClothingItem}.
 * - STILL_PENDING: donated online, waiting for physical drop-off or courier pickup.
 * - AVAILABLE: physically received by the organization and ready to allocate to a beneficiary.
 * - GIVEN_AWAY: allocated to a beneficiary via a {@link Resource}.
 */
public enum ItemStatus {
    STILL_PENDING("Still Pending"),
    AVAILABLE("Available"),
    GIVEN_AWAY("Given Away");

    private final String displayName;

    ItemStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
