package ru.antlegion.helper.ai;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import ru.antlegion.helper.core.TetraCore;

/**
 * Локальный планировщик «Тетрамино».
 * Ищет последовательность ходов для всех фигур из текущего лотка, а не только лучший одиночный ход.
 * Размещения фигур и линии поля заранее переводятся в две 64-битные маски.
 */
public final class TetraPlanner {
    private static final int BEAM_WIDTH = 192;
    private static final int CLEAR_WEIGHT = 120;
    private static final long[][][] PLACES = places();
    private static final long[][] LINES = lines();

    public static final class Geometry {
        public float boardX, boardY, boardSide;
        public final float[] slotX = new float[3], slotY = new float[3];
        public float liftY;
        public boolean rotate = false;
        public float cell() { return boardSide / TetraCore.SIZE; }
    }

    public static final class Move {
        public final int slot, r, c, total;
        public final int rot;
        public final int[][] shape;

        Move(int slot, int r, int c, int total, int[][] shape, int rot) {
            this.slot = slot;
            this.r = r;
            this.c = c;
            this.total = total;
            this.shape = shape;
            this.rot = rot;
        }
    }

    private TetraPlanner() {}

    /** Поиск с просмотром последовательностей до трёх фигур. */
    public static Move best(int[] board, int[][][] pieces, boolean rotate) {
        if (board == null || board.length != TetraCore.SIZE * TetraCore.SIZE
            || pieces == null || pieces.length == 0 || pieces.length > 63) return null;

        long lo = 0L, hi = 0L;
        for (int i = 0; i < board.length; i++) {
            if (board[i] == 0) continue;
            if (i < 64) lo |= 1L << i;
            else hi |= 1L << (i - 64);
        }

        @SuppressWarnings("unchecked")
        List<Placement>[] options = new List[pieces.length];
        for (int slot = 0; slot < pieces.length; slot++) {
            options[slot] = buildPlacements(pieces[slot], rotate);
        }

        ArrayList<SearchNode> beam = new ArrayList<SearchNode>();
        beam.add(new SearchNode(lo, hi, 0L, null, 0, 0));
        SearchNode best = null;

        for (int depth = 0; depth < pieces.length; depth++) {
            ArrayList<SearchNode> next = new ArrayList<SearchNode>();
            for (SearchNode node : beam) {
                for (int slot = 0; slot < pieces.length; slot++) {
                    long bit = 1L << slot;
                    if ((node.used & bit) != 0L || options[slot].isEmpty()) continue;
                    for (Placement p : options[slot]) {
                        if ((node.lo & p.lo) != 0L || (node.hi & p.hi) != 0L) continue;

                        long placedLo = node.lo | p.lo;
                        long placedHi = node.hi | p.hi;
                        Cleared cleared = clear(placedLo, placedHi);
                        int cumulative = node.cleared + cleared.points;
                        long used = node.used | bit;
                        int score = cumulative * CLEAR_WEIGHT
                            + evaluate(cleared.lo, cleared.hi)
                            + futurePotential(cleared.lo, cleared.hi, used, options);

                        Move first = node.first;
                        if (first == null) {
                            first = new Move(slot, p.r, p.c, score, p.shape, p.rot);
                        }
                        SearchNode candidate = new SearchNode(cleared.lo, cleared.hi, used, first, cumulative, score);
                        next.add(candidate);

                        if (best == null || usedCount(used) > usedCount(best.used)
                            || (usedCount(used) == usedCount(best.used) && score > best.score)) {
                            best = candidate;
                        }
                    }
                }
            }

            if (next.isEmpty()) break;
            Collections.sort(next, new Comparator<SearchNode>() {
                @Override public int compare(SearchNode a, SearchNode b) {
                    return a.score == b.score ? 0 : (a.score > b.score ? -1 : 1);
                }
            });

            beam.clear();
            Set<StateKey> seen = new HashSet<StateKey>();
            for (SearchNode node : next) {
                if (seen.add(new StateKey(node.lo, node.hi, node.used))) {
                    beam.add(node);
                    if (beam.size() == BEAM_WIDTH) break;
                }
            }
            if (beam.isEmpty()) break;
        }
        if (best == null || best.first == null) return null;
        Move first = best.first;
        return new Move(first.slot, first.r, first.c, best.score, first.shape, first.rot);
    }

