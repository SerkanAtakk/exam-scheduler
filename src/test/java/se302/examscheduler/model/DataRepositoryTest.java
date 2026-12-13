package se302.examscheduler.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * @author Pelin
 */
class DataRepositoryTest {

    @Test
    void enrollCreatesMissingCourseAndStudent() {
        DataRepository data = new DataRepository();
        assertTrue(data.enroll("SE302", "s1"));
        assertFalse(data.enroll("SE302", "s1"), "second enrolment is ignored");
        assertEquals(List.of("s1"), data.students());
        assertEquals(1, data.course("SE302").studentCount());
        assertEquals(List.of("SE302"), data.coursesOf("s1"));
    }

    @Test
    void removingAStudentRemovesItFromEveryAttendanceList() {
        DataRepository data = new DataRepository();
        data.enroll("A", "s1");
        data.enroll("B", "s1");
        data.enroll("B", "s2");
        data.removeStudent("s1");
        assertEquals(0, data.course("A").studentCount());
        assertEquals(List.of("s2"), List.copyOf(data.course("B").studentIds()));
        assertEquals(List.of("s2"), data.students());
    }

    @Test
    void renameCourseKeepsAttendanceAndPosition() {
        DataRepository data = new DataRepository();
        data.enroll("A", "s1");
        data.enroll("B", "s2");
        data.renameCourse("A", "A2");
        assertEquals(List.of("A2", "B"), data.courses().stream().map(Course::code).toList());
        assertTrue(data.course("A2").hasStudent("s1"));
        assertThrows(IllegalArgumentException.class, () -> data.renameCourse("A2", "B"));
    }

    @Test
    void replaceClassroomRejectsDuplicateNames() {
        DataRepository data = new DataRepository();
        data.putClassroom(new Classroom("R1", 10));
        data.putClassroom(new Classroom("R2", 20));
        data.replaceClassroom("R1", new Classroom("R1", 15));
        assertEquals(15, data.classroom("R1").capacity());
        assertEquals(35, data.totalSeats());
        assertThrows(IllegalArgumentException.class, () -> data.replaceClassroom("R1", new Classroom("R2", 5)));
    }

    @Test
    void classroomRejectsInvalidValues() {
        assertThrows(IllegalArgumentException.class, () -> new Classroom(" ", 10));
        assertThrows(IllegalArgumentException.class, () -> new Classroom("R", 0));
    }

    @Test
    void consistencyWarningsMentionEmptyCoursesAndIdleStudents() {
        DataRepository data = new DataRepository();
        data.putClassroom(new Classroom("R1", 1));
        data.addCourse("EMPTY");
        data.addStudent("idle");
        data.enroll("BIG", "s1");
        data.enroll("BIG", "s2");
        List<String> warnings = data.consistencyWarnings();
        assertEquals(3, warnings.size(), warnings.toString());
    }
}
