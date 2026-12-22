package com.nonprofit.model;

import com.nonprofit.pattern.command.ApproveApplicationCommand;
import com.nonprofit.pattern.command.AssignTaskCommand;
import com.nonprofit.pattern.command.CommandInvoker;
import com.nonprofit.pattern.command.IssueCertificateCommand;
import com.nonprofit.pattern.command.RejectApplicationCommand;
import com.nonprofit.pattern.facade.EventFacade;
import com.nonprofit.pattern.factory.event.EventCreator;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import java.util.Date;
import java.util.List;

/**
 * EventManager entity extending User.
 * Organizes events and reviews volunteer applications through the Command pattern:
 * it creates the commands (client) and runs them through its CommandInvoker, which keeps
 * the history used by undoLastAction().
 */
@Entity
@Table(name = "event_managers")
public class EventManager extends User {

    @Transient
    private CommandInvoker invoker = new CommandInvoker();

    /** Facade the manager creates and runs events through (UML: EventManager --> EventFacade). */
    @Transient
    private EventFacade eventFacade;

    public EventManager() {
        super();
        setRole("EVENT_MANAGER");
    }

    public EventManager(String name, String contactInfo, String passwordHash) {
        super(name, contactInfo, passwordHash, "EVENT_MANAGER");
    }

    // ---------- Events (through the EventFacade) ----------

    public Event createEvent(EventCreator creator, String name, Date date, String location, int capacity) {
        return getEventFacade().createEvent(creator, name, date, location, capacity);
    }

    public void editEvent(Event event, EventCreator creator, String name, Date date, String location, int capacity) {
        getEventFacade().editEvent(event, creator, name, date, location, capacity);
    }

    public void publishEvent(Event event) {
        getEventFacade().publishEvent(event);
    }

    public void startEvent(Event event) {
        getEventFacade().startEvent(event);
    }

    public void completeEvent(Event event) {
        getEventFacade().completeEvent(event);
    }

    public void cancelEvent(Event event, String reason) {
        getEventFacade().cancelEvent(event, reason);
    }

    // ---------- Volunteer applications (Command pattern) ----------

    /** All applications volunteers sent for this event. */
    public List<VolunteerApplication> trackApplications(Event event) {
        return event.getApplications();
    }

    /** Approves a pending application via {@link ApproveApplicationCommand}. */
    public void approveApplication(VolunteerApplication application) {
        getInvoker().executeCommand(new ApproveApplicationCommand(application));
    }

    /** Rejects a pending application via {@link RejectApplicationCommand}. */
    public void rejectApplication(VolunteerApplication application) {
        getInvoker().executeCommand(new RejectApplicationCommand(application));
    }

    /** Assigns a task to a volunteer via {@link AssignTaskCommand}. */
    public void assignVolunteerToTask(Volunteer volunteer, Task task) {
        getInvoker().executeCommand(new AssignTaskCommand(volunteer, task));
    }

    /** Issues a certificate via {@link IssueCertificateCommand} and returns it. */
    public Certificate issueCertificate(Volunteer volunteer, Event event) {
        IssueCertificateCommand command = new IssueCertificateCommand(volunteer, event);
        getInvoker().executeCommand(command);
        return command.getIssued();
    }

    /** Undoes the most recent command executed by this manager. */
    public void undoLastAction() {
        getInvoker().undoLast();
    }

    public EventFacade getEventFacade() {
        if (eventFacade == null) {
            eventFacade = new EventFacade();
        }
        return eventFacade;
    }

    public CommandInvoker getInvoker() {
        if (invoker == null) {
            invoker = new CommandInvoker();
        }
        return invoker;
    }
}
