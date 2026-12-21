package com.nonprofit.model;

import com.nonprofit.pattern.observer.IEventObserver;
import com.nonprofit.pattern.observer.IEventSubject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * Concrete subject of the Observer pattern (UML: Event implements IEventSubject).
 *
 * This class holds the Observer part of the UML Event (the observer lists and notify
 * methods) and the volunteer applications used by the Command pattern. The Events module
 * adds the rest from the diagram (State pattern fields and methods, tickets, tasks,
 * waiting list and the database mapping).
 *
 * Observers:
 *  - attendees: users registered for this event
 *  - acceptedVolunteers: volunteers whose application was approved
 *  - postObservers: announcers (AnnouncementPostObserver) that post to an audience
 * Each User observer then receives the message through its communication strategy
 * (Email / SMS / Social media).
 */
public abstract class Event implements IEventSubject {

    protected String name;
    protected Date date;
    protected String location;
    protected int capacity;

    // ---------- Observer (subject side) ----------
    // Not saved to the database: rebuild them when an event is loaded
    // (ticket holders -> addAttendee, approved applications -> addAcceptedVolunteer).
    private final List<IEventObserver> acceptedVolunteers = new ArrayList<>();
    private final List<IEventObserver> attendees = new ArrayList<>();
    private final List<IEventObserver> postObservers = new ArrayList<>();

    // ---------- Volunteering ----------
    private final List<VolunteerApplication> applications = new ArrayList<>();
    private final List<Task> tasks = new ArrayList<>();

    protected Event() {
    }

    protected Event(String name, Date date, String location, int capacity) {
        setDetails(name, date, location, capacity);
    }

    public void setDetails(String name, Date date, String location, int capacity) {
        this.name = name;
        this.date = date;
        this.location = location;
        this.capacity = capacity;
    }

    // ---------- IEventSubject ----------

    @Override
    public void addAttendee(IEventObserver observer) {
        addOnce(attendees, observer);
    }

    @Override
    public void addAcceptedVolunteer(IEventObserver observer) {
        addOnce(acceptedVolunteers, observer);
    }

    /** Adds an announcer, e.g. the AnnouncementPostObserver attached when the event is created. */
    @Override
    public void addPostObserver(IEventObserver observer) {
        addOnce(postObservers, observer);
    }

    @Override
    public void removeObserver(IEventObserver observer) {
        attendees.remove(observer);
        acceptedVolunteers.remove(observer);
        postObservers.remove(observer);
    }

    /** Tells everyone registered for this event, e.g. "Starts in one hour". */
    @Override
    public void notifyAttendees(String message) {
        notifyEach(attendees, message);
    }

    /** Tells the volunteers accepted for this event, e.g. "Please arrive at 9:00". */
    @Override
    public void notifyAcceptedVolunteers(String message) {
        notifyEach(acceptedVolunteers, message);
    }

    /** Public announcement through the announcers, e.g. when the event is published. */
    @Override
    public void notifyPostObservers(String message) {
        notifyEach(postObservers, message);
    }

    /**
     * Notifies every observer of every group, e.g. when the event is cancelled.
     * An observer that is in two groups (attendee and accepted volunteer) is told once.
     */
    @Override
    public void notifyAll(String message) {
        List<IEventObserver> everyone = new ArrayList<>();
        for (List<IEventObserver> group : List.of(attendees, acceptedVolunteers, postObservers)) {
            for (IEventObserver observer : group) {
                if (!everyone.contains(observer)) {
                    everyone.add(observer);
                }
            }
        }
        notifyEach(everyone, message);
    }

    private static void addOnce(List<IEventObserver> group, IEventObserver observer) {
        if (observer != null && !group.contains(observer)) {
            group.add(observer);
        }
    }

    /** Loops over a copy, so an observer may remove itself while being notified. */
    private void notifyEach(List<IEventObserver> group, String message) {
        for (IEventObserver observer : new ArrayList<>(group)) {
            observer.update(this, message);
        }
    }

    // ---------- Volunteering ----------

    /** Called by Volunteer.applyForEvent(). */
    public void addApplication(VolunteerApplication application) {
        if (application != null && !applications.contains(application)) {
            applications.add(application);
        }
    }

    public List<VolunteerApplication> getApplications() {
        return Collections.unmodifiableList(applications);
    }

    /** Adds a job to be done at this event; volunteers are then assigned to it. */
    public void addTask(Task task) {
        if (task != null && !tasks.contains(task)) {
            tasks.add(task);
        }
    }

    public List<Task> getTasks() {
        return Collections.unmodifiableList(tasks);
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

    // Read-only views: observers are added and removed only through the methods above
    public List<IEventObserver> getAttendees() {
        return Collections.unmodifiableList(attendees);
    }

    public List<IEventObserver> getAcceptedVolunteers() {
        return Collections.unmodifiableList(acceptedVolunteers);
    }

    public List<IEventObserver> getPostObservers() {
        return Collections.unmodifiableList(postObservers);
    }
}
