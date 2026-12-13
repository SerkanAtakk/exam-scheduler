package se302.examscheduler.scheduler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import se302.examscheduler.model.DataRepository;
import se302.examscheduler.model.Exam;
import se302.examscheduler.model.OptimizationGoal;
import se302.examscheduler.model.RoomAssignment;
import se302.examscheduler.model.RoomPolicy;
import se302.examscheduler.model.Schedule;
import se302.examscheduler.model.ScheduleConfig;
import se302.examscheduler.model.TimeSlot;

/**
 * Entry point of the scheduling engine.
 *
 * @author Serkan
 */
public final class ExamScheduler {

    // default time budget of the main search, in milliseconds
    public static final long DEFAULT_TIME_LIMIT_MS = 3_000;

    private static final long PROBE_TIME_LIMIT_MS = 300;

    public SchedulingResult schedule(DataRepository data, ScheduleConfig config) {
        return schedule(data, config, DEFAULT_TIME_LIMIT_MS);
    }

    public SchedulingResult schedule(DataRepository data, ScheduleConfig config, long timeLimitMs) {
        long started = System.nanoTime();
        List<String> messages = new ArrayList<>();
        ScheduleConfig cfg = config.copy();

        if (data.courses().isEmpty() || data.classrooms().isEmpty()) {
            messages.add(data.courses().isEmpty()
                    ? "There are no courses. Import the attendance lists first."
                    : "There are no classrooms. Import the classroom file first.");
            List<String> all = data.courses().stream().map(c -> c.code()).toList();
            return new SchedulingResult(new Schedule(cfg, List.of()), all, messages, true, null, null, millisSince(started));
        }

        Problem p = new Problem(data);
        RoomAllocator allocator = new RoomAllocator(p.rooms);
        int n = p.courseCount();

        // Courses that can never be scheduled, whatever the interval is.
        boolean[] excluded = new boolean[n];
        List<String> tooLarge = new ArrayList<>();
        for (int c = 0; c < n; c++) {
            if (p.seatsNeeded[c] > p.totalSeats) {
                excluded[c] = true;
                tooLarge.add(p.courseCodes[c] + " (" + p.seatsNeeded[c] + " students)");
            }
        }
        if (!tooLarge.isEmpty()) {
            messages.add("These courses have more students than all classrooms together (" + p.totalSeats
                    + " seats) and can never be scheduled: " + String.join(", ", tooLarge)
                    + ". Add classrooms or increase capacities.");
        }

        int minDays = lowerBoundDays(p, cfg.slotsPerDay());
        boolean impossible = minDays > cfg.days();
        // When the interval is provably too short a brief search is enough to get a partial schedule.
        Attempt attempt = attempt(p, allocator, excluded, cfg.days(), cfg.slotsPerDay(), cfg.goal(),
                impossible ? Math.min(timeLimitMs, PROBE_TIME_LIMIT_MS) : timeLimitMs);

        if (attempt.complete) {
            int[] slotOf = attempt.slotOf;
            if (cfg.goal() == OptimizationGoal.MINIMIZE_DAYS) {
                slotOf = squeezeDays(p, allocator, excluded, slotOf, cfg, minDays, messages);
            } else if (cfg.goal() == OptimizationGoal.CROWDED_FIRST || cfg.goal() == OptimizationGoal.CROWDED_LAST) {
                slotOf = orderDaysByCrowd(p, slotOf, cfg, cfg.goal() == OptimizationGoal.CROWDED_FIRST);
            }
            Schedule schedule = buildSchedule(p, allocator, slotOf, cfg);
            List<String> unscheduled = codesOf(p, slotOf);
            if (tooLarge.isEmpty()) {
                messages.add(0, "All " + n + " exams are scheduled in " + schedule.daysUsed() + " of "
                        + cfg.days() + " day(s) using " + schedule.usedRooms().size() + " classroom(s).");
            } else {
                messages.add(0, (n - unscheduled.size()) + " of " + n + " exams are scheduled; "
                        + unscheduled.size() + " course(s) do not fit into the classrooms.");
            }
            return new SchedulingResult(schedule, unscheduled, messages, false, null, null, millisSince(started));
        }

        // ---- no complete schedule: explain and suggest a larger interval
        Schedule partial = buildSchedule(p, allocator, attempt.slotOf, cfg);
        List<String> unscheduled = codesOf(p, attempt.slotOf);
        int schedulable = n - tooLarge.size();
        boolean proven = attempt.proven || impossible;
        messages.add(0, (proven ? "There is no solution: " : "No solution was found: ")
                + "only " + (n - unscheduled.size()) + " of " + n + " exams fit into " + cfg.days() + " day(s) x "
                + cfg.slotsPerDay() + " slot(s) without breaking the student constraints.");
        if (impossible) {
            messages.add(explainLowerBound(p, cfg.slotsPerDay(), minDays));
        }

        Integer suggestedDays = null;
        Integer suggestedSlots = null;
        if (schedulable > 0) {
            suggestedDays = smallestFeasibleDays(p, allocator, excluded, cfg, Math.max(minDays, cfg.days() + 1));
            suggestedSlots = smallestFeasibleSlots(p, allocator, excluded, cfg);
            if (suggestedDays != null) {
                messages.add("With " + suggestedDays + " days (and " + cfg.slotsPerDay()
                        + " slots per day) all schedulable exams fit.");
            }
            if (suggestedSlots != null) {
                messages.add("With " + suggestedSlots + " slots per day (and " + cfg.days()
                        + " days) all schedulable exams fit.");
            }
            if (suggestedDays == null && suggestedSlots == null) {
                messages.add("Extending the interval up to " + ScheduleConfig.MAX_DAYS + " days does not help. "
                        + "Check the attendance lists and the classroom capacities.");
            }
        }
        return new SchedulingResult(partial, unscheduled, messages, proven, suggestedDays, suggestedSlots,
                millisSince(started));
    }

