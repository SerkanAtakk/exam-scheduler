package se302.examscheduler.io;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import se302.examscheduler.model.Classroom;
import se302.examscheduler.model.Course;
import se302.examscheduler.model.DataRepository;

/**
 * Writes the current data back to disk in exactly the format CsvImporter reads, so that data
 * edited inside the application can be saved and imported again later.
 *
 * @author Pelin
 */
public final class DataExporter {

    private static final String EOL = "\r\n";

    // writes the four data files into the folder and returns the created paths
    public List<Path> exportAll(DataRepository data, Path folder) throws IOException {
        Files.createDirectories(folder);
        List<Path> written = new ArrayList<>();
        for (DataFileType type : DataFileType.values()) {
            Path target = folder.resolve(type.defaultFileName());
            export(data, type, target);
            written.add(target);
        }
        return written;
    }

    public void export(DataRepository data, DataFileType type, Path target) throws IOException {
        String content = switch (type) {
            case CLASSROOMS -> classrooms(data);
            case COURSES -> courses(data);
            case STUDENTS -> students(data);
            case ATTENDANCE -> attendance(data);
        };
        Files.writeString(target, content, StandardCharsets.UTF_8);
    }

    private String classrooms(DataRepository data) {
        StringBuilder sb = new StringBuilder("ALL OF THE CLASSROOMS; AND THEIR CAPACITIES IN THE SYSTEM").append(EOL);
        for (Classroom room : data.classrooms()) {
            sb.append(room.name()).append(';').append(room.capacity()).append(EOL);
        }
        return sb.toString();
    }

    private String courses(DataRepository data) {
        StringBuilder sb = new StringBuilder("ALL OF THE COURSES IN THE SYSTEM").append(EOL);
        for (Course course : data.courses()) {
            sb.append(course.code()).append(EOL);
        }
        return sb.toString();
    }

    private String students(DataRepository data) {
        StringBuilder sb = new StringBuilder("ALL OF THE STUDENTS IN THE SYSTEM").append(EOL);
        for (String id : data.students()) {
            sb.append(id).append(EOL);
        }
        return sb.toString();
    }

    private String attendance(DataRepository data) {
        StringBuilder sb = new StringBuilder();
        for (Course course : data.courses()) {
            sb.append(course.code()).append(EOL);
            sb.append(course.studentIds().stream()
                    .map(id -> "'" + id + "'")
                    .collect(Collectors.joining(", ", "[", "]")));
            sb.append(EOL).append(EOL);
        }
        return sb.toString();
    }
}
