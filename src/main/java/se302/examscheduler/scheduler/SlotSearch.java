package se302.examscheduler.scheduler;

import java.util.Arrays;
import java.util.Random;

import se302.examscheduler.model.OptimizationGoal;
import se302.examscheduler.model.ScheduleConfig;

/**
 * Assigns a time slot to every course with a constraint-satisfaction search.
 *
 * @author Serkan
 */
final class SlotSearch {

    private final Problem p;
    private final RoomAllocator allocator;
    private final int days;
    private final int slots;
    private final int totalSlots;
    private final OptimizationGoal goal;
    private final Random random; // null = deterministic run
    private final long deadlineNanos;
    private final long nodeLimit;
    private final boolean[] excluded;
    private final int target;

    private final int[] slotOf;        // course -> day * slots + slot, or -1
    private final int[][] slotCourses; // courses placed in every slot
    private final int[] slotSize;
    private final int[] slotSeats;
    private final byte[][] examsOfStudentOnDay;
    private final int[] examsOnDay;

    private int placed;
    private long nodes;
    private boolean aborted;
    private int[] best;
    private int bestPlaced = -1;

    SlotSearch(Problem p, RoomAllocator allocator, boolean[] excluded, int days, int slots,
               OptimizationGoal goal, Random random, long deadlineNanos, long nodeLimit) {
        this.p = p;
        this.allocator = allocator;
        this.excluded = excluded;
        this.days = days;
        this.slots = slots;
        this.totalSlots = days * slots;
        this.goal = goal;
        this.random = random;
        this.deadlineNanos = deadlineNanos;
        this.nodeLimit = nodeLimit;

        int n = p.courseCount();
        int toPlace = 0;
        for (int c = 0; c < n; c++) {
            if (!excluded[c]) {
                toPlace++;
            }
        }
        target = toPlace;
        slotOf = new int[n];
        Arrays.fill(slotOf, -1);
        slotCourses = new int[totalSlots][4];
        slotSize = new int[totalSlots];
        slotSeats = new int[totalSlots];
        examsOfStudentOnDay = new byte[p.studentCount][days];
        examsOnDay = new int[days];
    }

    // returns true when every course got a slot
    boolean run() {
        boolean complete = search();
        if (complete) {
            best = slotOf.clone();
            bestPlaced = placed;
        } else {
            completeGreedily();
        }
        return complete;
    }

    // true when the search stopped because of the node / time limit (so "no solution" is not proven)
    boolean aborted() {
        return aborted;
    }

    // best assignment found
    int[] assignment() {
        return best;
    }

    int placedCount() {
        return bestPlaced;
    }

    private boolean search() {
        if (placed == target) {
            return true;
        }
        nodes++;
        if (nodes > nodeLimit || ((nodes & 63) == 0 && System.nanoTime() > deadlineNanos)) {
            aborted = true;
            remember();
            return false;
        }

        int course = mostConstrainedCourse();
        if (course < 0) {
            remember();
            return false; // some course has no feasible slot left
        }
        int[] candidates = orderedSlots(course);
        for (int slot : candidates) {
            place(course, slot);
            if (search()) {
                return true;
            }
            undo(course, slot);
            if (aborted) {
                return false;
            }
        }
        return false;
    }

    // the unplaced course with the fewest feasible slots, or -1 when one of them has none
    private int mostConstrainedCourse() {
        int chosen = -1;
        int chosenCount = Integer.MAX_VALUE;
        int ties = 0;
        for (int c = 0; c < slotOf.length; c++) {
            if (slotOf[c] >= 0 || excluded[c]) {
                continue;
            }
            int count = 0;
            for (int t = 0; t < totalSlots && count <= chosenCount; t++) {
                if (canPlace(c, t)) {
                    count++;
                }
            }
            if (count == 0) {
                return -1;
            }
            if (count > chosenCount) {
                continue;
            }
            boolean better;
            if (chosen < 0 || count < chosenCount) {
                better = true;
                ties = 1;
            } else if (random != null) {
                ties++;
                better = random.nextInt(ties) == 0; // uniform choice among equally constrained courses
            } else {
                int byDegree = Integer.compare(p.conflicts.degree(c), p.conflicts.degree(chosen));
                better = byDegree > 0 || (byDegree == 0 && p.seatsNeeded[c] > p.seatsNeeded[chosen]);
            }
            if (better) {
                chosen = c;
                chosenCount = count;
            }
        }
        return chosen;
    }

