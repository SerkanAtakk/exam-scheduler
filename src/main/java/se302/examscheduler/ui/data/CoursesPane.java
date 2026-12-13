package se302.examscheduler.ui.data;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Window;
import se302.examscheduler.model.Course;
import se302.examscheduler.model.DataRepository;
import se302.examscheduler.ui.AppState;
import se302.examscheduler.ui.Dialogs;

/**
 * Courses on the left, the attendance list of the selected course on the right.
 *
 * @author Sude
 */
final class CoursesPane {

    private final AppState state;
    private final Window owner;
    private final SplitPane root = new SplitPane();
    private final ObservableList<Course> courses = FXCollections.observableArrayList();
    private final TableView<Course> table = new TableView<>(courses);
    private final ObservableList<String> attendance = FXCollections.observableArrayList();
    private final ListView<String> attendanceList = new ListView<>(attendance);
    private final Label attendanceTitle = new Label();
    private final TextField filter = new TextField();
    private final Button rename = new Button("Rename");
    private final Button delete = new Button("Delete");
    private final Button addStudent = new Button("Add Students");
    private final Button removeStudent = new Button("Remove Selected");

    CoursesPane(AppState state, Window owner) {
        this.state = state;
        this.owner = owner;

        TableColumn<Course, String> code = new TableColumn<>("Course code");
        code.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().code()));
        code.setPrefWidth(240);
        TableColumn<Course, Number> size = new TableColumn<>("Students");
        size.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().studentCount()));
        size.setPrefWidth(100);
        size.getStyleClass().add("numeric-column");
        table.getColumns().add(code);
        table.getColumns().add(size);
        table.setPlaceholder(new Label("No courses yet.\nImport the attendance lists (File > Import Folder) or press Add Course."));
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> showAttendance());

        filter.setPromptText("Filter courses");
        filter.textProperty().addListener((obs, old, now) -> refresh());
        HBox.setHgrow(filter, Priority.ALWAYS);

        Button add = new Button("Add Course");
        add.setOnAction(event -> addCourse());
        rename.setOnAction(event -> renameCourse());
        delete.setOnAction(event -> deleteCourse());

        BorderPane left = new BorderPane(table);
        left.setTop(bar(filter, add, rename, delete));

        attendanceList.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        attendanceList.setPlaceholder(new Label("Select a course to see its attendance list."));
        attendanceList.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> updateButtons());
        attendanceTitle.getStyleClass().add("section-title");
        addStudent.setOnAction(event -> addStudents());
        removeStudent.setOnAction(event -> removeStudents());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        BorderPane right = new BorderPane(attendanceList);
        right.setTop(bar(attendanceTitle, spacer, addStudent, removeStudent));

        root.getItems().addAll(left, right);
        root.setDividerPositions(0.45);
        updateButtons();
    }

    Node root() {
        return root;
    }

    void refresh() {
        Course selected = table.getSelectionModel().getSelectedItem();
        String needle = filter.getText() == null ? "" : filter.getText().trim().toLowerCase(Locale.ENGLISH);
        List<Course> visible = new ArrayList<>();
        for (Course course : state.data().courses()) {
            if (needle.isEmpty() || course.code().toLowerCase(Locale.ENGLISH).contains(needle)) {
                visible.add(course);
            }
        }
        courses.setAll(visible);
        if (selected != null) {
            // Course equality is by code, so the selection survives a refresh.
            int index = courses.indexOf(selected);
            if (index >= 0) {
                table.getSelectionModel().select(index);
            }
        }
        table.refresh();
        showAttendance();
    }

    private void showAttendance() {
        Course course = table.getSelectionModel().getSelectedItem();
        if (course == null) {
            attendance.clear();
            attendanceTitle.setText("Attendance list");
        } else {
            attendance.setAll(course.studentIds());
            attendanceTitle.setText("Attendance list of " + course.code() + " (" + course.studentCount() + " students)");
        }
        updateButtons();
    }

    private void updateButtons() {
        boolean none = table.getSelectionModel().getSelectedItem() == null;
        rename.setDisable(none);
        delete.setDisable(none);
        addStudent.setDisable(none);
        removeStudent.setDisable(none || attendanceList.getSelectionModel().getSelectedItems().isEmpty());
    }

    private void addCourse() {
        Dialogs.ask(owner, "Add course", "Course code:", "").ifPresent(code -> {
            DataRepository data = state.data();
            if (code.contains(" ") || code.contains(";") || code.contains(",")) {
                Dialogs.warning(owner, "Add course", "A course code cannot contain spaces, commas or semicolons.");
                return;
            }
            if (data.course(code) != null) {
                Dialogs.warning(owner, "Add course", "The course " + code + " already exists.");
                return;
            }
            Course created = data.addCourse(code);
            filter.clear();
            state.dataChanged();
            table.getSelectionModel().select(created);
            table.scrollTo(created);
        });
    }

    private void renameCourse() {
        Course course = table.getSelectionModel().getSelectedItem();
        if (course == null) {
            return;
        }
        Dialogs.ask(owner, "Rename course", "New code for " + course.code() + ":", course.code()).ifPresent(code -> {
            if (code.contains(" ") || code.contains(";") || code.contains(",")) {
                Dialogs.warning(owner, "Rename course", "A course code cannot contain spaces, commas or semicolons.");
                return;
            }
            try {
                state.data().renameCourse(course.code(), code);
            } catch (IllegalArgumentException e) {
                Dialogs.warning(owner, "Rename course", e.getMessage());
                return;
            }
            state.dataChanged();
            table.getSelectionModel().select(state.data().course(code));
        });
    }

    private void deleteCourse() {
        Course course = table.getSelectionModel().getSelectedItem();
        if (course == null) {
            return;
        }
        if (Dialogs.confirm(owner, "Delete course",
                "Delete " + course.code() + " and its attendance list (" + course.studentCount() + " students)?\n"
                        + "The students themselves stay in the system.", "Delete")) {
            state.data().removeCourse(course.code());
            state.dataChanged();
        }
    }

    private void addStudents() {
        Course course = table.getSelectionModel().getSelectedItem();
        if (course == null) {
            return;
        }
        Dialogs.ask(owner, "Add students to " + course.code(),
                "Student ID(s), separated by commas:", "").ifPresent(text -> {
            int added = 0;
            int already = 0;
            for (String token : text.split("[,;\\s]+")) {
                if (token.isBlank()) {
                    continue;
                }
                if (state.data().enroll(course.code(), token.trim())) {
                    added++;
                } else {
                    already++;
                }
            }
            if (added > 0) {
                state.dataChanged();
            }
            if (already > 0) {
                Dialogs.info(owner, "Add students", added + " student(s) added, " + already
                        + " were already on the attendance list.");
            }
        });
    }

    private void removeStudents() {
        Course course = table.getSelectionModel().getSelectedItem();
        List<String> selected = new ArrayList<>(attendanceList.getSelectionModel().getSelectedItems());
        if (course == null || selected.isEmpty()) {
            return;
        }
        if (selected.size() > 1 && !Dialogs.confirm(owner, "Remove students",
                "Remove " + selected.size() + " students from the attendance list of " + course.code() + "?", "Remove")) {
            return;
        }
        selected.forEach(id -> state.data().unenroll(course.code(), id));
        state.dataChanged();
    }

    static HBox bar(Node... nodes) {
        HBox bar = new HBox(8, nodes);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(8));
        return bar;
    }
}
