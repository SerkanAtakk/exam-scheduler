package se302.examscheduler.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import se302.examscheduler.model.Classroom;
import se302.examscheduler.model.Exam;
import se302.examscheduler.model.RoomAssignment;
import se302.examscheduler.model.Schedule;
import se302.examscheduler.model.ScheduleConfig;
import se302.examscheduler.model.TimeSlot;

/**
 * @author Zeynep
 */
class ScheduleExporterTest {

    private Schedule schedule;

    @BeforeEach
    void setUp() {
        Classroom r1 = new Classroom("R1", 2);
        Classroom r2 = new Classroom("R2", 2);
        ScheduleConfig config = new ScheduleConfig(2, 3);
        config.setStartDate(LocalDate.of(2025, 11, 3)); // a Monday
        schedule = new Schedule(config, List.of(
                new Exam("MATH", new TimeSlot(1, 0), List.of(new RoomAssignment(r1, List.of("s1")))),
                new Exam("BIG", new TimeSlot(0, 2), List.of(
                        new RoomAssignment(r1, List.of("s1", "s2")),
                        new RoomAssignment(r2, List.of("s3"))))));
    }

    @Test
    void byDayIsInTimeOrder() {
        ScheduleExporter.Table table = ScheduleExporter.byDay(schedule);
        assertEquals(List.of("Day", "Date", "Slot", "Time", "Course", "Classroom(s)", "Students"), table.headers());
        assertEquals(List.of("1", "Mon 03.11.2025", "3", "14:00-16:00", "BIG", "R1, R2", "3"), table.rows().get(0));
        assertEquals(List.of("2", "Tue 04.11.2025", "1", "09:00-11:00", "MATH", "R1", "1"), table.rows().get(1));
    }

    @Test
    void byCourseIsSortedByCourseCode() {
        List<List<String>> rows = ScheduleExporter.byCourse(schedule).rows();
        assertEquals(List.of("BIG", "MATH"), rows.stream().map(r -> r.get(0)).toList());
    }

    @Test
    void byClassroomCountsOnlyTheStudentsOfThatClassroom() {
        List<List<String>> r1 = ScheduleExporter.forClassroom(schedule, "R1");
        List<List<String>> r2 = ScheduleExporter.forClassroom(schedule, "R2");
        assertEquals(2, r1.size());
        assertEquals("2", r1.get(0).get(6), "two of the three BIG students sit in R1");
        assertEquals(1, r2.size());
        assertEquals("1", r2.get(0).get(6));
        assertEquals(3, ScheduleExporter.byClassroom(schedule).rows().size());
    }

    @Test
    void byStudentShowsThePersonalClassroom() {
        List<List<String>> s1 = ScheduleExporter.forStudent(schedule, "s1");
        assertEquals(2, s1.size());
        assertEquals(List.of("s1", "1", "Mon 03.11.2025", "3", "14:00-16:00", "BIG", "R1"), s1.get(0));
        assertEquals("R2", ScheduleExporter.forStudent(schedule, "s3").get(0).get(6));
        assertEquals(4, ScheduleExporter.byStudent(schedule).rows().size());
    }

    @Test
    void seatingListsEveryStudentWithTheClassroom() {
        List<List<String>> seating = ScheduleExporter.seatingOf(schedule.examOf("BIG"));
        assertEquals(List.of(List.of("s1", "R1"), List.of("s2", "R1"), List.of("s3", "R2")), seating);
    }

    @Test
    void exportWritesFourCsvFilesAndQuotesSeparators(@TempDir Path dir) throws IOException {
        List<Path> files = new ScheduleExporter().exportAll(schedule, dir);
        assertEquals(4, files.size());
        for (Path file : files) {
            assertTrue(Files.size(file) > 0, file.toString());
        }
        List<String> lines = Files.readAllLines(dir.resolve("schedule_by_day.csv"));
        assertEquals("﻿Day;Date;Slot;Time;Course;Classroom(s);Students", lines.get(0));
        assertEquals("1;Mon 03.11.2025;3;14:00-16:00;BIG;R1, R2;3", lines.get(1));

        ScheduleExporter.Table tricky = new ScheduleExporter.Table("t.csv", List.of("A"), List.of(List.of("x;\"y\"")));
        new ScheduleExporter().write(tricky, dir.resolve("t.csv"));
        assertEquals("\"x;\"\"y\"\"\"", Files.readAllLines(dir.resolve("t.csv")).get(1));
    }
}
