package com.nonprofit.model;

import jakarta.persistence.*;

/**
 * One entry of the food types list, edited by beneficiary managers on the Food types page.
 * Each {@link FoodItem} row represents one standard unit of a food type.
 * Items and needs save the code, which never changes, so a food type can be renamed freely.
 */
@Entity
@Table(name = "food_type")
public class FoodType {

    @Id
    @Column(name = "code")
    private String code;

    @Column(name = "name", nullable = false, unique = true, length = 60)
    private String displayName;

    @Column(name = "standard_unit", nullable = false, length = 60)
    private String standardUnit;

    @Column(name = "perishable", nullable = false)
    private boolean perishable;

    protected FoodType() {
    }

    public FoodType(String code, String displayName, String standardUnit, boolean perishable) {
        this.code = code;
        setDetails(displayName, standardUnit, perishable);
    }

    public void setDetails(String displayName, String standardUnit, boolean perishable) {
        this.displayName = displayName;
        this.standardUnit = standardUnit;
        this.perishable = perishable;
    }

    public String getCode() {
        return code;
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

    @Override
    public boolean equals(Object other) {
        return other instanceof FoodType type && code.equals(type.getCode());
    }

    @Override
    public int hashCode() {
        return code.hashCode();
    }
}
