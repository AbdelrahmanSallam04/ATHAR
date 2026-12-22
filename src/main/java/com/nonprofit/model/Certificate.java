package com.nonprofit.model;

import jakarta.persistence.*;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

/**
 * Certificate of volunteering (UML: Certificate): awarded to one volunteer for one event.
 * Created by IssueCertificateCommand, which calls generateCertificate() to give it its
 * id and issue date. Saved in the certificate table and loaded with its event.
 */
@Entity
@Table(name = "certificate")
public class Certificate {

    /** Database key; the certificate number shown to people is {@link #certificateId}. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "certificate_code", unique = true, length = 20)
    private String certificateId;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "issue_date")
    private Date issueDate;

    @ManyToOne(optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(optional = false)
    @JoinColumn(name = "volunteer_id", nullable = false)
    private Volunteer volunteer;

    /** Hours volunteered at the event; null on certificates issued before hours were tracked. */
    @Column(name = "hours")
    private Integer hours;

    /** For Hibernate only. */
    protected Certificate() {
    }

    public Certificate(Volunteer volunteer, Event event, int hours) {
        if (volunteer == null || event == null) {
            throw new IllegalArgumentException("A certificate needs a volunteer and an event.");
        }
        this.volunteer = volunteer;
        this.event = event;
        this.hours = hours;
    }

    /** Gives the certificate its unique id and today's issue date. */
    public void generateCertificate() {
        certificateId = "ATH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        issueDate = new Date();
    }

    public boolean isGenerated() {
        return certificateId != null;
    }

    /** What the certificate is awarded for, e.g. "volunteered 5 hours at “Winter drive” (Workshop, Cairo)". */
    public String getText() {
        String given = hours == null ? "volunteered" : "volunteered " + hours + (hours == 1 ? " hour" : " hours");
        return given + " at “" + event.getName() + "” (" + event.getTypeLabel() + ", " + event.getLocation() + ")";
    }

    public String getFormattedIssueDate() {
        return issueDate == null ? "" : new SimpleDateFormat("MMMM d, yyyy", Locale.ENGLISH).format(issueDate);
    }

    public Integer getHours() {
        return hours;
    }

    public Long getId() {
        return id;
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
