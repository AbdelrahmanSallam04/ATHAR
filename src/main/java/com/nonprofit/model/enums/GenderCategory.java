package com.nonprofit.model.enums;

/**
 * Target gender/age categories for {@link ClothingItem}.
 */
public enum GenderCategory {
    MEN("Men"),
    WOMEN("Women"),
    KIDS("Kids"),
    UNISEX("Unisex");

    private final String displayName;

    GenderCategory(String displayName) {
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
