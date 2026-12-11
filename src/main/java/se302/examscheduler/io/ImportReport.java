package se302.examscheduler.io;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What happened while one file was imported.
 *
 * @author Pelin
 */
public final class ImportReport {

    private final Path file;
    private final DataFileType type;
    private final List<String> warnings = new ArrayList<>();
    private int records;

    ImportReport(Path file, DataFileType type) {
        this.file = file;
        this.type = type;
    }

    public Path file() {
        return file;
    }

    public DataFileType type() {
        return type;
    }

    // number of classrooms / courses / students / attendance lists read from the file
    public int records() {
        return records;
    }

    public List<String> warnings() {
        return Collections.unmodifiableList(warnings);
    }

    public boolean hasWarnings() {
        return !warnings.isEmpty();
    }

    void setRecords(int records) {
        this.records = records;
    }

    void warn(String message) {
        warnings.add(message);
    }

    // for the one message that matters more than the line by line warnings
    void warnFirst(String message) {
        warnings.add(0, message);
    }

    void warnAtLine(int lineNumber, String message) {
        warnings.add("Line " + lineNumber + ": " + message);
    }

    // one line summary shown to the user after the import
    public String summary() {
        String noun = switch (type) {
            case CLASSROOMS -> "classroom(s)";
            case COURSES -> "course(s)";
            case STUDENTS -> "student(s)";
            case ATTENDANCE -> "attendance list(s)";
        };
        String text = records + " " + noun + " imported from " + file.getFileName();
        return warnings.isEmpty() ? text : text + " (" + warnings.size() + " warning(s))";
    }
}
