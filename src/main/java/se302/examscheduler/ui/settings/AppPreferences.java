package se302.examscheduler.ui.settings;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.prefs.Preferences;

import se302.examscheduler.model.OptimizationGoal;
import se302.examscheduler.model.RoomPolicy;
import se302.examscheduler.model.ScheduleConfig;

/**
 * Remembers the settings and the last used folder between two runs of the application (stored per
 * user by the operating system; on Windows in the registry).
 *
 * @author Duru
 */
public final class AppPreferences {

    private static final String NODE = "se302/examscheduler";

    private final Preferences prefs;

    public AppPreferences() {
        this(Preferences.userRoot().node(NODE));
    }

    // for tests
    public AppPreferences(Preferences prefs) {
        this.prefs = prefs;
    }

    public void loadInto(ScheduleConfig config) {
        ScheduleConfig defaults = new ScheduleConfig();
        apply(() -> config.setDays(prefs.getInt("days", defaults.days())));
        apply(() -> config.setSlotsPerDay(prefs.getInt("slotsPerDay", defaults.slotsPerDay())));
        apply(() -> {
            String date = prefs.get("startDate", "");
            config.setStartDate(date.isEmpty() ? null : LocalDate.parse(date));
        });
        apply(() -> config.setSkipWeekends(prefs.getBoolean("skipWeekends", defaults.skipWeekends())));
        apply(() -> config.setFirstExamStart(LocalTime.parse(prefs.get("firstExamStart", defaults.firstExamStart().toString()))));
        apply(() -> config.setExamMinutes(prefs.getInt("examMinutes", defaults.examMinutes())));
        apply(() -> config.setBreakMinutes(prefs.getInt("breakMinutes", defaults.breakMinutes())));
        apply(() -> config.setGoal(OptimizationGoal.valueOf(prefs.get("goal", defaults.goal().name()))));
        apply(() -> config.setRoomPolicy(RoomPolicy.valueOf(prefs.get("roomPolicy", defaults.roomPolicy().name()))));
    }

    public void save(ScheduleConfig config) {
        apply(() -> {
            prefs.putInt("days", config.days());
            prefs.putInt("slotsPerDay", config.slotsPerDay());
            prefs.put("startDate", config.startDate() == null ? "" : config.startDate().toString());
            prefs.putBoolean("skipWeekends", config.skipWeekends());
            prefs.put("firstExamStart", config.firstExamStart().toString());
            prefs.putInt("examMinutes", config.examMinutes());
            prefs.putInt("breakMinutes", config.breakMinutes());
            prefs.put("goal", config.goal().name());
            prefs.put("roomPolicy", config.roomPolicy().name());
            prefs.flush();
        });
    }

    // folder of the last import or export, or null
    public Path lastFolder() {
        try {
            String folder = prefs.get("lastFolder", "");
            return folder.isEmpty() ? null : Path.of(folder);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public void setLastFolder(Path folder) {
        if (folder != null) {
            apply(() -> prefs.put("lastFolder", folder.toAbsolutePath().toString()));
        }
    }

    @FunctionalInterface
    private interface Step {
        void run() throws Exception;
    }

    private static void apply(Step step) {
        try {
            step.run();
        } catch (Exception ignored) {
            // an unreadable preference keeps the default value
        }
    }
}
