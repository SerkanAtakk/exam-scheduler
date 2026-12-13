package se302.examscheduler.ui.schedule;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import se302.examscheduler.io.ScheduleExporter;
import se302.examscheduler.model.DataRepository;
import se302.examscheduler.model.Schedule;

/**
 * "For each student I would like to see the corresponding exam schedule".
 *
 * @author Zeynep
 */
final class StudentView extends LookupView {

    private final DataRepository data;

    StudentView(DataRepository data) {
        super("Search student ID",
                List.of("Student", "Day", "Date", "Slot", "Time", "Course", "Classroom"),
                "This student has no exam.");
        this.data = data;
    }

    @Override
    List<String> keysOf(Schedule schedule) {
        Set<String> ids = new TreeSet<>(Tables.NATURAL);
        ids.addAll(schedule.students());
        ids.addAll(data.students());
        return new ArrayList<>(ids);
    }

    @Override
    List<List<String>> rowsOf(Schedule schedule, String student) {
        return ScheduleExporter.forStudent(schedule, student);
    }

    @Override
    String titleOf(String student, int examCount) {
        return "Exam schedule of " + student + "  -  " + examCount + (examCount == 1 ? " exam" : " exams");
    }
}
