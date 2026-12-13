package se302.examscheduler.scheduler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import se302.examscheduler.io.CsvImporter;
import se302.examscheduler.model.Classroom;
import se302.examscheduler.model.DataRepository;
import se302.examscheduler.model.Exam;
import se302.examscheduler.model.OptimizationGoal;
import se302.examscheduler.model.RoomPolicy;
import se302.examscheduler.model.Schedule;
import se302.examscheduler.model.ScheduleConfig;
import se302.examscheduler.validation.ScheduleValidator;
import se302.examscheduler.validation.Violation;

/**
 * @author Serkan
 */
class ExamSchedulerTest {

    private final ExamScheduler scheduler = new ExamScheduler();
    private final ScheduleValidator validator = new ScheduleValidator();

    private static DataRepository sampleData() throws IOException {
        DataRepository data = new DataRepository();
        new CsvImporter().importFolder(Path.of("sample-data"), data);
        return data;
    }

    private void assertValid(SchedulingResult result, DataRepository data) {
        List<Violation> violations = validator.validate(result.schedule(), data);
        assertTrue(violations.isEmpty(), violations.toString());
        assertTrue(result.isComplete());
    }

    @Test
    void independentCoursesShareTheFirstSlot() {
        DataRepository data = new DataRepository();
        data.putClassroom(new Classroom("R1", 10));
        data.putClassroom(new Classroom("R2", 10));
        data.enroll("A", "s1");
        data.enroll("B", "s2");
        ScheduleConfig config = new ScheduleConfig(1, 1);

        SchedulingResult result = scheduler.schedule(data, config);
        assertValid(result, data);
        assertEquals(2, result.schedule().examsAt(0, 0).size());
    }

    @Test
    void aStudentNeverHasConsecutiveExamsOrMoreThanTwoADay() {
        DataRepository data = new DataRepository();
        data.putClassroom(new Classroom("R1", 10));
        for (String course : List.of("A", "B", "C", "D")) {
            data.enroll(course, "busy");
        }
        // 4 exams, max 2 per day -> 2 days are necessary and sufficient with 3 slots (1st and 3rd).
        SchedulingResult result = scheduler.schedule(data, new ScheduleConfig(2, 3));
        assertValid(result, data);
        for (int day = 0; day < 2; day++) {
            assertEquals(2, result.schedule().examsOnDay(day).size());
            assertTrue(result.schedule().examsAt(day, 1).isEmpty(), "the middle slot is the student's break");
        }
    }

    @Test
    void reportsNoSolutionAndSuggestsMoreDays() {
        DataRepository data = new DataRepository();
        data.putClassroom(new Classroom("R1", 10));
        for (String course : List.of("A", "B", "C", "D", "E")) {
            data.enroll(course, "busy");
        }
        SchedulingResult result = scheduler.schedule(data, new ScheduleConfig(2, 4));

        assertFalse(result.isComplete());
        assertEquals(1, result.unscheduledCourses().size());
        assertEquals(3, result.suggestedDays(), "5 exams of one student need 3 days");
        assertTrue(validator.validateConstraints(result.schedule(), data).isEmpty(),
                "the partial schedule still respects every constraint");
    }

    @Test
    void largeCourseIsSplitOverSeveralClassrooms() {
        DataRepository data = new DataRepository();
        data.putClassroom(new Classroom("Small", 10));
        data.putClassroom(new Classroom("Medium", 20));
        data.putClassroom(new Classroom("Large", 30));
        for (int i = 0; i < 45; i++) {
            data.enroll("BIG", "s" + i);
        }
        SchedulingResult result = scheduler.schedule(data, new ScheduleConfig(1, 1));
        assertValid(result, data);
        Exam exam = result.schedule().examOf("BIG");
        assertEquals("Large, Medium", exam.roomNames());
        assertEquals(45, exam.studentCount());
    }

    @Test
    void courseLargerThanAllClassroomsIsReportedButTheRestIsScheduled() {
        DataRepository data = new DataRepository();
        data.putClassroom(new Classroom("R1", 2));
        for (int i = 0; i < 5; i++) {
            data.enroll("HUGE", "h" + i);
        }
        data.enroll("OK", "s1");
        SchedulingResult result = scheduler.schedule(data, new ScheduleConfig(2, 2));
        assertEquals(List.of("HUGE"), result.unscheduledCourses());
        assertNotNull(result.schedule().examOf("OK"));
        assertFalse(result.isComplete());
    }

    @Test
    void smallestClassroomThatFitsIsChosen() {
        DataRepository data = new DataRepository();
        data.putClassroom(new Classroom("Big", 100));
        data.putClassroom(new Classroom("Small", 5));
        data.enroll("A", "s1");
        data.enroll("A", "s2");
        SchedulingResult result = scheduler.schedule(data, new ScheduleConfig(1, 1));
        assertEquals("Small", result.schedule().examOf("A").roomNames());
    }

