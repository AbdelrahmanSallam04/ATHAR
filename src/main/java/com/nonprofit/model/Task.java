package com.nonprofit.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A job to be done at an event (UML: Task). Event *-- Task, and Task * -- * Volunteer:
 * the assignment is kept on both sides by Volunteer.assignTask() / unassignTask().
 *
 * Kept in memory with its event until the Events module saves events to the database.
 */
public class Task {

    private final String description;
    private final List<String> requiredSkills;
    private final List<Volunteer> assignedVolunteers = new ArrayList<>();

    public Task(String description, List<String> requiredSkills) {
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Describe the task.");
        }
        this.description = description.trim();
        this.requiredSkills = requiredSkills == null ? List.of() : List.copyOf(requiredSkills);
    }

    public String getDescription() {
        return description;
    }

    public List<String> getRequiredSkills() {
        return requiredSkills;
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
