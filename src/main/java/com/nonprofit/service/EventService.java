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
import com.nonprofit.model.VolunteerTicket;
import com.nonprofit.model.enums.EventStatus;
import com.nonprofit.pattern.command.ApproveApplicationCommand;
import com.nonprofit.pattern.command.AssignTaskCommand;
import com.nonprofit.pattern.command.IManagerCommand;
import com.nonprofit.pattern.command.IssueCertificateCommand;
import com.nonprofit.pattern.command.RejectApplicationCommand;
import com.nonprofit.pattern.observer.AnnouncementPostObserver;
import com.nonprofit.pattern.strategy.matching.IMatchingStrategy;
import com.nonprofit.pattern.strategy.matching.VolunteerMatch;
import com.nonprofit.pattern.strategy.matching.VolunteerMatcher;
import com.nonprofit.repository.EventRepository;
import com.nonprofit.repository.VolunteeringRepository;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.Date;
import java.util.List;

/**
 * Event services next to the EventFacade: loading events, the volunteering use cases
 * (apply, withdraw, drop tasks, log hours; approve / reject / assign tasks / issue certificates / undo through the Command
 * pattern), and registration follow-ups (cancel a registration, mark attendance, leave the
 * waiting list). Creating events, the lifecycle steps and registering go through
 * {@link com.nonprofit.pattern.facade.EventFacade}.
 *
 * Events, their status, volunteer applications, tasks, certificates and tickets are saved in
 * the database ({@link EventRepository}, {@link VolunteeringRepository}).
 *
 * State: registration follow-ups are passed to the event, whose current state does the work
 * or refuses; the repository then saves what changed.
 *
 * Command: each manager action runs through the manager's CommandInvoker and is then saved.
 * If saving fails, the command is undone, so the screen and the database never disagree.
 *
 * Observer: observers are not saved, so they are attached again whenever events are loaded:
 * the announcer (AnnouncementPostObserver), ticket holders as attendees and approved
 * volunteers as accepted volunteers.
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
        // The id keeps events with the same date in a fixed order; the database returns them in any order
        events.sort(Comparator.comparing(Event::getDate).thenComparing(Event::getEventId));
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
    //  Event manager: create / publish / start / complete / cancel go through
    //  EventFacade (pattern/facade). This class keeps the rest.
    // =====================================================================

    /**
     * Automatic announcement right after an event is created: volunteers hear about it
     * first so they can apply to help. Called by the screen straight after createEvent().
     */
    public void announceNewEvent(Event event) {
        event.notifyPostObservers("New " + event.getTypeLabel().toLowerCase()
                + " coming up, and we need volunteers! Apply from the Volunteer page.");
    }

    /**
     * Reminds the attendees and accepted volunteers of every published event that starts within
     * a day (Observer). Each event is reminded once, even with several copies of the app open.
     */
    public void sendDueReminders() {
        Date now = new Date();
        List<Long> due = eventRepository.findDueForReminder(now, Date.from(now.toInstant().plus(Duration.ofDays(1))));
        if (due.isEmpty()) {
            return;
        }
        for (Event event : getEvents()) {
            boolean someoneToTell = !event.getAttendees().isEmpty() || !event.getAcceptedVolunteers().isEmpty();
            if (due.contains(event.getEventId()) && someoneToTell && eventRepository.claimReminder(event)) {
                String reminder = "Reminder: the event is on " + event.getWhenAndWhere() + ".";
                event.notifyAttendees(reminder);
                event.notifyAcceptedVolunteers(reminder);
            }
        }
    }

    // =====================================================================
    //  Registration (tickets): registering goes through EventFacade.registerForEvent;
    //  cancelling, attendance and the waiting list are handled here
    // =====================================================================

    /** Cancels the ticket's registration; a full event offers the place to the waiting list. */
    public void cancelRegistration(Event event, Ticket ticket) {
        eventRepository.applyAndSave(event, () -> {
            event.cancelRegistration(ticket);
            return null;
        });
    }

    /** Records that the ticket holder came (only while the event is ongoing). */
    public void markAttendance(Event event, Ticket ticket) {
        eventRepository.applyAndSave(event, () -> {
            event.markAttendance(ticket);
            return null;
        });
    }

    /** Leaves the waiting list of the event (no state change: the user simply stops waiting). */
    public void leaveWaitingList(Event event, User user) {
        if (!event.isWaiting(user)) {
            throw new IllegalStateException("You are not on the waiting list for this event.");
        }
        eventRepository.applyAndSave(event, () -> {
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

    // =====================================================================
    //  Volunteer: apply
    // =====================================================================

    /** Events the volunteer can apply to, plus every event they already applied to, soonest first. */
    public List<Event> getVolunteerEvents(Long volunteerId) {
        return getEvents().stream()
                .filter(event -> isOpenToVolunteers(event) || findApplication(event, volunteerId) != null)
                .toList();
    }

    /** True if volunteers can still apply: not started, cancelled or in the past. */
    public boolean isOpenToVolunteers(Event event) {
        return acceptsVolunteers(event) && event.getDate().after(new Date());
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
        VolunteerApplication earlier = findApplication(event, volunteer.getId());
        if (earlier != null) {
            // Only possible after withdrawing; the manager reviews it again
            earlier.reapply();
            volunteeringRepository.saveReapplication(earlier);
            return earlier;
        }
        VolunteerApplication application = volunteer.applyForEvent(event);
        volunteeringRepository.saveApplication(application);
        return application;
    }

    /** True while the volunteer may withdraw or drop tasks: pending or approved, before the event starts. */
    public boolean canLeave(VolunteerApplication application) {
        return acceptsVolunteers(application.getEvent())
                && (application.isPending() || VolunteerApplication.APPROVED.equals(application.getStatus()));
    }

    /** The volunteer leaves the event: no approval needed. Their tasks become free again. */
    public void withdraw(VolunteerApplication application) {
        requireCanLeave(application);
        application.getVolunteer().withdrawFrom(application);
        volunteeringRepository.saveWithdrawal(application);
    }

    /** The volunteer gives one task back but stays at the event. */
    public void dropTask(VolunteerApplication application, Task task) {
        requireCanLeave(application);
        application.getVolunteer().unassignTask(task);
        volunteeringRepository.saveDroppedTask(task, application.getVolunteer());
    }

    private void requireCanLeave(VolunteerApplication application) {
        if (!canLeave(application)) {
            throw new IllegalStateException("This is only possible before the event starts.");
        }
    }

    /** The approved volunteer's ticket (attendance and hours), or null. */
    public VolunteerTicket getVolunteerTicket(VolunteerApplication application) {
        return application.getEvent().findTicketOf(application.getVolunteer()) instanceof VolunteerTicket ticket
                ? ticket : null;
    }

    /** The volunteer logs their own hours for a completed event they attended. */
    public void logHours(VolunteerApplication application, int hours) {
        VolunteerTicket ticket = getVolunteerTicket(application);
        if (ticket == null) {
            throw new IllegalStateException("You have no volunteer ticket for this event.");
        }
        volunteeringRepository.saveHours(ticket, hours);
    }

    /** True if every certificate rule is met: completed, attended, hours logged, none issued yet. */
    public boolean canIssueCertificate(VolunteerApplication application) {
        VolunteerTicket ticket = getVolunteerTicket(application);
        return application.getEvent().getStatus() == EventStatus.COMPLETED
                && ticket != null && ticket.isAttended() && ticket.getHoursLogged() != null
                && getCertificate(application) == null;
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
        saveOrUndo(manager, () -> volunteeringRepository.saveRejection(application));
        tellVolunteer(application, "Thank you for applying to volunteer. "
                + "Unfortunately we could not accept your application this time.");
    }

    // ---------- Tasks and certificates ----------

    /** Adds a task to the event and saves it. */
    public Task addTask(Event event, String description, List<String> requiredSkills) {
        Task task = new Task(description, requiredSkills);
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
        task.setEvent(event);
        volunteeringRepository.saveTask(task);
        event.addTask(task); // once saved, so a failed save can be tried again
        return task;
    }

    public List<Task> getTasks(Event event) {
        return List.copyOf(event.getTasks());
    }

    /** Approved volunteers of the task's event who don't have the task yet, best match first. */
    public List<VolunteerMatch> rankVolunteers(Task task, IMatchingStrategy strategy) {
        List<Volunteer> candidates = task.getEvent().getApplications().stream()
                .filter(a -> VolunteerApplication.APPROVED.equals(a.getStatus()))
                .map(VolunteerApplication::getVolunteer)
                .filter(v -> !task.isAssignedTo(v.getId()))
                .toList();
        return new VolunteerMatcher(strategy).rank(candidates, task);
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
        saveOrUndo(manager, () -> volunteeringRepository.saveAssignment(task, application.getVolunteer()));
        tellVolunteer(application, "You have been assigned a task: " + task.getDescription() + ".");
    }

    /** Issues a certificate through IssueCertificateCommand, saves it, then tells the volunteer. */
    public Certificate issueCertificate(EventManager manager, VolunteerApplication application) {
        requireApproved(application, "Only approved volunteers can get a certificate.");
        Certificate certificate = manager.issueCertificate(application.getVolunteer(), application.getEvent());
        saveOrUndo(manager, () -> volunteeringRepository.saveCertificate(certificate, getVolunteerTicket(application)));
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
            volunteeringRepository.undoApproval(approve.getApplication());
            tellVolunteer(approve.getApplication(), "Update: your application to volunteer is back under review.");
        } else if (last instanceof RejectApplicationCommand reject) {
            volunteeringRepository.undoRejection(reject.getApplication());
            tellVolunteer(reject.getApplication(), "Update: your application to volunteer is back under review.");
        } else if (last instanceof AssignTaskCommand assign) {
            volunteeringRepository.undoAssignment(assign.getTask(), assign.getVolunteer());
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
}
