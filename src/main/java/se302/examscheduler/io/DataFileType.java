package se302.examscheduler.io;

/**
 * The four kinds of data files Student Affairs can import.
 *
 * @author Pelin
 */
public enum DataFileType {

    CLASSROOMS("Classrooms and capacities", "AllClassroomsAndTheirCapacities.csv", true),
    ATTENDANCE("Attendance lists (courses with registered students)", "AllAttendanceLists.csv", true),
    COURSES("Course list", "AllCourses.csv", false),
    STUDENTS("Student list", "AllStudents.csv", false);

    private final String label;
    private final String defaultFileName;
    private final boolean mandatory;

    DataFileType(String label, String defaultFileName, boolean mandatory) {
        this.label = label;
        this.defaultFileName = defaultFileName;
        this.mandatory = mandatory;
    }

    public String label() {
        return label;
    }

    // file name used when the data is exported back to disk
    public String defaultFileName() {
        return defaultFileName;
    }

    // classrooms and attendance lists are the two files the scheduler cannot work without
    public boolean mandatory() {
        return mandatory;
    }

    @Override
    public String toString() {
        return label;
    }
}
