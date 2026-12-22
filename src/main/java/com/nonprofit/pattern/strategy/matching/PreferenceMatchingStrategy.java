package com.nonprofit.pattern.strategy.matching;

import com.nonprofit.model.Task;
import com.nonprofit.model.Volunteer;

/** 1 if the volunteer enjoys this type of event, otherwise 0. */
public class PreferenceMatchingStrategy implements IMatchingStrategy {

    @Override
    public double score(Volunteer volunteer, Task task) {
        String type = task.getEvent().getTypeLabel();
        return volunteer.getPreferences().stream().anyMatch(type::equalsIgnoreCase) ? 1 : 0;
    }

    @Override
    public String getName() {
        return "Best preference";
    }
}
