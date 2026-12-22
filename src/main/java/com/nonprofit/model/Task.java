package com.nonprofit.model;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A job to be done at an event (UML: Task). Event *-- Task, and Task * -- * Volunteer:
 * the assignment is kept on both sides by Volunteer.assignTask() / unassignTask().
 *
 * Saved in the event_task table (skills and assigned volunteers in their own tables)
 * and loaded with its event.
 */
@Entity
@Table(name = "event_task")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "task_id")
    private Long taskId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @Column(name = "description", nullable = false)
    private String description;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "task_required_skill", joinColumns = @JoinColumn(name = "task_id"))
    @Column(name = "skill")
    private List<String> requiredSkills = new ArrayList<>();

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "task_volunteer",
            joinColumns = @JoinColumn(name = "task_id"),
            inverseJoinColumns = @JoinColumn(name = "volunteer_id"))
    private List<Volunteer> assignedVolunteers = new ArrayList<>();

    /** For Hibernate only. */
    protected Task() {
    }

    public Task(String description, List<String> requiredSkills) {
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Describe the task.");
        }
        this.description = description.trim();
        this.requiredSkills = requiredSkills == null ? new ArrayList<>() : new ArrayList<>(requiredSkills);
    }

    public Long getTaskId() {
        return taskId;
    }

    public Event getEvent() {
        return event;
    }

    // Package-private: set by Event.addTask
    public void setEvent(Event event) {
        this.event = event;
    }

    public String getDescription() {
        return description;
    }

    public List<String> getRequiredSkills() {
        return Collections.unmodifiableList(requiredSkills);
    }

    public List<Volunteer> getAssignedVolunteers() {
        return Collections.unmodifiableList(assignedVolunteers);
    }

    /** True if the user with this id is assigned (users are compared by id). */
    public boolean isAssignedTo(Long volunteerId) {
        return volunteerId != null
                && assignedVolunteers.stream().anyMatch(v -> volunteerId.equals(v.getId()));
    }

    // Package-private: only Volunteer.assignTask / unassignTask keep the two sides in step
    void addVolunteer(Volunteer volunteer) {
        if (!assignedVolunteers.contains(volunteer)) {
            assignedVolunteers.add(volunteer);
        }
    }

    void removeVolunteer(Volunteer volunteer) {
        assignedVolunteers.remove(volunteer);
    }
}
