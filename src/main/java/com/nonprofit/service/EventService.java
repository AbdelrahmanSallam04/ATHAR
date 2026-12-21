package com.nonprofit.service;

import com.nonprofit.model.Certificate;
import com.nonprofit.model.Event;
import com.nonprofit.model.EventManager;
import com.nonprofit.model.Fundraiser;
import com.nonprofit.model.Task;
import com.nonprofit.model.Ticket;
import com.nonprofit.model.User;
import com.nonprofit.model.Volunteer;
import com.nonprofit.model.VolunteerApplication;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.pattern.command.ApproveApplicationCommand;
import com.nonprofit.pattern.command.AssignTaskCommand;
import com.nonprofit.pattern.command.IManagerCommand;
import com.nonprofit.pattern.command.IssueCertificateCommand;
import com.nonprofit.pattern.command.RejectApplicationCommand;
import com.nonprofit.pattern.factory.event.EventCreator;
import com.nonprofit.pattern.factory.payment.PaymentCreator;
import com.nonprofit.pattern.observer.AnnouncementPostObserver;
import com.nonprofit.repository.EventRepository;
import com.nonprofit.repository.VolunteeringRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Event use cases: create, publish and cancel events (event manager), apply to volunteer
 * (volunteer), and approve / reject / assign tasks / issue certificates / undo (event manager,
 * Command pattern).
 *
 * Events, their status, volunteer applications, tasks, certificates and tickets are saved in
 * the database ({@link EventRepository}, {@link VolunteeringRepository}). The status is a
 * saved form of the event's current state.
 *
 * State: lifecycle and registration requests (publish, start, complete, cancel, register,
 * cancel a registration, mark attendance) are passed to the event, whose current state does
 * the work or refuses; this class then saves what changed.
 *
 * Factory Method: this class never names a concrete event type. The screen passes an
 * EventCreator (Fundraiser / Workshop / OutreachProgram creator), which builds the event.
 *
 * Command: each manager action runs through the manager's CommandInvoker and is then saved.
 * If saving fails, the command is undone, so the screen and the database never disagree.
 *
 * Observer: observers are not saved, so they are attached again whenever events are loaded:
 * the announcer (AnnouncementPostObserver), ticket holders as attendees and approved
 * volunteers as accepted volunteers. Creating an event announces it to volunteers;
 * publishing announces it to volunteers and donors; cancelling notifies every observer
 * (notifyAll). Managers never receive these.
 */
public class EventService {

    private final EventRepository eventRepository = new EventRepository();
    private final VolunteeringRepository volunteeringRepository = new VolunteeringRepository();

    /**
     * All events from the database, soonest first, with their observers attached and their
     * volunteers' applications, tasks and certificates linked.
     */
    public List<Event> getEvents() {
        List<Event> events = new ArrayList<>(eventRepository.findAll());
        events.sort(Comparator.comparing(Event::getDate));
        for (Event event : events) {
            rebuildLinks(event);
        }
        return events;
    }

    /** Fundraisers accepting donations (open, full or ongoing), soonest first. */
    public List<Fundraiser> getOpenFundraisers() {
        List<Fundraiser> open = new ArrayList<>();
        for (Event event : getEvents()) {
            if (event instanceof Fundraiser fundraiser && fundraiser.isAcceptingDonations()) {
                open.add(fundraiser);
            }
        }
        return open;
    }

    // =====================================================================
    //  Event manager: create / publish / cancel
    // =====================================================================

    /**
     * Creates the event as a draft, attaches the announcer (Observer) and saves it.
     * The creator decides which concrete event is built (Factory Method).
     *
     * @throws IllegalArgumentException if a required field is missing or invalid
     */
    public Event createEvent(EventCreator creator, String name, Date date, String location, int capacity) {
        if (creator == null) {
            throw new IllegalArgumentException("Choose the event type.");
        }
        Event event = creator.planEvent(name, date, location, capacity); // starts in DraftState
        attachAnnouncer(event);
        return eventRepository.save(event);
    }

    /**
     * Automatic announcement right after an event is created: volunteers hear about it
     * first so they can apply to help. Called by the screen straight after createEvent().
     */
    public void announceNewEvent(Event event) {
        event.notifyPostObservers("New " + event.getTypeLabel().toLowerCase()
                + " coming up, and we need volunteers! Apply from the Volunteer page.");
    }

    /** Publishes a draft (DraftState -> OpenState): its announcements now reach volunteers and donors. */
    public void publish(Event event) {
        applyAndSave(event, () -> {
            event.publish();
            return null;
        });
    }

    /** The event begins (Open / Full -> Ongoing): registration closes and attendees are welcomed. */
    public void start(Event event) {
        applyAndSave(event, () -> {
            event.start();
            return null;
        });
    }

