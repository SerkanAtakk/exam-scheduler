package se302.examscheduler.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import se302.examscheduler.model.DataRepository;

/**
 * @author Pelin
 */
class CsvImporterTest {

    static final Path SAMPLE = Path.of("sample-data");

    private final CsvImporter importer = new CsvImporter();

    @Test
    void importsTheSampleFolderGivenByTheCustomer() throws IOException {
        DataRepository data = new DataRepository();
        List<ImportReport> reports = importer.importFolder(SAMPLE, data);

        assertEquals(4, reports.size());
        assertEquals(10, data.classrooms().size());
        assertEquals(20, data.courses().size());
        assertEquals(250, data.students().size());
        assertEquals(40, data.classroom("Classroom_02").capacity(), "trailing space after the capacity is ignored");
        data.courses().forEach(c -> assertEquals(40, c.studentCount(), c.code()));
        assertTrue(data.course("CourseCode_01").hasStudent("Std_ID_170"));
        reports.forEach(r -> assertFalse(r.hasWarnings(), r.summary() + " " + r.warnings()));
    }

    @Test
    void detectsTheTypeOfEverySampleFile() throws IOException {
        assertEquals(DataFileType.CLASSROOMS,
                CsvImporter.detectType(SAMPLE.resolve("sampleData_AllClassroomsAndTheirCapacities.csv")));
        assertEquals(DataFileType.COURSES, CsvImporter.detectType(SAMPLE.resolve("sampleData_AllCourses.csv")));
        assertEquals(DataFileType.STUDENTS, CsvImporter.detectType(SAMPLE.resolve("sampleData_AllStudents.csv")));
        assertEquals(DataFileType.ATTENDANCE,
                CsvImporter.detectType(SAMPLE.resolve("sampleData_AllAttendanceLists.csv")));
    }

    @Test
    void detectsTypeFromContentWhenTheFileNameSaysNothing(@TempDir Path dir) throws IOException {
        Path rooms = write(dir, "a.csv", "A101;30\nA102;45\n");
        Path attendance = write(dir, "b.csv", "SE302\n['s1', 's2']\n");
        Path unknown = write(dir, "c.csv", "x\ny\n");
        assertEquals(DataFileType.CLASSROOMS, CsvImporter.detectType(rooms));
        assertEquals(DataFileType.ATTENDANCE, CsvImporter.detectType(attendance));
        assertNull(CsvImporter.detectType(unknown));
    }

    @Test
    void classroomsToleratesMissingHeaderCommasAndReportsBadLines(@TempDir Path dir) throws IOException {
        Path file = write(dir, "rooms.csv", "﻿A101,30\nA102 ; 45 \nbroken line\nA103;-5\nA101;35\n");
        DataRepository data = new DataRepository();
        ImportReport report = importer.importFile(file, DataFileType.CLASSROOMS, data);

        assertEquals(2, data.classrooms().size());
        assertEquals(35, data.classroom("A101").capacity(), "the last duplicate wins");
        assertEquals(45, data.classroom("A102").capacity());
        assertEquals(3, report.warnings().size(), report.warnings().toString());
    }

    @Test
    void readsAFileSavedByExcelOnATurkishWindows(@TempDir Path dir) throws IOException {
        String text = "ALL OF THE CLASSROOMS; AND THEIR CAPACITIES IN THE SYSTEM\r\nAmfi \u015e;120;\r\n;;\r\n\u0130\u0130BF Salonu;35;\r\n";
        Path file = dir.resolve("derslikler.csv");
        Files.write(file, text.getBytes(Charset.forName("windows-1254")));
        DataRepository data = new DataRepository();
        ImportReport report = importer.importFile(file, DataFileType.CLASSROOMS, data);

        assertEquals(2, data.classrooms().size());
        assertEquals(120, data.classroom("Amfi \u015e").capacity());
        assertNotNull(data.classroom("\u0130\u0130BF Salonu"));
        assertFalse(report.hasWarnings(), report.warnings().toString());
    }

