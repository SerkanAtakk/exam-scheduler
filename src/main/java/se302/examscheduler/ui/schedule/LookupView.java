package se302.examscheduler.ui.schedule;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import se302.examscheduler.model.Schedule;

/**
 * Master-detail screen shared by the classroom view and the student view.
 *
 * @author Zeynep
 */
abstract class LookupView {

    private final SplitPane root = new SplitPane();
    private final TextField filter = new TextField();
    private final ObservableList<String> visibleKeys = FXCollections.observableArrayList();
    private final ListView<String> list = new ListView<>(visibleKeys);
    private final Label title = new Label();
    private final TableView<List<String>> table;
    private List<String> keys = List.of();
    private Schedule schedule;

    LookupView(String filterPrompt, List<String> headers, String emptyText) {
        table = Tables.create(headers, 1, emptyText);

        filter.setPromptText(filterPrompt);
        filter.textProperty().addListener((obs, old, now) -> applyFilter());
        HBox filterBox = new HBox(filter);
        HBox.setHgrow(filter, javafx.scene.layout.Priority.ALWAYS);
        filterBox.setPadding(new Insets(8));
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(String key, boolean empty) {
                super.updateItem(key, empty);
                setText(empty || key == null ? null : key + "   (" + examCount(key) + ")");
            }
        });
        list.setPlaceholder(new Label("Nothing to show."));
        list.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> showDetail(now));
        BorderPane left = new BorderPane(list);
        left.setTop(filterBox);

        title.getStyleClass().add("section-title");
        HBox titleBox = new HBox(title);
        titleBox.setAlignment(Pos.CENTER_LEFT);
        titleBox.setPadding(new Insets(12, 8, 12, 8));
        BorderPane right = new BorderPane(table);
        right.setTop(titleBox);

        root.getItems().addAll(left, right);
        root.setDividerPositions(0.28);
    }

    Node root() {
        return root;
    }

    // entries of the list on the left
    abstract List<String> keysOf(Schedule schedule);

    // rows of the detail table for one entry (the first cell is the entry itself)
    abstract List<List<String>> rowsOf(Schedule schedule, String key);

    // title above the detail table
    abstract String titleOf(String key, int examCount);

    void update(Schedule schedule) {
        this.schedule = schedule;
        String selected = list.getSelectionModel().getSelectedItem();
        keys = schedule == null ? List.of() : keysOf(schedule);
        if (schedule != null) {
            Tables.showDates(table, schedule.config().startDate() != null);
        }
        applyFilter();
        if (selected != null && visibleKeys.contains(selected)) {
            list.getSelectionModel().select(selected);
        } else if (!visibleKeys.isEmpty()) {
            list.getSelectionModel().select(0);
        } else {
            showDetail(null);
        }
    }

    private int examCount(String key) {
        return schedule == null ? 0 : rowsOf(schedule, key).size();
    }

    private void applyFilter() {
        String needle = filter.getText() == null ? "" : filter.getText().trim().toLowerCase(Locale.ENGLISH);
        String selected = list.getSelectionModel().getSelectedItem();
        List<String> visible = new ArrayList<>();
        for (String key : keys) {
            if (needle.isEmpty() || key.toLowerCase(Locale.ENGLISH).contains(needle)) {
                visible.add(key);
            }
        }
        visibleKeys.setAll(visible);
        if (selected != null && visible.contains(selected)) {
            list.getSelectionModel().select(selected);
        } else if (!visible.isEmpty() && !needle.isEmpty()) {
            list.getSelectionModel().select(0);
        }
    }

    private void showDetail(String key) {
        if (key == null || schedule == null) {
            table.setItems(FXCollections.observableArrayList());
            title.setText("");
            return;
        }
        List<List<String>> rows = rowsOf(schedule, key);
        table.setItems(FXCollections.observableArrayList(rows));
        title.setText(titleOf(key, rows.size()));
    }
}
