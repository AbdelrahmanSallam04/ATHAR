package com.nonprofit.model;

import com.nonprofit.pattern.observer.IEventObserver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * Subject of the Observer pattern (UML: Event).
 *
 * This class currently holds only the Observer part of the UML Event: the basic fields and
 * the observer lists / notify methods. The Events module adds the rest from the diagram
 * (Factory Method subclasses Fundraiser / Workshop / OutreachProgram, the State pattern
 * fields and methods, tickets, tasks, applications, and the database mapping).
 *
 * Observers:
 *  - attendees and acceptedVolunteers: Users, notified about this event only
 *  - postObservers: the AnnouncementPostObserver, which announces to every user
 * Each User observer then uses its communication strategy (Email / SMS / Social media).
 */
public abstract class Event {

    protected String name;
    protected Date date;
    protected String location;
    protected int capacity;

    // ---------- Observer (subject side) ----------
    // Not saved to the database: rebuild them when an event is loaded
    // (ticket holders -> addAttendee, accepted applications -> addAcceptedVolunteer).
    private final List<IEventObserver> acceptedVolunteers = new ArrayList<>();
    private final List<IEventObserver> attendees = new ArrayList<>();
    private IEventObserver postObservers;

    protected Event() {
    }

    protected Event(String name, Date date, String location, int capacity) {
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

    /** Sets the post observer (the announcer attached by EventFacade.createEvent). */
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
