package se302.examscheduler.ui.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.stage.Window;
import se302.examscheduler.model.Course;
import se302.examscheduler.ui.AppState;
import se302.examscheduler.ui.Dialogs;

/**
 * Table of all students with the courses they are registered to; students can be added and
 * deleted (deleting also removes the student from every attendance list).
 *
 * @author Sude
 */
final class StudentsPane {

    // one table row
    private record StudentRow(String id, int courseCount, String courses) {
    }

    private final AppState state;
    private final Window owner;
    private final BorderPane root = new BorderPane();
    private final ObservableList<StudentRow> rows = FXCollections.observableArrayList();
    private final TableView<StudentRow> table = new TableView<>(rows);
    private final TextField filter = new TextField();
    private final Button delete = new Button("Delete");

    StudentsPane(AppState state, Window owner) {
        this.state = state;
        this.owner = owner;

        TableColumn<StudentRow, String> id = new TableColumn<>("Student ID");
        id.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().id()));
        id.setPrefWidth(180);
        TableColumn<StudentRow, Number> count = new TableColumn<>("Courses");
        count.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().courseCount()));
        count.setPrefWidth(90);
        count.getStyleClass().add("numeric-column");
        TableColumn<StudentRow, String> courses = new TableColumn<>("Registered to");
        courses.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().courses()));
        courses.setPrefWidth(700);
        table.getColumns().add(id);
        table.getColumns().add(count);
        table.getColumns().add(courses);
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        table.setPlaceholder(new Label("No students yet.\nStudents are created automatically when attendance lists are imported."));
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, now) ->
                delete.setDisable(table.getSelectionModel().getSelectedItems().isEmpty()));

        filter.setPromptText("Filter by student ID or course code");
        filter.textProperty().addListener((obs, old, now) -> refresh());
        HBox.setHgrow(filter, Priority.ALWAYS);
        Button add = new Button("Add Student");
        add.setOnAction(event -> addStudent());
        delete.setOnAction(event -> deleteStudents());
        delete.setDisable(true);

        root.setTop(CoursesPane.bar(filter, add, delete));
        root.setCenter(table);
    }

    Node root() {
        return root;
    }

    void refresh() {
        Map<String, List<String>> coursesOf = new HashMap<>();
        for (Course course : state.data().courses()) {
            for (String student : course.studentIds()) {
                coursesOf.computeIfAbsent(student, k -> new ArrayList<>()).add(course.code());
            }
        }
        String needle = filter.getText() == null ? "" : filter.getText().trim().toLowerCase(Locale.ENGLISH);
        List<StudentRow> visible = new ArrayList<>();
        for (String student : state.data().students()) {
            List<String> codes = coursesOf.getOrDefault(student, List.of());
            String joined = String.join(", ", codes);
            if (needle.isEmpty() || student.toLowerCase(Locale.ENGLISH).contains(needle)
                    || joined.toLowerCase(Locale.ENGLISH).contains(needle)) {
                visible.add(new StudentRow(student, codes.size(), joined));
            }
        }
        rows.setAll(visible);
    }

    private void addStudent() {
        Dialogs.ask(owner, "Add student", "Student ID(s), separated by commas:", "").ifPresent(text -> {
            int added = 0;
            for (String token : text.split("[,;\\s]+")) {
                if (!token.isBlank() && state.data().addStudent(token.trim())) {
                    added++;
                }
            }
            if (added == 0) {
                Dialogs.info(owner, "Add student", "These students already exist.");
                return;
            }
            filter.clear();
            state.dataChanged();
        });
    }

    private void deleteStudents() {
        List<StudentRow> selected = new ArrayList<>(table.getSelectionModel().getSelectedItems());
        if (selected.isEmpty()) {
            return;
        }
        String what = selected.size() == 1 ? selected.get(0).id() : selected.size() + " students";
        if (Dialogs.confirm(owner, "Delete student",
                "Delete " + what + " from the system and from every attendance list?", "Delete")) {
            selected.forEach(row -> state.data().removeStudent(row.id()));
            state.dataChanged();
        }
    }
}
