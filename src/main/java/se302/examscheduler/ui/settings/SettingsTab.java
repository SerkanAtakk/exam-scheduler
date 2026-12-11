package se302.examscheduler.ui.settings;

import java.time.LocalTime;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import se302.examscheduler.model.OptimizationGoal;
import se302.examscheduler.model.RoomPolicy;
import se302.examscheduler.model.ScheduleConfig;
import se302.examscheduler.ui.AppState;

/**
 * The "Settings" tab.
 *
 * @author Duru
 */
public final class SettingsTab {

    private final AppState state;
    private final ScheduleConfig config;
    private final ScrollPane root = new ScrollPane();

    private final Spinner<Integer> days = spinner(1, ScheduleConfig.MAX_DAYS, 1);
    private final Spinner<Integer> slots = spinner(1, ScheduleConfig.MAX_SLOTS_PER_DAY, 1);
    private final Label intervalSummary = new Label();
    private final DatePicker startDate = new DatePicker();
    private final CheckBox skipWeekends = new CheckBox("Skip Saturdays and Sundays");
    private final Spinner<Integer> startHour = spinner(0, 23, 1);
    private final Spinner<Integer> startMinute = spinner(0, 59, 5);
    private final Spinner<Integer> examMinutes = spinner(10, 600, 5);
    private final Spinner<Integer> breakMinutes = spinner(0, 600, 5);
    private final Label slotPreview = new Label();
    private final ComboBox<OptimizationGoal> goal = new ComboBox<>();
    private final Label goalDescription = new Label();
    private final ComboBox<RoomPolicy> roomPolicy = new ComboBox<>();
    private final Label roomPolicyDescription = new Label();

    // true while the controls are being filled from the config, so that they do not write back
    private boolean loading;

    public SettingsTab(AppState state) {
        this.state = state;
        this.config = state.config();

        goal.getItems().setAll(OptimizationGoal.values());
        roomPolicy.getItems().setAll(RoomPolicy.values());
        startDate.setPromptText("optional");
        startDate.setEditable(false);
        Button clearDate = new Button("Clear");
        clearDate.setOnAction(event -> startDate.setValue(null));
        Button defaults = new Button("Restore Defaults");
        defaults.setOnAction(event -> restoreDefaults());

        GridPane interval = form();
        interval.addRow(0, new Label("Number of days:"), days);
        interval.addRow(1, new Label("Exam slots per day:"), slots);
        interval.add(hint(intervalSummary), 0, 2, 2, 1);

        GridPane calendar = form();
        calendar.addRow(0, new Label("First day of the exams:"), new HBox(8, startDate, clearDate));
        calendar.add(skipWeekends, 1, 1);
        HBox time = new HBox(6, startHour, new Label(":"), startMinute);
        time.setAlignment(Pos.CENTER_LEFT);
        calendar.addRow(2, new Label("First exam starts at:"), time);
        calendar.addRow(3, new Label("Exam duration (minutes):"), examMinutes);
        calendar.addRow(4, new Label("Break between slots (minutes):"), breakMinutes);
        calendar.add(hint(slotPreview), 0, 5, 2, 1);

        GridPane optimisation = form();
        optimisation.addRow(0, new Label("Goal:"), goal);
        optimisation.add(hint(goalDescription), 1, 1);
        optimisation.addRow(2, new Label("Classrooms:"), roomPolicy);
        optimisation.add(hint(roomPolicyDescription), 1, 3);

        Label rules = new Label(
                "- A student never has two exams at the same time.\n"
                        + "- A student never has exams in two consecutive slots of a day (there is always a break).\n"
                        + "- A student never has more than " + ScheduleConfig.MAX_EXAMS_PER_DAY + " exams on the same day.\n"
                        + "- A classroom hosts one exam per slot and never more students than it has seats;\n"
                        + "  a course that is too large for one classroom is split over several classrooms.\n\n"
                        + "These rules are requirements of Student Affairs and cannot be switched off. If no schedule\n"
                        + "exists, the program says so and proposes a longer interval instead of breaking a rule.");

        VBox content = new VBox(16,
                section("Exam interval", interval),
                section("Calendar and times (used for the labels of the schedule)", calendar),
                section("Optimisation", optimisation),
                section("Rules that always apply", rules),
                defaults);
        content.setPadding(new Insets(18));
        content.setMaxWidth(820);
        root.setContent(content);
        root.setFitToWidth(true);

        installListeners();
        state.configVersionProperty().addListener((obs, old, now) -> load());
        state.dataVersionProperty().addListener((obs, old, now) -> updateSummaries());
        load();
    }

    public Node root() {
        return root;
    }

    private void load() {
        loading = true;
        days.getValueFactory().setValue(config.days());
        slots.getValueFactory().setValue(config.slotsPerDay());
        startDate.setValue(config.startDate());
        skipWeekends.setSelected(config.skipWeekends());
        startHour.getValueFactory().setValue(config.firstExamStart().getHour());
        startMinute.getValueFactory().setValue(config.firstExamStart().getMinute());
        examMinutes.getValueFactory().setValue(config.examMinutes());
        breakMinutes.getValueFactory().setValue(config.breakMinutes());
        goal.setValue(config.goal());
        roomPolicy.setValue(config.roomPolicy());
        loading = false;
        updateSummaries();
    }

