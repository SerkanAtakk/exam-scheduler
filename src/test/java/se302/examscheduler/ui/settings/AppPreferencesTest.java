package se302.examscheduler.ui.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import se302.examscheduler.model.OptimizationGoal;
import se302.examscheduler.model.RoomPolicy;
import se302.examscheduler.model.ScheduleConfig;

/**
 * @author Duru
 */
class AppPreferencesTest {

    private Preferences node;
    private AppPreferences preferences;

    @BeforeEach
    void setUp() {
        node = Preferences.userRoot().node("se302/examscheduler-unit-test-" + System.nanoTime());
        preferences = new AppPreferences(node);
    }

    @AfterEach
    void tearDown() throws BackingStoreException {
        node.removeNode();
    }

    @Test
    void savedSettingsComeBack() {
        ScheduleConfig config = new ScheduleConfig(9, 6);
        config.setStartDate(LocalDate.of(2025, 11, 3));
        config.setSkipWeekends(false);
        config.setFirstExamStart(LocalTime.of(8, 30));
        config.setExamMinutes(90);
        config.setBreakMinutes(15);
        config.setGoal(OptimizationGoal.MINIMIZE_DAYS);
        config.setRoomPolicy(RoomPolicy.BALANCED_USAGE);
        preferences.save(config);

        ScheduleConfig loaded = new ScheduleConfig();
        preferences.loadInto(loaded);
        assertEquals(9, loaded.days());
        assertEquals(6, loaded.slotsPerDay());
        assertEquals(LocalDate.of(2025, 11, 3), loaded.startDate());
        assertEquals(false, loaded.skipWeekends());
        assertEquals(LocalTime.of(8, 30), loaded.firstExamStart());
        assertEquals(90, loaded.examMinutes());
        assertEquals(15, loaded.breakMinutes());
        assertEquals(OptimizationGoal.MINIMIZE_DAYS, loaded.goal());
        assertEquals(RoomPolicy.BALANCED_USAGE, loaded.roomPolicy());
    }

    @Test
    void nothingSavedMeansDefaults() {
        ScheduleConfig loaded = new ScheduleConfig();
        preferences.loadInto(loaded);
        assertEquals(5, loaded.days());
        assertEquals(4, loaded.slotsPerDay());
        assertNull(loaded.startDate());
        assertNull(preferences.lastFolder());
    }

    @Test
    void brokenValuesAreIgnored() {
        node.putInt("days", 9999);
        node.put("goal", "NOT_A_GOAL");
        node.put("startDate", "yesterday");
        node.putInt("slotsPerDay", 6);

        ScheduleConfig loaded = new ScheduleConfig();
        preferences.loadInto(loaded);
        assertEquals(5, loaded.days(), "out-of-range value keeps the default");
        assertEquals(OptimizationGoal.BALANCED, loaded.goal());
        assertNull(loaded.startDate());
        assertEquals(6, loaded.slotsPerDay(), "valid values next to broken ones are still used");
    }

    @Test
    void remembersTheLastFolder() {
        Path folder = Path.of("some", "folder").toAbsolutePath();
        preferences.setLastFolder(folder);
        assertEquals(folder, preferences.lastFolder());
    }
}