    private static final class SearchNode {
        final long lo, hi, used;
        final Move first;
        final int cleared, score;
        SearchNode(long lo, long hi, long used, Move first, int cleared, int score) {
            this.lo = lo; this.hi = hi; this.used = used;
            this.first = first; this.cleared = cleared; this.score = score;
        }
    }

    private static final class StateKey {
        final long lo, hi, used;
        StateKey(long lo, long hi, long used) { this.lo = lo; this.hi = hi; this.used = used; }
        @Override public int hashCode() {
            long x = lo * 0x9E3779B97F4A7C15L ^ Long.rotateLeft(hi, 23) ^ Long.rotateLeft(used, 41);
            return (int) (x ^ (x >>> 32));
        }
        @Override public boolean equals(Object other) {
            if (!(other instanceof StateKey)) return false;
            StateKey k = (StateKey) other;
            return lo == k.lo && hi == k.hi && used == k.used;
        }
    }

    private static final class Placement {
        final long lo, hi;
        final int r, c, rot;
        final int[][] shape;
        Placement(long lo, long hi, int r, int c, int rot, int[][] shape) {
            this.lo = lo; this.hi = hi; this.r = r; this.c = c; this.rot = rot; this.shape = shape;
        }
    }

    private static final class Cleared {
        final long lo, hi;
        final int points;
        Cleared(long lo, long hi, int points) { this.lo = lo; this.hi = hi; this.points = points; }
    }

    private static List<Placement> buildPlacements(int[][] source, boolean rotate) {
        if (source == null || source.length == 0) return Collections.emptyList();
        List<int[][]> variants = rotate ? TetraCore.variants(source)
            : Collections.singletonList(TetraCore.normalize(source));
        ArrayList<Placement> out = new ArrayList<Placement>();
        int[][] current = TetraCore.normalize(source);
        for (int[][] shape : variants) {
            int turns = rotationsTo(current, shape);
            int h = TetraCore.height(shape), w = TetraCore.width(shape);
            for (int r = 0; r <= TetraCore.SIZE - h; r++) {
                for (int c = 0; c <= TetraCore.SIZE - w; c++) {
                    long lo = 0L, hi = 0L;
                    for (int[] cell : shape) {
                        int index = (r + cell[0]) * TetraCore.SIZE + c + cell[1];
                        if (index < 64) lo |= 1L << index;
                        else hi |= 1L << (index - 64);
                    }
                    out.add(new Placement(lo, hi, r, c, turns, shape));
                }
            }
        }
        return out;
    }

    private static int usedCount(long used) {
        return Long.bitCount(used);
    }

