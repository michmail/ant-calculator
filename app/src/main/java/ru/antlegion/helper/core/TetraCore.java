package ru.antlegion.helper.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ant Legion Helper — «Мудрость муравьёв: тетрамино». Логика игры (без интерфейса).
 * Точный перенос tetramino-core.js (сайт). Без Android, без AWT, без статического изменяемого
 * состояния: solve() можно вызывать из любого потока.
 *
 * Поле: int[81] (0 — пусто, 1 — отметка пользователя, 2..4 — поставлено AI из слота 0..2).
 */
public final class TetraCore {
    private TetraCore() { }

    public static final int N = 9;
    public static final int FULL = 511;
    public static final int POINTS_PER_UNIT = 9;
    public static final int DEFAULT_BEAM = 260;

    // веса оценки (как в JS)
    private static final int W_UNIT = 30;
    private static final double W_FILL = 1.6;
    private static final double W_TRANS = 1.0;
    private static final int W_ISO = 8;
    private static final int W_POCKET = 4;
    private static final int W_UNPLACED = 5000;

    private static final int[] POP = new int[512];
    static {
        for (int i = 1; i < 512; i++) POP[i] = POP[i >> 1] + (i & 1);
    }

    // ---------------------------------------------------------------- типы

    /** Фигура в фиксированном положении (19 штук, без поворотов). */
    public static final class Piece {
        public final String id;
        public final String group;
        public final String name;
        /** клетки {строка, столбец} */
        public final int[][] cells;
        public final int w;
        public final int h;
        final int[] base;

        Piece(String id, String group, String name, int[][] cells) {
            int ww = 0, hh = 0;
            for (int i = 0; i < cells.length; i++) {
                if (cells[i][0] + 1 > hh) hh = cells[i][0] + 1;
                if (cells[i][1] + 1 > ww) ww = cells[i][1] + 1;
            }
            int[] b = new int[hh];
            for (int i = 0; i < cells.length; i++) b[cells[i][0]] |= 1 << cells[i][1];
            this.id = id;
            this.group = group;
            this.name = name;
            this.cells = cells;
            this.w = ww;
            this.h = hh;
            this.base = b;
        }
    }

    /** Фигура из колоды: номер ячейки (0..2) и сама фигура. */
    public static final class DeckItem {
        public final int slot;
        public final Piece piece;

        public DeckItem(int slot, Piece piece) {
            this.slot = slot;
            this.piece = piece;
        }
    }

    /** Ход: поставить фигуру pieceId из ячейки slot левым верхним углом в (r, c). */
    public static final class Move {
        public final int slot;
        public final String pieceId;
        public final int r;
        public final int c;
        /** маски очищаемых строк (9 бит), столбцов (9 бит), квадратов 3×3 (9 бит) */
        public final int fr;
        public final int fc;
        public final int fb;
        /** сколько линий очищено этим ходом */
        public final int units;
        /** очки за ход (units × 9) */
        public final int points;

        Move(int slot, String pieceId, int r, int c, int fr, int fc, int fb, int units, int points) {
            this.slot = slot;
            this.pieceId = pieceId;
            this.r = r;
            this.c = c;
            this.fr = fr;
            this.fc = fc;
            this.fb = fb;
            this.units = units;
            this.points = points;
        }

        public Piece piece() {
            return pieceById(pieceId);
        }
    }

    /** Результат постановки одной фигуры (placeRows). */
    public static final class Placement {
        public final int[] rows;
        public final int fr;
        public final int fc;
        public final int fb;
        public final int units;
        public final int points;

        Placement(int[] rows, int fr, int fc, int fb, int units, int points) {
            this.rows = rows;
            this.fr = fr;
            this.fc = fc;
            this.fb = fb;
            this.units = units;
            this.points = points;
        }
    }