    @Test
    void customerSampleDoesNotFitIntoFiveDaysOfFourSlots() throws IOException {
        DataRepository data = sampleData();
        SchedulingResult result = scheduler.schedule(data, new ScheduleConfig(5, 4), 1_000);

        assertFalse(result.isComplete());
        assertFalse(result.unscheduledCourses().isEmpty());
        assertNotNull(result.suggestedDays());
        assertTrue(validator.validateConstraints(result.schedule(), data).isEmpty());

        // The suggestion must really work.
        SchedulingResult extended = scheduler.schedule(data, new ScheduleConfig(result.suggestedDays(), 4));
        assertValid(extended, data);
    }

    @ParameterizedTest
    @EnumSource(OptimizationGoal.class)
    void customerSampleIsScheduledForEveryGoal(OptimizationGoal goal) throws IOException {
        DataRepository data = sampleData();
        ScheduleConfig config = new ScheduleConfig(12, 4);
        config.setGoal(goal);
        SchedulingResult result = scheduler.schedule(data, config);
        assertValid(result, data);
        assertEquals(20, result.schedule().exams().size());
    }

    @Test
    void minimizeDaysLeavesTheLastDaysFree() throws IOException {
        DataRepository data = sampleData();
        ScheduleConfig balanced = new ScheduleConfig(15, 4);
        ScheduleConfig compact = new ScheduleConfig(15, 4);
        compact.setGoal(OptimizationGoal.MINIMIZE_DAYS);

        Schedule spread = scheduler.schedule(data, balanced).schedule();
        Schedule packed = scheduler.schedule(data, compact).schedule();

        assertTrue(packed.daysUsed() < spread.daysUsed(), packed.daysUsed() + " vs " + spread.daysUsed());
        int lastDay = packed.exams().stream().mapToInt(e -> e.slot().day()).max().orElseThrow();
        assertEquals(packed.daysUsed() - 1, lastDay, "used days are at the start of the interval");
    }

    @Test
    void crowdedFirstPutsTheBusiestDayFirst() {
        DataRepository data = new DataRepository();
        data.putClassroom(new Classroom("R1", 50));
        data.enroll("TINY", "x");
        data.enroll("TINY2", "x");
        data.enroll("TINY3", "x"); // forces a second day for student x
        for (int i = 0; i < 30; i++) {
            data.enroll("BIG", "b" + i);
        }
        ScheduleConfig config = new ScheduleConfig(3, 3);
        config.setGoal(OptimizationGoal.CROWDED_FIRST);
        Schedule first = scheduler.schedule(data, config).schedule();
        assertEquals(0, first.examOf("BIG").slot().day());

        config.setGoal(OptimizationGoal.CROWDED_LAST);
        Schedule last = scheduler.schedule(data, config).schedule();
        int bigDay = last.examOf("BIG").slot().day();
        assertEquals(last.exams().stream().mapToInt(e -> e.slot().day()).max().orElseThrow(), bigDay);
    }

    @Test
    void balancedRoomPolicyUsesMoreClassrooms() throws IOException {
        DataRepository data = sampleData();
        ScheduleConfig fewest = new ScheduleConfig(12, 4);
        ScheduleConfig balanced = new ScheduleConfig(12, 4);
        balanced.setRoomPolicy(RoomPolicy.BALANCED_USAGE);

        SchedulingResult a = scheduler.schedule(data, fewest);
        SchedulingResult b = scheduler.schedule(data, balanced);
        assertValid(a, data);
        assertValid(b, data);
        assertTrue(b.schedule().usedRooms().size() > a.schedule().usedRooms().size());
    }

    @Test
    void randomDataSetsAlwaysProduceValidSchedules() {
        Random random = new Random(302);
        for (int round = 0; round < 15; round++) {
            DataRepository data = new DataRepository();
            int rooms = 2 + random.nextInt(5);
            for (int r = 0; r < rooms; r++) {
                data.putClassroom(new Classroom("R" + r, 10 + random.nextInt(40)));
            }
            int courses = 5 + random.nextInt(25);
            int students = 50 + random.nextInt(250);
            for (int c = 0; c < courses; c++) {
                int size = 5 + random.nextInt(50);
                for (int i = 0; i < size; i++) {
                    data.enroll("C" + c, "S" + random.nextInt(students));
                }
            }
            ScheduleConfig config = new ScheduleConfig(3 + random.nextInt(8), 2 + random.nextInt(4));
            config.setGoal(OptimizationGoal.values()[round % OptimizationGoal.values().length]);
            config.setRoomPolicy(RoomPolicy.values()[round % 2]);

            SchedulingResult result = scheduler.schedule(data, config, 500);
            List<Violation> violations = validator.validateConstraints(result.schedule(), data);
            assertTrue(violations.isEmpty(), "round " + round + ": " + violations);
            assertEquals(courses, result.schedule().exams().size() + result.unscheduledCourses().size());
            if (result.isComplete()) {
                assertTrue(validator.validate(result.schedule(), data).isEmpty());
            }
        }
    }
}
