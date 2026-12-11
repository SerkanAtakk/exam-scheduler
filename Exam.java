package se302.examscheduler.model;

import java.util.List;
import java.util.stream.Collectors;

/**
 * A scheduled exam.
 *
 * @author Pelin
 */
public record Exam(String courseCode, TimeSlot slot, List<RoomAssignment> rooms) {

    public Exam {
        rooms = List.copyOf(rooms);
    }

    public int studentCount() {
        return rooms.stream().mapToInt(RoomAssignment::studentCount).sum();
    }

    // "Classroom_01" or "Classroom_01, Classroom_02" when the exam is split
    public String roomNames() {
        return rooms.stream().map(r -> r.room().name()).collect(Collectors.joining(", "));
    }

    public boolean usesRoom(String roomName) {
        return rooms.stream().anyMatch(r -> r.room().name().equals(roomName));
    }

    public boolean hasStudent(String studentId) {
        return rooms.stream().anyMatch(r -> r.studentIds().contains(studentId));
    }

    // the classroom where this student sits, or null when the student does not take this exam
    public Classroom roomOf(String studentId) {
        for (RoomAssignment assignment : rooms) {
            if (assignment.studentIds().contains(studentId)) {
                return assignment.room();
            }
        }
        return null;
    }

    // number of students of this exam seated in the given classroom
    public int studentsIn(String roomName) {
        return rooms.stream()
                .filter(r -> r.room().name().equals(roomName))
                .mapToInt(RoomAssignment::studentCount)
                .sum();
    }
}