    private void installListeners() {
        days.valueProperty().addListener((obs, old, now) -> store(() -> config.setDays(now)));
        slots.valueProperty().addListener((obs, old, now) -> store(() -> config.setSlotsPerDay(now)));
        startDate.valueProperty().addListener((obs, old, now) -> store(() -> config.setStartDate(now)));
        skipWeekends.selectedProperty().addListener((obs, old, now) -> store(() -> config.setSkipWeekends(now)));
        startHour.valueProperty().addListener((obs, old, now) -> store(this::storeStartTime));
        startMinute.valueProperty().addListener((obs, old, now) -> store(this::storeStartTime));
        examMinutes.valueProperty().addListener((obs, old, now) -> store(() -> config.setExamMinutes(now)));
        breakMinutes.valueProperty().addListener((obs, old, now) -> store(() -> config.setBreakMinutes(now)));
        goal.valueProperty().addListener((obs, old, now) -> store(() -> config.setGoal(now)));
        roomPolicy.valueProperty().addListener((obs, old, now) -> store(() -> config.setRoomPolicy(now)));
    }

    private void storeStartTime() {
        config.setFirstExamStart(LocalTime.of(startHour.getValue(), startMinute.getValue()));
    }

    private void store(Runnable change) {
        if (loading) {
            return;
        }
        change.run();
        state.configChanged(); // triggers load(), which also refreshes the summaries
    }

    private void restoreDefaults() {
        ScheduleConfig fresh = new ScheduleConfig();
        config.setDays(fresh.days());
        config.setSlotsPerDay(fresh.slotsPerDay());
        config.setStartDate(null);
        config.setSkipWeekends(fresh.skipWeekends());
        config.setFirstExamStart(fresh.firstExamStart());
        config.setExamMinutes(fresh.examMinutes());
        config.setBreakMinutes(fresh.breakMinutes());
        config.setGoal(fresh.goal());
        config.setRoomPolicy(fresh.roomPolicy());
        state.configChanged();
    }

    private void updateSummaries() {
        int rooms = state.data().classrooms().size();
        intervalSummary.setText(config.days() + " days x " + config.slotsPerDay() + " slots = " + config.totalSlots()
                + " exam slots in total. " + state.data().courses().size() + " courses have to be placed; "
                + (rooms == 0 ? "no classrooms are loaded yet." : "up to " + rooms + " exams can run at the same time."));

        StringBuilder preview = new StringBuilder();
        for (int slot = 0; slot < config.slotsPerDay(); slot++) {
            preview.append(slot == 0 ? "" : "    ").append("Slot ").append(slot + 1).append(": ").append(config.timeLabel(slot));
        }
        if (!config.slotsFitInOneDay()) {
            preview.append("\nWarning: the last slot ends after midnight. Reduce the duration, the break or the number of slots.");
        }
        if (config.startDate() != null) {
            preview.append("\nFirst day: ").append(config.dateLabel(0))
                    .append("    Last day: ").append(config.dateLabel(config.days() - 1));
        }
        slotPreview.setText(preview.toString());
        goalDescription.setText(config.goal().description());
        roomPolicyDescription.setText(config.roomPolicy().description());
    }

    private static Spinner<Integer> spinner(int min, int max, int step) {
        SpinnerValueFactory.IntegerSpinnerValueFactory values =
                new SpinnerValueFactory.IntegerSpinnerValueFactory(min, max, min, step);
        // Typed text: a number outside the limits becomes the nearest limit, anything else keeps the old value.
        values.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer value) {
                return value == null ? "" : value.toString();
            }

            @Override
            public Integer fromString(String text) {
                try {
                    return Math.max(min, Math.min(max, Integer.parseInt(text.trim())));
                } catch (NumberFormatException e) {
                    return values.getValue();
                }
            }
        });
        Spinner<Integer> spinner = new Spinner<>(values);
        spinner.setEditable(true);
        spinner.setPrefWidth(100);
        // A typed number counts as soon as the field loses the focus; the field then shows the value in use.
        spinner.focusedProperty().addListener((obs, old, focused) -> {
            if (!focused) {
                spinner.commitValue();
                spinner.getEditor().setText(String.valueOf(spinner.getValue()));
            }
        });
        return spinner;
    }

    private static GridPane form() {
        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(10);
        return grid;
    }

    private static Label hint(Label label) {
        label.getStyleClass().add("hint");
        label.setWrapText(true);
        return label;
    }

    private static Node section(String title, Node content) {
        Label heading = new Label(title);
        heading.getStyleClass().add("section-title");
        VBox box = new VBox(12, heading, content);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(14, 16, 16, 16));
        return box;
    }
}
