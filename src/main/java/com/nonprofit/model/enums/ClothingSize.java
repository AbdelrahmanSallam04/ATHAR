package com.nonprofit.model.enums;

/**
 * Standardized clothing sizes for {@link ClothingItem}.
 */
public enum ClothingSize {
    XS("XS"),
    S("S"),
    M("M"),
    L("L"),
    XL("XL"),
    XXL("XXL"),
    KIDS("Kids");

    private final String displayName;

    ClothingSize(String displayName) {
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
