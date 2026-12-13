package se302.examscheduler.scheduler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import se302.examscheduler.model.Classroom;

/**
 * Decides which classrooms the exams of one time slot use.
 *
 * @author Serkan
 */
final class RoomAllocator {

    private final int[] capacity; // sorted ascending
    private final int totalSeats;

    RoomAllocator(Classroom[] roomsSortedByCapacity) {
        capacity = new int[roomsSortedByCapacity.length];
        int sum = 0;
        for (int i = 0; i < capacity.length; i++) {
            capacity[i] = roomsSortedByCapacity[i].capacity();
            sum += capacity[i];
        }
        totalSeats = sum;
    }

    int roomCount() {
        return capacity.length;
    }

    // cheap necessary condition, used before the exact packing
    boolean mayFit(int examCount, int seats) {
        return examCount <= capacity.length && seats <= totalSeats;
    }

    // packs the exams of one slot using as few classrooms as possible
    int[][] pack(int[] seats) {
        return pack(seats, null);
    }

    // same as pack(int[]), but when usage is given the least used classroom that fits is preferred (BALANCED_USAGE)
    int[][] pack(int[] seats, int[] usage) {
        if (seats.length > capacity.length) {
            return null;
        }
        Integer[] order = new Integer[seats.length];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        Arrays.sort(order, (a, b) -> Integer.compare(seats[b], seats[a]));

        boolean[] taken = new boolean[capacity.length];
        int[][] result = new int[seats.length][];
        for (int exam : order) {
            int[] rooms = allocate(seats[exam], taken, usage);
            if (rooms == null) {
                return null;
            }
            result[exam] = rooms;
        }
        return result;
    }

    private int[] allocate(int need, boolean[] taken, int[] usage) {
        int single = pickSingle(need, taken, usage);
        if (single >= 0) {
            taken[single] = true;
            return new int[] {single};
        }
        // Split: take the largest free classrooms until every student has a seat.
        List<Integer> chosen = new ArrayList<>();
        int remaining = need;
        for (int r = capacity.length - 1; r >= 0 && remaining > 0; r--) {
            if (!taken[r]) {
                chosen.add(r);
                taken[r] = true;
                remaining -= capacity[r];
            }
        }
        if (remaining > 0) {
            chosen.forEach(r -> taken[r] = false);
            return null;
        }
        // The last classroom may be bigger than necessary: swap it for the smallest one that is enough.
        int last = chosen.remove(chosen.size() - 1);
        taken[last] = false;
        int stillNeeded = remaining + capacity[last];
        int replacement = pickSingle(stillNeeded, taken, usage);
        taken[replacement] = true;
        chosen.add(replacement);
        return chosen.stream().mapToInt(Integer::intValue).toArray();
    }

    // smallest (or least used) free classroom with at least need seats, or -1
    private int pickSingle(int need, boolean[] taken, int[] usage) {
        int best = -1;
        for (int r = 0; r < capacity.length; r++) {
            if (taken[r] || capacity[r] < need) {
                continue;
            }
            if (usage == null) {
                return r; // capacities are sorted: the first hit is the best fit
            }
            if (best < 0 || usage[r] < usage[best]) {
                best = r;
            }
        }
        return best;
    }

    // splits the students over the chosen classrooms proportionally to capacity
    int[] seatsPerRoom(int students, int[] rooms) {
        int[] seats = new int[rooms.length];
        if (rooms.length == 1) {
            seats[0] = students;
            return seats;
        }
        long total = 0;
        for (int r : rooms) {
            total += capacity[r];
        }
        int assigned = 0;
        for (int i = 0; i < rooms.length; i++) {
            seats[i] = (int) Math.min(capacity[rooms[i]], (long) students * capacity[rooms[i]] / total);
            assigned += seats[i];
        }
        for (int i = 0; assigned < students; i = (i + 1) % rooms.length) {
            if (seats[i] < capacity[rooms[i]]) {
                seats[i]++;
                assigned++;
            }
        }
        return seats;
    }
}
