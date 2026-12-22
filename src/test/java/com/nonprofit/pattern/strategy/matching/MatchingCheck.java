package com.nonprofit.pattern.strategy.matching;

import com.nonprofit.model.Availability;
import com.nonprofit.model.Task;
import com.nonprofit.model.Volunteer;
import com.nonprofit.model.Workshop;
import com.nonprofit.model.enums.PartOfDay;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Set;

/** Self-check of the ranking: run main(). The project has no test library. */
public class MatchingCheck {

    public static void main(String[] args) {
        Workshop event = new Workshop("Teacher", "");
        // 25 December 2026 is a Friday
        event.setDetails("First aid day", Date.from(LocalDateTime.of(2026, 12, 25, 10, 0)
                .atZone(ZoneId.systemDefault()).toInstant()), "Cairo", 20);
        Task task = new Task("Help guests", List.of("First aid", "Driving"));
        event.addTask(task);

        Volunteer full = volunteer("Sara", List.of("first aid", "Driving"), List.of("Workshop"), DayOfWeek.FRIDAY);
        Volunteer half = volunteer("Omar", List.of("Driving"), List.of(), DayOfWeek.FRIDAY);
        Volunteer fan = volunteer("Ali", List.of(), List.of("Workshop"), DayOfWeek.MONDAY);

        check(new BestOverallStrategy().score(full, task), 1.0);
        check(new BestOverallStrategy().score(half, task), 0.55);
        check(new BestOverallStrategy().score(fan, task), 0.2);
        check(new SkillMatchingStrategy().score(half, task), 0.5);

        Task simple = new Task("Welcome guests", List.of());
        event.addTask(simple);
        check(new SkillMatchingStrategy().score(fan, simple), 1.0);

        VolunteerMatcher matcher = new VolunteerMatcher(new BestOverallStrategy());
        expect(names(matcher.rank(List.of(fan, half, full), task)), List.of("Sara", "Omar", "Ali"));
        matcher.setStrategy(new PreferenceMatchingStrategy());
        expect(names(matcher.rank(List.of(full, half, fan), task)), List.of("Ali", "Sara", "Omar"));
        expect(matcher.rank(List.of(fan), task).get(0).warnings(),
                List.of("Missing skills: First aid, Driving", "Not usually free on Fri morning"));

        expect(PartOfDay.of(LocalTime.of(11, 59)), PartOfDay.MORNING);
        expect(PartOfDay.of(LocalTime.NOON), PartOfDay.AFTERNOON);
        expect(PartOfDay.of(LocalTime.of(17, 0)), PartOfDay.EVENING);
        System.out.println("Matching check passed");
    }

    private static Volunteer volunteer(String name, List<String> skills, List<String> preferences, DayOfWeek day) {
        Volunteer volunteer = new Volunteer(name, name, "");
        volunteer.setSkills(skills);
        volunteer.setPreferences(preferences);
        volunteer.setAvailability(Set.of(new Availability(day, PartOfDay.MORNING)));
        return volunteer;
    }

    private static List<String> names(List<VolunteerMatch> matches) {
        return matches.stream().map(m -> m.volunteer().getName()).toList();
    }

    private static void check(double actual, double expected) {
        if (Math.abs(actual - expected) > 1e-9) {
            throw new AssertionError("expected " + expected + " but got " + actual);
        }
    }

    private static void expect(Object actual, Object expected) {
        if (!expected.equals(actual)) {
            throw new AssertionError("expected " + expected + " but got " + actual);
        }
    }
}