    /** Результат solve(). Если ничего не влезает: moves пуст, points = 0, variants = 0. */
    public static final class Result {
        public final List<Move> moves;
        public final int points;
        public final double value;
        /** сколько различных вариантов нашлось (до 12) */
        public final int variants;
        /** сколько фигур не поместилось (0, если вариантов нет) */
        public final int unplaced;

        Result(List<Move> moves, int points, double value, int variants, int unplaced) {
            this.moves = moves;
            this.points = points;
            this.value = value;
            this.variants = variants;
            this.unplaced = unplaced;
        }
    }

    // ---------------------------------------------------------------- 19 фигур

    public static final Piece[] PIECES = new Piece[] {
        new Piece("I-h", "I", "Палка, лёжа", new int[][] {{0, 0}, {0, 1}, {0, 2}, {0, 3}}),
        new Piece("I-v", "I", "Палка, стоя", new int[][] {{0, 0}, {1, 0}, {2, 0}, {3, 0}}),
        new Piece("O", "O", "Квадрат", new int[][] {{0, 0}, {0, 1}, {1, 0}, {1, 1}}),
        new Piece("T-up", "T", "Т, вверх", new int[][] {{0, 1}, {1, 0}, {1, 1}, {1, 2}}),
        new Piece("T-right", "T", "Т, вправо", new int[][] {{0, 0}, {1, 0}, {1, 1}, {2, 0}}),
        new Piece("T-down", "T", "Т, вниз", new int[][] {{0, 0}, {0, 1}, {0, 2}, {1, 1}}),
        new Piece("T-left", "T", "Т, влево", new int[][] {{0, 1}, {1, 0}, {1, 1}, {2, 1}}),
        new Piece("S-h", "S", "S, лёжа", new int[][] {{0, 1}, {0, 2}, {1, 0}, {1, 1}}),
        new Piece("S-v", "S", "S, стоя", new int[][] {{0, 0}, {1, 0}, {1, 1}, {2, 1}}),
        new Piece("Z-h", "Z", "Z, лёжа", new int[][] {{0, 0}, {0, 1}, {1, 1}, {1, 2}}),
        new Piece("Z-v", "Z", "Z, стоя", new int[][] {{0, 1}, {1, 0}, {1, 1}, {2, 0}}),
        new Piece("L-0", "L", "Г, прямая", new int[][] {{0, 0}, {1, 0}, {2, 0}, {2, 1}}),
        new Piece("L-1", "L", "Г, на боку", new int[][] {{0, 0}, {0, 1}, {0, 2}, {1, 0}}),
        new Piece("L-2", "L", "Г, сверху", new int[][] {{0, 0}, {0, 1}, {1, 1}, {2, 1}}),
        new Piece("L-3", "L", "Г, лёжа", new int[][] {{0, 2}, {1, 0}, {1, 1}, {1, 2}}),
        new Piece("J-0", "J", "J, прямая", new int[][] {{0, 1}, {1, 1}, {2, 0}, {2, 1}}),
        new Piece("J-1", "J", "J, на боку", new int[][] {{0, 0}, {1, 0}, {1, 1}, {1, 2}}),
        new Piece("J-2", "J", "J, сверху", new int[][] {{0, 0}, {0, 1}, {1, 0}, {2, 0}}),
        new Piece("J-3", "J", "J, лёжа", new int[][] {{0, 0}, {0, 1}, {0, 2}, {1, 2}})
    };

    /** Фигура по id (например "T-up") или null. */
    public static Piece pieceById(String id) {
        if (id == null) return null;
        for (int i = 0; i < PIECES.length; i++) if (PIECES[i].id.equals(id)) return PIECES[i];
        return null;
    }

    // ---------------------------------------------------------------- поле

    public static int[] emptyBoard() {
        return new int[N * N];
    }

    /** board: 81 число (0 — пусто, иначе занято) → 9 масок строк. */
    public static int[] boardToRows(int[] board) {
        int[] rows = new int[N];
        for (int r = 0; r < N; r++) {
            int m = 0;
            for (int c = 0; c < N; c++) if (board[r * N + c] != 0) m |= 1 << c;
            rows[r] = m;
        }
        return rows;
    }

