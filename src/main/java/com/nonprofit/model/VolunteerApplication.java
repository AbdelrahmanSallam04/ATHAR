package com.nonprofit.model;

import jakarta.persistence.*;

import java.util.Date;

/**
 * A volunteer's request to help at an event (UML: VolunteerApplication).
 * Created by Volunteer.applyForEvent(); it is the receiver of ApproveApplicationCommand
 * and RejectApplicationCommand, which change its status through updateStatus().
 * The volunteer can withdraw it until the event starts, and apply again (back to PENDING).
 *
 * Saved in the volunteer_application table and loaded with its event.
 */
@Entity
@Table(name = "volunteer_application")
public class VolunteerApplication {

    public static final String PENDING = "PENDING";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";
    public static final String WITHDRAWN = "WITHDRAWN";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "application_id")
    private Long applicationId;

    @Column(name = "status", nullable = false, length = 20)
    private String status = PENDING;

    @ManyToOne(optional = false)
    @JoinColumn(name = "volunteer_id", nullable = false)
    private Volunteer volunteer;

    @ManyToOne(optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "applied_at", nullable = false)
    private Date appliedAt = new Date();

    /** For Hibernate only. */
    protected VolunteerApplication() {
    }

    public VolunteerApplication(Volunteer volunteer, Event event) {
        if (volunteer == null || event == null) {
            throw new IllegalArgumentException("An application needs a volunteer and an event.");
        }
        this.volunteer = volunteer;
        this.event = event;
    }

    public void updateStatus(String status) {
        if (!PENDING.equals(status) && !APPROVED.equals(status)
                && !REJECTED.equals(status) && !WITHDRAWN.equals(status)) {
            throw new IllegalArgumentException("Unknown application status: " + status);
        }
        this.status = status;
    }

    /** Applies again after withdrawing: the manager has to review it again. */
    public void reapply() {
        if (!WITHDRAWN.equals(status)) {
            throw new IllegalStateException("You already applied for this event.");
        }
        status = PENDING;
        appliedAt = new Date();
    }

    public Long getApplicationId() {
        return applicationId;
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
