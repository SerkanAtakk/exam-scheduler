package se302.examscheduler.scheduler;

/**
 * The conflict graph of the courses.
 *
 * @author Serkan
 */
final class ConflictGraph {

    private final boolean[][] conflict;
    private final int[] degree;

    ConflictGraph(int[][] courseStudents, int studentCount) {
        int n = courseStudents.length;
        conflict = new boolean[n][n];
        degree = new int[n];

        // Invert the attendance lists: courses of every student.
        int[] perStudent = new int[studentCount];
        for (int[] students : courseStudents) {
            for (int s : students) {
                perStudent[s]++;
            }
        }
        int[][] coursesOf = new int[studentCount][];
        for (int s = 0; s < studentCount; s++) {
            coursesOf[s] = new int[perStudent[s]];
        }
        int[] fill = new int[studentCount];
        for (int c = 0; c < n; c++) {
            for (int s : courseStudents[c]) {
                coursesOf[s][fill[s]++] = c;
            }
        }
        for (int[] courses : coursesOf) {
            for (int i = 0; i < courses.length; i++) {
                for (int j = i + 1; j < courses.length; j++) {
                    int a = courses[i];
                    int b = courses[j];
                    if (!conflict[a][b]) {
                        conflict[a][b] = true;
                        conflict[b][a] = true;
                        degree[a]++;
                        degree[b]++;
                    }
                }
            }
        }
    }

    boolean conflicts(int a, int b) {
        return conflict[a][b];
    }

    // number of courses that share at least one student with this course
    int degree(int course) {
        return degree[course];
    }

    // size of a large clique
    int largeCliqueSize() {
        int n = degree.length;
        if (n == 0) {
            return 0;
        }
        Integer[] byDegree = new Integer[n];
        for (int i = 0; i < n; i++) {
            byDegree[i] = i;
        }
        java.util.Arrays.sort(byDegree, (a, b) -> Integer.compare(degree[b], degree[a]));
        int best = 1;
        int starts = Math.min(n, 12);
        int[] clique = new int[n];
        for (int start = 0; start < starts; start++) {
            int size = 0;
            clique[size++] = byDegree[start];
            for (int candidate : byDegree) {
                boolean joins = candidate != clique[0];
                for (int i = 0; i < size && joins; i++) {
                    joins = conflict[candidate][clique[i]];
                }
                if (joins) {
                    clique[size++] = candidate;
                }
            }
            best = Math.max(best, size);
        }
        return best;
    }
}