    /** The event is over (Ongoing -> Completed): attendees and volunteers are thanked. */
    public void complete(Event event) {
        applyAndSave(event, () -> {
            event.complete();
            return null;
        });
    }

    /**
     * Cancels an event and notifies every observer (notifyAll): the announcer tells the
     * audience that heard about it, and accepted volunteers and attendees are told directly.
     */
    public void cancel(Event event, String reason) {
        String why = required(reason, "Give a reason for the cancellation.");
        applyAndSave(event, () -> {
            event.cancel(why);
            return null;
        });
    }

    // =====================================================================
    //  Registration (tickets): donors for fundraisers, beneficiaries for workshops
    // =====================================================================

    /**
     * Registers the user for the event. Returns their ticket, or null if the event was full
     * and they joined the waiting list.
     *
     * @param paymentCreator how to pay for a paid (fundraiser) ticket; null for free tickets
     */
    public Ticket register(Event event, User user, PaymentCreator paymentCreator) {
        return applyAndSave(event, () -> event.registerUser(user, paymentCreator));
    }

    /** Cancels the ticket's registration; a full event offers the place to the waiting list. */
    public void cancelRegistration(Event event, Ticket ticket) {
        applyAndSave(event, () -> {
            event.cancelRegistration(ticket);
            return null;
        });
    }

    /** Records that the ticket holder came (only while the event is ongoing). */
    public void markAttendance(Event event, Ticket ticket) {
        applyAndSave(event, () -> {
            event.markAttendance(ticket);
            return null;
        });
    }

    /** Leaves the waiting list of the event (no state change: the user simply stops waiting). */
    public void leaveWaitingList(Event event, User user) {
        if (!event.isWaiting(user)) {
            throw new IllegalStateException("You are not on the waiting list for this event.");
        }
        applyAndSave(event, () -> {
            event.removeFromWaitingList(user);
            return null;
        });
    }

