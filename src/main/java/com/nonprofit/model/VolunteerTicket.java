package com.nonprofit.model;

import jakarta.persistence.*;

/**
 * Free ticket marking a volunteer as staff at an event (any event type).
 * Does not take an attendee's place, so it is not counted in the event's capacity.
 *
 * Issued when the volunteer's application is approved. The volunteering module
 * (VolunteerApplication, ApproveApplicationCommand) does not exist yet, so nothing
 * issues these tickets for now; the link to the application is added with that module.
 */
@Entity
@Table(name = "volunteer_ticket")
public class VolunteerTicket extends Ticket {

    @ManyToOne(optional = false)
    @JoinColumn(name = "volunteer_id", nullable = false)
    private Volunteer volunteer;

    /** For Hibernate only. */
    protected VolunteerTicket() {
    }

    public VolunteerTicket(Event event, Volunteer volunteer) {
        super(event);
        this.volunteer = volunteer;
    }

    @Override
    public boolean countsTowardCapacity() {
        return false;
    }

    @Override
    public User getHolder() {
        return volunteer;
    }

    @Override
    public String getTypeLabel() {
        return "Volunteer";
    }

    public Volunteer getVolunteer() {
        return volunteer;
    }
}
