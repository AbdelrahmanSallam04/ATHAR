package com.nonprofit.pattern.strategy.matching;

import com.nonprofit.model.Task;
import com.nonprofit.model.Volunteer;

/** Combines the other strategies: 50% skills, 30% availability, 20% preference. */
public class BestOverallStrategy implements IMatchingStrategy {

    private final IMatchingStrategy skills = new SkillMatchingStrategy();
    private final IMatchingStrategy availability = new AvailabilityMatchingStrategy();
    private final IMatchingStrategy preference = new PreferenceMatchingStrategy();

    @Override
    public double score(Volunteer volunteer, Task task) {
        return 0.5 * skills.score(volunteer, task)
                + 0.3 * availability.score(volunteer, task)
                + 0.2 * preference.score(volunteer, task);
    }

    @Override
    public String getName() {
        return "Best overall";
    }
}
