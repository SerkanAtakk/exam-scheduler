package se302.examscheduler.model;

import java.util.Objects;

/**
 * A classroom that can host exams.
 *
 * @author Pelin
 */
public record Classroom(String name, int capacity) {

    public Classroom {
        Objects.requireNonNull(name, "name");
        name = name.trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Classroom name cannot be empty.");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity of " + name + " must be a positive number.");
        }
    }

    @Override
    public String toString() {
        return name + " (" + capacity + " seats)";
    }
}
