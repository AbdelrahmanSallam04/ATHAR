package com.nonprofit.model;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Volunteer entity extending User.
 * Represents volunteers with associated skills, preferences, and logged hours.
 */
@Entity
@Table(name = "volunteers")
public class Volunteer extends User {

    @Column(name = "volunteer_hours", nullable = false)
    private int volunteerHours = 0;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "volunteer_skills", joinColumns = @JoinColumn(name = "volunteer_id"))
    @Column(name = "skill")
    private List<String> skills = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "volunteer_preferences", joinColumns = @JoinColumn(name = "volunteer_id"))
    @Column(name = "preference")
    private List<String> preferences = new ArrayList<>();

    /** Staff tickets for the events this volunteer works at (read-only side; tickets are saved one by one). */
    @OneToMany(mappedBy = "volunteer")
    private List<VolunteerTicket> tickets = new ArrayList<>();

    // UML lists. Applications, tasks and certificates are saved in their own tables with their
    // event; these lists are rebuilt from them whenever events are loaded (EventService).
    @Transient
    private List<VolunteerApplication> applications = new ArrayList<>();

    @Transient
    private List<Task> assignedTasks = new ArrayList<>();

    @Transient
    private List<Certificate> certificates = new ArrayList<>();

    public Volunteer() {
        super();
        setRole("VOLUNTEER");
    }

    /**
     * Applies to help at an event (UML: applyForEvent). The application starts PENDING
     * and is added to the event, where an event manager approves or rejects it.
     */
    public VolunteerApplication applyForEvent(Event event) {
        VolunteerApplication application = new VolunteerApplication(this, event);
        event.addApplication(application);
        getApplications().add(application);
        return application;
    }

    public List<VolunteerApplication> getApplications() {
        if (applications == null) {
            applications = new ArrayList<>();
        }
        return applications;
    }

    // ---------- Tasks (UML: assignTask / unassignTask) ----------

    /** Receiver of AssignTaskCommand: links this volunteer and the task on both sides. */
    public void assignTask(Task task) {
        if (task == null) {
            throw new IllegalArgumentException("Choose a task.");
        }
        if (!getAssignedTasks().contains(task)) {
            assignedTasks.add(task);
            task.addVolunteer(this);
        }
    }

    /** Used by AssignTaskCommand.undo(). */
    public void unassignTask(Task task) {
        getAssignedTasks().remove(task);
        if (task != null) {
            task.removeVolunteer(this);
        }
    }

    public List<Task> getAssignedTasks() {
        if (assignedTasks == null) {
            assignedTasks = new ArrayList<>();
        }
        return assignedTasks;
    }

    // ---------- Certificates (UML: removeCertificate) ----------

    /** Called by IssueCertificateCommand.execute(); the event keeps it too. */
    public void addCertificate(Certificate certificate) {
        if (certificate != null && !getCertificates().contains(certificate)) {
            certificates.add(certificate);
            certificate.getEvent().addCertificate(certificate);
        }
    }

    /** Used by IssueCertificateCommand.undo(). */
    public void removeCertificate(Certificate certificate) {
        getCertificates().remove(certificate);
        if (certificate != null) {
            certificate.getEvent().removeCertificate(certificate);
        }
    }

    public List<Certificate> getCertificates() {
        if (certificates == null) {
            certificates = new ArrayList<>();
        }
        return certificates;
    }

    /** This volunteer's certificate for the event, or null (events are compared by id once saved). */
    public Certificate getCertificateFor(Event event) {
        return getCertificates().stream().filter(c -> sameEvent(c.getEvent(), event)).findFirst().orElse(null);
    }

    private static boolean sameEvent(Event a, Event b) {
        return a == b || (a != null && b != null && a.getEventId() != null && a.getEventId().equals(b.getEventId()));
    }

    public Volunteer(String name, String contactInfo, String passwordHash) {
        super(name, contactInfo, passwordHash, "VOLUNTEER");
        this.volunteerHours = 0;
    }

    /** Loaded lazily: read it inside an open session. */
    public List<VolunteerTicket> getTickets() {
        return tickets;
    }

    public int getVolunteerHours() {
        return volunteerHours;
    }

    public void setVolunteerHours(int volunteerHours) {
        this.volunteerHours = volunteerHours;
    }

    public List<String> getSkills() {
        return skills;
    }

    public void setSkills(List<String> skills) {
        this.skills = skills != null ? skills : new ArrayList<>();
    }

    public List<String> getPreferences() {
        return preferences;
    }

    public void setPreferences(List<String> preferences) {
        this.preferences = preferences != null ? preferences : new ArrayList<>();
    }

    public void addSkill(String skill) {
        if (skill != null && !skill.trim().isEmpty()) {
            this.skills.add(skill.trim());
        }
    }

    public void addPreference(String preference) {
        if (preference != null && !preference.trim().isEmpty()) {
            this.preferences.add(preference.trim());
        }
    }
}
