package se302.examscheduler.ui;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Separator;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToolBar;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import se302.examscheduler.MainApp;
import se302.examscheduler.io.CsvImporter;
import se302.examscheduler.io.DataExporter;
import se302.examscheduler.io.DataFileType;
import se302.examscheduler.io.ImportReport;
import se302.examscheduler.io.ScheduleExporter;
import se302.examscheduler.model.DataRepository;
import se302.examscheduler.scheduler.ExamScheduler;
import se302.examscheduler.scheduler.SchedulingResult;
import se302.examscheduler.ui.data.DataTab;
import se302.examscheduler.ui.help.HelpWindow;
import se302.examscheduler.ui.schedule.ScheduleTab;
import se302.examscheduler.ui.settings.AppPreferences;
import se302.examscheduler.ui.settings.SettingsTab;
import se302.examscheduler.validation.ScheduleValidator;
import se302.examscheduler.validation.Violation;

/**
 * The main window.
 *
 * @author Sude
 */
public final class MainWindow {

    private static final String[] SAMPLE_FILES = {
        "sampleData_AllClassroomsAndTheirCapacities.csv",
        "sampleData_AllCourses.csv",
        "sampleData_AllStudents.csv",
        "sampleData_AllAttendanceLists.csv",
    };

    private final Stage stage;
    private final AppState state;
    private final AppPreferences preferences;
    private final CsvImporter importer = new CsvImporter();

    private final BorderPane root = new BorderPane();
    private final TabPane tabs = new TabPane();
    private final Tab dataTab = new Tab("1  Data");
    private final Tab settingsTab = new Tab("2  Settings");
    private final Tab scheduleTab = new Tab("3  Schedule");
    private final Label statusLabel = new Label("Welcome. Import the data files to start (File > Import Folder).");
    private final Label countsLabel = new Label();
    private final ProgressIndicator busy = new ProgressIndicator();
    private final Button generateButton = new Button("Generate Schedule");
    private final Button exportButton = new Button("Export Schedule");
    private MenuItem exportScheduleItem;
    private MenuItem validateItem;

