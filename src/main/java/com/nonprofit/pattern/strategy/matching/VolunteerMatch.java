package com.nonprofit.pattern.strategy.matching;

import com.nonprofit.model.Volunteer;

import java.util.List;

/** One ranked volunteer: their score (0 to 1) and what the manager should know before assigning. */
public record VolunteerMatch(Volunteer volunteer, double score, List<String> warnings) {
}
