package se302.examscheduler.io;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import se302.examscheduler.model.Exam;
import se302.examscheduler.model.RoomAssignment;
import se302.examscheduler.model.Schedule;
import se302.examscheduler.model.ScheduleConfig;

/**
 * Turns a Schedule into the four tables the customer wants to see - per course, per day, per
 * classroom and per student - and writes them as CSV files.
 *
 * @author Zeynep
 */
public final class ScheduleExporter {

    // a named table
    public record Table(String fileName, List<String> headers, List<List<String>> rows) {
    }

    public static final String NOT_SCHEDULED = "(not scheduled)";

    private static final char SEPARATOR = ';';
    private static final String EOL = "\r\n";

    // one row per exam
    public static Table byCourse(Schedule schedule) {
        List<Exam> exams = new ArrayList<>(schedule.exams());
        exams.sort((a, b) -> a.courseCode().compareTo(b.courseCode()));
        List<List<String>> rows = new ArrayList<>();
        for (Exam exam : exams) {
            List<String> row = new ArrayList<>();
            row.add(exam.courseCode());
            row.addAll(when(schedule.config(), exam));
            row.add(exam.roomNames());
            row.add(String.valueOf(exam.studentCount()));
            rows.add(row);
        }
        return new Table("schedule_by_course.csv",
                List.of("Course", "Day", "Date", "Slot", "Time", "Classroom(s)", "Students"), rows);
    }

    // one row per exam in time order
    public static Table byDay(Schedule schedule) {
        List<List<String>> rows = new ArrayList<>();
        for (Exam exam : schedule.exams()) {
            List<String> row = new ArrayList<>(when(schedule.config(), exam));
            row.add(exam.courseCode());
            row.add(exam.roomNames());
            row.add(String.valueOf(exam.studentCount()));
            rows.add(row);
        }
        return new Table("schedule_by_day.csv",
                List.of("Day", "Date", "Slot", "Time", "Course", "Classroom(s)", "Students"), rows);
    }

    // one row per classroom and exam
    public static Table byClassroom(Schedule schedule) {
        List<List<String>> rows = new ArrayList<>();
        for (String room : schedule.usedRooms()) {
            rows.addAll(forClassroom(schedule, room));
        }
        return new Table("schedule_by_classroom.csv",
                List.of("Classroom", "Day", "Date", "Slot", "Time", "Course", "Students"), rows);
    }

    // the rows of byClassroom(Schedule) that belong to one classroom
    public static List<List<String>> forClassroom(Schedule schedule, String room) {
        List<List<String>> rows = new ArrayList<>();
        for (Exam exam : schedule.examsInRoom(room)) {
            List<String> row = new ArrayList<>();
            row.add(room);
            row.addAll(when(schedule.config(), exam));
            row.add(exam.courseCode());
            row.add(String.valueOf(exam.studentsIn(room)));
            rows.add(row);
        }
        return rows;
    }

    // one row per student and exam
    public static Table byStudent(Schedule schedule) {
        List<List<String>> rows = new ArrayList<>();
        for (String student : schedule.students()) {
            rows.addAll(forStudent(schedule, student));
        }
        return new Table("schedule_by_student.csv",
                List.of("Student", "Day", "Date", "Slot", "Time", "Course", "Classroom"), rows);
    }

    // the rows of byStudent(Schedule) that belong to one student
    public static List<List<String>> forStudent(Schedule schedule, String student) {
        List<List<String>> rows = new ArrayList<>();
        for (Exam exam : schedule.examsOfStudent(student)) {
            List<String> row = new ArrayList<>();
            row.add(student);
            row.addAll(when(schedule.config(), exam));
            row.add(exam.courseCode());
            row.add(exam.roomOf(student).name());
            rows.add(row);
        }
        return rows;
    }

    // seating of one exam
    public static List<List<String>> seatingOf(Exam exam) {
        List<List<String>> rows = new ArrayList<>();
        for (RoomAssignment room : exam.rooms()) {
            for (String student : room.studentIds()) {
                rows.add(List.of(student, room.room().name()));
            }
        }
        return rows;
    }

    // day number, date, slot number and time of an exam - the four columns every table shares
    private static List<String> when(ScheduleConfig config, Exam exam) {
        int day = exam.slot().day();
        int slot = exam.slot().slot();
        return List.of(String.valueOf(day + 1), config.dateLabel(day), String.valueOf(slot + 1), config.timeLabel(slot));
    }

    // writes the four tables into the folder and returns the created files
    public List<Path> exportAll(Schedule schedule, Path folder) throws IOException {
        Files.createDirectories(folder);
        List<Path> written = new ArrayList<>();
        for (Table table : List.of(byDay(schedule), byCourse(schedule), byClassroom(schedule), byStudent(schedule))) {
            Path target = folder.resolve(table.fileName());
            write(table, target);
            written.add(target);
        }
        return written;
    }

    public void write(Table table, Path target) throws IOException {
        StringBuilder sb = new StringBuilder("﻿"); // BOM so that Excel recognises UTF-8
        appendRow(sb, table.headers());
        for (List<String> row : table.rows()) {
            appendRow(sb, row);
        }
        Files.writeString(target, sb.toString(), StandardCharsets.UTF_8);
    }

    private static void appendRow(StringBuilder sb, List<String> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                sb.append(SEPARATOR);
            }
            sb.append(escape(cells.get(i)));
        }
        sb.append(EOL);
    }

    private static String escape(String cell) {
        if (cell.indexOf(SEPARATOR) < 0 && cell.indexOf('"') < 0 && cell.indexOf('\n') < 0) {
            return cell;
        }
        return '"' + cell.replace("\"", "\"\"") + '"';
    }
}
