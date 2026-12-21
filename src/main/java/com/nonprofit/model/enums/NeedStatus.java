package com.nonprofit.model.enums;

/**
 * Lifecycle status of a beneficiary's {@link Need} in the two-step workflow:
 * PENDING -> APPROVED (or REJECTED) -> COVERED (once a Resource is allocated).
 */
public enum NeedStatus {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    COVERED("Covered");

    private final String displayName;

    NeedStatus(String displayName) {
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
