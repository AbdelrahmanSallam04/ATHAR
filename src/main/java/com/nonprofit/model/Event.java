package com.nonprofit.model;

import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.pattern.observer.IEventObserver;
import com.nonprofit.pattern.observer.IEventSubject;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * Concrete subject of the Observer pattern (UML: Event implements IEventSubject) and
 * product of the Factory Method.
 *
 * Concrete events are created by an EventCreator (Fundraiser / Workshop / OutreachProgram
 * creators), which then fills in the shared details through {@link #setDetails}.
 * Saved in the "event" table; each subclass adds its own table (JOINED inheritance).
 *
 * Tickets: the event type decides which ticket it issues through {@link #createTicket(User)}
 * (Fundraiser: DonorTicket, Workshop: BeneficiaryTicket, OutreachProgram: none). Only tickets
 * that count toward capacity (not volunteer tickets) can make the event full; once it is full,
 * people wait in the waiting list.
 *
 * Volunteering: volunteers' applications, the event's tasks and the certificates awarded for
 * it are saved in their own tables and loaded with the event. These collections are read-only
 * here: each item is saved on its own (EventService / VolunteeringRepository), so saving an
 * event never overwrites applications that other users sent in the meantime.
 * Still to come from the diagram: the State pattern fields and methods.
 *
 * Observers (not saved; rebuilt when events are loaded):
 *  - attendees: users holding a ticket for this event
 *  - acceptedVolunteers: volunteers whose application was approved
 *  - postObservers: announcers (AnnouncementPostObserver) that post to an audience
 * Each User observer then receives the message through its communication strategy
 * (Email / SMS / Social media).
 */
@Entity
@Table(name = "event")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Event implements IEventSubject {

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

    /** Every ticket issued for this event (UML: Event *-- Ticket). Saved one by one. */
    @OneToMany(mappedBy = "event")
    private List<Ticket> tickets = new ArrayList<>();

    /** People waiting for a place while the event is full, first come first served. */
    @ManyToMany
    @JoinTable(name = "event_waiting_list",
            joinColumns = @JoinColumn(name = "event_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    @OrderColumn(name = "position")
    private List<User> waitingList = new ArrayList<>();

    // ---------- Volunteering (saved one by one, loaded with the event) ----------

    @OneToMany(mappedBy = "event")
    private List<VolunteerApplication> applications = new ArrayList<>();

    @OneToMany(mappedBy = "event")
    private List<Task> tasks = new ArrayList<>();

    /** Certificates awarded for this event (UML: Certificate --> Event). */
    @OneToMany(mappedBy = "event")
    private List<Certificate> certificates = new ArrayList<>();

    // ---------- Observer (subject side) ----------
    // Not saved to the database: rebuilt when events are loaded
    // (ticket holders -> addAttendee, approved applications -> addAcceptedVolunteer).
    @Transient
    private final List<IEventObserver> acceptedVolunteers = new ArrayList<>();
    @Transient
    private final List<IEventObserver> attendees = new ArrayList<>();
    @Transient
    private final List<IEventObserver> postObservers = new ArrayList<>();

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

    // ---------- Tickets ----------

    /**
     * Factory method: issues this event type's ticket for the user, without adding it.
     *
     * @throws IllegalArgumentException if this kind of user cannot register for this event type
     */
    public abstract Ticket createTicket(User user);

    /** True when the attendee tickets (volunteer tickets excluded) fill the capacity. */
    public boolean isFull() {
        return getAttendeeCount() >= capacity;
    }

    /** Number of tickets that take a place (volunteer tickets are not counted). */
    public int getAttendeeCount() {
        return (int) tickets.stream().filter(Ticket::countsTowardCapacity).count();
    }

    public int getPlacesLeft() {
        return Math.max(0, capacity - getAttendeeCount());
    }

    public void addTicket(Ticket ticket) {
        if (ticket != null && !tickets.contains(ticket)) {
            ticket.setEvent(this);
            tickets.add(ticket);
        }
    }

    public void removeTicket(Ticket ticket) {
        tickets.remove(ticket);
    }

    /** The user's ticket for this event, or null if they have none. */
    public Ticket findTicketOf(User user) {
        if (user == null || user.getId() == null) {
            return null;
        }
        for (Ticket ticket : tickets) {
            User holder = ticket.getHolder();
            if (holder != null && user.getId().equals(holder.getId())) {
                return ticket;
            }
        }
        return null;
    }

    public void addToWaitingList(User user) {
        if (user != null && !isWaiting(user)) {
            waitingList.add(user);
        }
    }

    /** Removes and returns the first person waiting, or null if nobody is waiting. */
    public User pollWaitingList() {
        return waitingList.isEmpty() ? null : waitingList.remove(0);
    }

    public boolean isWaiting(User user) {
        return user != null && user.getId() != null
                && waitingList.stream().anyMatch(u -> user.getId().equals(u.getId()));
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
            task.setEvent(this);
            tasks.add(task);
        }
    }

    public List<Task> getTasks() {
        return Collections.unmodifiableList(tasks);
    }

    /** Called by IssueCertificateCommand (through Volunteer.addCertificate). */
    public void addCertificate(Certificate certificate) {
        if (certificate != null && !certificates.contains(certificate)) {
            certificates.add(certificate);
        }
    }

    /** Used when a certificate is withdrawn (IssueCertificateCommand.undo). */
    public void removeCertificate(Certificate certificate) {
        certificates.remove(certificate);
    }

    public List<Certificate> getCertificates() {
        return Collections.unmodifiableList(certificates);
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

    public List<Ticket> getTickets() {
        return Collections.unmodifiableList(tickets);
    }

    public List<User> getWaitingList() {
        return Collections.unmodifiableList(waitingList);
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
