package se302.examscheduler.ui.schedule;

import java.util.Comparator;
import java.util.List;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

/**
 * Builds the read-only tables of the schedule views from plain rows of text, so that every view
 * (and the CSV export) can share the same row data.
 *
 * @author Zeynep
 */
final class Tables {

    // sorts "2" before "10" and otherwise alphabetically, so number columns sort as numbers
    static final Comparator<String> NATURAL = (a, b) -> {
        if (isNumber(a) && isNumber(b)) {
            return Integer.compare(Integer.parseInt(a), Integer.parseInt(b));
        }
        int ignoringCase = a.compareToIgnoreCase(b);
        return ignoringCase != 0 ? ignoringCase : a.compareTo(b);
    };

    private Tables() {
    }

    static TableView<List<String>> create(List<String> headers, int skip, String placeholder) {
        TableView<List<String>> table = new TableView<>();
        for (int i = skip; i < headers.size(); i++) {
            int index = i;
            String title = headers.get(i);
            TableColumn<List<String>, String> column = new TableColumn<>(title);
            column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().get(index)));
            column.setComparator(NATURAL);
            column.setPrefWidth(widthOf(title));
            if (title.equals("Day") || title.equals("Slot") || title.equals("Students")) {
                column.getStyleClass().add("numeric-column");
            }
            table.getColumns().add(column);
        }
        table.setPlaceholder(new Label(placeholder));
        return table;
    }

    // the Date column is only useful when a start date was entered in the settings
    static void showDates(TableView<List<String>> table, boolean visible) {
        for (TableColumn<List<String>, ?> column : table.getColumns()) {
            if (column.getText().equals("Date")) {
                column.setVisible(visible);
            }
        }
    }

    private static double widthOf(String title) {
        return switch (title) {
            case "Day", "Slot" -> 60;
            case "Students" -> 90;
            case "Time" -> 120;
            case "Date" -> 140;
            case "Classroom(s)" -> 260;
            default -> 180;
        };
    }

    private static boolean isNumber(String text) {
        if (text.isEmpty() || text.length() > 9) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isDigit(text.charAt(i))) {
                return false;
            }
        }
        return true;
    }
}