    @Test
    void attendanceSupportsBothBlockAndOneLineFormats(@TempDir Path dir) throws IOException {
        Path file = write(dir, "att.csv", String.join("\r\n",
                "SE302",
                "['s1', 's2', 's2']",
                "",
                "MATH101;s2;s3",
                "EMPTY",
                ""));
        DataRepository data = new DataRepository();
        ImportReport report = importer.importFile(file, DataFileType.ATTENDANCE, data);

        assertEquals(List.of("s1", "s2"), List.copyOf(data.course("SE302").studentIds()));
        assertEquals(List.of("s2", "s3"), List.copyOf(data.course("MATH101").studentIds()));
        assertNotNull(data.course("EMPTY"));
        assertEquals(List.of("s1", "s2", "s3"), data.students(), "students are created from the attendance lists");
        assertEquals(2, report.warnings().size(), "duplicate student + course without list: " + report.warnings());
    }

    @Test
    void reimportReplacesTheOldData(@TempDir Path dir) throws IOException {
        DataRepository data = new DataRepository();
        importer.importFile(write(dir, "r1.csv", "HEADER LINE\nA;10\nB;20\n"), DataFileType.CLASSROOMS, data);
        importer.importFile(write(dir, "r2.csv", "HEADER LINE\nB;25\nC;30\n"), DataFileType.CLASSROOMS, data);
        assertEquals(List.of("B", "C"), data.classrooms().stream().map(c -> c.name()).toList());
        assertEquals(25, data.classroom("B").capacity());

        importer.importFile(write(dir, "a1.csv", "X\n['s1']\nY\n['s2']\n"), DataFileType.ATTENDANCE, data);
        importer.importFile(write(dir, "a2.csv", "X\n['s3']\n"), DataFileType.ATTENDANCE, data);
        assertEquals(List.of("s3"), List.copyOf(data.course("X").studentIds()));
        assertEquals(0, data.course("Y").studentCount(), "a course missing from the new file loses its list");
    }

    @Test
    void aFileWithNothingUsableLeavesTheDataAlone(@TempDir Path dir) throws IOException {
        DataRepository data = new DataRepository();
        importer.importFolder(SAMPLE, data);

        Path wrong = write(dir, "wrong.csv", "just some text\nmore text here\n");
        ImportReport report = importer.importFile(wrong, DataFileType.CLASSROOMS, data);
        assertEquals("No classroom was found in the file. Nothing was changed.", report.warnings().get(0));
        assertEquals(10, data.classrooms().size());

        importer.importFile(write(dir, "blank.csv", "\n\n"), DataFileType.ATTENDANCE, data);
        assertEquals(40, data.course("CourseCode_03").studentCount());
    }

    @Test
    void aFileThatIsNotTextIsSkipped(@TempDir Path dir) throws IOException {
        Path picture = dir.resolve("photo.png");
        Files.write(picture, new byte[] {(byte) 0x89, 'P', 'N', 'G', (byte) 0x81, (byte) 0x8d, (byte) 0x90, 0, 1, 2});
        assertNull(CsvImporter.detectType(picture));

        DataRepository data = new DataRepository();
        Path rooms = SAMPLE.resolve("sampleData_AllClassroomsAndTheirCapacities.csv");
        List<ImportReport> reports = importer.importFiles(List.of(picture, rooms), data);
        assertEquals(1, reports.size());
        assertEquals(10, data.classrooms().size());
        assertTrue(reports.get(0).warnings().stream().anyMatch(w -> w.contains("photo.png")));
    }

    @Test
    void exportedDataCanBeImportedAgain(@TempDir Path dir) throws IOException {
        DataRepository original = new DataRepository();
        importer.importFolder(SAMPLE, original);
        original.removeStudent("Std_ID_001");
        original.enroll("NewCourse", "Std_ID_999");

        new DataExporter().exportAll(original, dir);
        DataRepository copy = new DataRepository();
        List<ImportReport> reports = importer.importFolder(dir, copy);

        assertEquals(4, reports.size());
        assertEquals(original.students(), copy.students());
        assertEquals(original.classrooms(), copy.classrooms());
        assertEquals(original.courses().size(), copy.courses().size());
        original.courses().forEach(c ->
                assertEquals(List.copyOf(c.studentIds()), List.copyOf(copy.course(c.code()).studentIds()), c.code()));
    }

    private static Path write(Path dir, String name, String content) throws IOException {
        Path file = dir.resolve(name);
        Files.writeString(file, content);
        return file;
    }
}
