package se302.examscheduler.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

/**
 * @author Duru
 */
class ScheduleConfigTest {

    @Test
    void defaultsMatchTheExampleOfTheCustomer() {
        ScheduleConfig config = new ScheduleConfig();
        assertEquals(5, config.days());
        assertEquals(4, config.slotsPerDay());
        assertEquals(20, config.totalSlots());
        assertEquals(2, ScheduleConfig.MAX_EXAMS_PER_DAY);
        assertTrue(ScheduleConfig.NO_CONSECUTIVE_EXAMS);
    }

    @Test
    void slotTimesFollowDurationAndBreak() {
        ScheduleConfig config = new ScheduleConfig(5, 4);
        config.setFirstExamStart(LocalTime.of(9, 0));
        config.setExamMinutes(90);
        config.setBreakMinutes(30);
        assertEquals("09:00-10:30", config.timeLabel(0));
        assertEquals("11:00-12:30", config.timeLabel(1));
        assertEquals("Slot 4 (15:00-16:30)", config.slotLabel(3));
        assertTrue(config.slotsFitInOneDay());
        config.setExamMinutes(400);
        assertFalse(config.slotsFitInOneDay());
    }

    @Test
    void weekendsAreSkippedWhenRequested() {
        ScheduleConfig config = new ScheduleConfig(7, 4);
        config.setStartDate(LocalDate.of(2025, 11, 6)); // a Thursday
        assertEquals(LocalDate.of(2025, 11, 7), config.dateOfDay(1));
        assertEquals(LocalDate.of(2025, 11, 10), config.dateOfDay(2), "Saturday and Sunday are skipped");
        assertEquals("Day 3 - Mon 10.11.2025", config.dayLabel(2));

        config.setSkipWeekends(false);
        assertEquals(LocalDate.of(2025, 11, 8), config.dateOfDay(2));
    }

    @Test
    void withoutStartDateDaysAreOnlyNumbered() {
        ScheduleConfig config = new ScheduleConfig(3, 2);
        assertNull(config.dateOfDay(0));
        assertEquals("Day 1", config.dayLabel(0));
        assertEquals("", config.dateLabel(0));
    }

    @Test
    void rejectsValuesOutsideTheSupportedRange() {
        ScheduleConfig config = new ScheduleConfig();
        assertThrows(IllegalArgumentException.class, () -> config.setDays(0));
        assertThrows(IllegalArgumentException.class, () -> config.setSlotsPerDay(ScheduleConfig.MAX_SLOTS_PER_DAY + 1));
        assertThrows(IllegalArgumentException.class, () -> config.setExamMinutes(5));
    }

    @Test
    void copyIsIndependent() {
        ScheduleConfig config = new ScheduleConfig(5, 4);
        ScheduleConfig copy = config.copy();
        copy.setDays(9);
        copy.setGoal(OptimizationGoal.MINIMIZE_DAYS);
        assertEquals(5, config.days());
        assertEquals(OptimizationGoal.BALANCED, config.goal());
    }
}
