package com.nonprofit.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A registration for an event (UML: Ticket), split by who holds it:
 * DonorTicket (Fundraiser, paid), BeneficiaryTicket (Workshop, free) and
 * VolunteerTicket (any event, free, not counted in capacity).
 *
 * The event type decides which ticket it issues (Event.createTicket); the event's
 * state will decide when registration is allowed (State pattern, next step).
 */
@Entity
@Table(name = "ticket")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ticket_id")
    protected Long ticketId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    protected Event event;

    @Column(name = "attended", nullable = false)
    protected boolean attended;

    @Column(name = "issued_at", nullable = false)
    protected LocalDateTime issuedAt = LocalDateTime.now();

    /** For Hibernate only. */
    protected Ticket() {
    }

    protected Ticket(Event event) {
        this.event = event;
    }

    /** Records that the holder came to the event. */
    public void markAttended() {
        attended = true;
    }

    /** Hook: tickets are free unless a subclass says otherwise. */
    public double getPrice() {
        return 0;
    }

    /** Hook: attendee tickets take a place; volunteer tickets override this to false. */
    public boolean countsTowardCapacity() {
        return true;
    }

    /** The user this ticket belongs to (donor, beneficiary or volunteer). */
    public abstract User getHolder();

    /** Shown on the ticket, e.g. "Donor". */
    public abstract String getTypeLabel();

    public Long getTicketId() {
        return ticketId;
    }

    public Event getEvent() {
        return event;
    }

    void setEvent(Event event) {
        this.event = event;
    }

    public boolean isAttended() {
        return attended;
    }

    public LocalDateTime getIssuedAt() {
        return issuedAt;
    }
}
