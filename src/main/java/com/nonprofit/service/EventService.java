package com.nonprofit.service;

import com.nonprofit.model.Certificate;
import com.nonprofit.model.Event;
import com.nonprofit.model.EventManager;
import com.nonprofit.model.Task;
import com.nonprofit.model.Fundraiser;
import com.nonprofit.model.OutreachProgram;
import com.nonprofit.model.Volunteer;
import com.nonprofit.model.VolunteerApplication;
import com.nonprofit.model.Workshop;
import com.nonprofit.pattern.command.ApproveApplicationCommand;
import com.nonprofit.pattern.command.AssignTaskCommand;
import com.nonprofit.pattern.command.IManagerCommand;
import com.nonprofit.pattern.command.IssueCertificateCommand;
import com.nonprofit.pattern.command.RejectApplicationCommand;
import com.nonprofit.pattern.observer.AnnouncementPostObserver;
import com.nonprofit.pattern.observer.IEventObserver;
import com.nonprofit.service.CommunicationService.Audience;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Event use cases: create, publish and cancel events (event manager), apply to volunteer
 * (volunteer), and approve / reject / undo applications (event manager, Command pattern).
 *
 * Temporary, in memory only: events and applications are not saved to the database yet and
 * are lost when the app closes. The Events module will replace this with the database
 * mapping, the Factory Method creators and the State pattern (which will own the status below).
 *
 * Observer: every new event gets an AnnouncementPostObserver as a post observer.
 * Creating an event announces it to volunteers; publishing announces it to volunteers
 * and donors; cancelling notifies every observer (notifyAll). Managers never receive these.
 */
public class EventService {

    public static final String TYPE_FUNDRAISER = "Fundraiser";
    public static final String TYPE_WORKSHOP = "Workshop";
    public static final String TYPE_OUTREACH = "Outreach program";

    /** Simple status until the State pattern is added. */
    public enum Status { DRAFT, PUBLISHED, CANCELLED }

    // Shared by every screen while the app runs; LOCK guards all of it
    private static final Object LOCK = new Object();
    private static final List<Event> EVENTS = new ArrayList<>();
    private static final Map<Event, Status> STATUS = new IdentityHashMap<>();

    /** Fields from the create-event form; only the ones for the chosen type are used. */
    public record EventForm(String type, String name, Date date, String location, int capacity,
                            Double targetAmount, String instructor, String materials, String targetArea) {
    }

    public List<Event> getEvents() {
        synchronized (LOCK) {
            List<Event> sorted = new ArrayList<>(EVENTS);
            sorted.sort((a, b) -> a.getDate().compareTo(b.getDate()));
            return Collections.unmodifiableList(sorted);
        }
    }

    public Status getStatus(Event event) {
        synchronized (LOCK) {
            return STATUS.getOrDefault(event, Status.DRAFT);
        }
    }

    // =====================================================================
    //  Event manager: create / publish / cancel
    // =====================================================================

    /**
     * Creates the event as a draft and attaches the announcer (Observer).
     *
     * @throws IllegalArgumentException if a required field is missing or invalid
     */
    public Event createEvent(EventForm form) {
        String name = required(form.name(), "Event name is required.");
        String location = required(form.location(), "Location is required.");
        if (form.date() == null) {
            throw new IllegalArgumentException("Choose the event date and time.");
        }
        if (form.date().before(new Date())) {
            throw new IllegalArgumentException("The event date must be in the future.");
        }
        if (form.capacity() < 1) {
            throw new IllegalArgumentException("Capacity must be at least 1.");
        }

        Event event = switch (form.type() == null ? "" : form.type()) {
            case TYPE_FUNDRAISER -> {
                if (form.targetAmount() == null || form.targetAmount() <= 0) {
                    throw new IllegalArgumentException("Enter a target amount greater than 0.");
                }
                yield new Fundraiser(name, form.date(), location, form.capacity(), form.targetAmount());
            }
            case TYPE_WORKSHOP -> new Workshop(name, form.date(), location, form.capacity(),
                    required(form.instructor(), "Instructor is required for a workshop."),
                    form.materials() == null ? "" : form.materials().trim());
            case TYPE_OUTREACH -> new OutreachProgram(name, form.date(), location, form.capacity(),
                    required(form.targetArea(), "Target area is required for an outreach program."));
            default -> throw new IllegalArgumentException("Choose the event type.");
        };

        synchronized (LOCK) {
            // Observer: while the event is a draft, its announcements go to volunteers only
            event.addPostObserver(new AnnouncementPostObserver(Audience.VOLUNTEERS));
            EVENTS.add(event);
            STATUS.put(event, Status.DRAFT);
        }
        return event;
    }

