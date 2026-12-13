package se302.examscheduler.model;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * A course together with its attendance list (the IDs of the registered students).
 *
 * @author Pelin
 */
public final class Course {

    private final String code;
    private final Set<String> studentIds = new LinkedHashSet<>();

    public Course(String code) {
        Objects.requireNonNull(code, "code");
        this.code = code.trim();
        if (this.code.isEmpty()) {
            throw new IllegalArgumentException("Course code cannot be empty.");
        }
    }

    public Course(String code, Collection<String> studentIds) {
        this(code);
        studentIds.forEach(this::addStudent);
    }

    public String code() {
        return code;
    }

    // read-only view of the attendance list, in file order
    public Set<String> studentIds() {
        return Collections.unmodifiableSet(studentIds);
    }

    public int studentCount() {
        return studentIds.size();
    }

    public boolean hasStudent(String studentId) {
        return studentIds.contains(studentId);
    }

    // returns false if the student was already registered or the id is blank
    boolean addStudent(String studentId) {
        if (studentId == null || studentId.isBlank()) {
            return false;
        }
        return studentIds.add(studentId.trim());
    }

    boolean removeStudent(String studentId) {
        return studentIds.remove(studentId);
    }

    void clearStudents() {
        studentIds.clear();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Course other && code.equals(other.code);
    }

    @Override
    public int hashCode() {
        return code.hashCode();
    }

    @Override
    public String toString() {
        return code;
    }
}
