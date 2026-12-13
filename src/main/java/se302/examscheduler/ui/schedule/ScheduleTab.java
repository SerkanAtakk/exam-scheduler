package se302.examscheduler.ui.schedule;

import java.util.List;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import se302.examscheduler.model.Schedule;
import se302.examscheduler.scheduler.SchedulingResult;
import se302.examscheduler.ui.AppState;

/**
 * The "Schedule" tab.
 *
 * @author Zeynep
 */
public final class ScheduleTab {

    private final AppState state;
    private final Runnable regenerate;
    private final Runnable openSettings;

    private final BorderPane root = new BorderPane();
    private final VBox banners = new VBox();
    private final TabPane views = new TabPane();
    private final Label placeholder = new Label(
            "No schedule yet.\n\n1. Import the classrooms and the attendance lists on the Data tab.\n"
                    + "2. Choose the number of days and slots on the Settings tab.\n"
                    + "3. Press Generate Schedule (F5).");

    private final DayView dayView;
    private final CourseView courseView = new CourseView();
    private final ClassroomView classroomView;
    private final StudentView studentView;
    private final Tab courseTab = new Tab("By Course");

    public ScheduleTab(AppState state, Runnable regenerate, Runnable openSettings) {
        this.state = state;
        this.regenerate = regenerate;
        this.openSettings = openSettings;
        this.classroomView = new ClassroomView(state.data());
        this.studentView = new StudentView(state.data());
        this.dayView = new DayView(course -> {
            views.getSelectionModel().select(courseTab);
            courseView.select(course);
        });

        Tab dayTab = new Tab("By Day", dayView.root());
        courseTab.setContent(courseView.root());
        Tab classroomTab = new Tab("By Classroom", classroomView.root());
        Tab studentTab = new Tab("By Student", studentView.root());
        views.getTabs().addAll(dayTab, courseTab, classroomTab, studentTab);
        views.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        views.getStyleClass().add("sub-tabs");

        placeholder.getStyleClass().add("placeholder");
        root.setTop(banners);
        root.setCenter(new StackPane(views, placeholder));

        state.resultProperty().addListener((obs, old, now) -> refresh());
        state.outdatedProperty().addListener((obs, old, now) -> refreshBanners());
        refresh();
    }

    public Node root() {
        return root;
    }

    private void refresh() {
        SchedulingResult result = state.result();
        Schedule schedule = result == null ? null : result.schedule();
        boolean show = schedule != null && !schedule.isEmpty();
        views.setVisible(show);
        placeholder.setVisible(!show);
        dayView.update(show ? schedule : null);
        courseView.update(show ? schedule : null, result == null ? List.of() : result.unscheduledCourses());
        classroomView.update(show ? schedule : null);
        studentView.update(show ? schedule : null);
        refreshBanners();
    }

    private void refreshBanners() {
        banners.getChildren().clear();
        SchedulingResult result = state.result();
        if (result == null) {
            return;
        }
        if (state.outdatedProperty().get()) {
            Button again = new Button("Generate Again");
            again.setOnAction(event -> regenerate.run());
            banners.getChildren().add(banner("banner-warning",
                    "The data or the settings changed after this schedule was generated.",
                    List.of("The schedule below may no longer be correct."), again));
        }
        if (result.isComplete()) {
            banners.getChildren().add(banner("banner-success", headline(result), rest(result)));
        } else {
            banners.getChildren().add(noSolutionBanner(result));
        }
    }

    private Node noSolutionBanner(SchedulingResult result) {
        FlowPane actions = new FlowPane(8, 8);
        if (result.suggestedDays() != null) {
            int days = result.suggestedDays();
            Button button = new Button("Extend to " + days + " days and generate again");
            button.getStyleClass().add("primary");
            button.setOnAction(event -> {
                state.config().setDays(days);
                state.configChanged();
                regenerate.run();
            });
            actions.getChildren().add(button);
        }
        if (result.suggestedSlotsPerDay() != null) {
            int slots = result.suggestedSlotsPerDay();
            Button button = new Button("Use " + slots + " slots per day and generate again");
            button.setOnAction(event -> {
                state.config().setSlotsPerDay(slots);
                state.configChanged();
                regenerate.run();
            });
            actions.getChildren().add(button);
        }
        Button settings = new Button("Open Settings");
        settings.setOnAction(event -> openSettings.run());
        actions.getChildren().add(settings);

        List<String> lines = new java.util.ArrayList<>(rest(result));
        if (!result.unscheduledCourses().isEmpty()) {
            lines.add("Not scheduled (" + result.unscheduledCourses().size() + "): "
                    + String.join(", ", result.unscheduledCourses()));
        }
        if (!result.schedule().isEmpty()) {
            lines.add("The partial schedule below respects every rule; only the listed courses are missing.");
        }
        return banner("banner-error", headline(result), lines, actions);
    }

    private static String headline(SchedulingResult result) {
        return result.messages().isEmpty() ? "Schedule generated." : result.messages().get(0);
    }

    private static List<String> rest(SchedulingResult result) {
        return result.messages().size() <= 1 ? List.of() : result.messages().subList(1, result.messages().size());
    }

    private static Node banner(String styleClass, String headline, List<String> lines, Node... actions) {
        Label title = new Label(headline);
        title.getStyleClass().add("banner-title");
        title.setWrapText(true);
        VBox text = new VBox(3, title);
        for (String line : lines) {
            Label label = new Label(line);
            label.setWrapText(true);
            text.getChildren().add(label);
        }
        HBox.setHgrow(text, Priority.ALWAYS);
        VBox box = new VBox(8, text);
        if (actions.length > 0) {
            HBox row = new HBox(8, actions);
            row.setAlignment(Pos.CENTER_LEFT);
            box.getChildren().add(row);
        }
        box.getStyleClass().addAll("banner", styleClass);
        box.setPadding(new Insets(10, 14, 10, 14));
        box.setMinHeight(Region.USE_PREF_SIZE);
        return box;
    }
}
