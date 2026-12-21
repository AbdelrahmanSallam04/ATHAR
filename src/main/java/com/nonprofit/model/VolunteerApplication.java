package com.nonprofit.model;

import java.util.Date;

/**
 * A volunteer's request to help at an event (UML: VolunteerApplication).
 * Created by Volunteer.applyForEvent(); it is the receiver of ApproveApplicationCommand
 * and RejectApplicationCommand, which change its status through updateStatus().
 *
 * Kept in memory with its event until the Events module saves events to the database.
 */
public class VolunteerApplication {

    public static final String PENDING = "PENDING";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";

    private String status = PENDING;
    private final Volunteer volunteer;
    private final Event event;
    private final Date appliedAt = new Date();

    public VolunteerApplication(Volunteer volunteer, Event event) {
        if (volunteer == null || event == null) {
            throw new IllegalArgumentException("An application needs a volunteer and an event.");
        }
        this.volunteer = volunteer;
        this.event = event;
    }

    public void updateStatus(String status) {
        if (!PENDING.equals(status) && !APPROVED.equals(status) && !REJECTED.equals(status)) {
            throw new IllegalArgumentException("Unknown application status: " + status);
        }
        this.status = status;
    }

    public String getStatus() {
        return status;
    }

    public boolean isPending() {
        return PENDING.equals(status);
    }

    public Volunteer getVolunteer() {
        return volunteer;
    }

    public Event getEvent() {
        return event;
    }

    public Date getAppliedAt() {
        return appliedAt;
    }

    /** True if this application belongs to the user with this id (users are compared by id). */
    public boolean isFrom(Long userId) {
        return userId != null && userId.equals(volunteer.getId());
    }
}
