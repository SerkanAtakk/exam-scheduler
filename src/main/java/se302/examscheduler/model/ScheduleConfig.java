package se302.examscheduler.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * The exam interval chosen by Student Affairs.
 *
 * @author Duru
 */
public final class ScheduleConfig {

    // hard constraint 2
    public static final int MAX_EXAMS_PER_DAY = 2;
    // hard constraint 1
    public static final boolean NO_CONSECUTIVE_EXAMS = true;

    public static final int MAX_DAYS = 60;
    public static final int MAX_SLOTS_PER_DAY = 12;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE dd.MM.yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private int days = 5;
    private int slotsPerDay = 4;
    private LocalDate startDate;
    private boolean skipWeekends = true;
    private LocalTime firstExamStart = LocalTime.of(9, 0);
    private int examMinutes = 120;
    private int breakMinutes = 30;
    private OptimizationGoal goal = OptimizationGoal.BALANCED;
    private RoomPolicy roomPolicy = RoomPolicy.FEWEST_ROOMS;

    public ScheduleConfig() {
    }

    public ScheduleConfig(int days, int slotsPerDay) {
        setDays(days);
        setSlotsPerDay(slotsPerDay);
    }

    public ScheduleConfig copy() {
        ScheduleConfig c = new ScheduleConfig(days, slotsPerDay);
        c.startDate = startDate;
        c.skipWeekends = skipWeekends;
        c.firstExamStart = firstExamStart;
        c.examMinutes = examMinutes;
        c.breakMinutes = breakMinutes;
        c.goal = goal;
        c.roomPolicy = roomPolicy;
        return c;
    }

    public int days() {
        return days;
    }

    public void setDays(int days) {
        if (days < 1 || days > MAX_DAYS) {
            throw new IllegalArgumentException("Number of days must be between 1 and " + MAX_DAYS + ".");
        }
        this.days = days;
    }

    public int slotsPerDay() {
        return slotsPerDay;
    }

    public void setSlotsPerDay(int slotsPerDay) {
        if (slotsPerDay < 1 || slotsPerDay > MAX_SLOTS_PER_DAY) {
            throw new IllegalArgumentException("Slots per day must be between 1 and " + MAX_SLOTS_PER_DAY + ".");
        }
        this.slotsPerDay = slotsPerDay;
    }

    public int totalSlots() {
        return days * slotsPerDay;
    }

    // first day of the exam interval, or null when only "Day 1, Day 2, ..." labels are wanted
    public LocalDate startDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public boolean skipWeekends() {
        return skipWeekends;
    }

    public void setSkipWeekends(boolean skipWeekends) {
        this.skipWeekends = skipWeekends;
    }

    public LocalTime firstExamStart() {
        return firstExamStart;
    }

    public void setFirstExamStart(LocalTime firstExamStart) {
        this.firstExamStart = firstExamStart == null ? LocalTime.of(9, 0) : firstExamStart;
    }

    public int examMinutes() {
        return examMinutes;
    }

    public void setExamMinutes(int examMinutes) {
        if (examMinutes < 10 || examMinutes > 600) {
            throw new IllegalArgumentException("Exam duration must be between 10 and 600 minutes.");
        }
        this.examMinutes = examMinutes;
    }

    public int breakMinutes() {
        return breakMinutes;
    }

    public void setBreakMinutes(int breakMinutes) {
        if (breakMinutes < 0 || breakMinutes > 600) {
            throw new IllegalArgumentException("Break must be between 0 and 600 minutes.");
        }
        this.breakMinutes = breakMinutes;
    }

    // true when all slots of a day end before midnight
    public boolean slotsFitInOneDay() {
        long lastEnd = firstExamStart.toSecondOfDay() / 60L
                + (long) slotsPerDay * examMinutes + (long) (slotsPerDay - 1) * breakMinutes;
        return lastEnd <= 24 * 60;
    }

    public OptimizationGoal goal() {
        return goal;
    }

    public void setGoal(OptimizationGoal goal) {
        this.goal = goal == null ? OptimizationGoal.BALANCED : goal;
    }

    public RoomPolicy roomPolicy() {
        return roomPolicy;
    }

    public void setRoomPolicy(RoomPolicy roomPolicy) {
        this.roomPolicy = roomPolicy == null ? RoomPolicy.FEWEST_ROOMS : roomPolicy;
    }

    // calendar date of a day index (0-based), or null when no start date is set
    public LocalDate dateOfDay(int day) {
        if (startDate == null) {
            return null;
        }
        LocalDate date = startDate;
        if (skipWeekends) {
            date = nextWorkingDay(date);
        }
        for (int i = 0; i < day; i++) {
            date = date.plusDays(1);
            if (skipWeekends) {
                date = nextWorkingDay(date);
            }
        }
        return date;
    }

    private static LocalDate nextWorkingDay(LocalDate date) {
        while (date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY) {
            date = date.plusDays(1);
        }
        return date;
    }

    // "Day 3" or "Day 3 - Wed 05.11.2025"
    public String dayLabel(int day) {
        LocalDate date = dateOfDay(day);
        return date == null ? "Day " + (day + 1) : "Day " + (day + 1) + " - " + DATE.format(date);
    }

    public String dateLabel(int day) {
        LocalDate date = dateOfDay(day);
        return date == null ? "" : DATE.format(date);
    }

    public LocalTime slotStart(int slot) {
        return firstExamStart.plusMinutes((long) slot * (examMinutes + breakMinutes));
    }

    public LocalTime slotEnd(int slot) {
        return slotStart(slot).plusMinutes(examMinutes);
    }

    // "09:00-11:00"
    public String timeLabel(int slot) {
        return TIME.format(slotStart(slot)) + "-" + TIME.format(slotEnd(slot));
    }

    // "Slot 2 (11:30-13:30)"
    public String slotLabel(int slot) {
        return "Slot " + (slot + 1) + " (" + timeLabel(slot) + ")";
    }

    public String describe(TimeSlot slot) {
        return dayLabel(slot.day()) + ", " + slotLabel(slot.slot());
    }
}
