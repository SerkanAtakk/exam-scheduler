package se302.examscheduler.model;

/**
 * What the scheduler should optimise once the hard constraints are satisfied.
 *
 * @author Serkan
 */
public enum OptimizationGoal {

    BALANCED("Spread exams evenly over the interval",
            "Every day gets roughly the same number of exams."),
    MINIMIZE_DAYS("Finish in the minimum number of days",
            "Exams are packed into as few days as possible; the remaining days stay free."),
    CROWDED_FIRST("Crowded days at the beginning",
            "Days with the most exam-takers (large courses) are placed at the start of the interval."),
    CROWDED_LAST("Crowded days at the end",
            "Days with the most exam-takers (large courses) are placed at the end of the interval.");

    private final String label;
    private final String description;

    OptimizationGoal(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    @Override
    public String toString() {
        return label;
    }
}