    private static final class Attempt {
        final int[] slotOf;
        final boolean complete;
        final boolean proven; // only meaningful when not complete
        final int placed;

        Attempt(int[] slotOf, boolean complete, boolean proven, int placed) {
            this.slotOf = slotOf;
            this.complete = complete;
            this.proven = proven;
            this.placed = placed;
        }
    }

    private Attempt attempt(Problem p, RoomAllocator allocator, boolean[] excluded, int days, int slots,
                            OptimizationGoal goal, long budgetMs) {
        long deadline = System.nanoTime() + budgetMs * 1_000_000L;
        long nodeLimit = 20_000L + 100L * p.courseCount();

        SlotSearch first = new SlotSearch(p, allocator, excluded, days, slots, goal, null, deadline, nodeLimit);
        if (first.run()) {
            return new Attempt(first.assignment(), true, false, first.placedCount());
        }
        if (!first.aborted()) {
            return new Attempt(first.assignment(), false, true, first.placedCount()); // search space exhausted
        }
        Attempt best = new Attempt(first.assignment(), false, false, first.placedCount());
        for (long seed = 1; System.nanoTime() < deadline; seed++) {
            SlotSearch restart = new SlotSearch(p, allocator, excluded, days, slots, goal,
                    new Random(seed), deadline, nodeLimit / 4);
            if (restart.run()) {
                return new Attempt(restart.assignment(), true, false, restart.placedCount());
            }
            if (!restart.aborted()) {
                return new Attempt(best.placed >= restart.placedCount() ? best.slotOf : restart.assignment(),
                        false, true, Math.max(best.placed, restart.placedCount()));
            }
            if (restart.placedCount() > best.placed) {
                best = new Attempt(restart.assignment(), false, false, restart.placedCount());
            }
        }
        return best;
    }

    // a student can sit at most this many exams a day
    private static int examsPerDayLimit(int slotsPerDay) {
        int withBreaks = ScheduleConfig.NO_CONSECUTIVE_EXAMS ? (slotsPerDay + 1) / 2 : slotsPerDay;
        return Math.min(ScheduleConfig.MAX_EXAMS_PER_DAY, withBreaks);
    }

    // courses that pairwise share students need different, non-consecutive slots
    private static int cliqueExamsPerDay(int slotsPerDay) {
        return ScheduleConfig.NO_CONSECUTIVE_EXAMS ? (slotsPerDay + 1) / 2 : slotsPerDay;
    }

    private static int daysForBusiestStudent(Problem p, int slotsPerDay) {
        int perDay = examsPerDayLimit(slotsPerDay);
        return (p.maxCoursesOfAStudent() + perDay - 1) / perDay;
    }

    private static int daysForClique(Problem p, int slotsPerDay) {
        int perDay = cliqueExamsPerDay(slotsPerDay);
        return (p.cliqueSize + perDay - 1) / perDay;
    }

