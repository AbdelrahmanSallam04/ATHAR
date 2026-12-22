package com.nonprofit.model;

import jakarta.persistence.*;

/**
 * One entry of the clothing types list, edited by beneficiary managers on the Clothing types page.
 * Items and needs save the code, which never changes, so a clothing type can be renamed freely.
 */
@Entity
@Table(name = "clothing_category")
public class ClothingCategory {

    @Id
    @Column(name = "code")
    private String code;

    @Column(name = "name", nullable = false, unique = true, length = 60)
    private String displayName;

    protected ClothingCategory() {
    }

    public ClothingCategory(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() {
        return code;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ClothingCategory category && code.equals(category.getCode());
    }

    @Override
    public int hashCode() {
        return code.hashCode();
    }
}
