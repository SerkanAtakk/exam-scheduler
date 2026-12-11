package se302.examscheduler.ui.data;

import javafx.scene.Node;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.stage.Window;
import se302.examscheduler.ui.AppState;

/**
 * The "Data" tab.
 *
 * @author Sude
 */
public final class DataTab {

    private final TabPane tabs = new TabPane();

    public DataTab(AppState state, Window owner) {
        CoursesPane courses = new CoursesPane(state, owner);
        ClassroomsPane classrooms = new ClassroomsPane(state, owner);
        StudentsPane students = new StudentsPane(state, owner);

        Tab coursesTab = new Tab("Courses & Attendance Lists", courses.root());
        Tab classroomsTab = new Tab("Classrooms", classrooms.root());
        Tab studentsTab = new Tab("Students", students.root());
        tabs.getTabs().addAll(coursesTab, classroomsTab, studentsTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getStyleClass().add("sub-tabs");

        Runnable refresh = () -> {
            courses.refresh();
            classrooms.refresh();
            students.refresh();
            coursesTab.setText("Courses & Attendance Lists (" + state.data().courses().size() + ")");
            classroomsTab.setText("Classrooms (" + state.data().classrooms().size() + ")");
            studentsTab.setText("Students (" + state.data().students().size() + ")");
        };
        state.dataVersionProperty().addListener((obs, old, now) -> refresh.run());
        refresh.run();
    }

    public Node root() {
        return tabs;
    }
}
