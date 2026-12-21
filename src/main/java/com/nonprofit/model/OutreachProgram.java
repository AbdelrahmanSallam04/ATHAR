package com.nonprofit.model;

import java.util.Date;

/**
 * Outreach program event (UML: OutreachProgram extends Event): field work in a target area.
 */
public class OutreachProgram extends Event {

    private String targetArea;

    public OutreachProgram(String name, Date date, String location, int capacity, String targetArea) {
        super(name, date, location, capacity);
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
