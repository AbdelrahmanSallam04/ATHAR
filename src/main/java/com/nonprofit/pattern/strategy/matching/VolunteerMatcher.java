package com.nonprofit.pattern.strategy.matching;

import com.nonprofit.model.Availability;
import com.nonprofit.model.Task;
import com.nonprofit.model.Volunteer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/** Context of the matching Strategy: ranks volunteers for a task with the chosen strategy. */
public class VolunteerMatcher {

    private IMatchingStrategy strategy;

    public VolunteerMatcher(IMatchingStrategy strategy) {
        setStrategy(strategy);
    }

    public void setStrategy(IMatchingStrategy strategy) {
        if (strategy == null) {
            throw new IllegalArgumentException("Choose how to rank the volunteers.");
        }
        this.strategy = strategy;
    }

    /** Best match first; equal scores by name. Warnings don't depend on the strategy. */
    public List<VolunteerMatch> rank(Collection<Volunteer> volunteers, Task task) {
        return volunteers.stream()
                .map(v -> new VolunteerMatch(v, strategy.score(v, task), warnings(v, task)))
                .sorted(Comparator.comparingDouble(VolunteerMatch::score).reversed()
                        .thenComparing(m -> m.volunteer().getName(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static List<String> warnings(Volunteer volunteer, Task task) {
        List<String> warnings = new ArrayList<>();
        List<String> missing = SkillMatchingStrategy.missingSkills(volunteer, task);
        if (!missing.isEmpty()) {
            warnings.add("Missing skills: " + String.join(", ", missing));
        }
        Availability start = Availability.of(task.getEvent().getDate());
        if (volunteer.getAvailability().isEmpty()) {
            warnings.add("Has not set their free times");
        } else if (!volunteer.getAvailability().contains(start)) {
            warnings.add("Not usually free on " + start.getLabel());
        }
        return warnings;
    }
}
