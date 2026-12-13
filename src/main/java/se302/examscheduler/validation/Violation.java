package se302.examscheduler.validation;

/**
 * One broken rule found by the ScheduleValidator.
 *
 * @author Duru
 */
public record Violation(Type type, String message) {

    public enum Type {
        // a course of the data set has no exam
        COURSE_NOT_SCHEDULED("Course without exam"),
        // a course has more than one exam
        DUPLICATE_EXAM("Course scheduled twice"),
        // an exam is outside the configured days / slots
        SLOT_OUT_OF_RANGE("Exam outside the interval"),
        // a student has two exams in the same slot
        STUDENT_CLASH("Two exams at the same time"),
        // customer constraint 1
        CONSECUTIVE_EXAMS("Consecutive exams"),
        // customer constraint 2
        TOO_MANY_EXAMS_PER_DAY("More than 2 exams a day"),
        // two exams use the same classroom in the same slot
        ROOM_DOUBLE_BOOKED("Classroom used twice"),
        // more students than seats in a classroom
        ROOM_OVER_CAPACITY("Classroom over capacity"),
        // the students seated for an exam are not exactly the attendance list of the course
        SEATING_MISMATCH("Seating does not match attendance list");

        private final String label;

        Type(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    @Override
    public String toString() {
        return type.label() + ": " + message;
    }
}