    public MainWindow(Stage stage, AppState state, AppPreferences preferences) {
        this.stage = stage;
        this.state = state;
        this.preferences = preferences;

        dataTab.setContent(new DataTab(state, stage).root());
        settingsTab.setContent(new SettingsTab(state).root());
        scheduleTab.setContent(new ScheduleTab(state, this::generateSchedule,
                () -> tabs.getSelectionModel().select(settingsTab)).root());
        tabs.getTabs().addAll(dataTab, settingsTab, scheduleTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getStyleClass().add("main-tabs");

        root.setTop(new VBox(buildMenuBar(), buildToolBar()));
        root.setCenter(tabs);
        root.setBottom(buildStatusBar());

        state.dataVersionProperty().addListener((obs, old, now) -> updateCounts());
        state.resultProperty().addListener((obs, old, now) -> updateCommandStates());
        updateCounts();
        updateCommandStates();
    }

    public Parent root() {
        return root;
    }

    // f1 opens the manual, F5 generates; files or folders dropped on the window are imported
    public void installShortcutsAndDragDrop(Scene scene) {
        scene.setOnDragOver(event -> {
            if (event.getDragboard().hasFiles()) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });
        scene.setOnDragDropped(event -> {
            List<File> files = event.getDragboard().getFiles();
            event.setDropCompleted(files != null && !files.isEmpty());
            event.consume();
            if (files != null && !files.isEmpty()) {
                importDropped(files);
            }
        });
    }

    private MenuBar buildMenuBar() {
        Menu file = new Menu("_File");
        file.getItems().add(item("Import _Folder...", "Shortcut+O", this::importFolder));
        file.getItems().add(item("Import F_iles...", "Shortcut+Shift+O", this::importFiles));
        Menu single = new Menu("Import _Single File As");
        for (DataFileType type : DataFileType.values()) {
            single.getItems().add(item(type.label() + "...", null, () -> importSingle(type)));
        }
        file.getItems().add(single);
        file.getItems().add(item("Load Sa_mple Data", null, this::loadSampleData));
        file.getItems().add(new SeparatorMenuItem());
        file.getItems().add(item("Save _Data Files...", "Shortcut+S", this::exportData));
        exportScheduleItem = item("_Export Schedule...", "Shortcut+E", this::exportSchedule);
        file.getItems().add(exportScheduleItem);
        file.getItems().add(new SeparatorMenuItem());
        file.getItems().add(item("_Clear All Data", null, this::clearData));
        file.getItems().add(item("E_xit", "Shortcut+Q", stage::close));

        Menu schedule = new Menu("_Schedule");
        schedule.getItems().add(item("_Generate Schedule", "F5", this::generateSchedule));
        validateItem = item("_Validate Schedule", "F6", this::validateSchedule);
        schedule.getItems().add(validateItem);
        schedule.getItems().add(new SeparatorMenuItem());
        schedule.getItems().add(item("_Settings", null, () -> tabs.getSelectionModel().select(settingsTab)));

        Menu help = new Menu("_Help");
        help.getItems().add(item("_User Manual", "F1", () -> HelpWindow.show(stage, null)));
        help.getItems().add(item("_Quick Start", null, () -> HelpWindow.show(stage, "Quick start")));
        help.getItems().add(item("_File Formats", null, () -> HelpWindow.show(stage, "File formats")));
        help.getItems().add(item("_Rules and Constraints", null, () -> HelpWindow.show(stage, "Rules and constraints")));
        help.getItems().add(item("_No Solution?", null, () -> HelpWindow.show(stage, "When there is no solution")));
        help.getItems().add(new SeparatorMenuItem());
        help.getItems().add(item("_About", null, this::showAbout));

        return new MenuBar(file, schedule, help);
    }

    private static MenuItem item(String text, String accelerator, Runnable action) {
        MenuItem item = new MenuItem(text);
        if (accelerator != null) {
            item.setAccelerator(accelerator.startsWith("F")
                    ? new KeyCodeCombination(KeyCode.valueOf(accelerator))
                    : KeyCombination.keyCombination(accelerator));
        }
        item.setOnAction(event -> action.run());
        return item;
    }

    private ToolBar buildToolBar() {
        Button importFolder = new Button("Import Folder");
        importFolder.setTooltip(new Tooltip("Import all data files of a folder (Ctrl+O)"));
        importFolder.setOnAction(event -> importFolder());

        Button importFilesButton = new Button("Import Files");
        importFilesButton.setTooltip(new Tooltip("Choose one or more data files; the kind of each file is detected"));
        importFilesButton.setOnAction(event -> importFiles());

        generateButton.getStyleClass().add("primary");
        generateButton.setTooltip(new Tooltip("Build the exam schedule from the current data and settings (F5)"));
        generateButton.setOnAction(event -> generateSchedule());

        exportButton.setTooltip(new Tooltip("Save the schedule as CSV files (Ctrl+E)"));
        exportButton.setOnAction(event -> exportSchedule());

        Button helpButton = new Button("Help");
        helpButton.setTooltip(new Tooltip("Open the user manual (F1)"));
        helpButton.setOnAction(event -> HelpWindow.show(stage, null));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return new ToolBar(importFolder, importFilesButton, new Separator(), generateButton, exportButton,
                spacer, helpButton);
    }

    private HBox buildStatusBar() {
        busy.setVisible(false);
        busy.setPrefSize(16, 16);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(8, busy, statusLabel, spacer, countsLabel);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(4, 10, 4, 10));
        bar.getStyleClass().add("status-bar");
        return bar;
    }

    private void updateCounts() {
        DataRepository data = state.data();
        countsLabel.setText(data.classrooms().size() + " classrooms (" + data.totalSeats() + " seats)   |   "
                + data.courses().size() + " courses   |   " + data.students().size() + " students");
    }

    private void updateCommandStates() {
        boolean noSchedule = state.result() == null || state.result().schedule().isEmpty();
        exportButton.setDisable(noSchedule);
        exportScheduleItem.setDisable(noSchedule);
        validateItem.setDisable(noSchedule);
    }

    private void status(String message) {
        statusLabel.setText(message);
    }

