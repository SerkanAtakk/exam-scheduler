package se302.examscheduler.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * The output of the program.
 *
 * @author Zeynep
 */
public final class Schedule {

    private static final Comparator<Exam> BY_TIME =
            Comparator.comparing(Exam::slot).thenComparing(Exam::courseCode);

    private final ScheduleConfig config;
    private final List<Exam> exams;

    public Schedule(ScheduleConfig config, List<Exam> exams) {
        this.config = config.copy();
        List<Exam> sorted = new ArrayList<>(exams);
        sorted.sort(BY_TIME);
        this.exams = List.copyOf(sorted);
    }

    public ScheduleConfig config() {
        return config;
    }

    // all exams ordered by day, slot and course code
    public List<Exam> exams() {
        return exams;
    }

    public boolean isEmpty() {
        return exams.isEmpty();
    }

    public Exam examOf(String courseCode) {
        for (Exam exam : exams) {
            if (exam.courseCode().equals(courseCode)) {
                return exam;
            }
        }
        return null;
    }

    public List<Exam> examsOfStudent(String studentId) {
        return exams.stream().filter(e -> e.hasStudent(studentId)).toList();
    }

    // every student that takes at least one exam, sorted by id
    public Set<String> students() {
        Set<String> ids = new TreeSet<>();
        for (Exam exam : exams) {
            for (RoomAssignment room : exam.rooms()) {
                ids.addAll(room.studentIds());
            }
        }
        return ids;
    }

    public List<Exam> examsInRoom(String roomName) {
        return exams.stream().filter(e -> e.usesRoom(roomName)).toList();
    }

    // names of the classrooms used at least once, sorted
    public Set<String> usedRooms() {
        Set<String> names = new TreeSet<>();
        for (Exam exam : exams) {
            for (RoomAssignment room : exam.rooms()) {
                names.add(room.room().name());
            }
        }
        return names;
    }

    public List<Exam> examsAt(int day, int slot) {
        return exams.stream().filter(e -> e.slot().day() == day && e.slot().slot() == slot).toList();
    }

    public List<Exam> examsOnDay(int day) {
        return exams.stream().filter(e -> e.slot().day() == day).toList();
    }

    // number of days that contain at least one exam
    public int daysUsed() {
        return (int) exams.stream().mapToInt(e -> e.slot().day()).distinct().count();
    }
}
