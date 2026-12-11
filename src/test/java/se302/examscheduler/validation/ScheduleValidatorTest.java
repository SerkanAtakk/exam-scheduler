package se302.examscheduler.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import se302.examscheduler.model.Classroom;
import se302.examscheduler.model.DataRepository;
import se302.examscheduler.model.Exam;
import se302.examscheduler.model.RoomAssignment;
import se302.examscheduler.model.Schedule;
import se302.examscheduler.model.ScheduleConfig;
import se302.examscheduler.model.TimeSlot;

/**
 * Every rule is broken on purpose once, with hand-written schedules.
 *
 * @author Duru
 */
class ScheduleValidatorTest {

    private final ScheduleValidator validator = new ScheduleValidator();
    private final Classroom r1 = new Classroom("R1", 2);
    private final Classroom r2 = new Classroom("R2", 2);
    private final ScheduleConfig config = new ScheduleConfig(2, 4);
    private DataRepository data;

    @BeforeEach
    void setUp() {
        data = new DataRepository();
        data.putClassroom(r1);
        data.putClassroom(r2);
        data.enroll("A", "s1");
        data.enroll("B", "s1");
        data.enroll("C", "s1");
    }

    private static Exam exam(String course, int day, int slot, Classroom room, String... students) {
        return new Exam(course, new TimeSlot(day, slot), List.of(new RoomAssignment(room, List.of(students))));
    }

    private Set<Violation.Type> typesOf(Exam... exams) {
        return validator.validate(new Schedule(config, List.of(exams)), data).stream()
                .map(Violation::type)
                .collect(Collectors.toSet());
    }

    @Test
    void validScheduleHasNoViolations() {
        assertTrue(typesOf(
                exam("A", 0, 0, r1, "s1"),
                exam("B", 0, 2, r1, "s1"),
                exam("C", 1, 0, r1, "s1")).isEmpty());
    }

    @Test
    void detectsMissingCourse() {
        assertEquals(Set.of(Violation.Type.COURSE_NOT_SCHEDULED), typesOf(
                exam("A", 0, 0, r1, "s1"),
                exam("B", 0, 2, r1, "s1")));
    }

    @Test
    void detectsTwoExamsAtTheSameTime() {
        assertEquals(Set.of(Violation.Type.STUDENT_CLASH), typesOf(
                exam("A", 0, 0, r1, "s1"),
                exam("B", 0, 0, r2, "s1"),
                exam("C", 1, 0, r1, "s1")));
    }

    @Test
    void detectsConsecutiveExams() {
        assertEquals(Set.of(Violation.Type.CONSECUTIVE_EXAMS), typesOf(
                exam("A", 0, 1, r1, "s1"),
                exam("B", 0, 2, r1, "s1"),
                exam("C", 1, 0, r1, "s1")));
    }

    @Test
    void lastSlotOfADayAndFirstSlotOfTheNextDayAreNotConsecutive() {
        assertTrue(typesOf(
                exam("A", 0, 3, r1, "s1"),
                exam("B", 1, 0, r1, "s1"),
                exam("C", 1, 2, r1, "s1")).isEmpty());
    }

    @Test
    void detectsMoreThanTwoExamsADay() {
        ScheduleConfig longDay = new ScheduleConfig(1, 5);
        List<Violation> violations = validator.validate(new Schedule(longDay, List.of(
                exam("A", 0, 0, r1, "s1"),
                exam("B", 0, 2, r1, "s1"),
                exam("C", 0, 4, r1, "s1"))), data);
        assertEquals(List.of(Violation.Type.TOO_MANY_EXAMS_PER_DAY), violations.stream().map(Violation::type).toList());
    }

    @Test
    void detectsClassroomUsedTwiceAndOverCapacity() {
        data.enroll("D", "s2");
        data.enroll("D", "s3");
        data.enroll("D", "s4");
        assertEquals(Set.of(Violation.Type.ROOM_DOUBLE_BOOKED, Violation.Type.ROOM_OVER_CAPACITY), typesOf(
                exam("A", 0, 0, r1, "s1"),
                exam("B", 0, 2, r1, "s1"),
                exam("C", 1, 0, r1, "s1"),
                exam("D", 0, 0, r1, "s2", "s3", "s4")));
    }

    @Test
    void detectsWrongSeatingAndSlotOutsideInterval() {
        assertEquals(Set.of(Violation.Type.SEATING_MISMATCH, Violation.Type.SLOT_OUT_OF_RANGE), typesOf(
                exam("A", 0, 0, r1, "s1"),
                exam("B", 0, 2, r1, "someone-else"),
                exam("C", 5, 0, r1, "s1")));
    }

    @Test
    void detectsCourseScheduledTwice() {
        assertTrue(typesOf(
                exam("A", 0, 0, r1, "s1"),
                exam("A", 1, 2, r1, "s1"),
                exam("B", 0, 2, r1, "s1"),
                exam("C", 1, 0, r1, "s1")).contains(Violation.Type.DUPLICATE_EXAM));
    }
}