    /**
     * Automatic announcement right after an event is created: volunteers hear about it
     * first so they can apply to help. Called by the screen straight after createEvent().
     */
    public void announceNewEvent(Event event) {
        event.notifyPostObservers("New " + event.getTypeLabel().toLowerCase()
                + " coming up, and we need volunteers! Apply from the Volunteer page.");
    }

    /** Publishes a draft: from now on its announcements reach volunteers and donors. */
    public void publish(Event event) {
        synchronized (LOCK) {
            if (getStatus(event) != Status.DRAFT) {
                throw new IllegalStateException("Only draft events can be published.");
            }
            STATUS.put(event, Status.PUBLISHED);
            // Swap the announcer for one with the wider audience
            for (IEventObserver observer : List.copyOf(event.getPostObservers())) {
                if (observer instanceof AnnouncementPostObserver) {
                    event.removeObserver(observer);
                }
            }
            event.addPostObserver(new AnnouncementPostObserver(Audience.VOLUNTEERS_AND_DONORS));
        }
        event.notifyPostObservers("Registration is now open!");
    }

    /**
     * Cancels an event and notifies every observer (notifyAll): the announcer tells the
     * audience that heard about it, and accepted volunteers and attendees are told directly.
     */
    public void cancel(Event event, String reason) {
        String why = required(reason, "Give a reason for the cancellation.");
        synchronized (LOCK) {
            if (getStatus(event) == Status.CANCELLED) {
                throw new IllegalStateException("This event is already cancelled.");
            }
            STATUS.put(event, Status.CANCELLED);
        }
        event.notifyAll("This event has been cancelled. " + why);
    }

    // =====================================================================
    //  Volunteer: apply
    // =====================================================================

    /** Events a volunteer can still apply to: not cancelled and not in the past. */
    public List<Event> getOpenEvents() {
        Date now = new Date();
        return getEvents().stream()
                .filter(e -> getStatus(e) != Status.CANCELLED && e.getDate().after(now))
                .toList();
    }

    /** The volunteer's application for this event, or null if they have not applied. */
    public VolunteerApplication findApplication(Event event, Long volunteerId) {
        synchronized (LOCK) {
            for (VolunteerApplication application : event.getApplications()) {
                if (application.isFrom(volunteerId)) {
                    return application;
                }
            }
            return null;
        }
    }

    /** Applies the volunteer to help at the event (Volunteer.applyForEvent). */
    public VolunteerApplication apply(Volunteer volunteer, Event event) {
        if (volunteer == null) {
            throw new IllegalStateException("Only volunteers can apply to help at events.");
        }
        synchronized (LOCK) {
            if (getStatus(event) == Status.CANCELLED) {
                throw new IllegalStateException("This event was cancelled.");
            }
            if (event.getDate().before(new Date())) {
                throw new IllegalStateException("This event has already taken place.");
            }
            if (findApplication(event, volunteer.getId()) != null) {
                throw new IllegalStateException("You already applied for this event.");
            }
            return volunteer.applyForEvent(event);
        }
    }

    // =====================================================================
    //  Event manager: review applications (Command pattern)
    // =====================================================================

    /** Snapshot of the event's applications (EventManager.trackApplications). */
    public List<VolunteerApplication> getApplications(EventManager manager, Event event) {
        synchronized (LOCK) {
            return List.copyOf(manager.trackApplications(event));
        }
    }

    public long countPending(Event event) {
        synchronized (LOCK) {
            return event.getApplications().stream().filter(VolunteerApplication::isPending).count();
        }
    }

    /** Approves through ApproveApplicationCommand, then tells the volunteer. */
    public void approve(EventManager manager, VolunteerApplication application) {
        synchronized (LOCK) {
            manager.approveApplication(application);
        }
        tellVolunteer(application, "Good news! Your application to volunteer was approved. "
                + "You will now receive this event's updates.");
    }

    /** Rejects through RejectApplicationCommand, then tells the volunteer. */
    public void reject(EventManager manager, VolunteerApplication application) {
        synchronized (LOCK) {
            manager.rejectApplication(application);
        }
        tellVolunteer(application, "Thank you for applying to volunteer. "
                + "Unfortunately we could not accept your application this time.");
    }

    // ---------- Tasks and certificates ----------

