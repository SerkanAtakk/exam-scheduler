package se302.examscheduler.validation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import se302.examscheduler.model.Course;
import se302.examscheduler.model.DataRepository;
import se302.examscheduler.model.Exam;
import se302.examscheduler.model.RoomAssignment;
import se302.examscheduler.model.Schedule;
import se302.examscheduler.model.ScheduleConfig;
import se302.examscheduler.model.TimeSlot;

/**
 * Independent check of a finished schedule.
 *
 * @author Duru
 */
public final class ScheduleValidator {

    // returns all violations, empty list = schedule is valid and complete
    public List<Violation> validate(Schedule schedule, DataRepository data) {
        List<Violation> violations = new ArrayList<>();
        ScheduleConfig config = schedule.config();
        checkCoverage(schedule, data, violations);
        checkSlotsAndRooms(schedule, config, violations);
        checkStudents(schedule, config, violations);
        return violations;
    }

    // only the customer's hard constraints and classroom rules, ignoring courses that are not scheduled
    public List<Violation> validateConstraints(Schedule schedule, DataRepository data) {
        return validate(schedule, data).stream()
                .filter(v -> v.type() != Violation.Type.COURSE_NOT_SCHEDULED)
                .toList();
    }

    private void checkCoverage(Schedule schedule, DataRepository data, List<Violation> out) {
        Map<String, Integer> examCount = new HashMap<>();
        for (Exam exam : schedule.exams()) {
            examCount.merge(exam.courseCode(), 1, Integer::sum);
        }
        for (Course course : data.courses()) {
            int count = examCount.getOrDefault(course.code(), 0);
            if (count == 0) {
                out.add(new Violation(Violation.Type.COURSE_NOT_SCHEDULED, course.code() + " has no exam."));
            } else if (count > 1) {
                out.add(new Violation(Violation.Type.DUPLICATE_EXAM, course.code() + " has " + count + " exams."));
            }
        }
        for (Exam exam : schedule.exams()) {
            Course course = data.course(exam.courseCode());
            if (course == null) {
                continue; // the course was removed after scheduling; the UI marks the schedule as outdated
            }
            Set<String> seated = new HashSet<>();
            int seats = 0;
            for (RoomAssignment room : exam.rooms()) {
                seated.addAll(room.studentIds());
                seats += room.studentCount();
            }
            if (seats != seated.size() || !seated.equals(course.studentIds())) {
                out.add(new Violation(Violation.Type.SEATING_MISMATCH,
                        exam.courseCode() + ": " + seats + " seats assigned for " + course.studentCount()
                                + " registered students."));
            }
        }
    }

    private void checkSlotsAndRooms(Schedule schedule, ScheduleConfig config, List<Violation> out) {
        Map<String, String> roomOwner = new HashMap<>(); // "day/slot/room" -> course
        for (Exam exam : schedule.exams()) {
            TimeSlot slot = exam.slot();
            if (slot.day() >= config.days() || slot.slot() >= config.slotsPerDay()) {
                out.add(new Violation(Violation.Type.SLOT_OUT_OF_RANGE,
                        exam.courseCode() + " is at " + slot + " but the interval has " + config.days()
                                + " days x " + config.slotsPerDay() + " slots."));
            }
            if (exam.rooms().isEmpty()) {
                out.add(new Violation(Violation.Type.ROOM_OVER_CAPACITY, exam.courseCode() + " has no classroom."));
            }
            for (RoomAssignment room : exam.rooms()) {
                if (room.studentCount() > room.room().capacity()) {
                    out.add(new Violation(Violation.Type.ROOM_OVER_CAPACITY,
                            exam.courseCode() + ": " + room.studentCount() + " students in " + room.room().name()
                                    + " (" + room.room().capacity() + " seats)."));
                }
                String key = slot.day() + "/" + slot.slot() + "/" + room.room().name();
                String other = roomOwner.putIfAbsent(key, exam.courseCode());
                if (other != null && !other.equals(exam.courseCode())) {
                    out.add(new Violation(Violation.Type.ROOM_DOUBLE_BOOKED,
                            room.room().name() + " hosts both " + other + " and " + exam.courseCode() + " at "
                                    + slot + "."));
                }
            }
        }
    }

    private void checkStudents(Schedule schedule, ScheduleConfig config, List<Violation> out) {
        Map<String, List<Exam>> examsOf = new TreeMap<>();
        for (Exam exam : schedule.exams()) {
            for (RoomAssignment room : exam.rooms()) {
                for (String student : room.studentIds()) {
                    examsOf.computeIfAbsent(student, k -> new ArrayList<>()).add(exam);
                }
            }
        }
        for (Map.Entry<String, List<Exam>> entry : examsOf.entrySet()) {
            String student = entry.getKey();
            List<Exam> exams = entry.getValue(); // already ordered by time, see Schedule
            Map<Integer, Integer> perDay = new TreeMap<>();
            for (int i = 0; i < exams.size(); i++) {
                Exam current = exams.get(i);
                perDay.merge(current.slot().day(), 1, Integer::sum);
                for (int j = i + 1; j < exams.size(); j++) {
                    Exam next = exams.get(j);
                    if (current.slot().equals(next.slot())) {
                        out.add(new Violation(Violation.Type.STUDENT_CLASH,
                                student + " has " + current.courseCode() + " and " + next.courseCode()
                                        + " at the same time (" + current.slot() + ")."));
                    } else if (ScheduleConfig.NO_CONSECUTIVE_EXAMS && current.slot().isConsecutiveTo(next.slot())) {
                        out.add(new Violation(Violation.Type.CONSECUTIVE_EXAMS,
                                student + " has " + current.courseCode() + " and " + next.courseCode()
                                        + " in consecutive slots on day " + (current.slot().day() + 1) + "."));
                    }
                }
            }
            perDay.forEach((day, count) -> {
                if (count > ScheduleConfig.MAX_EXAMS_PER_DAY) {
                    out.add(new Violation(Violation.Type.TOO_MANY_EXAMS_PER_DAY,
                            student + " has " + count + " exams on day " + (day + 1) + "."));
                }
            });
        }
    }
}
