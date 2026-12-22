package com.nonprofit.model;

import com.nonprofit.model.enums.EventStatus;
import jakarta.persistence.*;

/**
 * Free ticket marking a volunteer as staff at an event (any event type).
 * Does not take an attendee's place, so it is not counted in the event's capacity.
 *
 * Issued by ApproveApplicationCommand when the volunteer's application is approved. After the
 * event, volunteers who attended log the hours they gave on this ticket.
 */
@Entity
@Table(name = "volunteer_ticket")
public class VolunteerTicket extends Ticket {

    @ManyToOne(optional = false)
    @JoinColumn(name = "volunteer_id", nullable = false)
    private Volunteer volunteer;

    public static final int MAX_HOURS = 24;

    /** Hours the volunteer logged for this event, or null if not logged yet. */
    @Column(name = "hours_logged")
    private Integer hoursLogged;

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

    /** Logs (or corrects) the volunteer's own hours, once the event is completed and they attended. */
    public void logHours(int hours) {
        if (getEvent().getStatus() != EventStatus.COMPLETED) {
            throw new IllegalStateException("You can log your hours once the event is completed.");
        }
        if (!isAttended()) {
            throw new IllegalStateException("You were not marked as attended at this event.");
        }
        if (hours < 1 || hours > MAX_HOURS) {
            throw new IllegalArgumentException("Hours must be between 1 and " + MAX_HOURS + ".");
        }
        hoursLogged = hours;
    }

    public Integer getHoursLogged() {
        return hoursLogged;
    }

    public Volunteer getVolunteer() {
        return volunteer;
    }
}
