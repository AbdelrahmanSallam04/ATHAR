package com.nonprofit.model.enums;

/**
 * Standardized food item types with built-in standard package/unit sizes and perishability.
 * Each {@link FoodItem} row represents one standard unit of a {@link FoodType}.
 */
public enum FoodType {
    OIL("Oil", "1 L bottle", false),
    MILK("Milk", "1 L carton", true),
    EGGS("Eggs", "Pack of 10", true),
    BUTTER("Butter", "250 g cube", true),
    PASTA("Pasta", "500 g pack", false),
    RICE("Rice", "3 kg bag", false),
    CHICKEN("Chicken", "1 kg", true),
    MEAT("Meat", "1 kg", true);

    private final String displayName;
    private final String standardUnit;
    private final boolean perishable;

    FoodType(String displayName, String standardUnit, boolean perishable) {
        this.displayName = displayName;
        this.standardUnit = standardUnit;
        this.perishable = perishable;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getStandardUnit() {
        return standardUnit;
    }

    public boolean isPerishable() {
        return perishable;
    }

    public String getLabel() {
        return displayName + " (" + standardUnit + ")";
    }

    @Override
    public String toString() {
        return getLabel();
    }
}
