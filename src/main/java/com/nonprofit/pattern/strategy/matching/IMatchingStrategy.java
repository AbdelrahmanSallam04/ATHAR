package com.nonprofit.pattern.strategy.matching;

import com.nonprofit.model.Task;
import com.nonprofit.model.Volunteer;

/**
 * Strategy interface for ranking volunteers for a task (UML: IMatchingStrategy).
 * The event manager picks the strategy; VolunteerMatcher ranks with whichever is set.
 */
public interface IMatchingStrategy {

    /** How well the volunteer suits the task, from 0 (not at all) to 1 (perfectly). */
    double score(Volunteer volunteer, Task task);

    /** Shown in the manager's list of rankings, e.g. "Best skills". */
    String getName();
}
