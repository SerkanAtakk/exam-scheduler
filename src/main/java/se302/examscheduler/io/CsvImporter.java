package se302.examscheduler.io;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import se302.examscheduler.model.Classroom;
import se302.examscheduler.model.Course;
import se302.examscheduler.model.DataRepository;

/**
 * Reads the data files prepared by Student Affairs into a DataRepository.
 *
 * @author Pelin
 */
public final class CsvImporter {

    // order in which the files of a folder are imported so that the result does not depend on file names
    private static final List<DataFileType> IMPORT_ORDER = List.of(
            DataFileType.CLASSROOMS, DataFileType.STUDENTS, DataFileType.COURSES, DataFileType.ATTENDANCE);

    // imports one file as the given type
    public ImportReport importFile(Path file, DataFileType type, DataRepository data) throws IOException {
        List<String> lines;
        try {
            lines = readLines(file);
        } catch (CharacterCodingException e) {
            throw new IOException(file.getFileName() + " is not a text file.");
        }
        ImportReport report = new ImportReport(file, type);
        switch (type) {
            case CLASSROOMS -> importClassrooms(lines, data, report);
            case COURSES -> importCourses(lines, data, report);
            case STUDENTS -> importStudents(lines, data, report);
            case ATTENDANCE -> importAttendance(lines, data, report);
        }
        return report;
    }

    // imports several files, working out the type of each one from its content and name
    public List<ImportReport> importFiles(List<Path> files, DataRepository data) throws IOException {
        Map<DataFileType, Path> byType = new EnumMap<>(DataFileType.class);
        List<Path> unknown = new ArrayList<>();
        List<String> duplicates = new ArrayList<>();
        for (Path file : files) {
            DataFileType type = detectType(file);
            if (type == null) {
                unknown.add(file);
            } else if (byType.putIfAbsent(type, file) != null) {
                duplicates.add(file.getFileName() + " (second " + type.label().toLowerCase(Locale.ENGLISH) + " file)");
            }
        }
        List<ImportReport> reports = new ArrayList<>();
        for (DataFileType type : IMPORT_ORDER) {
            Path file = byType.get(type);
            if (file != null) {
                reports.add(importFile(file, type, data));
            }
        }
        if (!reports.isEmpty()) {
            ImportReport first = reports.get(0);
            unknown.forEach(f -> first.warn("Skipped " + f.getFileName() + ": could not recognise what kind of data it contains."));
            duplicates.forEach(d -> first.warn("Skipped " + d + "."));
        }
        return reports;
    }

    // imports every .csv / .txt file of a folder
    public List<ImportReport> importFolder(Path folder, DataRepository data) throws IOException {
        List<Path> files;
        try (Stream<Path> stream = Files.list(folder)) {
            files = stream.filter(Files::isRegularFile)
                    .filter(CsvImporter::looksLikeDataFile)
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
        }
        return importFiles(files, data);
    }

    // guesses what a file contains
    public static DataFileType detectType(Path file) throws IOException {
        List<String> lines;
        try {
            lines = readLines(file);
        } catch (CharacterCodingException e) {
            return null; // a picture, a spreadsheet, ... - not a text file at all
        }
        List<String> head = lines.stream().map(String::trim).filter(l -> !l.isEmpty()).limit(10).toList();
        if (head.isEmpty()) {
            return null;
        }
        if (head.stream().anyMatch(l -> l.startsWith("["))) {
            return DataFileType.ATTENDANCE;
        }
        DataFileType byHeader = typeFromWords(head.get(0));
        if (byHeader != null && head.get(0).contains(" ")) {
            return byHeader;
        }
        DataFileType byName = typeFromWords(file.getFileName().toString());
        if (byName != null) {
            return byName;
        }
        boolean allPairs = head.stream().allMatch(l -> {
            String[] parts = splitFields(l);
            return parts.length == 2 && isInteger(parts[1]);
        });
        return allPairs ? DataFileType.CLASSROOMS : null;
    }

