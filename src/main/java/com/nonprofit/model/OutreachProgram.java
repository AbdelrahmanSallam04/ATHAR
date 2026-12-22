package com.nonprofit.model;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicUpdate;

/**
 * Outreach program event (UML: OutreachProgram extends Event): field work in a target area.
 * Product of the Factory Method: created by OutreachProgramCreator.
 */
@Entity
@DynamicUpdate // editing writes only what changed, never a status or total another user just saved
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

    /** Outreach programs are field work for an area: there is no attendee registration. */
    @Override
    public Ticket createTicket(User user) {
        throw new IllegalArgumentException("Outreach programs have no attendee registration.");
    }

    @Override
    public void copyDetails(Event changes) {
        super.copyDetails(changes);
        targetArea = ((OutreachProgram) changes).targetArea;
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
