package com.nonprofit.pattern.strategy.matching;

import com.nonprofit.model.Availability;
import com.nonprofit.model.Task;
import com.nonprofit.model.Volunteer;

/** 1 if the volunteer is usually free when the task's event starts, otherwise 0. */
public class AvailabilityMatchingStrategy implements IMatchingStrategy {

    @Override
    public double score(Volunteer volunteer, Task task) {
        return volunteer.getAvailability().contains(Availability.of(task.getEvent().getDate())) ? 1 : 0;
    }

    @Override
    public String getName() {
        return "Best availability";
    }
}