    private void importFolder() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Choose the folder that contains the data files");
        setInitialDirectory(chooser);
        File folder = chooser.showDialog(stage);
        if (folder != null) {
            preferences.setLastFolder(folder.toPath());
            runImport(() -> importer.importFolder(folder.toPath(), state.data()), folder.getName());
        }
    }

    private void importFiles() {
        FileChooser chooser = dataFileChooser("Choose the data files (classrooms, attendance lists, ...)");
        List<File> files = chooser.showOpenMultipleDialog(stage);
        if (files != null && !files.isEmpty()) {
            preferences.setLastFolder(files.get(0).toPath().getParent());
            List<Path> paths = files.stream().map(File::toPath).toList();
            runImport(() -> importer.importFiles(paths, state.data()), files.size() + " file(s)");
        }
    }

    private void importSingle(DataFileType type) {
        FileChooser chooser = dataFileChooser("Choose the file: " + type.label());
        File file = chooser.showOpenDialog(stage);
        if (file != null) {
            preferences.setLastFolder(file.toPath().getParent());
            runImport(() -> List.of(importer.importFile(file.toPath(), type, state.data())), file.getName());
        }
    }

    private void importDropped(List<File> files) {
        List<Path> paths = new ArrayList<>();
        try {
            for (File file : files) {
                if (file.isDirectory()) {
                    try (var stream = Files.list(file.toPath())) {
                        stream.filter(Files::isRegularFile)
                                .filter(p -> p.toString().toLowerCase().matches(".*\\.(csv|txt)$"))
                                .forEach(paths::add);
                    }
                } else {
                    paths.add(file.toPath());
                }
            }
        } catch (IOException e) {
            Dialogs.error(stage, "Import failed", "The dropped folder could not be read:\n" + e.getMessage());
            return;
        }
        runImport(() -> importer.importFiles(paths, state.data()), paths.size() + " dropped file(s)");
    }

    private void loadSampleData() {
        try {
            Path folder = Files.createTempDirectory("exam-scheduler-sample");
            for (String name : SAMPLE_FILES) {
                try (InputStream in = MainApp.class.getResourceAsStream("sample/" + name)) {
                    if (in == null) {
                        throw new IOException("The sample file " + name + " is missing from the application.");
                    }
                    Files.copy(in, folder.resolve(name), StandardCopyOption.REPLACE_EXISTING);
                }
            }
            runImport(() -> importer.importFolder(folder, state.data()), "the sample data");
        } catch (IOException e) {
            Dialogs.error(stage, "Sample data", e.getMessage());
        }
    }

    @FunctionalInterface
    private interface ImportAction {
        List<ImportReport> run() throws IOException;
    }

    private void runImport(ImportAction action, String source) {
        List<ImportReport> reports;
        try {
            reports = action.run();
        } catch (IOException | RuntimeException e) {
            Dialogs.error(stage, "Import failed", "The data could not be read from " + source + ":\n" + e.getMessage());
            return;
        }
        if (reports.isEmpty()) {
            Dialogs.warning(stage, "Nothing imported",
                    "No data file was recognised in " + source + ".\n\n"
                            + "See Help > File Formats for the expected content, or use "
                            + "File > Import Single File As to choose the kind of file yourself.");
            return;
        }
        state.dataChanged();
        tabs.getSelectionModel().select(dataTab);

        List<String> lines = new ArrayList<>();
        boolean warnings = false;
        for (ImportReport report : reports) {
            lines.add(report.type().label() + ": " + report.summary());
            for (String warning : report.warnings()) {
                lines.add("    - " + warning);
                warnings = true;
            }
        }
        for (String warning : state.data().consistencyWarnings()) {
            lines.add("Note: " + warning);
        }
        List<String> missing = new ArrayList<>();
        if (state.data().classrooms().isEmpty()) {
            missing.add("classrooms");
        }
        if (state.data().courses().isEmpty()) {
            missing.add("attendance lists");
        }
        status("Imported " + reports.size() + " file(s) from " + source
                + (missing.isEmpty() ? ". Ready to generate the schedule." : ". Still missing: " + String.join(", ", missing) + "."));
        if (warnings) {
            Dialogs.details(stage, Alert.AlertType.WARNING, "Import finished with warnings",
                    "The files were imported, but some lines need your attention:", lines);
        }
    }

    private FileChooser dataFileChooser(String title) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Data files (*.csv, *.txt)", "*.csv", "*.txt"),
                new FileChooser.ExtensionFilter("All files", "*.*"));
        Path last = preferences.lastFolder();
        if (last != null && Files.isDirectory(last)) {
            chooser.setInitialDirectory(last.toFile());
        }
        return chooser;
    }

    private void setInitialDirectory(DirectoryChooser chooser) {
        Path last = preferences.lastFolder();
        if (last != null && Files.isDirectory(last)) {
            chooser.setInitialDirectory(last.toFile());
        }
    }

    private void exportData() {
        if (state.data().isEmpty()) {
            Dialogs.info(stage, "Save data files", "There is no data to save yet.");
            return;
        }
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Choose the folder where the four data files are saved");
        setInitialDirectory(chooser);
        File folder = chooser.showDialog(stage);
        if (folder == null) {
            return;
        }
        try {
            List<Path> written = new DataExporter().exportAll(state.data(), folder.toPath());
            status("Saved " + written.size() + " data files to " + folder);
            Dialogs.info(stage, "Data files saved",
                    "The current data was saved to:\n" + folder + "\n\nThese files can be imported again later.");
        } catch (IOException e) {
            Dialogs.error(stage, "Save failed", "The data files could not be written:\n" + e.getMessage());
        }
    }

    private void exportSchedule() {
        if (state.result() == null || state.result().schedule().isEmpty()) {
            Dialogs.info(stage, "Export schedule", "Generate a schedule first.");
            return;
        }
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Choose the folder where the schedule files are saved");
        setInitialDirectory(chooser);
        File folder = chooser.showDialog(stage);
        if (folder == null) {
            return;
        }
        try {
            List<Path> written = new ScheduleExporter().exportAll(state.result().schedule(), folder.toPath());
            status("Exported the schedule to " + folder);
            List<String> names = written.stream().map(p -> p.getFileName().toString()).toList();
            Dialogs.details(stage, Alert.AlertType.INFORMATION, "Schedule exported",
                    "The schedule was saved as CSV files (they open in Excel) in:\n" + folder, names);
        } catch (IOException e) {
            Dialogs.error(stage, "Export failed", "The schedule could not be written:\n" + e.getMessage());
        }
    }

    private void clearData() {
        if (state.data().isEmpty()) {
            return;
        }
        if (Dialogs.confirm(stage, "Clear all data",
                "Remove all classrooms, courses and students from the application?\nFiles on disk are not touched.",
                "Clear")) {
            state.data().clear();
            state.setResult(null);
            state.dataChanged();
            status("All data cleared.");
        }
    }

    private void generateSchedule() {
        if (!state.data().isReadyForScheduling()) {
            Dialogs.warning(stage, "Data is missing",
                    "The scheduler needs at least:\n"
                            + "  - the classrooms with their capacities, and\n"
                            + "  - the attendance lists (courses with their registered students).\n\n"
                            + "Use File > Import Folder, or add them by hand on the Data tab.");
            tabs.getSelectionModel().select(dataTab);
            return;
        }
        Task<SchedulingResult> task = new Task<>() {
            @Override
            protected SchedulingResult call() {
                return new ExamScheduler().schedule(state.data(), state.config());
            }
        };
        task.setOnSucceeded(event -> {
            setBusy(false);
            SchedulingResult result = task.getValue();
            state.setResult(result);
            tabs.getSelectionModel().select(scheduleTab);
            status(result.messages().isEmpty() ? "Schedule generated." : result.messages().get(0));
        });
        task.setOnFailed(event -> {
            setBusy(false);
            Throwable error = task.getException();
            Dialogs.error(stage, "Scheduling failed", "An unexpected error occurred:\n" + error);
        });
        setBusy(true);
        status("Generating the schedule...");
        Thread thread = new Thread(task, "exam-scheduler");
        thread.setDaemon(true);
        thread.start();
    }

    // while the scheduler runs in the background the window is locked so the data cannot change under it
    private void setBusy(boolean running) {
        busy.setVisible(running);
        root.getTop().setDisable(running);
        root.getCenter().setDisable(running);
    }

    private void validateSchedule() {
        SchedulingResult result = state.result();
        if (result == null) {
            return;
        }
        List<Violation> violations = new ScheduleValidator().validate(result.schedule(), state.data());
        if (violations.isEmpty()) {
            Dialogs.info(stage, "Schedule is valid",
                    "Every course has an exam and no rule is broken:\n"
                            + "  - no student has two exams at the same time,\n"
                            + "  - no student has exams in consecutive slots,\n"
                            + "  - no student has more than 2 exams a day,\n"
                            + "  - no classroom is used twice in a slot or over its capacity.");
        } else {
            Dialogs.details(stage, Alert.AlertType.WARNING, "Validation result",
                    violations.size() + " problem(s) found"
                            + (state.outdatedProperty().get() ? " (the data changed after the schedule was generated):" : ":"),
                    violations.stream().map(Violation::toString).toList());
        }
    }

    private void showAbout() {
        Dialogs.info(stage, "About " + MainApp.TITLE,
                MainApp.TITLE + " " + MainApp.VERSION + "\n\n"
                        + "Desktop application for Student Affairs that builds an exam schedule from the "
                        + "classroom list and the attendance lists.\n\n"
                        + "SE 302 - Principles of Software Engineering, term project.\n"
                        + "Team: Serkan, Pelin, Sude, Zeynep, Duru.");
    }
}
