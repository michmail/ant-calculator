import java.util.Arrays;
import ru.antlegion.helper.ai.TetraPlanner;
import ru.antlegion.helper.core.TetraCore;

/** Regression checks for the live-game Tetramino planner. */
public final class TetraPlannerTest {
    private static int ok, bad;

    private static void check(boolean value, String name) {
        if (value) ok++;
        else {
            bad++;
            System.out.println("FAIL: " + name);
        }
    }

    public static void main(String[] args) {
        // Completing a row must beat a placement that leaves the row unfinished.
        int[] board = new int[81];
        Arrays.fill(board, 0, 8, 1);
        TetraPlanner.Move clear = TetraPlanner.best(board,
            new int[][][] { new int[][] { {0, 0} } }, false);
        check(clear != null && clear.r == 0 && clear.c == 8,
            "choose immediate row clear");

        // All three current pieces should be considered; the planner must return a legal first move.
        int[] empty = new int[81];
        int[][][] hand = {
            { {0, 0}, {0, 1} },
            { {0, 0}, {1, 0} },
            { {0, 0}, {0, 1}, {1, 0} }
        };
        TetraPlanner.Move sequence = TetraPlanner.best(empty, hand, false);
        check(sequence != null && sequence.slot >= 0 && sequence.slot < 3,
            "plan current three-piece hand");
        if (sequence != null) {
            check(TetraCore.canPlace(empty, sequence.shape, sequence.r, sequence.c),
                "first move is legal");
        }

        // Rotation remains opt-in: the same vertical-only gap is impossible without rotation.
        int[] almostFull = new int[81];
        Arrays.fill(almostFull, 1);
        almostFull[0] = 0;
        almostFull[9] = 0;
        int[][] horizontal = { {0, 0}, {0, 1} };
        check(TetraPlanner.best(almostFull, new int[][][] {horizontal}, false) == null,
            "rotation disabled");
        TetraPlanner.Move rotated = TetraPlanner.best(almostFull,
            new int[][][] {horizontal}, true);
        check(rotated != null && rotated.rot == 1,
            "rotation enabled");

        int[] full = new int[81];
        Arrays.fill(full, 1);
        check(TetraPlanner.best(full, new int[][][] { { {0, 0} } }, false) == null,
            "no legal placement returns null");

        System.out.println("TetraPlannerTest ok=" + ok + " bad=" + bad);
        if (bad > 0) System.exit(1);
    }
}