    private void importClassrooms(List<String> lines, DataRepository data, ImportReport report) {
        Map<String, Classroom> rooms = new LinkedHashMap<>();
        boolean firstContentLine = true;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = splitFields(line);
            if (parts.length == 0 || (parts.length == 1 && parts[0].isEmpty())) {
                continue; // Excel writes an empty row as ";"
            }
            boolean valid = parts.length >= 2 && !parts[0].isEmpty() && isInteger(parts[1]);
            if (!valid) {
                if (!firstContentLine) {
                    report.warnAtLine(i + 1, "expected \"ClassroomName;Capacity\" but found \"" + line + "\" - skipped.");
                }
                firstContentLine = false;
                continue; // the first invalid line is the header
            }
            firstContentLine = false;
            int capacity = Integer.parseInt(parts[1]);
            if (capacity <= 0) {
                report.warnAtLine(i + 1, "capacity of " + parts[0] + " must be positive - skipped.");
                continue;
            }
            if (rooms.containsKey(parts[0])) {
                report.warnAtLine(i + 1, "classroom " + parts[0] + " appears more than once - the last capacity is used.");
            }
            rooms.put(parts[0], new Classroom(parts[0], capacity));
        }
        if (rooms.isEmpty()) {
            report.warnFirst("No classroom was found in the file. Nothing was changed.");
            return;
        }
        data.clearClassrooms();
        rooms.values().forEach(data::putClassroom);
        report.setRecords(rooms.size());
    }

    private void importCourses(List<String> lines, DataRepository data, ImportReport report) {
        Set<String> codes = readSimpleList(lines, report, "course");
        if (codes.isEmpty()) {
            return;
        }
        List<String> dropped = new ArrayList<>();
        for (Course existing : data.courses()) {
            if (!codes.contains(existing.code())) {
                data.removeCourse(existing.code());
                if (existing.studentCount() > 0) {
                    dropped.add(existing.code());
                }
            }
        }
        codes.forEach(data::addCourse);
        report.setRecords(codes.size());
        if (!dropped.isEmpty()) {
            report.warn("Removed " + dropped.size() + " course(s) that are not in the course file although they had"
                    + " attendance lists: " + String.join(", ", dropped));
        }
    }

    private void importStudents(List<String> lines, DataRepository data, ImportReport report) {
        Set<String> ids = readSimpleList(lines, report, "student");
        if (ids.isEmpty()) {
            return;
        }
        Set<String> enrolled = new LinkedHashSet<>();
        data.courses().forEach(course -> enrolled.addAll(course.studentIds()));
        List<String> previous = data.students();
        for (String old : previous) {
            if (!ids.contains(old) && !enrolled.contains(old)) {
                data.removeStudent(old);
            }
        }
        ids.forEach(data::addStudent);
        report.setRecords(ids.size());
        long missing = enrolled.stream().filter(id -> !ids.contains(id)).count();
        if (missing > 0) {
            report.warn(missing + " student(s) appear in attendance lists but not in the student file - they were kept.");
        }
    }

    // reads a "header line + one value per line" file
    private Set<String> readSimpleList(List<String> lines, ImportReport report, String noun) {
        Set<String> values = new LinkedHashSet<>();
        boolean firstContentLine = true;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty()) {
                continue;
            }
            if (firstContentLine) {
                firstContentLine = false;
                if (isHeader(line)) {
                    continue;
                }
            }
            String[] parts = splitFields(line);
            String value = parts.length == 0 ? "" : parts[0];
            if (value.isEmpty()) {
                continue;
            }
            if (value.contains(" ")) {
                report.warnAtLine(i + 1, "\"" + value + "\" does not look like a " + noun + " id - skipped.");
                continue;
            }
            if (!values.add(value)) {
                report.warnAtLine(i + 1, noun + " " + value + " appears more than once - ignored.");
            }
        }
        if (values.isEmpty()) {
            report.warn("No " + noun + " was found in the file. Nothing was changed.");
        }
        return values;
    }

    private void importAttendance(List<String> lines, DataRepository data, ImportReport report) {
        Map<String, Set<String>> attendance = new LinkedHashMap<>();
        String currentCourse = null;
        int currentCourseLine = 0;
        boolean firstContentLine = true;

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty()) {
                continue;
            }
            boolean first = firstContentLine;
            firstContentLine = false;

            if (line.startsWith("[")) {
                if (currentCourse == null) {
                    report.warnAtLine(i + 1, "student list without a course code above it - skipped.");
                    continue;
                }
                addStudents(attendance.get(currentCourse), parseList(line), currentCourse, i + 1, report);
                currentCourse = null;
                continue;
            }
            if (first && isHeader(line)) {
                continue;
            }
            if (currentCourse != null) {
                report.warnAtLine(currentCourseLine, "course " + currentCourse + " has no student list.");
            }
            // Either a bare course code, or the one-line form "Code;Std1;Std2;..."
            String[] parts = splitFields(line);
            String code = parts[0];
            if (code.isEmpty() || code.contains(" ")) {
                report.warnAtLine(i + 1, "\"" + line + "\" is not a course code - skipped.");
                currentCourse = null;
                continue;
            }
            if (attendance.containsKey(code)) {
                report.warnAtLine(i + 1, "course " + code + " appears more than once - the lists are merged.");
            }
            attendance.computeIfAbsent(code, k -> new LinkedHashSet<>());
            if (parts.length > 1) {
                List<String> inline = new ArrayList<>(List.of(parts).subList(1, parts.length));
                addStudents(attendance.get(code), inline, code, i + 1, report);
                currentCourse = null;
            } else {
                currentCourse = code;
                currentCourseLine = i + 1;
            }
        }
        if (currentCourse != null) {
            report.warnAtLine(currentCourseLine, "course " + currentCourse + " has no student list.");
        }

        if (attendance.isEmpty()) {
            report.warnFirst("No attendance list was found in the file. Nothing was changed.");
            return;
        }
        // Replace every attendance list; courses that are not in this file end up empty.
        boolean hadCourseList = !data.courses().isEmpty();
        List<String> unknownCourses = new ArrayList<>();
        for (Course course : data.courses()) {
            data.setAttendance(course.code(), List.of());
        }
        for (Map.Entry<String, Set<String>> entry : attendance.entrySet()) {
            if (hadCourseList && data.course(entry.getKey()) == null) {
                unknownCourses.add(entry.getKey());
            }
            data.setAttendance(entry.getKey(), entry.getValue());
        }
        report.setRecords(attendance.size());
        if (!unknownCourses.isEmpty()) {
            report.warn(unknownCourses.size() + " course(s) were not in the course list and have been added: "
                    + String.join(", ", unknownCourses));
        }
    }

    private void addStudents(Set<String> target, List<String> ids, String course, int lineNumber, ImportReport report) {
        int duplicates = 0;
        for (String id : ids) {
            if (!target.add(id)) {
                duplicates++;
            }
        }
        if (duplicates > 0) {
            report.warnAtLine(lineNumber, duplicates + " duplicate student id(s) in the list of " + course + " - ignored.");
        }
        if (ids.isEmpty()) {
            report.warnAtLine(lineNumber, "the student list of " + course + " is empty.");
        }
    }

    // parses ['Std_ID_170', 'Std_ID_077'] (quotes and brackets are optional)
    static List<String> parseList(String line) {
        List<String> ids = new ArrayList<>();
        String body = line.replace("[", "").replace("]", "");
        for (String token : body.split("[,;\\t]")) {
            String id = unquote(token);
            if (!id.isEmpty()) {
                ids.add(id);
            }
        }
        return ids;
    }

    private static boolean looksLikeDataFile(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ENGLISH);
        return !name.startsWith(".") && (name.endsWith(".csv") || name.endsWith(".txt"));
    }

    private static DataFileType typeFromWords(String text) {
        String upper = text.toUpperCase(Locale.ENGLISH);
        if (upper.contains("CLASSROOM") || upper.contains("CAPACIT")) {
            return DataFileType.CLASSROOMS;
        }
        if (upper.contains("ATTENDANCE")) {
            return DataFileType.ATTENDANCE;
        }
        if (upper.contains("STUDENT")) {
            return DataFileType.STUDENTS;
        }
        if (upper.contains("COURSE")) {
            return DataFileType.COURSES;
        }
        return null;
    }

    // a header is free text such as "ALL OF THE STUDENTS IN THE SYSTEM"
    private static boolean isHeader(String line) {
        String[] parts = splitFields(line);
        return parts.length > 0 && parts[0].contains(" ");
    }

    private static String[] splitFields(String line) {
        String[] raw = line.split("[;,\\t]");
        List<String> fields = new ArrayList<>();
        for (String field : raw) {
            fields.add(unquote(field));
        }
        while (fields.size() > 1 && fields.get(fields.size() - 1).isEmpty()) {
            fields.remove(fields.size() - 1); // trailing separators, e.g. "Std_ID_001;;"
        }
        return fields.toArray(new String[0]);
    }

    private static String unquote(String token) {
        String t = token.trim();
        while (t.length() >= 1 && (t.charAt(0) == '\'' || t.charAt(0) == '"')) {
            t = t.substring(1).trim();
        }
        while (t.length() >= 1 && (t.charAt(t.length() - 1) == '\'' || t.charAt(t.length() - 1) == '"')) {
            t = t.substring(0, t.length() - 1).trim();
        }
        return t;
    }

    private static boolean isInteger(String text) {
        if (text.isEmpty() || text.length() > 9) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!(Character.isDigit(c) || (i == 0 && c == '-' && text.length() > 1))) {
                return false;
            }
        }
        return true;
    }

    // reads a text file as UTF-8, falling back to the Turkish Windows code page for files saved by Excel
    static List<String> readLines(Path file) throws IOException {
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (CharacterCodingException e) {
            lines = Files.readAllLines(file, Charset.forName("windows-1254"));
        }
        if (!lines.isEmpty() && lines.get(0).startsWith("﻿")) {
            lines = new ArrayList<>(lines);
            lines.set(0, lines.get(0).substring(1));
        }
        return lines;
    }
}
