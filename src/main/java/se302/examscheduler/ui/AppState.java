package se302.examscheduler.ui;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import se302.examscheduler.model.DataRepository;
import se302.examscheduler.model.ScheduleConfig;
import se302.examscheduler.scheduler.SchedulingResult;

/**
 * The single shared state of the running application.
 *
 * @author Sude
 */
public final class AppState {

    private final DataRepository data = new DataRepository();
    private final ScheduleConfig config = new ScheduleConfig();
    private final ObjectProperty<SchedulingResult> result = new SimpleObjectProperty<>();
    private final BooleanProperty outdated = new SimpleBooleanProperty(false);
    private final IntegerProperty dataVersion = new SimpleIntegerProperty();
    private final IntegerProperty configVersion = new SimpleIntegerProperty();

    public DataRepository data() {
        return data;
    }

    public ScheduleConfig config() {
        return config;
    }

    // the last scheduling result, or null when no schedule has been generated yet
    public SchedulingResult result() {
        return result.get();
    }

    public ObjectProperty<SchedulingResult> resultProperty() {
        return result;
    }

    public void setResult(SchedulingResult newResult) {
        outdated.set(false);
        result.set(newResult);
    }

    // true when data or settings changed after the current schedule was generated
    public ReadOnlyBooleanProperty outdatedProperty() {
        return outdated;
    }

    public ReadOnlyIntegerProperty dataVersionProperty() {
        return dataVersion;
    }

    public ReadOnlyIntegerProperty configVersionProperty() {
        return configVersion;
    }

    // must be called after every change of the DataRepository
    public void dataChanged() {
        if (result.get() != null) {
            outdated.set(true);
        }
        dataVersion.set(dataVersion.get() + 1);
    }

    // must be called after every change of the ScheduleConfig
    public void configChanged() {
        if (result.get() != null) {
            outdated.set(true);
        }
        configVersion.set(configVersion.get() + 1);
    }
}
