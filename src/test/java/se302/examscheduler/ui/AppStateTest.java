package se302.examscheduler.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import se302.examscheduler.model.Classroom;
import se302.examscheduler.scheduler.ExamScheduler;
import se302.examscheduler.scheduler.SchedulingResult;

/**
 * The shared state drives every screen, so its notifications are tested without opening a window.
 *
 * @author Sude
 */
class AppStateTest {

    private static SchedulingResult someResult(AppState state) {
        state.data().putClassroom(new Classroom("R1", 10));
        state.data().enroll("A", "s1");
        return new ExamScheduler().schedule(state.data(), state.config());
    }

    @Test
    void startsEmptyAndNotOutdated() {
        AppState state = new AppState();
        assertNull(state.result());
        assertFalse(state.outdatedProperty().get());
        assertTrue(state.data().isEmpty());
    }

    @Test
    void changesBeforeTheFirstScheduleDoNotMarkAnythingOutdated() {
        AppState state = new AppState();
        state.dataChanged();
        state.configChanged();
        assertFalse(state.outdatedProperty().get());
    }

    @Test
    void dataOrSettingsChangeMarksTheScheduleOutdatedUntilItIsGeneratedAgain() {
        AppState state = new AppState();
        state.setResult(someResult(state));
        assertFalse(state.outdatedProperty().get());

        state.dataChanged();
        assertTrue(state.outdatedProperty().get());

        state.setResult(someResult(state));
        assertFalse(state.outdatedProperty().get());

        state.configChanged();
        assertTrue(state.outdatedProperty().get());
    }

    @Test
    void listenersAreNotifiedOnEveryChange() {
        AppState state = new AppState();
        List<String> events = new ArrayList<>();
        state.dataVersionProperty().addListener((obs, old, now) -> events.add("data"));
        state.configVersionProperty().addListener((obs, old, now) -> events.add("config"));
        state.resultProperty().addListener((obs, old, now) -> events.add("result"));

        state.dataChanged();
        state.dataChanged();
        state.configChanged();
        state.setResult(someResult(state));

        assertEquals(List.of("data", "data", "config", "result"), events);
    }
}
