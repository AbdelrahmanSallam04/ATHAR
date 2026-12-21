package com.nonprofit.model.enums;

/**
 * Strict categories of beneficiary needs, matching the three supported donation types.
 */
public enum NeedCategory {
    FINANCIAL("Financial"),
    FOOD("Food"),
    CLOTHING("Clothing");

    private final String displayName;

    NeedCategory(String displayName) {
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