    // no schedule can be shorter than this
    static int lowerBoundDays(Problem p, int slotsPerDay) {
        return Math.max(1, Math.max(daysForBusiestStudent(p, slotsPerDay), daysForClique(p, slotsPerDay)));
    }

    private static String explainLowerBound(Problem p, int slotsPerDay, int minDays) {
        if (daysForClique(p, slotsPerDay) >= daysForBusiestStudent(p, slotsPerDay)) {
            return "Reason: " + p.cliqueSize + " courses share students with each other pairwise, so each of them "
                    + "needs its own slot with a free slot in between. A day of " + slotsPerDay + " slot(s) has room for only "
                    + cliqueExamsPerDay(slotsPerDay) + " such exam(s), so at least " + minDays + " days are needed.";
        }
        return "Reason: a student is registered to " + p.maxCoursesOfAStudent() + " courses. With at most "
                + examsPerDayLimit(slotsPerDay) + " exam(s) per student per day at least " + minDays
                + " days are needed.";
    }

    // smallest number of days >= from for which a quick search finds a schedule, or null
    private Integer smallestFeasibleDays(Problem p, RoomAllocator allocator, boolean[] excluded,
                                         ScheduleConfig cfg, int from) {
        if (from > ScheduleConfig.MAX_DAYS) {
            return null;
        }
        // Gallop upwards (from, from+1, from+3, from+7, ...) and then bisect.
        int low = from - 1; // largest value known (or assumed) to fail
        int high = -1;
        int step = 1;
        int candidate = from;
        while (true) {
            if (probe(p, allocator, excluded, candidate, cfg.slotsPerDay())) {
                high = candidate;
                break;
            }
            low = candidate;
            if (candidate == ScheduleConfig.MAX_DAYS) {
                return null;
            }
            candidate = Math.min(ScheduleConfig.MAX_DAYS, candidate + step);
            step *= 2;
        }
        while (high - low > 1) {
            int mid = (low + high) / 2;
            if (probe(p, allocator, excluded, mid, cfg.slotsPerDay())) {
                high = mid;
            } else {
                low = mid;
            }
        }
        return high;
    }

    private Integer smallestFeasibleSlots(Problem p, RoomAllocator allocator, boolean[] excluded, ScheduleConfig cfg) {
        for (int slots = cfg.slotsPerDay() + 1; slots <= ScheduleConfig.MAX_SLOTS_PER_DAY; slots++) {
            if (lowerBoundDays(p, slots) > cfg.days()) {
                continue;
            }
            if (probe(p, allocator, excluded, cfg.days(), slots)) {
                return slots;
            }
        }
        return null;
    }

    private boolean probe(Problem p, RoomAllocator allocator, boolean[] excluded, int days, int slots) {
        return attempt(p, allocator, excluded, days, slots, OptimizationGoal.BALANCED, PROBE_TIME_LIMIT_MS).complete;
    }

    // mINIMIZE_DAYS
    private int[] squeezeDays(Problem p, RoomAllocator allocator, boolean[] excluded, int[] slotOf,
                              ScheduleConfig cfg, int minDays, List<String> messages) {
        int slots = cfg.slotsPerDay();
        int[] best = compactDays(slotOf, cfg.days(), slots);
        int used = daysUsed(best, slots);
        while (used > minDays) {
            Attempt shorter = attempt(p, allocator, excluded, used - 1, slots, OptimizationGoal.MINIMIZE_DAYS,
                    PROBE_TIME_LIMIT_MS);
            if (!shorter.complete) {
                break;
            }
            best = compactDays(shorter.slotOf, used - 1, slots);
            used = daysUsed(best, slots);
        }
        if (used < cfg.days()) {
            messages.add("The exams need only " + used + " day(s); the last " + (cfg.days() - used) + " day(s) stay free.");
        }
        return best;
    }

    // moves the days that contain exams to the front, keeping their order
    private static int[] compactDays(int[] slotOf, int days, int slots) {
        boolean[] used = new boolean[days];
        for (int t : slotOf) {
            if (t >= 0) {
                used[t / slots] = true;
            }
        }
        int[] newDay = new int[days];
        int next = 0;
        for (int d = 0; d < days; d++) {
            if (used[d]) {
                newDay[d] = next++;
            }
        }
        return remapDays(slotOf, newDay, slots);
    }

