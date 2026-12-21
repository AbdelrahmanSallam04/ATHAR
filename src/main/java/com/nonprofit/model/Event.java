package com.nonprofit.model;

import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.pattern.observer.IEventObserver;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * Subject of the Observer pattern and product of the Factory Method (UML: Event).
 *
 * Concrete events are created by an EventCreator (Fundraiser / Workshop / OutreachProgram
 * creators), which then fills in the shared details through {@link #setDetails}.
 * Saved in the "event" table; each subclass adds its own table (JOINED inheritance).
 * Still to come from the diagram: the State pattern fields and methods, tickets, tasks
 * and applications.
 *
 * Observers:
 *  - attendees and acceptedVolunteers: Users, notified about this event only
 *  - postObservers: the AnnouncementPostObserver, which announces to every user
 * Each User observer then uses its communication strategy (Email / SMS / Social media).
 */
@Entity
@Table(name = "event")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "event_id")
    protected Long eventId;

    @Column(name = "name", nullable = false)
    protected String name;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "event_date", nullable = false)
    protected Date date;

    @Column(name = "location", nullable = false)
    protected String location;

    @Column(name = "capacity", nullable = false)
    protected int capacity;

    /**
     * Simple status until the State pattern is added. Stored as plain text (not a MySQL
     * ENUM column) so new statuses can be added later without changing the table.
     */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 20)
    protected EventStatus status = EventStatus.DRAFT;

    // ---------- Observer (subject side) ----------
    // Not saved to the database: rebuild them when an event is loaded
    // (ticket holders -> addAttendee, accepted applications -> addAcceptedVolunteer).
    @Transient
    private final List<IEventObserver> acceptedVolunteers = new ArrayList<>();
    @Transient
    private final List<IEventObserver> attendees = new ArrayList<>();
    @Transient
    private IEventObserver postObservers;

    protected Event() {
    }

    /**
     * Fills in the details every event shares. Called by EventCreator.planEvent()
     * (Factory Method) right after the concrete event is created.
     */
    public void setDetails(String name, Date date, String location, int capacity) {
        this.name = name;
        this.date = date;
        this.location = location;
        this.capacity = capacity;
    }

    public void addAcceptedVolunteer(IEventObserver observer) {
        if (observer != null && !acceptedVolunteers.contains(observer)) {
            acceptedVolunteers.add(observer);
        }
    }

    public void addAttendee(IEventObserver observer) {
        if (observer != null && !attendees.contains(observer)) {
            attendees.add(observer);
        }
    }

    /** Sets the post observer (the announcer attached by EventService.createEvent). */
    public void setPostObservers(IEventObserver observer) {
        this.postObservers = observer;
    }

    /** Stops notifying this observer, e.g. when a registration is cancelled. */
    public void removeObserver(IEventObserver observer) {
        attendees.remove(observer);
        acceptedVolunteers.remove(observer);
        if (postObservers == observer) {
            postObservers = null;
        }
    }

    /** Tells everyone registered for this event, e.g. "Starts in one hour". */
    public void notifyAttendees(String message) {
        for (IEventObserver observer : new ArrayList<>(attendees)) {
            observer.update(this, message);
        }
    }

    /** Tells the volunteers accepted for this event. */
    public void notifyAcceptedVolunteers(String message) {
        for (IEventObserver observer : new ArrayList<>(acceptedVolunteers)) {
            observer.update(this, message);
        }
    }

    /** Public announcement to every user, e.g. when the event is published. */
    public void notifyPostObservers(String message) {
        if (postObservers != null) {
            postObservers.update(this, message);
        }
    }

    /** Display name of the event type, e.g. "Workshop". */
    public abstract String getTypeLabel();

    /** One line with the type-specific details, e.g. the instructor of a workshop. */
    public abstract String getDetails();

    // ---------- Getters / setters ----------

    public Long getEventId() {
        return eventId;
    }

    public EventStatus getStatus() {
        return status;
    }

    public void setStatus(EventStatus status) {
        this.status = status;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Date getDate() {
        return date;
    }

    public void setDate(Date date) {
        this.date = date;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        this.capacity = capacity;
    }

    public List<IEventObserver> getAttendees() {
        return Collections.unmodifiableList(attendees);
    }

    public List<IEventObserver> getAcceptedVolunteers() {
        return Collections.unmodifiableList(acceptedVolunteers);
    }

    public IEventObserver getPostObservers() {
        return postObservers;
    }
}