    // feasible slots of a course in the order they should be tried
    private int[] orderedSlots(int course) {
        // All completely empty days are interchangeable: trying the first one is enough.
        int firstEmptyDay = -1;
        for (int d = 0; d < days; d++) {
            if (examsOnDay[d] == 0) {
                firstEmptyDay = d;
                break;
            }
        }
        long[] keyed = new long[totalSlots];
        int count = 0;
        for (int t = 0; t < totalSlots; t++) {
            int day = t / slots;
            if (examsOnDay[day] == 0 && day != firstEmptyDay) {
                continue;
            }
            if (!canPlace(course, t)) {
                continue;
            }
            // A randomised restart shuffles slots that are equally good for the goal.
            long noise = random == null ? 0 : random.nextInt(1 << 10);
            long priority;
            if (goal == OptimizationGoal.MINIMIZE_DAYS) {
                // earliest day first, so that exams pile up at the start of the interval
                priority = ((long) day << 10) | noise;
            } else {
                // emptiest day first, then emptiest slot, so that exams spread over the interval
                priority = ((long) examsOnDay[day] << 30) | ((long) slotSize[t] << 10) | noise;
            }
            keyed[count++] = (priority << 12) | t; // the slot index travels in the low 12 bits
        }
        long[] sorted = Arrays.copyOf(keyed, count);
        Arrays.sort(sorted);
        int[] result = new int[count];
        for (int i = 0; i < count; i++) {
            result[i] = (int) (sorted[i] & 0xFFF);
        }
        return result;
    }

    private boolean canPlace(int course, int t) {
        int slot = t % slots;
        // Same slot (clash) and neighbouring slots (no consecutive exams) for shared students.
        if (conflictsWithSlot(course, t)) {
            return false;
        }
        if (ScheduleConfig.NO_CONSECUTIVE_EXAMS) {
            if (slot > 0 && conflictsWithSlot(course, t - 1)) {
                return false;
            }
            if (slot < slots - 1 && conflictsWithSlot(course, t + 1)) {
                return false;
            }
        }
        // At most MAX_EXAMS_PER_DAY exams per student per day.
        int day = t / slots;
        for (int student : p.courseStudents[course]) {
            if (examsOfStudentOnDay[student][day] >= ScheduleConfig.MAX_EXAMS_PER_DAY) {
                return false;
            }
        }
        // Classrooms.
        if (!allocator.mayFit(slotSize[t] + 1, slotSeats[t] + p.seatsNeeded[course])) {
            return false;
        }
        if (slotSize[t] == 0) {
            return true; // alone in the slot: mayFit already proved there are enough seats
        }
        int[] seats = new int[slotSize[t] + 1];
        for (int i = 0; i < slotSize[t]; i++) {
            seats[i] = p.seatsNeeded[slotCourses[t][i]];
        }
        seats[slotSize[t]] = p.seatsNeeded[course];
        return allocator.pack(seats) != null;
    }

    private boolean conflictsWithSlot(int course, int t) {
        int[] others = slotCourses[t];
        for (int i = 0; i < slotSize[t]; i++) {
            if (p.conflicts.conflicts(course, others[i])) {
                return true;
            }
        }
        return false;
    }

    private void place(int course, int t) {
        slotOf[course] = t;
        if (slotSize[t] == slotCourses[t].length) {
            slotCourses[t] = Arrays.copyOf(slotCourses[t], slotSize[t] * 2);
        }
        slotCourses[t][slotSize[t]++] = course;
        slotSeats[t] += p.seatsNeeded[course];
        int day = t / slots;
        for (int student : p.courseStudents[course]) {
            examsOfStudentOnDay[student][day]++;
        }
        examsOnDay[day]++;
        placed++;
    }

    private void undo(int course, int t) {
        slotOf[course] = -1;
        slotSize[t]--; // placements are undone in reverse order, so the course is the last one
        slotSeats[t] -= p.seatsNeeded[course];
        int day = t / slots;
        for (int student : p.courseStudents[course]) {
            examsOfStudentOnDay[student][day]--;
        }
        examsOnDay[day]--;
        placed--;
    }

    private void remember() {
        if (placed > bestPlaced) {
            bestPlaced = placed;
            best = slotOf.clone();
        }
    }

    // after a failed search
    private void completeGreedily() {
        remember();
        int[] snapshot = best.clone();
        // A failed search has undone all of its placements, so the state is empty here.
        for (int c = 0; c < snapshot.length; c++) {
            if (snapshot[c] >= 0) {
                place(c, snapshot[c]);
            }
        }
        Integer[] rest = new Integer[slotOf.length];
        for (int c = 0; c < rest.length; c++) {
            rest[c] = c;
        }
        Arrays.sort(rest, (a, b) -> Integer.compare(p.seatsNeeded[b], p.seatsNeeded[a]));
        for (int c : rest) {
            if (slotOf[c] >= 0 || excluded[c]) {
                continue;
            }
            int[] candidates = orderedSlots(c);
            if (candidates.length > 0) {
                place(c, candidates[0]);
            }
        }
        best = slotOf.clone();
        bestPlaced = placed;
    }
}
