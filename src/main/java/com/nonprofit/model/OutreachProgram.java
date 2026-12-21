package com.nonprofit.model;

import jakarta.persistence.*;

/**
 * Outreach program event (UML: OutreachProgram extends Event): field work in a target area.
 * Product of the Factory Method: created by OutreachProgramCreator.
 */
@Entity
@Table(name = "outreach_program")
public class OutreachProgram extends Event {

    @Column(name = "target_area", nullable = false)
    private String targetArea;

    /** For Hibernate only. */
    protected OutreachProgram() {
    }

    public OutreachProgram(String targetArea) {
        this.targetArea = targetArea;
    }

    @Override
    public String getTypeLabel() {
        return "Outreach program";
    }

    @Override
    public String getDetails() {
        return "Target area: " + targetArea;
    }

    public String getTargetArea() {
        return targetArea;
    }

    public void setTargetArea(String targetArea) {
        this.targetArea = targetArea;
    }
}
