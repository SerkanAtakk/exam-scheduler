package se302.examscheduler.ui.schedule;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import se302.examscheduler.model.Exam;
import se302.examscheduler.model.Schedule;
import se302.examscheduler.model.ScheduleConfig;

/**
 * "For each day I would like to see the exams in each slot".
 *
 * @author Zeynep
 */
final class DayView {

    private final GridPane grid = new GridPane();
    private final ScrollPane root = new ScrollPane(grid);
    private final Consumer<String> onCourseClicked;

    DayView(Consumer<String> onCourseClicked) {
        this.onCourseClicked = onCourseClicked;
        grid.getStyleClass().add("day-grid");
        grid.setHgap(6);
        grid.setVgap(6);
        grid.setPadding(new Insets(12));
        root.setFitToWidth(true);
        root.getStyleClass().add("day-scroll");
    }

    Node root() {
        return root;
    }

    void update(Schedule schedule) {
        grid.getChildren().clear();
        grid.getColumnConstraints().clear();
        if (schedule == null) {
            return;
        }
        ScheduleConfig config = schedule.config();

        ColumnConstraints dayColumn = new ColumnConstraints();
        dayColumn.setMinWidth(150);
        grid.getColumnConstraints().add(dayColumn);
        for (int slot = 0; slot < config.slotsPerDay(); slot++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setHgrow(Priority.ALWAYS);
            column.setMinWidth(170);
            column.setPercentWidth(-1);
            grid.getColumnConstraints().add(column);
            Label header = new Label("Slot " + (slot + 1) + "\n" + config.timeLabel(slot));
            header.getStyleClass().add("grid-header");
            header.setMaxWidth(Double.MAX_VALUE);
            grid.add(header, slot + 1, 0);
        }
        Label corner = new Label("Day");
        corner.getStyleClass().add("grid-header");
        corner.setMaxWidth(Double.MAX_VALUE);
        corner.setMaxHeight(Double.MAX_VALUE);
        grid.add(corner, 0, 0);

        for (int day = 0; day < config.days(); day++) {
            List<Exam> ofDay = schedule.examsOnDay(day);
            String date = config.dateLabel(day);
            Label dayLabel = new Label("Day " + (day + 1) + (date.isEmpty() ? "" : "\n" + date)
                    + "\n" + ofDay.size() + (ofDay.size() == 1 ? " exam" : " exams"));
            dayLabel.getStyleClass().add("grid-day");
            dayLabel.setMaxWidth(Double.MAX_VALUE);
            dayLabel.setMaxHeight(Double.MAX_VALUE);
            grid.add(dayLabel, 0, day + 1);

            for (int slot = 0; slot < config.slotsPerDay(); slot++) {
                VBox cell = new VBox(4);
                cell.getStyleClass().add("grid-cell");
                cell.setMinHeight(64);
                for (Exam exam : schedule.examsAt(day, slot)) {
                    cell.getChildren().add(card(exam));
                }
                if (cell.getChildren().isEmpty()) {
                    cell.getStyleClass().add("grid-cell-empty");
                }
                grid.add(cell, slot + 1, day + 1);
            }
        }
    }

    private Node card(Exam exam) {
        Label course = new Label(exam.courseCode());
        course.getStyleClass().add("exam-course");
        Label where = new Label(exam.roomNames() + "  -  " + exam.studentCount() + " students");
        where.getStyleClass().add("exam-detail");
        where.setWrapText(true);
        VBox card = new VBox(1, course, where);
        card.getStyleClass().add("exam-card");
        String seating = exam.rooms().stream()
                .map(r -> r.room().name() + ": " + r.studentCount() + " of " + r.room().capacity() + " seats")
                .collect(Collectors.joining("\n"));
        Tooltip.install(card, new Tooltip(exam.courseCode() + "\n" + seating + "\nClick to see the students"));
        card.setOnMouseClicked(event -> onCourseClicked.accept(exam.courseCode()));
        return card;
    }
}
