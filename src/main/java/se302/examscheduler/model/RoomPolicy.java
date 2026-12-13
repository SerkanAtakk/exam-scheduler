package se302.examscheduler.model;

/**
 * How classrooms are picked for the exams that share a time slot.
 *
 * @author Serkan
 */
public enum RoomPolicy {

    FEWEST_ROOMS("Use as few classrooms as possible",
            "Each exam gets the smallest classroom that fits; the same classrooms are reused."),
    BALANCED_USAGE("Balance classroom usage",
            "Exams are distributed over all classrooms so every classroom is used a similar number of times.");

    private final String label;
    private final String description;

    RoomPolicy(String label, String description) {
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
