import java.util.Arrays;
import java.util.Random;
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

        // Deterministic stress checks across the 64-bit mask boundary and dense boards.
        Random random = new Random(731942L);
        int[][][] shapes = {
            { {0, 0} },
            { {0, 0}, {0, 1} },
            { {0, 0}, {1, 0} },
            { {0, 0}, {0, 1}, {1, 0} },
            { {0, 0}, {0, 1}, {0, 2}, {1, 1} },
            { {0, 0}, {1, 0}, {2, 0}, {3, 0}, {3, 1} }
        };
        for (int sample = 0; sample < 12; sample++) {
            int[] state = new int[81];
            for (int i = 0; i < state.length; i++) state[i] = random.nextFloat() < .43f ? 1 : 0;
            int[] before = state.clone();
            int[][][] tray = { shapes[random.nextInt(shapes.length)], shapes[random.nextInt(shapes.length)], shapes[random.nextInt(shapes.length)] };
            TetraPlanner.Move candidate = TetraPlanner.best(state, tray, false);
            check(Arrays.equals(state, before), "planner leaves board unchanged " + sample);
            if (candidate != null) check(TetraCore.canPlace(state, candidate.shape, candidate.r, candidate.c),
                "random position is legal " + sample);
        }

        System.out.println("TetraPlannerTest ok=" + ok + " bad=" + bad);
        if (bad > 0) System.exit(1);
    }
}