    public static boolean canPlaceRows(int[] rows, Piece p, int r, int c) {
        if (r < 0 || c < 0 || r + p.h > N || c + p.w > N) return false;
        for (int i = 0; i < p.h; i++) if ((rows[r + i] & (p.base[i] << c)) != 0) return false;
        return true;
    }

    /** Ставит фигуру и очищает заполненные строки/столбцы/квадраты (все сразу). null — ставить нельзя. */
    public static Placement placeRows(int[] rows, Piece p, int r, int c) {
        if (r < 0 || c < 0 || r + p.h > N || c + p.w > N) return null;
        int[] nr = rows.clone();
        int i, j;
        for (i = 0; i < p.h; i++) {
            int m = p.base[i] << c;
            if ((nr[r + i] & m) != 0) return null;
            nr[r + i] |= m;
        }
        int fr = 0, fc = FULL, fb = 0;
        for (i = 0; i < N; i++) {
            if (nr[i] == FULL) fr |= 1 << i;
            fc &= nr[i];
        }
        for (i = 0; i < 3; i++) {
            int tri = nr[3 * i] & nr[3 * i + 1] & nr[3 * i + 2];
            for (j = 0; j < 3; j++) if (((tri >> (3 * j)) & 7) == 7) fb |= 1 << (3 * i + j);
        }
        int units = POP[fr] + POP[fc] + POP[fb];
        if (units != 0) {
            for (i = 0; i < N; i++) {
                int cm = fc;
                if (((fr >> i) & 1) != 0) cm = FULL;
                for (j = 0; j < 3; j++) if (((fb >> ((i / 3) * 3 + j)) & 1) != 0) cm |= 7 << (3 * j);
                nr[i] &= ~cm & FULL;
            }
        }
        return new Placement(nr, fr, fc, fb, units, units * POINTS_PER_UNIT);
    }

