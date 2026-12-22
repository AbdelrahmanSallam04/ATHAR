package com.nonprofit.pattern.strategy.matching;

import com.nonprofit.model.Task;
import com.nonprofit.model.Volunteer;

import java.util.List;

/** The share of the task's required skills that the volunteer has. */
public class SkillMatchingStrategy implements IMatchingStrategy {

    @Override
    public double score(Volunteer volunteer, Task task) {
        int required = task.getRequiredSkills().size();
        return required == 0 ? 1 : 1 - (double) missingSkills(volunteer, task).size() / required;
    }

    static List<String> missingSkills(Volunteer volunteer, Task task) {
        return task.getRequiredSkills().stream()
                .filter(skill -> volunteer.getSkills().stream().noneMatch(skill::equalsIgnoreCase))
                .toList();
    }

    @Override
    public String getName() {
        return "Best skills";
    }
}