    /** Adds a task to the event; skills are comma separated, e.g. "first aid, driving". */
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
        synchronized (LOCK) {
            if (getStatus(event) == Status.CANCELLED) {
                throw new IllegalStateException("This event was cancelled.");
            }
            boolean duplicate = event.getTasks().stream()
                    .anyMatch(t -> t.getDescription().equalsIgnoreCase(task.getDescription()));
            if (duplicate) {
                throw new IllegalArgumentException("This event already has that task.");
            }
            event.addTask(task);
        }
        return task;
    }

    public List<Task> getTasks(Event event) {
        synchronized (LOCK) {
            return List.copyOf(event.getTasks());
        }
    }

    /** Tasks of the event the volunteer is not assigned to yet. */
    public List<Task> getAssignableTasks(VolunteerApplication application) {
        synchronized (LOCK) {
            return application.getEvent().getTasks().stream()
                    .filter(t -> !application.getVolunteer().getAssignedTasks().contains(t))
                    .toList();
        }
    }

    /** Tasks of this event assigned to the volunteer. */
    public List<Task> getAssignedTasks(VolunteerApplication application) {
        synchronized (LOCK) {
            return application.getVolunteer().getAssignedTasks().stream()
                    .filter(t -> application.getEvent().getTasks().contains(t))
                    .toList();
        }
    }

    /** Assigns a task through AssignTaskCommand, then tells the volunteer. */
    public void assignTask(EventManager manager, VolunteerApplication application, Task task) {
        synchronized (LOCK) {
            requireApproved(application, "Only approved volunteers can be given tasks.");
            if (!application.getEvent().getTasks().contains(task)) {
                throw new IllegalArgumentException("Choose a task of this event.");
            }
            manager.assignVolunteerToTask(application.getVolunteer(), task);
        }
        tellVolunteer(application, "You have been assigned a task: " + task.getDescription() + ".");
    }

    /** Issues a certificate through IssueCertificateCommand, then tells the volunteer. */
    public Certificate issueCertificate(EventManager manager, VolunteerApplication application) {
        Certificate certificate;
        synchronized (LOCK) {
            requireApproved(application, "Only approved volunteers can get a certificate.");
            certificate = manager.issueCertificate(application.getVolunteer(), application.getEvent());
        }
        tellVolunteer(application, "Thank you for volunteering! Your certificate "
                + certificate.getCertificateId() + " is ready on your Volunteer page.");
        return certificate;
    }

    /** The volunteer's certificate for the application's event, or null. */
    public Certificate getCertificate(VolunteerApplication application) {
        synchronized (LOCK) {
            return application.getVolunteer().getCertificateFor(application.getEvent());
        }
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
     * Undoes the manager's last command and tells the volunteer their application is
     * back under review. Returns the description of the undone action.
     */
    public String undoLastAction(EventManager manager) {
        IManagerCommand last;
        synchronized (LOCK) {
            List<IManagerCommand> history = manager.getInvoker().getHistory();
            if (history.isEmpty()) {
                throw new IllegalStateException("There is nothing to undo.");
            }
            last = history.get(history.size() - 1);
            manager.undoLastAction();
        }
        // Tell the volunteer what changed
        if (last instanceof ApproveApplicationCommand approve) {
            tellVolunteer(approve.getApplication(), "Update: your application to volunteer is back under review.");
        } else if (last instanceof RejectApplicationCommand reject) {
            tellVolunteer(reject.getApplication(), "Update: your application to volunteer is back under review.");
        } else if (last instanceof AssignTaskCommand assign) {
            assign.getVolunteer().update(findEventOf(assign.getTask()),
                    "Update: you are no longer assigned to the task: " + assign.getTask().getDescription() + ".");
        } else if (last instanceof IssueCertificateCommand issue) {
            issue.getVolunteer().update(issue.getEvent(),
                    "Update: the certificate issued to you for this event was withdrawn.");
        }
        return last.getDescription();
    }

    /**
     * Personal message to the volunteer through IEventObserver.update(), so it goes out
     * through their communication strategy and is saved to their inbox.
     */
    private static void tellVolunteer(VolunteerApplication application, String message) {
        application.getVolunteer().update(application.getEvent(), message);
    }

    /** The event a task belongs to (Event *-- Task). */
    private static Event findEventOf(Task task) {
        synchronized (LOCK) {
            for (Event event : EVENTS) {
                if (event.getTasks().contains(task)) {
                    return event;
                }
            }
        }
        throw new IllegalStateException("The task does not belong to any event.");
    }

    private static String required(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }
}
