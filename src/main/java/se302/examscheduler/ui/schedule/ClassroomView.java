package se302.examscheduler.ui.schedule;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import se302.examscheduler.io.ScheduleExporter;
import se302.examscheduler.model.Classroom;
import se302.examscheduler.model.DataRepository;
import se302.examscheduler.model.Schedule;

/**
 * "For each classroom I would like to see the corresponding exams of the courses".
 *
 * @author Zeynep
 */
final class ClassroomView extends LookupView {

    private final DataRepository data;

    ClassroomView(DataRepository data) {
        super("Filter classrooms",
                List.of("Classroom", "Day", "Date", "Slot", "Time", "Course", "Students"),
                "No exam takes place in this classroom.");
        this.data = data;
    }

    @Override
    List<String> keysOf(Schedule schedule) {
        Set<String> names = new TreeSet<>(Tables.NATURAL);
        names.addAll(schedule.usedRooms());
        for (Classroom room : data.classrooms()) {
            names.add(room.name());
        }
        return new ArrayList<>(names);
    }

    @Override
    List<List<String>> rowsOf(Schedule schedule, String room) {
        return ScheduleExporter.forClassroom(schedule, room);
    }

    @Override
    String titleOf(String room, int examCount) {
        Classroom classroom = data.classroom(room);
        String seats = classroom == null ? "" : " (" + classroom.capacity() + " seats)";
        return "Exams in " + room + seats + "  -  " + examCount + (examCount == 1 ? " exam" : " exams");
    }
}