    /**
     * True if this kind of user can hold a ticket for this event type. Asks the event's own
     * factory method (createTicket), so the rule lives with the event type, not the screen.
     */
    public boolean canRegister(Event event, User user) {
        try {
            event.createTicket(user);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** What the user would pay for a ticket to this event (0 for free tickets). */
    public double getTicketPrice(Event event, User user) {
        return event.createTicket(user).getPrice();
    }

    /**
     * Runs a State pattern action on the event, then saves what it changed in one transaction:
     * the status, new / removed / attended tickets and the waiting list.
     * If saving fails the error reaches the screen, which reloads the events from the database.
     */
    private <T> T applyAndSave(Event event, Supplier<T> action) {
        List<Ticket> before = new ArrayList<>(event.getTickets());
        Set<Ticket> attendedBefore = Collections.newSetFromMap(new IdentityHashMap<>());
        before.stream().filter(Ticket::isAttended).forEach(attendedBefore::add);

        T result = action.get();

        List<Ticket> after = event.getTickets();
        List<Ticket> issued = after.stream().filter(t -> !containsSame(before, t)).toList();
        List<Ticket> cancelled = before.stream().filter(t -> !containsSame(after, t)).toList();
        List<Ticket> attended = after.stream()
                .filter(t -> t.isAttended() && !attendedBefore.contains(t) && t.getTicketId() != null).toList();
        eventRepository.saveStateChanges(event, issued, cancelled, attended);
        return result;
    }

    private static boolean containsSame(List<Ticket> tickets, Ticket ticket) {
        return tickets.stream().anyMatch(t -> t == ticket);
    }

    // =====================================================================
    //  Volunteer: apply
    // =====================================================================

    /** Events a volunteer can still apply to: not started, cancelled or in the past. */
    public List<Event> getOpenEvents() {
        Date now = new Date();
        return getEvents().stream()
                .filter(e -> acceptsVolunteers(e) && e.getDate().after(now))
                .toList();
    }

    /** The volunteer's application for this event, or null if they have not applied. */
    public VolunteerApplication findApplication(Event event, Long volunteerId) {
        for (VolunteerApplication application : event.getApplications()) {
            if (application.isFrom(volunteerId)) {
                return application;
            }
        }
        return null;
    }

    /** Applies the volunteer to help at the event (Volunteer.applyForEvent) and saves the application. */
    public VolunteerApplication apply(Volunteer volunteer, Event event) {
        if (volunteer == null) {
            throw new IllegalStateException("Only volunteers can apply to help at events.");
        }
        if (event.getStatus() == EventStatus.CANCELLED) {
            throw new IllegalStateException("This event was cancelled.");
        }
        if (!acceptsVolunteers(event)) {
            throw new IllegalStateException("This event has already started.");
        }
        if (event.getDate().before(new Date())) {
            throw new IllegalStateException("This event has already taken place.");
        }
        if (findApplication(event, volunteer.getId()) != null) {
            throw new IllegalStateException("You already applied for this event.");
        }
        VolunteerApplication application = volunteer.applyForEvent(event);
        volunteeringRepository.saveApplication(application);
        return application;
    }

    // =====================================================================
    //  Event manager: review applications (Command pattern)
    // =====================================================================

    /** Snapshot of the event's applications (EventManager.trackApplications). */
    public List<VolunteerApplication> getApplications(EventManager manager, Event event) {
        return List.copyOf(manager.trackApplications(event));
    }

    public long countPending(Event event) {
        return event.getApplications().stream().filter(VolunteerApplication::isPending).count();
    }

    /** Approves through ApproveApplicationCommand (which issues a volunteer ticket), then tells the volunteer. */
    public void approve(EventManager manager, VolunteerApplication application) {
        manager.approveApplication(application);
        saveOrUndo(manager, () -> {
            ApproveApplicationCommand approve = (ApproveApplicationCommand) lastCommand(manager);
            volunteeringRepository.saveApproval(application, approve.getIssuedTicket());
        });
        tellVolunteer(application, "Good news! Your application to volunteer was approved. "
                + "You will now receive this event's updates.");
    }

    /** Rejects through RejectApplicationCommand, then tells the volunteer. */
    public void reject(EventManager manager, VolunteerApplication application) {
        manager.rejectApplication(application);
        saveOrUndo(manager, () -> volunteeringRepository.updateApplication(application));
        tellVolunteer(application, "Thank you for applying to volunteer. "
                + "Unfortunately we could not accept your application this time.");
    }

    // ---------- Tasks and certificates ----------

    /** Adds a task to the event and saves it; skills are comma separated, e.g. "first aid, driving". */
    public Task addTask(Event event, String description, String skills) {
        List<String> required = new ArrayList<>();
        if (skills != null) {
            for (String skill : skills.split(",")) {
                if (!skill.isBlank()) {
                    required.add(skill.trim());
                }
            }
        }
        Task task = new Task(description, required);
        if (event.getStatus() == EventStatus.CANCELLED) {
            throw new IllegalStateException("This event was cancelled.");
        }
        if (event.getStatus() == EventStatus.COMPLETED) {
            throw new IllegalStateException("This event is over.");
        }
        boolean duplicate = event.getTasks().stream()
                .anyMatch(t -> t.getDescription().equalsIgnoreCase(task.getDescription()));
        if (duplicate) {
            throw new IllegalArgumentException("This event already has that task.");
        }
        event.addTask(task);
        volunteeringRepository.saveTask(task);
        return task;
    }

    public List<Task> getTasks(Event event) {
        return List.copyOf(event.getTasks());
    }

    /** Tasks of the event the volunteer is not assigned to yet. */
    public List<Task> getAssignableTasks(VolunteerApplication application) {
        return application.getEvent().getTasks().stream()
                .filter(t -> !application.getVolunteer().getAssignedTasks().contains(t))
                .toList();
    }

    /** Tasks of this event assigned to the volunteer. */
    public List<Task> getAssignedTasks(VolunteerApplication application) {
        return application.getVolunteer().getAssignedTasks().stream()
                .filter(t -> application.getEvent().getTasks().contains(t))
                .toList();
    }

    /** Assigns a task through AssignTaskCommand, saves it, then tells the volunteer. */
    public void assignTask(EventManager manager, VolunteerApplication application, Task task) {
        requireApproved(application, "Only approved volunteers can be given tasks.");
        if (!application.getEvent().getTasks().contains(task)) {
            throw new IllegalArgumentException("Choose a task of this event.");
        }
        manager.assignVolunteerToTask(application.getVolunteer(), task);
        saveOrUndo(manager, () -> volunteeringRepository.updateTask(task));
        tellVolunteer(application, "You have been assigned a task: " + task.getDescription() + ".");
    }

    /** Issues a certificate through IssueCertificateCommand, saves it, then tells the volunteer. */
    public Certificate issueCertificate(EventManager manager, VolunteerApplication application) {
        requireApproved(application, "Only approved volunteers can get a certificate.");
        Certificate certificate = manager.issueCertificate(application.getVolunteer(), application.getEvent());
        saveOrUndo(manager, () -> volunteeringRepository.saveCertificate(certificate));
        tellVolunteer(application, "Thank you for volunteering! Your certificate "
                + certificate.getCertificateId() + " is ready on your Volunteer page.");
        return certificate;
    }

    /** The volunteer's certificate for the application's event, or null. */
    public Certificate getCertificate(VolunteerApplication application) {
        return application.getVolunteer().getCertificateFor(application.getEvent());
    }

    private static void requireApproved(VolunteerApplication application, String message) {
        if (!VolunteerApplication.APPROVED.equals(application.getStatus())) {
            throw new IllegalStateException(message);
        }
    }

    /** Description of the action that undo would reverse, or null if there is none. */
    public String getLastAction(EventManager manager) {
        List<IManagerCommand> history = manager.getInvoker().getHistory();
        return history.isEmpty() ? null : history.get(history.size() - 1).getDescription();
    }

    /**
     * Undoes the manager's last command, saves the reversal and tells the volunteer what
     * changed. Returns the description of the undone action.
     */
    public String undoLastAction(EventManager manager) {
        IManagerCommand last = lastCommand(manager);
        if (last == null) {
            throw new IllegalStateException("There is nothing to undo.");
        }
        // Captured before undo(): undo forgets the issued certificate
        Certificate withdrawn = last instanceof IssueCertificateCommand issue ? issue.getIssued() : null;
        manager.undoLastAction();

        if (last instanceof ApproveApplicationCommand approve) {
            volunteeringRepository.undoApproval(approve.getApplication(), approve.getIssuedTicket());
            tellVolunteer(approve.getApplication(), "Update: your application to volunteer is back under review.");
        } else if (last instanceof RejectApplicationCommand reject) {
            volunteeringRepository.updateApplication(reject.getApplication());
            tellVolunteer(reject.getApplication(), "Update: your application to volunteer is back under review.");
        } else if (last instanceof AssignTaskCommand assign) {
            volunteeringRepository.updateTask(assign.getTask());
            assign.getVolunteer().update(assign.getTask().getEvent(),
                    "Update: you are no longer assigned to the task: " + assign.getTask().getDescription() + ".");
        } else if (last instanceof IssueCertificateCommand issue) {
            volunteeringRepository.deleteCertificate(withdrawn);
            issue.getVolunteer().update(issue.getEvent(),
                    "Update: the certificate issued to you for this event was withdrawn.");
        }
        return last.getDescription();
    }

    private static IManagerCommand lastCommand(EventManager manager) {
        List<IManagerCommand> history = manager.getInvoker().getHistory();
        return history.isEmpty() ? null : history.get(history.size() - 1);
    }

    /** Saves the command that just ran; if saving fails, undoes it so memory matches the database. */
    private static void saveOrUndo(EventManager manager, Runnable save) {
        try {
            save.run();
        } catch (RuntimeException e) {
            manager.undoLastAction();
            throw e;
        }
    }

    /**
     * Personal message to the volunteer through IEventObserver.update(), so it goes out
     * through their communication strategy and is saved to their inbox.
     */
    private static void tellVolunteer(VolunteerApplication application, String message) {
        application.getVolunteer().update(application.getEvent(), message);
    }

    /**
     * Observers and the volunteers' in-memory lists are not saved, so they are rebuilt
     * from the loaded tickets, applications, tasks and certificates.
     */
    private static void rebuildLinks(Event event) {
        attachAnnouncer(event);
        for (Ticket ticket : event.getTickets()) {
            if (ticket.countsTowardCapacity() && ticket.getHolder() != null) {
                event.addAttendee(ticket.getHolder());
            }
        }
        for (VolunteerApplication application : event.getApplications()) {
            Volunteer volunteer = application.getVolunteer();
            if (!volunteer.getApplications().contains(application)) {
                volunteer.getApplications().add(application);
            }
            if (VolunteerApplication.APPROVED.equals(application.getStatus())) {
                event.addAcceptedVolunteer(volunteer);
            }
        }
        for (Task task : event.getTasks()) {
            for (Volunteer volunteer : task.getAssignedVolunteers()) {
                if (!volunteer.getAssignedTasks().contains(task)) {
                    volunteer.getAssignedTasks().add(task);
                }
            }
        }
        for (Certificate certificate : event.getCertificates()) {
            Volunteer volunteer = certificate.getVolunteer();
            if (!volunteer.getCertificates().contains(certificate)) {
                volunteer.getCertificates().add(certificate);
            }
        }
    }

    /** Volunteers can apply until the event starts (Draft, Open or Full). */
    private static boolean acceptsVolunteers(Event event) {
        EventStatus status = event.getStatus();
        return status == EventStatus.DRAFT || status.isPublished();
    }

    /**
     * Observer: one announcer per event. Its audience follows the event's state
     * (draft: volunteers; published: volunteers and donors).
     */
    private static void attachAnnouncer(Event event) {
        boolean hasAnnouncer = event.getPostObservers().stream()
                .anyMatch(o -> o instanceof AnnouncementPostObserver);
        if (!hasAnnouncer) {
            event.addPostObserver(new AnnouncementPostObserver());
        }
    }

    private static String required(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }
}
