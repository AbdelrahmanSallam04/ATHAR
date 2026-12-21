package com.nonprofit.model.enums;

/**
 * Standardized clothing categories for {@link ClothingItem}.
 */
public enum ClothingCategory {
    SHOES("Shoes"),
    PANTS("Pants"),
    T_SHIRT("T-Shirt"),
    SHIRT("Shirt"),
    HOODIE("Hoodie"),
    JACKET("Jacket"),
    SHORTS("Shorts");

    private final String displayName;

    ClothingCategory(String displayName) {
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
