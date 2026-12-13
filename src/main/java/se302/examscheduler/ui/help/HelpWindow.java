package se302.examscheduler.ui.help;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * The user manual of the application.
 *
 * @author Duru
 */
public final class HelpWindow {

    private static final String RESOURCE = "/se302/examscheduler/help/manual.txt";
    private static final String STYLE = "/se302/examscheduler/css/app.css";
    private static HelpWindow instance;

    private final Stage stage = new Stage();
    private final Map<String, List<String>> topics;
    private final ListView<String> topicList = new ListView<>();
    private final VBox page = new VBox(8);
    private final ScrollPane pageScroll = new ScrollPane(page);

    // opens the manual (or brings it to the front) at the given topic; null shows the first topic
    public static void show(Window owner, String topic) {
        if (instance == null) {
            instance = new HelpWindow(owner);
        }
        instance.open(topic);
    }

    private HelpWindow(Window owner) {
        topics = loadTopics();
        topicList.getItems().setAll(topics.keySet());
        topicList.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> render(now));
        topicList.setMinWidth(210);

        page.setPadding(new Insets(18, 22, 22, 22));
        page.getStyleClass().add("help-page");
        pageScroll.setFitToWidth(true);

        SplitPane split = new SplitPane(topicList, pageScroll);
        split.setDividerPositions(0.27);
        Scene scene = new Scene(split, 880, 620);
        java.net.URL css = HelpWindow.class.getResource(STYLE);
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }
        stage.initOwner(owner);
        stage.setTitle("Exam Scheduler - User Manual");
        stage.setScene(scene);
    }

    private void open(String topic) {
        if (topic != null && topics.containsKey(topic)) {
            topicList.getSelectionModel().select(topic);
        } else if (topicList.getSelectionModel().getSelectedItem() == null) {
            topicList.getSelectionModel().selectFirst();
        }
        stage.show();
        stage.toFront();
    }

    private void render(String topic) {
        page.getChildren().clear();
        if (topic == null) {
            return;
        }
        Label title = new Label(topic);
        title.getStyleClass().add("help-title");
        page.getChildren().add(title);
        for (String line : topics.get(topic)) {
            if (line.isBlank()) {
                continue;
            }
            Label label;
            if (line.startsWith("# ")) {
                label = new Label(line.substring(2));
                label.getStyleClass().add("help-heading");
            } else if (line.startsWith("- ")) {
                label = new Label("•  " + line.substring(2));
                label.getStyleClass().add("help-bullet");
            } else if (line.startsWith("    ")) {
                label = new Label(line.substring(4));
                label.getStyleClass().add("help-code");
                label.setMaxWidth(Double.MAX_VALUE);
            } else {
                label = new Label(line);
            }
            label.setWrapText(true);
            page.getChildren().add(label);
        }
        pageScroll.setVvalue(0);
    }

    // reads the manual; never fails - a missing file becomes a single explanatory topic
    static Map<String, List<String>> loadTopics() {
        Map<String, List<String>> result = new LinkedHashMap<>();
        try (InputStream in = HelpWindow.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IOException("resource not found");
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            List<String> current = null;
            StringBuilder code = null;
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("== ")) {
                    current = new ArrayList<>();
                    result.put(line.substring(3).trim(), current);
                    code = null;
                } else if (current != null) {
                    // Consecutive example lines are merged into one block.
                    if (line.startsWith("    ")) {
                        if (code == null) {
                            code = new StringBuilder(line);
                        } else {
                            code.append('\n').append(line.substring(4));
                            current.remove(current.size() - 1);
                        }
                        current.add(code.toString());
                    } else {
                        code = null;
                        current.add(line);
                    }
                }
            }
        } catch (IOException e) {
            result.put("Manual not available", List.of("The help file could not be loaded: " + e.getMessage()));
        }
        return result;
    }
}
