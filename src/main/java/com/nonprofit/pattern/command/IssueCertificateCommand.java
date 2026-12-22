package com.nonprofit.pattern.command;

import com.nonprofit.model.Certificate;
import com.nonprofit.model.Event;
import com.nonprofit.model.Volunteer;
import com.nonprofit.model.VolunteerTicket;
import com.nonprofit.model.enums.EventStatus;

/**
 * ConcreteCommand that issues a volunteering certificate (receiver: Volunteer).
 * Only volunteers accepted for the event can get one, and only one per event: the event must be
 * completed, and the volunteer must have attended and logged their hours.
 * Remembers the issued certificate so undo() can remove it.
 */
public class IssueCertificateCommand implements IManagerCommand {

    private final Volunteer volunteer;
    private final Event event;
    private Certificate issued;

    public IssueCertificateCommand(Volunteer volunteer, Event event) {
        this.volunteer = volunteer;
        this.event = event;
    }

    @Override
    public void execute() {
        if (volunteer == null || event == null) {
            throw new IllegalStateException("Choose a volunteer and an event.");
        }
        if (!event.getAcceptedVolunteers().contains(volunteer)) {
            throw new IllegalStateException("Only approved volunteers of this event can get a certificate.");
        }
        if (volunteer.getCertificateFor(event) != null) {
            throw new IllegalStateException(volunteer.getName() + " already has a certificate for this event.");
        }
        if (event.getStatus() != EventStatus.COMPLETED) {
            throw new IllegalStateException("Certificates can be issued once the event is completed.");
        }
        if (!(event.findTicketOf(volunteer) instanceof VolunteerTicket ticket) || !ticket.isAttended()) {
            throw new IllegalStateException(volunteer.getName() + " was not marked as attended at this event.");
        }
        if (ticket.getHoursLogged() == null) {
            throw new IllegalStateException(volunteer.getName() + " has not logged their hours yet.");
        }
        Certificate certificate = new Certificate(volunteer, event, ticket.getHoursLogged());
        certificate.generateCertificate();
        volunteer.addCertificate(certificate);
        issued = certificate;
    }

    @Override
    public void undo() {
        if (issued != null) {
            volunteer.removeCertificate(issued);
            issued = null;
        }
    }

    @Override
    public String getDescription() {
        if (volunteer == null || event == null) {
            return "Issue certificate";
        }
        return "Issued a certificate to " + volunteer.getName() + " for " + event.getName();
    }

    /** The certificate created by execute(), or null before execute / after undo. */
    public Certificate getIssued() {
        return issued;
    }

    public Volunteer getVolunteer() {
        return volunteer;
    }

    public Event getEvent() {
        return event;
    }
}
