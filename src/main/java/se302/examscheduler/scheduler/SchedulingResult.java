package se302.examscheduler.scheduler;

import java.util.List;

import se302.examscheduler.model.Schedule;

/**
 * Everything the scheduler reports back.
 *
 * @author Serkan
 */
public final class SchedulingResult {

    private final Schedule schedule;
    private final List<String> unscheduledCourses;
    private final List<String> messages;
    private final boolean infeasibilityProven;
    private final Integer suggestedDays;
    private final Integer suggestedSlotsPerDay;
    private final long elapsedMillis;

    SchedulingResult(Schedule schedule, List<String> unscheduledCourses, List<String> messages,
                     boolean infeasibilityProven, Integer suggestedDays, Integer suggestedSlotsPerDay,
                     long elapsedMillis) {
        this.schedule = schedule;
        this.unscheduledCourses = List.copyOf(unscheduledCourses);
        this.messages = List.copyOf(messages);
        this.infeasibilityProven = infeasibilityProven;
        this.suggestedDays = suggestedDays;
        this.suggestedSlotsPerDay = suggestedSlotsPerDay;
        this.elapsedMillis = elapsedMillis;
    }

    // true when every course has an exam and all constraints hold
    public boolean isComplete() {
        return unscheduledCourses.isEmpty() && !schedule.isEmpty();
    }

    // the schedule; partial (some courses missing) when isComplete() is false
    public Schedule schedule() {
        return schedule;
    }

    public List<String> unscheduledCourses() {
        return unscheduledCourses;
    }

    // human readable explanations and warnings, most important first
    public List<String> messages() {
        return messages;
    }

    // true when the search space was exhausted, i.e. no schedule exists for this interval
    public boolean infeasibilityProven() {
        return infeasibilityProven;
    }

    // smallest number of days (with the current slots per day) for which a schedule was found, or null
    public Integer suggestedDays() {
        return suggestedDays;
    }

    // smallest number of slots per day (with the current number of days) for which a schedule was found, or null
    public Integer suggestedSlotsPerDay() {
        return suggestedSlotsPerDay;
    }

    public long elapsedMillis() {
        return elapsedMillis;
    }
}
