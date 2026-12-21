package com.nonprofit.pattern.command;

import com.nonprofit.model.Task;
import com.nonprofit.model.Volunteer;

/**
 * ConcreteCommand that assigns a task to a volunteer (receiver: Volunteer).
 * undo() unassigns it again.
 */
public class AssignTaskCommand implements IManagerCommand {

    private final Volunteer volunteer;
    private final Task task;
    private boolean executed;

    public AssignTaskCommand(Volunteer volunteer, Task task) {
        this.volunteer = volunteer;
        this.task = task;
    }

    @Override
    public void execute() {
        if (volunteer == null || task == null) {
            throw new IllegalStateException("Choose a volunteer and a task.");
        }
        if (volunteer.getAssignedTasks().contains(task)) {
            throw new IllegalStateException(volunteer.getName() + " is already assigned to \""
                    + task.getDescription() + "\".");
        }
        volunteer.assignTask(task);
        executed = true;
    }

    @Override
    public void undo() {
        if (executed) {
            volunteer.unassignTask(task);
            executed = false;
        }
    }

    @Override
    public String getDescription() {
        if (volunteer == null || task == null) {
            return "Assign task";
        }
        return "Assigned \"" + task.getDescription() + "\" to " + volunteer.getName();
    }

    public Volunteer getVolunteer() {
        return volunteer;
    }

    public Task getTask() {
        return task;
    }
}
