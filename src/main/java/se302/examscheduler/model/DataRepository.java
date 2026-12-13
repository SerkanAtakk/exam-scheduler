package se302.examscheduler.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * In-memory store for everything Student Affairs imports or edits.
 *
 * @author Pelin
 */
public final class DataRepository {

    private final Map<String, Classroom> classrooms = new LinkedHashMap<>();
    private final Map<String, Course> courses = new LinkedHashMap<>();
    private final Set<String> students = new LinkedHashSet<>();

    public List<Classroom> classrooms() {
        return new ArrayList<>(classrooms.values());
    }

    public Classroom classroom(String name) {
        return classrooms.get(name);
    }

    // adds the classroom, replacing an existing one with the same name
    public void putClassroom(Classroom classroom) {
        classrooms.put(classroom.name(), classroom);
    }

    // replaces oldName with the given classroom, keeping its position in the list
    public void replaceClassroom(String oldName, Classroom updated) {
        if (!oldName.equals(updated.name()) && classrooms.containsKey(updated.name())) {
            throw new IllegalArgumentException("A classroom named " + updated.name() + " already exists.");
        }
        Map<String, Classroom> copy = new LinkedHashMap<>();
        classrooms.forEach((name, room) -> {
            if (name.equals(oldName)) {
                copy.put(updated.name(), updated);
            } else {
                copy.put(name, room);
            }
        });
        classrooms.clear();
        classrooms.putAll(copy);
    }

    public boolean removeClassroom(String name) {
        return classrooms.remove(name) != null;
    }

    public void clearClassrooms() {
        classrooms.clear();
    }

    public int totalSeats() {
        return classrooms.values().stream().mapToInt(Classroom::capacity).sum();
    }

    public List<Course> courses() {
        return new ArrayList<>(courses.values());
    }

    public Course course(String code) {
        return courses.get(code);
    }

    // returns the course with this code, creating an empty one when it does not exist yet
    public Course addCourse(String code) {
        String key = code.trim();
        Course existing = courses.get(key);
        if (existing != null) {
            return existing;
        }
        Course created = new Course(key);
        courses.put(created.code(), created);
        return created;
    }

    public boolean removeCourse(String code) {
        return courses.remove(code) != null;
    }

    public void renameCourse(String oldCode, String newCode) {
        String target = newCode.trim();
        if (target.equals(oldCode)) {
            return;
        }
        if (courses.containsKey(target)) {
            throw new IllegalArgumentException("A course with code " + target + " already exists.");
        }
        Map<String, Course> copy = new LinkedHashMap<>();
        courses.forEach((code, course) -> {
            if (code.equals(oldCode)) {
                copy.put(target, new Course(target, course.studentIds()));
            } else {
                copy.put(code, course);
            }
        });
        courses.clear();
        courses.putAll(copy);
    }

    public void clearCourses() {
        courses.clear();
    }

    // replaces the attendance list of a course; unknown students are added to the student list
    public void setAttendance(String courseCode, Collection<String> studentIds) {
        Course course = addCourse(courseCode);
        course.clearStudents();
        for (String id : studentIds) {
            enroll(course.code(), id);
        }
    }

    // registers a student to a course
    public boolean enroll(String courseCode, String studentId) {
        if (studentId == null || studentId.isBlank()) {
            return false;
        }
        String id = studentId.trim();
        students.add(id);
        return addCourse(courseCode).addStudent(id);
    }

    public boolean unenroll(String courseCode, String studentId) {
        Course course = courses.get(courseCode);
        return course != null && course.removeStudent(studentId);
    }

    public List<String> students() {
        return new ArrayList<>(students);
    }

    public boolean hasStudent(String studentId) {
        return students.contains(studentId);
    }

    public boolean addStudent(String studentId) {
        if (studentId == null || studentId.isBlank()) {
            return false;
        }
        return students.add(studentId.trim());
    }

    // removes the student from the system and from every attendance list
    public boolean removeStudent(String studentId) {
        courses.values().forEach(course -> course.removeStudent(studentId));
        return students.remove(studentId);
    }

    public void clearStudents() {
        students.clear();
        courses.values().forEach(Course::clearStudents);
    }

    // codes of the courses this student is registered to, in course order
    public List<String> coursesOf(String studentId) {
        List<String> result = new ArrayList<>();
        for (Course course : courses.values()) {
            if (course.hasStudent(studentId)) {
                result.add(course.code());
            }
        }
        return result;
    }

    public void clear() {
        classrooms.clear();
        courses.clear();
        students.clear();
    }

    public boolean isEmpty() {
        return classrooms.isEmpty() && courses.isEmpty() && students.isEmpty();
    }

    // true when the two mandatory inputs (classrooms and courses) are present
    public boolean isReadyForScheduling() {
        return !classrooms.isEmpty() && !courses.isEmpty();
    }

    // soft problems in the data that do not prevent scheduling but that Student Affairs probably wants to know about
    public List<String> consistencyWarnings() {
        List<String> warnings = new ArrayList<>();
        List<String> emptyCourses = new ArrayList<>();
        for (Course course : courses.values()) {
            if (course.studentCount() == 0) {
                emptyCourses.add(course.code());
            }
        }
        if (!emptyCourses.isEmpty()) {
            warnings.add(emptyCourses.size() + " course(s) have no registered students: " + abbreviate(emptyCourses));
        }
        Set<String> enrolled = new LinkedHashSet<>();
        courses.values().forEach(course -> enrolled.addAll(course.studentIds()));
        List<String> idle = new ArrayList<>(students);
        idle.removeAll(enrolled);
        if (!idle.isEmpty()) {
            warnings.add(idle.size() + " student(s) are not registered to any course: " + abbreviate(idle));
        }
        int largestRoom = classrooms.values().stream().mapToInt(Classroom::capacity).max().orElse(0);
        long needSplit = courses.values().stream().filter(c -> c.studentCount() > largestRoom).count();
        if (largestRoom > 0 && needSplit > 0) {
            warnings.add(needSplit + " course(s) are larger than the biggest classroom and will be split over several classrooms.");
        }
        return Collections.unmodifiableList(warnings);
    }

    private static String abbreviate(List<String> items) {
        int shown = Math.min(items.size(), 5);
        String text = String.join(", ", items.subList(0, shown));
        return items.size() > shown ? text + ", ..." : text;
    }
}