    /** Номера клеток (0..80), которые очищаются при данных fr/fc/fb. */
    public static int[] clearedCells(int fr, int fc, int fb) {
        int[] tmp = new int[N * N];
        int n = 0;
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                if (((fr >> r) & 1) != 0 || ((fc >> c) & 1) != 0 || ((fb >> ((r / 3) * 3 + (c / 3))) & 1) != 0) {
                    tmp[n++] = r * N + c;
                }
            }
        }
        int[] out = new int[n];
        System.arraycopy(tmp, 0, out, 0, n);
        return out;
    }

    // ---------------------------------------------------------------- оценка поля

    public static double heurRows(int[] rows) {
        int filled = 0, trans = 0, iso = 0;
        for (int i = 0; i < N; i++) {
            int row = rows[i];
            filled += POP[row];
            trans += POP[(row ^ (row >> 1)) & 255];
            if (i < N - 1) trans += POP[row ^ rows[i + 1]];
            int empty = ~row & FULL;
            int L = ((row << 1) | 1) & FULL;
            int R = (row >> 1) | 256;
            int U = i > 0 ? rows[i - 1] : FULL;
            int D = i < N - 1 ? rows[i + 1] : FULL;
            iso += POP[empty & L & R & U & D];
        }
        return -filled * W_FILL - trans * W_TRANS - iso * W_ISO;
    }

    /** Клетки в «карманах» — связных пустых областях меньше 4 клеток. */
    public static int pocketCells(int[] rows) {
        boolean[] seen = new boolean[81];
        int[] stack = new int[81];
        int total = 0;
        for (int s = 0; s < 81; s++) {
            int sr = s / 9, sc = s % 9;
            if (seen[s] || ((rows[sr] >> sc) & 1) != 0) continue;
            int comp = 0, sp = 0;
            stack[sp++] = s;
            seen[s] = true;
            while (sp > 0) {
                int cur = stack[--sp];
                comp++;
                int cr = cur / 9, cc = cur % 9, nb;
                if (cr > 0) { nb = cur - 9; if (!seen[nb] && ((rows[cr - 1] >> cc) & 1) == 0) { seen[nb] = true; stack[sp++] = nb; } }
                if (cr < 8) { nb = cur + 9; if (!seen[nb] && ((rows[cr + 1] >> cc) & 1) == 0) { seen[nb] = true; stack[sp++] = nb; } }
                if (cc > 0) { nb = cur - 1; if (!seen[nb] && ((rows[cr] >> (cc - 1)) & 1) == 0) { seen[nb] = true; stack[sp++] = nb; } }
                if (cc < 8) { nb = cur + 1; if (!seen[nb] && ((rows[cr] >> (cc + 1)) & 1) == 0) { seen[nb] = true; stack[sp++] = nb; } }
            }
            if (comp < 4) total += comp;
        }
        return total;
    }

    // ---------------------------------------------------------------- подбор ходов

    private static final class MoveNode {
        final Move move;
        final MoveNode prev;

        MoveNode(Move move, MoveNode prev) {
            this.move = move;
            this.prev = prev;
        }
    }

    private static final class State {
        final int[] rows;
        final int units;
        final int unplaced;
        final double v;
        final MoveNode node;
        final int count;
        double value;
        int points;

        State(int[] rows, int units, int unplaced, double v, MoveNode node, int count) {
            this.rows = rows;
            this.units = units;
            this.unplaced = unplaced;
            this.v = v;
            this.node = node;
            this.count = count;
        }
    }

    /** Ключ «поле + число пропущенных фигур» (в JS — строка rows.join(',') + '#' + unplaced). */
    private static final class Key {
        final long a;
        final long b;

        Key(int[] rows, int unplaced) {
            long x = 0;
            for (int i = 0; i < 7; i++) x |= ((long) rows[i]) << (9 * i);
            long y = rows[7] | ((long) rows[8] << 9) | ((long) unplaced << 18);
            this.a = x;
            this.b = y;
        }

        @Override
        public int hashCode() {
            long h = a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL;
            h ^= (h >>> 32);
            return (int) h;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Key)) return false;
            Key k = (Key) o;
            return k.a == a && k.b == b;
        }
    }

    private static List<List<DeckItem>> permutations(List<DeckItem> arr) {
        List<List<DeckItem>> out = new ArrayList<List<DeckItem>>();
        java.util.HashSet<String> seen = new java.util.HashSet<String>();
        permRec(new ArrayList<DeckItem>(), arr, out, seen);
        return out;
    }

    private static void permRec(List<DeckItem> cur, List<DeckItem> rest, List<List<DeckItem>> out, java.util.HashSet<String> seen) {
        if (rest.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < cur.size(); i++) {
                if (i > 0) sb.append('|');
                sb.append(cur.get(i).piece.id);
            }
            if (seen.add(sb.toString())) out.add(cur);
            return;
        }
        for (int i = 0; i < rest.size(); i++) {
            List<DeckItem> nc = new ArrayList<DeckItem>(cur);
            nc.add(rest.get(i));
            List<DeckItem> nrest = new ArrayList<DeckItem>(rest);
            nrest.remove(i);
            permRec(nc, nrest, out, seen);
        }
    }

    private static int sign(double d) {
        return d < 0 ? -1 : (d > 0 ? 1 : 0);
    }

    private static final Result NONE = new Result(Collections.<Move>emptyList(), 0, 0, 0, 0);

    public static Result solve(int[] boardOrRows, List<DeckItem> deck, int variant) {
        return solve(boardOrRows, deck, variant, DEFAULT_BEAM);
    }

    /**
     * Подбор ходов. boardOrRows — int[81] (поле) или int[9] (маски строк). deck — фигуры, которые нужно
     * поставить (null-элементы пропускаются). variant — какой по счёту вариант взять (0 — лучший),
     * beam — ширина перебора (0 или меньше — 260).
     */
    public static Result solve(int[] boardOrRows, List<DeckItem> deck, int variant, int beam) {
        if (beam <= 0) beam = DEFAULT_BEAM;
        final int[] rows0 = boardOrRows.length == 9 ? boardOrRows.clone() : boardToRows(boardOrRows);
        List<DeckItem> items = new ArrayList<DeckItem>();
        if (deck != null) for (DeckItem d : deck) if (d != null && d.piece != null) items.add(d);
        if (items.isEmpty()) return NONE;

        final List<State> results = new ArrayList<State>();
        Comparator<State> byV = new Comparator<State>() {
            public int compare(State a, State b) { return sign(b.v - a.v); }
        };

        for (List<DeckItem> perm : permutations(items)) {
            List<State> states = new ArrayList<State>();
            states.add(new State(rows0, 0, 0, 0, null, 0));
            for (int d = 0; d < perm.size(); d++) {
                DeckItem it = perm.get(d);
                Piece p = it.piece;
                Map<Key, State> seen = new LinkedHashMap<Key, State>();
                for (int si = 0; si < states.size(); si++) {
                    State st = states.get(si);
                    boolean any = false;
                    for (int r = 0; r + p.h <= N; r++) {
                        for (int c = 0; c + p.w <= N; c++) {
                            Placement res = placeRows(st.rows, p, r, c);
                            if (res == null) continue;
                            any = true;
                            Key key = new Key(res.rows, st.unplaced);
                            int units = st.units + res.units;
                            double v = units * W_UNIT + heurRows(res.rows) - st.unplaced * W_UNPLACED;
                            State prev = seen.get(key);
                            if (prev != null && prev.v >= v) continue;
                            Move mv = new Move(it.slot, p.id, r, c, res.fr, res.fc, res.fb, res.units, res.points);
                            State ns = new State(res.rows, units, st.unplaced, v, new MoveNode(mv, st.node), st.count + 1);
                            seen.put(key, ns);
                        }
                    }
                    if (!any) { // эта фигура никуда не помещается — пропускаем её
                        int u = st.unplaced + 1;
                        Key skey = new Key(st.rows, u);
                        if (!seen.containsKey(skey)) {
                            seen.put(skey, new State(st.rows, st.units, u,
                                st.units * W_UNIT + heurRows(st.rows) - u * W_UNPLACED, st.node, st.count));
                        }
                    }
                }
                List<State> next = new ArrayList<State>(seen.values());
                Collections.sort(next, byV);
                states = next.size() > beam ? new ArrayList<State>(next.subList(0, beam)) : next;
            }
            results.addAll(states);
        }

        // окончательная оценка лучших кандидатов (с карманами)
        Collections.sort(results, byV);
        List<State> top = new ArrayList<State>(results.subList(0, Math.min(160, results.size())));
        for (State s : top) {
            s.value = s.v - pocketCells(s.rows) * W_POCKET;
            s.points = s.units * POINTS_PER_UNIT;
        }
        Collections.sort(top, new Comparator<State>() {
            public int compare(State a, State b) {
                int s = sign(b.value - a.value);
                if (s != 0) return s;
                return a.count - b.count;
            }
        });

        // варианты: разные итоговые поля
        List<State> distinct = new ArrayList<State>();
        java.util.HashSet<Key> used = new java.util.HashSet<Key>();
        for (int t = 0; t < top.size() && distinct.size() < 12; t++) {
            if (!used.add(new Key(top.get(t).rows, 0))) continue;
            distinct.add(top.get(t));
        }
        if (distinct.isEmpty()) return NONE;
        int n = distinct.size();
        int vi = ((variant % n) + n) % n;
        State best = distinct.get(vi);

        Move[] arr = new Move[best.count];
        int k = best.count;
        for (MoveNode nd = best.node; nd != null; nd = nd.prev) arr[--k] = nd.move;
        List<Move> moves = new ArrayList<Move>(arr.length);
        Collections.addAll(moves, arr);
        return new Result(Collections.unmodifiableList(moves), best.points, best.value, n, best.unplaced);
    }
}
