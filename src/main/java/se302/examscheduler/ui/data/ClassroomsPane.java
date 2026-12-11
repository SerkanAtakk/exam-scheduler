package se302.examscheduler.ui.data;

import java.util.Optional;

import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Window;
import se302.examscheduler.model.Classroom;
import se302.examscheduler.ui.AppState;
import se302.examscheduler.ui.Dialogs;

/**
 * Table of classrooms with their capacities; classrooms can be added, edited and deleted.
 *
 * @author Sude
 */
final class ClassroomsPane {

    private static final int MAX_CAPACITY = 5000;

    private final AppState state;
    private final Window owner;
    private final BorderPane root = new BorderPane();
    private final ObservableList<Classroom> rooms = FXCollections.observableArrayList();
    private final TableView<Classroom> table = new TableView<>(rooms);
    private final Label summary = new Label();
    private final Button edit = new Button("Edit");
    private final Button delete = new Button("Delete");

    ClassroomsPane(AppState state, Window owner) {
        this.state = state;
        this.owner = owner;

        TableColumn<Classroom, String> name = new TableColumn<>("Classroom");
        name.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().name()));
        name.setPrefWidth(260);
        TableColumn<Classroom, Number> capacity = new TableColumn<>("Capacity (seats)");
        capacity.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().capacity()));
        capacity.setPrefWidth(140);
        capacity.getStyleClass().add("numeric-column");
        table.getColumns().add(name);
        table.getColumns().add(capacity);
        table.setPlaceholder(new Label("No classrooms yet.\nImport the classroom file (File > Import Folder) or press Add Classroom."));
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> updateButtons());
        table.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && table.getSelectionModel().getSelectedItem() != null) {
                editRoom();
            }
        });

        Button add = new Button("Add Classroom");
        add.setOnAction(event -> addRoom());
        edit.setOnAction(event -> editRoom());
        delete.setOnAction(event -> deleteRoom());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        summary.getStyleClass().add("section-title");

        root.setTop(CoursesPane.bar(summary, spacer, add, edit, delete));
        root.setCenter(table);
        updateButtons();
    }

    Node root() {
        return root;
    }

    void refresh() {
        Classroom selected = table.getSelectionModel().getSelectedItem();
        rooms.setAll(state.data().classrooms());
        if (selected != null) {
            rooms.stream().filter(r -> r.name().equals(selected.name())).findFirst()
                    .ifPresent(r -> table.getSelectionModel().select(r));
        }
        summary.setText(rooms.size() + " classrooms, " + state.data().totalSeats() + " seats in total");
        updateButtons();
    }

    private void updateButtons() {
        boolean none = table.getSelectionModel().getSelectedItem() == null;
        edit.setDisable(none);
        delete.setDisable(none);
    }

    private void addRoom() {
        askRoom("Add classroom", null).ifPresent(room -> {
            if (state.data().classroom(room.name()) != null) {
                Dialogs.warning(owner, "Add classroom", "A classroom named " + room.name() + " already exists.");
                return;
            }
            state.data().putClassroom(room);
            state.dataChanged();
        });
    }

    private void editRoom() {
        Classroom current = table.getSelectionModel().getSelectedItem();
        if (current == null) {
            return;
        }
        askRoom("Edit classroom", current).ifPresent(room -> {
            try {
                state.data().replaceClassroom(current.name(), room);
            } catch (IllegalArgumentException e) {
                Dialogs.warning(owner, "Edit classroom", e.getMessage());
                return;
            }
            state.dataChanged();
        });
    }

    private void deleteRoom() {
        Classroom current = table.getSelectionModel().getSelectedItem();
        if (current != null && Dialogs.confirm(owner, "Delete classroom",
                "Delete " + current.name() + " (" + current.capacity() + " seats)?", "Delete")) {
            state.data().removeClassroom(current.name());
            state.dataChanged();
        }
    }

    // small form with a name and a capacity; OK is refused until both are acceptable
    private Optional<Classroom> askRoom(String title, Classroom initial) {
        Dialog<Classroom> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle(title);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField name = new TextField(initial == null ? "" : initial.name());
        name.setPromptText("e.g. Classroom_11");
        TextField capacity = new TextField(String.valueOf(initial == null ? 40 : initial.capacity()));
        capacity.setPrefColumnCount(6);

        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(10);
        form.setPadding(new Insets(16));
        form.addRow(0, new Label("Name:"), name);
        form.addRow(1, new Label("Capacity:"), capacity);
        dialog.getDialogPane().setContent(form);

        Node ok = dialog.getDialogPane().lookupButton(ButtonType.OK);
        ok.setDisable(name.getText().isBlank());
        name.textProperty().addListener((obs, old, now) -> ok.setDisable(now.isBlank()));
        ok.addEventFilter(ActionEvent.ACTION, event -> {
            String problem = problemIn(name.getText(), capacity.getText());
            if (problem != null) {
                Dialogs.warning(dialog.getDialogPane().getScene().getWindow(), title, problem);
                event.consume(); // the form stays open so the value can be corrected
            }
        });
        Platform.runLater(name::requestFocus);

        dialog.setResultConverter(button -> button == ButtonType.OK
                ? new Classroom(name.getText().trim(), Integer.parseInt(capacity.getText().trim()))
                : null);
        return dialog.showAndWait();
    }

    // what is wrong with the typed values, or null when they are fine
    private static String problemIn(String name, String capacity) {
        if (name.contains(";") || name.contains(",")) {
            return "A classroom name cannot contain commas or semicolons.";
        }
        try {
            int seats = Integer.parseInt(capacity.trim());
            if (seats >= 1 && seats <= MAX_CAPACITY) {
                return null;
            }
        } catch (NumberFormatException e) {
            // not a number, reported below
        }
        return "The capacity must be a whole number between 1 and " + MAX_CAPACITY + ".";
    }
}
