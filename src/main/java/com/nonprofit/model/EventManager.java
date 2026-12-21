package com.nonprofit.model;

import com.nonprofit.pattern.command.ApproveApplicationCommand;
import com.nonprofit.pattern.command.AssignTaskCommand;
import com.nonprofit.pattern.command.CommandInvoker;
import com.nonprofit.pattern.command.IssueCertificateCommand;
import com.nonprofit.pattern.command.RejectApplicationCommand;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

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

    public EventManager() {
        super();
        setRole("EVENT_MANAGER");
    }

    public EventManager(String name, String contactInfo, String passwordHash) {
        super(name, contactInfo, passwordHash, "EVENT_MANAGER");
    }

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

    public CommandInvoker getInvoker() {
        if (invoker == null) {
            invoker = new CommandInvoker();
        }
        return invoker;
    }
}
