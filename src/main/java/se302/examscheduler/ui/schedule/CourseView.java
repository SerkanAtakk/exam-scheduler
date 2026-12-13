package se302.examscheduler.ui.schedule;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import se302.examscheduler.io.ScheduleExporter;
import se302.examscheduler.model.Exam;
import se302.examscheduler.model.Schedule;

/**
 * "For each course I would like to see the exact time and the assigned classroom".
 *
 * @author Zeynep
 */
final class CourseView {

    private static final List<String> HEADERS =
            List.of("Course", "Day", "Date", "Slot", "Time", "Classroom(s)", "Students");

    private final SplitPane root = new SplitPane();
    private final TableView<List<String>> table = Tables.create(HEADERS, 0, "No exams.");
    private final TableView<List<String>> seating =
            Tables.create(List.of("Student", "Classroom"), 0, "Select a course to see where its students sit.");
    private final TextField filter = new TextField();
    private final Label seatingTitle = new Label("Seating");
    private Schedule schedule;
    private List<List<String>> allRows = List.of();

    CourseView() {
        filter.setPromptText("Filter by course code or classroom");
        filter.textProperty().addListener((obs, old, now) -> applyFilter());
        filter.setMaxWidth(Double.MAX_VALUE);
        HBox top = new HBox(filter);
        HBox.setHgrow(filter, javafx.scene.layout.Priority.ALWAYS);
        top.setPadding(new Insets(8));
        BorderPane left = new BorderPane(table);
        left.setTop(top);

        seatingTitle.getStyleClass().add("section-title");
        HBox seatingTop = new HBox(seatingTitle);
        seatingTop.setAlignment(Pos.CENTER_LEFT);
        seatingTop.setPadding(new Insets(12, 8, 12, 8));
        BorderPane right = new BorderPane(seating);
        right.setTop(seatingTop);

        table.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> showSeating(now));
        root.getItems().addAll(left, right);
        root.setDividerPositions(0.68);
    }

    Node root() {
        return root;
    }

    void update(Schedule schedule, List<String> unscheduledCourses) {
        this.schedule = schedule;
        List<List<String>> rows = new ArrayList<>();
        if (schedule != null) {
            rows.addAll(ScheduleExporter.byCourse(schedule).rows());
            for (String course : unscheduledCourses) {
                rows.add(List.of(course, "", "", "", "", ScheduleExporter.NOT_SCHEDULED, ""));
            }
            rows.sort((a, b) -> Tables.NATURAL.compare(a.get(0), b.get(0)));
            Tables.showDates(table, schedule.config().startDate() != null);
        }
        allRows = rows;
        applyFilter();
    }

    // selects a course, e.g. after its card was clicked in the day view
    void select(String courseCode) {
        filter.clear();
        for (List<String> row : table.getItems()) {
            if (row.get(0).equals(courseCode)) {
                table.getSelectionModel().select(row);
                table.scrollTo(row);
                return;
            }
        }
    }

    private void applyFilter() {
        String needle = filter.getText() == null ? "" : filter.getText().trim().toLowerCase(Locale.ENGLISH);
        List<List<String>> visible = new ArrayList<>();
        for (List<String> row : allRows) {
            if (needle.isEmpty() || row.get(0).toLowerCase(Locale.ENGLISH).contains(needle)
                    || row.get(5).toLowerCase(Locale.ENGLISH).contains(needle)) {
                visible.add(row);
            }
        }
        table.setItems(FXCollections.observableArrayList(visible));
        showSeating(null);
    }

    private void showSeating(List<String> row) {
        Exam exam = row == null || schedule == null ? null : schedule.examOf(row.get(0));
        if (exam == null) {
            seating.setItems(FXCollections.observableArrayList());
            seatingTitle.setText(row == null ? "Seating" : row.get(0) + " is not scheduled");
            return;
        }
        seating.setItems(FXCollections.observableArrayList(ScheduleExporter.seatingOf(exam)));
        seatingTitle.setText("Seating of " + exam.courseCode() + "  -  " + schedule.config().describe(exam.slot()));
    }
}
