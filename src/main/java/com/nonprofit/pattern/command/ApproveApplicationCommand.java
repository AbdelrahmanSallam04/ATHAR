package com.nonprofit.pattern.command;

import com.nonprofit.model.Event;
import com.nonprofit.model.Volunteer;
import com.nonprofit.model.VolunteerApplication;
import com.nonprofit.model.VolunteerTicket;

/**
 * ConcreteCommand that approves a PENDING volunteer application (receiver: VolunteerApplication).
 * Approving also makes the volunteer an observer of the event (addAcceptedVolunteer), so they
 * receive the event's updates. Remembers previousStatus so undo() can restore it.
 */
public class ApproveApplicationCommand implements IManagerCommand {

    private final VolunteerApplication application;
    private String previousStatus;
    private boolean addedAsObserver;
    private boolean wasAttendee;
    private VolunteerTicket issuedTicket;

    public ApproveApplicationCommand(VolunteerApplication application) {
        this.application = application;
    }

    @Override
    public void execute() {
        if (application == null) {
            throw new IllegalStateException("Cannot approve a null application.");
        }
        if (!application.isPending()) {
            throw new IllegalStateException("Only pending applications can be approved (current status: "
                    + application.getStatus() + ").");
        }
        Event event = application.getEvent();
        Volunteer volunteer = application.getVolunteer();

        previousStatus = application.getStatus();
        addedAsObserver = !event.getAcceptedVolunteers().contains(volunteer);
        wasAttendee = event.getAttendees().contains(volunteer);

        application.updateStatus(VolunteerApplication.APPROVED);
        event.addAcceptedVolunteer(volunteer);
        // Approved volunteers get a free staff ticket (not counted in the capacity)
        if (event.findTicketOf(volunteer) == null) {
            issuedTicket = new VolunteerTicket(event, volunteer);
            event.addTicket(issuedTicket);
        }
    }

    @Override
    public void undo() {
        if (application == null || previousStatus == null) {
            return;
        }
        application.updateStatus(previousStatus);
        if (issuedTicket != null) {
            application.getEvent().removeTicket(issuedTicket);
        }
        if (addedAsObserver) {
            Event event = application.getEvent();
            // removeObserver() takes the volunteer out of every group, so put back an attendee
            event.removeObserver(application.getVolunteer());
            if (wasAttendee) {
                event.addAttendee(application.getVolunteer());
            }
        }
    }

    @Override
    public String getDescription() {
        if (application == null) {
            return "Approve application";
        }
        return "Approved " + application.getVolunteer().getName()
                + " to volunteer at " + application.getEvent().getName();
    }

    /**
     * The volunteer ticket issued by execute(), or null if the volunteer already had one.
     * Still returned after undo(), so the caller can delete it from the database.
     */
    public VolunteerTicket getIssuedTicket() {
        return issuedTicket;
    }

    public VolunteerApplication getApplication() {
        return application;
    }
}