    // cROWDED_FIRST / CROWDED_LAST
    private static int[] orderDaysByCrowd(Problem p, int[] slotOf, ScheduleConfig cfg, boolean crowdedFirst) {
        int days = cfg.days();
        int slots = cfg.slotsPerDay();
        long[] load = new long[days];
        for (int c = 0; c < slotOf.length; c++) {
            if (slotOf[c] >= 0) {
                load[slotOf[c] / slots] += p.courseStudents[c].length;
            }
        }
        Integer[] order = new Integer[days];
        for (int d = 0; d < days; d++) {
            order[d] = d;
        }
        Arrays.sort(order, (a, b) -> {
            boolean emptyA = load[a] == 0;
            boolean emptyB = load[b] == 0;
            if (emptyA != emptyB) {
                return emptyA ? 1 : -1; // free days always go to the end of the interval
            }
            int byLoad = Long.compare(load[a], load[b]);
            if (byLoad != 0) {
                return crowdedFirst ? -byLoad : byLoad;
            }
            return Integer.compare(a, b);
        });
        int[] newDay = new int[days];
        for (int position = 0; position < days; position++) {
            newDay[order[position]] = position;
        }
        return remapDays(slotOf, newDay, slots);
    }

    private static int[] remapDays(int[] slotOf, int[] newDay, int slots) {
        int[] result = new int[slotOf.length];
        for (int c = 0; c < slotOf.length; c++) {
            result[c] = slotOf[c] < 0 ? -1 : newDay[slotOf[c] / slots] * slots + slotOf[c] % slots;
        }
        return result;
    }

    private static int daysUsed(int[] slotOf, int slots) {
        int last = -1;
        for (int t : slotOf) {
            if (t >= 0) {
                last = Math.max(last, t / slots);
            }
        }
        return last + 1;
    }

    private Schedule buildSchedule(Problem p, RoomAllocator allocator, int[] slotOf, ScheduleConfig cfg) {
        int slots = cfg.slotsPerDay();
        int totalSlots = cfg.totalSlots();
        List<List<Integer>> coursesAt = new ArrayList<>();
        for (int t = 0; t < totalSlots; t++) {
            coursesAt.add(new ArrayList<>());
        }
        for (int c = 0; c < slotOf.length; c++) {
            if (slotOf[c] >= 0) {
                coursesAt.get(slotOf[c]).add(c);
            }
        }
        int[] usage = new int[p.rooms.length];
        boolean balanced = cfg.roomPolicy() == RoomPolicy.BALANCED_USAGE;
        List<Exam> exams = new ArrayList<>();

        for (int t = 0; t < totalSlots; t++) {
            List<Integer> courses = coursesAt.get(t);
            if (courses.isEmpty()) {
                continue;
            }
            int[] seats = courses.stream().mapToInt(c -> p.seatsNeeded[c]).toArray();
            int[][] rooms = balanced ? allocator.pack(seats, usage) : null;
            if (rooms == null) {
                rooms = allocator.pack(seats); // the packing the search has verified
            }
            TimeSlot slot = new TimeSlot(t / slots, t % slots);
            for (int i = 0; i < courses.size(); i++) {
                int course = courses.get(i);
                String[] students = p.courseStudentIds[course];
                int[] perRoom = allocator.seatsPerRoom(students.length, rooms[i]);
                List<RoomAssignment> assignments = new ArrayList<>();
                int from = 0;
                for (int r = 0; r < rooms[i].length; r++) {
                    List<String> seated = Arrays.asList(students).subList(from, from + perRoom[r]);
                    assignments.add(new RoomAssignment(p.rooms[rooms[i][r]], seated));
                    from += perRoom[r];
                    usage[rooms[i][r]]++;
                }
                assignments.sort((a, b) -> a.room().name().compareTo(b.room().name()));
                exams.add(new Exam(p.courseCodes[course], slot, assignments));
            }
        }
        return new Schedule(cfg, exams);
    }

    private static List<String> codesOf(Problem p, int[] slotOf) {
        List<String> codes = new ArrayList<>();
        for (int c = 0; c < slotOf.length; c++) {
            if (slotOf[c] < 0) {
                codes.add(p.courseCodes[c]);
            }
        }
        return codes;
    }

    private static long millisSince(long startedNanos) {
        return (System.nanoTime() - startedNanos) / 1_000_000L;
    }
}
