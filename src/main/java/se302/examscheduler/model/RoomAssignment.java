package se302.examscheduler.model;

import java.util.List;

/**
 * The part of an exam that takes place in one classroom.
 *
 * @author Pelin
 */
public record RoomAssignment(Classroom room, List<String> studentIds) {

    public RoomAssignment {
        studentIds = List.copyOf(studentIds);
    }

    public int studentCount() {
        return studentIds.size();
    }
}