    /** Строки, столбцы и квадраты 3×3; пересекающиеся линии очищаются одним действием. */
    private static long[][] lines() {
        long[][] out = new long[27][2];
        int n = 0;
        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) addCell(out[n], r * 9 + c);
            n++;
        }
        for (int c = 0; c < 9; c++) {
            for (int r = 0; r < 9; r++) addCell(out[n], r * 9 + c);
            n++;
        }
        for (int br = 0; br < 9; br += 3) {
            for (int bc = 0; bc < 9; bc += 3) {
                for (int r = br; r < br + 3; r++)
                    for (int c = bc; c < bc + 3; c++) addCell(out[n], r * 9 + c);
                n++;
            }
        }
        return out;
    }

    private static void addCell(long[] mask, int index) {
        if (index < 64) mask[0] |= 1L << index;
        else mask[1] |= 1L << (index - 64);
    }

    private static Cleared clear(long lo, long hi) {
        long clearLo = 0L, clearHi = 0L;
        int count = 0;
        for (long[] line : LINES) {
            if ((lo & line[0]) == line[0] && (hi & line[1]) == line[1]) {
                clearLo |= line[0];
                clearHi |= line[1];
                count++;
            }
        }
        return count == 0 ? new Cleared(lo, hi, 0)
            : new Cleared(lo & ~clearLo, hi & ~clearHi, count * 9);
    }

    /** Оценка свободного пространства, потенциальных линий и возможности поставить известные фигуры. */
    private static int evaluate(long lo, long hi) {
        int occupied = Long.bitCount(lo) + Long.bitCount(hi);
        int empty = 81 - occupied;
        int edges = 0, isolated = 0, narrow = 0;
        for (int i = 0; i < 81; i++) {
            if (isSet(lo, hi, i)) continue;
            int r = i / 9, c = i % 9, neighbours = 0;
            if (r == 0 || isSet(lo, hi, i - 9)) edges++; else neighbours++;
            if (r == 8 || isSet(lo, hi, i + 9)) edges++; else neighbours++;
            if (c == 0 || isSet(lo, hi, i - 1)) edges++; else neighbours++;
            if (c == 8 || isSet(lo, hi, i + 1)) edges++; else neighbours++;
            if (neighbours == 0) isolated++;
            else if (neighbours == 1) narrow++;
        }

        int nearLines = 0;
        for (long[] line : LINES) {
            int filled = Long.bitCount(lo & line[0]) + Long.bitCount(hi & line[1]);
            if (filled == 8) nearLines += 10;
            else if (filled == 7) nearLines += 3;
        }

        int mobility = 0;
        for (long[][] shape : PLACES) {
            int fits = 0;
            for (long[] place : shape) {
                if ((place[0] & lo) == 0L && (place[1] & hi) == 0L && ++fits == 6) break;
            }
            mobility += fits == 0 ? -45 : fits * 3;
        }
        return empty * 8 + mobility + nearLines - edges * 12 - isolated * 32 - narrow * 4;
    }

    private static int futurePotential(long lo, long hi, long used, List<Placement>[] options) {
        int score = 0;
        for (int slot = 0; slot < options.length; slot++) {
            if ((used & (1L << slot)) != 0L || options[slot].isEmpty()) continue;
            int fits = 0;
            for (Placement p : options[slot]) {
                if ((p.lo & lo) == 0L && (p.hi & hi) == 0L && ++fits == 8) break;
            }
            score += fits == 0 ? -120 : fits * 10;
        }
        return score - deadPocketPenalty(lo, hi, used, options);
    }

    /** Penalize empty connected pockets that cannot hold any remaining tray piece. */
    private static int deadPocketPenalty(long lo, long hi, long used, List<Placement>[] options) {
        boolean[] seen = new boolean[81];
        int[] queue = new int[81];
        int penalty = 0;
        for (int start = 0; start < 81; start++) {
            if (seen[start] || isSet(lo, hi, start)) continue;
            long regionLo = 0L, regionHi = 0L;
            int head = 0, tail = 0, size = 0;
            queue[tail++] = start;
            seen[start] = true;
            while (head < tail) {
                int p = queue[head++];
                size++;
                if (p < 64) regionLo |= 1L << p;
                else regionHi |= 1L << (p - 64);
                int r = p / 9, col = p % 9;
                if (r > 0) tail = enqueue(p - 9, seen, queue, tail, lo, hi);
                if (r < 8) tail = enqueue(p + 9, seen, queue, tail, lo, hi);
                if (col > 0) tail = enqueue(p - 1, seen, queue, tail, lo, hi);
                if (col < 8) tail = enqueue(p + 1, seen, queue, tail, lo, hi);
            }
            boolean usable = false;
            for (int slot = 0; slot < options.length && !usable; slot++) {
                if ((used & (1L << slot)) != 0L) continue;
                for (Placement p : options[slot]) {
                    if ((p.lo & regionLo) == p.lo && (p.hi & regionHi) == p.hi) {
                        usable = true;
                        break;
                    }
                }
            }
            if (!usable) penalty += Math.min(size, 9) * 22;
        }
        return penalty;
    }

    private static int enqueue(int p, boolean[] seen, int[] queue, int tail, long lo, long hi) {
        if (!seen[p] && !isSet(lo, hi, p)) {
            seen[p] = true;
            queue[tail++] = p;
        }
        return tail;
    }

    private static boolean isSet(long lo, long hi, int index) {
        return index < 64 ? (lo & (1L << index)) != 0L : (hi & (1L << (index - 64))) != 0L;
    }

    /** Все положения каждой из фигур игры на поле в виде битовых масок (81 клетка = два long). */
    private static long[][][] places() {
        long[][][] all = new long[TetraCore.SHAPES.length][][];
        for (int s = 0; s < all.length; s++) {
            int[][] shape = TetraCore.SHAPES[s];
            ArrayList<long[]> list = new ArrayList<long[]>();
            for (int r = 0; r <= TetraCore.SIZE - TetraCore.height(shape); r++) {
                for (int c = 0; c <= TetraCore.SIZE - TetraCore.width(shape); c++) {
                    long[] mask = new long[2];
                    for (int[] p : shape) addCell(mask, (r + p[0]) * TetraCore.SIZE + c + p[1]);
                    list.add(mask);
                }
            }
            all[s] = list.toArray(new long[0][]);
        }
        return all;
    }

    /** Поворот фигуры на 90° по часовой (клетки {строка, столбец}), результат нормализован. */
    public static int[][] rotateCw(int[][] shape) {
        int[][] n = TetraCore.normalize(shape);
        int h = TetraCore.height(n);
        int[][] out = new int[n.length][2];
        for (int i = 0; i < n.length; i++) {
            out[i][0] = n[i][1];
            out[i][1] = h - 1 - n[i][0];
        }
        return TetraCore.normalize(out);
    }

    public static boolean sameShape(int[][] a, int[][] b) {
        if (a == null || b == null || a.length != b.length) return false;
        return Arrays.equals(flatten(TetraCore.normalize(a)), flatten(TetraCore.normalize(b)));
    }

    private static int[] flatten(int[][] shape) {
        int[] out = new int[shape.length * 2];
        for (int i = 0; i < shape.length; i++) {
            out[i * 2] = shape[i][0];
            out[i * 2 + 1] = shape[i][1];
        }
        return out;
    }

    /** Сколько поворотов по часовой нужно, чтобы показанная фигура стала целевой (0..3). */
    static int rotationsTo(int[][] shown, int[][] target) {
        int[][] current = TetraCore.normalize(shown);
        for (int k = 0; k < 4; k++) {
            if (sameShape(current, target)) return k;
            current = rotateCw(current);
        }
        return 0;
    }

    public static float cellCx(Geometry g, int c) {
        return g.boardX + (c + 0.5f) * g.cell();
    }

    public static float cellCy(Geometry g, int r) {
        return g.boardY + (r + 0.5f) * g.cell();
    }

    /** Перетаскивание: палец берёт фигуру за центр её рамки и несёт в центр рамки на выбранном месте. */
    public static AiAction toAction(Move m, Geometry g) {
        int h = TetraCore.height(m.shape), w = TetraCore.width(m.shape);
        float tx = g.boardX + (m.c + w / 2f) * g.cell();
        float ty = g.boardY + (m.r + h / 2f) * g.cell() + g.liftY;
        int slot = Math.max(0, Math.min(2, m.slot));
        AiAction action = AiAction.swipe(g.slotX[slot], g.slotY[slot], tx, ty, 450,
            "фигура " + (m.slot + 1) + " на строку " + (m.r + 1) + ", столбец " + (m.c + 1));
        action.cells = new float[m.shape.length][];
        for (int i = 0; i < m.shape.length; i++) {
            action.cells[i] = new float[] {
                g.boardX + (m.c + m.shape[i][1]) * g.cell(),
                g.boardY + (m.r + m.shape[i][0]) * g.cell(), g.cell()
            };
        }
        float sw = (w * .555f + .15f) * g.cell();
        float sh = (h * .555f + .15f) * g.cell();
        action.source = new float[] {g.slotX[slot] - sw / 2, g.slotY[slot] - sh / 2, sw, sh};
        return action;
    }

    public static List<AiAction> toActions(Move m, Geometry g) {
        ArrayList<AiAction> out = new ArrayList<AiAction>();
        int slot = Math.max(0, Math.min(2, m.slot));
        for (int i = 0; i < m.rot; i++) {
            out.add(AiAction.tap(g.slotX[slot], g.slotY[slot], "повернуть фигуру " + (m.slot + 1)));
            out.add(AiAction.pause(250));
        }
        out.add(toAction(m, g));
        return out;
    }

    public static List<AiAction> plan(int[] board, int[][][] pieces, Geometry g) {
        Move move = best(board, pieces, g.rotate);
        return move == null ? new ArrayList<AiAction>() : toActions(move, g);
    }
}