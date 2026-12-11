package se302.examscheduler.model;

/**
 * One exam slot of the interval.
 *
 * @author Pelin
 */
public record TimeSlot(int day, int slot) implements Comparable<TimeSlot> {

    public TimeSlot {
        if (day < 0 || slot < 0) {
            throw new IllegalArgumentException("Day and slot must not be negative.");
        }
    }

    // true when the other slot is directly before or after this one on the same day
    public boolean isConsecutiveTo(TimeSlot other) {
        return day == other.day && Math.abs(slot - other.slot) == 1;
    }

    @Override
    public int compareTo(TimeSlot other) {
        int byDay = Integer.compare(day, other.day);
        return byDay != 0 ? byDay : Integer.compare(slot, other.slot);
    }

    @Override
    public String toString() {
        return "Day " + (day + 1) + " / Slot " + (slot + 1);
    }
}
