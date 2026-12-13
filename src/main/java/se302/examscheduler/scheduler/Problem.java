package se302.examscheduler.scheduler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import se302.examscheduler.model.Classroom;
import se302.examscheduler.model.Course;
import se302.examscheduler.model.DataRepository;

/**
 * Compact, index-based snapshot of the data used by the search.
 *
 * @author Serkan
 */
final class Problem {

    final String[] courseCodes;
    // student ids of every course in attendance-list order
    final String[][] courseStudentIds;
    // student indexes of every course
    final int[][] courseStudents;
    // seats an exam needs (at least 1 so that an empty course still gets a classroom)
    final int[] seatsNeeded;
    final int studentCount;
    // number of courses of every student
    final int[] coursesPerStudent;
    final String[] studentIds;
    // classrooms sorted by capacity (smallest first), then by name
    final Classroom[] rooms;
    final int totalSeats;
    final ConflictGraph conflicts;
    // size of a group of courses that pairwise share students (see largeCliqueSize())
    final int cliqueSize;

    Problem(DataRepository data) {
        List<Course> courses = data.courses();
        int n = courses.size();
        courseCodes = new String[n];
        courseStudentIds = new String[n][];
        courseStudents = new int[n][];
        seatsNeeded = new int[n];

        Map<String, Integer> index = new HashMap<>();
        List<String> ids = new ArrayList<>();
        for (int c = 0; c < n; c++) {
            Course course = courses.get(c);
            courseCodes[c] = course.code();
            courseStudentIds[c] = course.studentIds().toArray(new String[0]);
            courseStudents[c] = new int[courseStudentIds[c].length];
            for (int i = 0; i < courseStudentIds[c].length; i++) {
                String id = courseStudentIds[c][i];
                Integer s = index.get(id);
                if (s == null) {
                    s = ids.size();
                    index.put(id, s);
                    ids.add(id);
                }
                courseStudents[c][i] = s;
            }
            seatsNeeded[c] = Math.max(1, courseStudents[c].length);
        }
        studentCount = ids.size();
        studentIds = ids.toArray(new String[0]);
        coursesPerStudent = new int[studentCount];
        for (int[] students : courseStudents) {
            for (int s : students) {
                coursesPerStudent[s]++;
            }
        }

        List<Classroom> sorted = new ArrayList<>(data.classrooms());
        sorted.sort(Comparator.comparingInt(Classroom::capacity).thenComparing(Classroom::name));
        rooms = sorted.toArray(new Classroom[0]);
        totalSeats = sorted.stream().mapToInt(Classroom::capacity).sum();

        conflicts = new ConflictGraph(courseStudents, studentCount);
        cliqueSize = conflicts.largeCliqueSize();
    }

    int courseCount() {
        return courseCodes.length;
    }

    int maxCoursesOfAStudent() {
        int max = 0;
        for (int k : coursesPerStudent) {
            max = Math.max(max, k);
        }
        return max;
    }
}
