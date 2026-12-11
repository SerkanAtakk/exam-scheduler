package se302.examscheduler;

import javafx.application.Application;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;
import se302.examscheduler.ui.AppState;
import se302.examscheduler.ui.MainWindow;
import se302.examscheduler.ui.settings.AppPreferences;

/**
 * JavaFX entry point.
 *
 * @author Sude
 */
public class MainApp extends Application {

    public static final String TITLE = "Exam Scheduler";
    public static final String VERSION = "1.0.0";

    private final AppState state = new AppState();
    private final AppPreferences preferences = new AppPreferences();

    @Override
    public void start(Stage stage) {
        preferences.loadInto(state.config());
        MainWindow window = new MainWindow(stage, state, preferences);

        Scene scene = new Scene(window.root(), 1180, 760);
        scene.getStylesheets().add(MainApp.class.getResource("css/app.css").toExternalForm());
        window.installShortcutsAndDragDrop(scene);

        stage.setTitle(TITLE);
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.setScene(scene);
        // on a small laptop screen (or a scaled one) the window would not fit, so it fills the screen
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        if (screen.getWidth() < 1200 || screen.getHeight() < 800) {
            stage.setMaximized(true);
        }
        stage.show();
    }

    @Override
    public void stop() {
        preferences.save(state.config());
    }
}
