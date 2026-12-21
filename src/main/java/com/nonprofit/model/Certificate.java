package com.nonprofit.model;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

/**
 * Certificate of volunteering (UML: Certificate): awarded to one volunteer for one event.
 * Created by IssueCertificateCommand, which calls generateCertificate() to give it its
 * id and issue date.
 */
public class Certificate {

    private String certificateId;
    private Date issueDate;
    private final Event event;
    private final Volunteer volunteer;

    public Certificate(Volunteer volunteer, Event event) {
        if (volunteer == null || event == null) {
            throw new IllegalArgumentException("A certificate needs a volunteer and an event.");
        }
        this.volunteer = volunteer;
        this.event = event;
    }

    /** Gives the certificate its unique id and today's issue date. */
    public void generateCertificate() {
        certificateId = "ATH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        issueDate = new Date();
    }

    public boolean isGenerated() {
        return certificateId != null;
    }

    /** The certificate wording, for display. */
    public String getText() {
        String day = issueDate == null ? "" : new SimpleDateFormat("MMMM d, yyyy", Locale.ENGLISH).format(issueDate);
        return "ATHAR certifies that " + volunteer.getName()
                + " volunteered at \"" + event.getName() + "\" (" + event.getTypeLabel() + ", "
                + event.getLocation() + ").\n\nIssued " + day + " · Certificate " + certificateId;
    }

    public String getCertificateId() {
        return certificateId;
    }

    public Date getIssueDate() {
        return issueDate;
    }

    public Event getEvent() {
        return event;
    }

    public Volunteer getVolunteer() {
        return volunteer;
    }
}
