package com.nonprofit.pattern.command;

import com.nonprofit.model.VolunteerApplication;

/**
 * ConcreteCommand that rejects a PENDING volunteer application (receiver: VolunteerApplication).
 * Remembers previousStatus so undo() can restore it.
 */
public class RejectApplicationCommand implements IManagerCommand {

    private final VolunteerApplication application;
    private String previousStatus;

    public RejectApplicationCommand(VolunteerApplication application) {
        this.application = application;
    }

    @Override
    public void execute() {
        if (application == null) {
            throw new IllegalStateException("Cannot reject a null application.");
        }
        if (!application.isPending()) {
            throw new IllegalStateException("Only pending applications can be rejected (current status: "
                    + application.getStatus() + ").");
        }
        previousStatus = application.getStatus();
        application.updateStatus(VolunteerApplication.REJECTED);
    }

    @Override
    public void undo() {
        if (application != null && previousStatus != null) {
            application.updateStatus(previousStatus);
        }
    }

    @Override
    public String getDescription() {
        if (application == null) {
            return "Reject application";
        }
        return "Rejected " + application.getVolunteer().getName()
                + "'s application for " + application.getEvent().getName();
    }

    public VolunteerApplication getApplication() {
        return application;
    }
}
