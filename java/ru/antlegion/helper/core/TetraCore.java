package ru.antlegion.helper.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Логика «Мудрости муравьёв: тетрамино» — перенос tetramino.js сайта без изменений (61 фигура, подбор хода по очкам и заполнению линий). */
public final class TetraCore {
    private TetraCore() {}

    public static final int SIZE = 9, BOX = 3, MAX_DRAW = 5;

    /** Исходные фигуры в порядке сайта: клетки {строка, столбец}. */
    private static final int[][][] RAW = {
        {{0, 0}},
        {{0, 0}, {0, 1}},
        {{0, 0}, {1, 0}},
        {{0, 0}, {1, 1}},
        {{1, 0}, {0, 1}},
        {{0, 0}, {0, 1}, {0, 2}},
        {{0, 0}, {1, 0}, {2, 0}},
        {{0, 0}, {1, 1}, {2, 2}},
        {{2, 0}, {1, 1}, {0, 2}},
        {{0, 0}, {0, 1}, {1, 0}},
        {{0, 0}, {1, 0}, {1, 1}},
        {{0, 1}, {1, 0}, {1, 1}},
        {{0, 0}, {0, 1}, {1, 1}},
        {{0, 0}, {0, 1}, {0, 2}, {0, 3}},
        {{0, 0}, {1, 0}, {2, 0}, {3, 0}},
        {{0, 0}, {0, 1}, {1, 0}, {1, 1}},
        {{0, 0}, {1, 0}, {2, 0}, {2, 1}},
        {{0, 2}, {1, 0}, {1, 1}, {1, 2}},
        {{0, 0}, {0, 1}, {1, 1}, {2, 1}},
        {{0, 0}, {0, 1}, {0, 2}, {1, 0}},
        {{0, 0}, {0, 1}, {1, 0}, {2, 0}},
        {{0, 0}, {0, 1}, {0, 2}, {1, 2}},
        {{0, 1}, {1, 1}, {2, 0}, {2, 1}},
        {{0, 0}, {1, 0}, {1, 1}, {1, 2}},
        {{0, 1}, {1, 0}, {1, 1}, {1, 2}},
        {{0, 0}, {1, 0}, {1, 1}, {2, 0}},
        {{0, 1}, {1, 0}, {1, 1}, {2, 1}},
        {{0, 0}, {0, 1}, {0, 2}, {1, 1}},
        {{0, 0}, {0, 1}, {1, 1}, {1, 2}},
        {{0, 1}, {1, 0}, {1, 1}, {2, 0}},
        {{0, 0}, {1, 0}, {1, 1}, {2, 1}},
        {{0, 1}, {0, 2}, {1, 0}, {1, 1}},
        {{0, 0}, {1, 1}, {2, 2}, {3, 3}},
        {{3, 0}, {2, 1}, {1, 2}, {0, 3}},
        {{0, 0}, {0, 1}, {0, 2}, {0, 3}, {0, 4}},
        {{0, 0}, {1, 0}, {2, 0}, {3, 0}, {4, 0}},
        {{0, 0}, {1, 0}, {1, 1}, {1, 2}, {2, 0}},
        {{0, 0}, {0, 1}, {0, 2}, {1, 1}, {2, 1}},
        {{0, 1}, {1, 1}, {2, 0}, {2, 1}, {2, 2}},
        {{0, 2}, {1, 0}, {1, 1}, {1, 2}, {2, 2}},
        {{0, 0}, {0, 1}, {0, 2}, {1, 0}, {1, 2}},
        {{0, 0}, {0, 1}, {1, 1}, {2, 0}, {2, 1}},
        {{0, 0}, {0, 1}, {1, 0}, {2, 0}, {2, 1}},
        {{0, 0}, {0, 2}, {1, 0}, {1, 1}, {1, 2}},
        {{0, 0}, {0, 1}, {0, 2}, {1, 0}, {2, 0}},
        {{0, 0}, {0, 1}, {0, 2}, {1, 2}, {2, 2}},
        {{0, 2}, {1, 2}, {2, 0}, {2, 1}, {2, 2}},
        {{0, 0}, {1, 0}, {2, 0}, {2, 1}, {2, 2}},
        {{0, 1}, {1, 0}, {1, 1}, {1, 2}, {2, 1}},
        {{0, 0}, {0, 1}, {1, 1}, {2, 1}, {3, 1}},
        {{0, 0}, {0, 1}, {1, 0}, {2, 0}, {3, 0}},
        {{0, 0}, {0, 1}, {0, 2}, {0, 3}, {1, 0}},
        {{0, 3}, {1, 0}, {1, 1}, {1, 2}, {1, 3}},
        {{0, 0}, {0, 1}, {0, 2}, {0, 3}, {1, 3}},
        {{0, 0}, {1, 0}, {1, 1}, {1, 2}, {1, 3}},
        {{0, 1}, {1, 1}, {2, 1}, {3, 0}, {3, 1}},
        {{0, 0}, {1, 0}, {2, 0}, {3, 0}, {3, 1}},
        {{0, 0}, {0, 1}, {1, 1}, {2, 1}, {2, 2}},
        {{0, 1}, {0, 2}, {1, 1}, {2, 0}, {2, 1}},
        {{0, 0}, {1, 0}, {1, 1}, {1, 2}, {2, 2}},
        {{0, 2}, {1, 0}, {1, 1}, {1, 2}, {2, 0}},
    };

    /** Итоговые 61 фигура: нормализованные, связные (по 8 соседям), без повторов. */
    public static final int[][][] SHAPES;

    static {
        List<int[][]> all = new ArrayList<int[][]>();
        Set<String> seen = new HashSet<String>();
        for (int[][] s : RAW) {
            int[][] n = normalize(s);
            if (!isConnected8(n)) continue;
            String k = keyOf(n);
            if (seen.add(k)) all.add(n);
        }
        int cnt = Math.min(61, all.size());
        SHAPES = new int[cnt][][];
        for (int i = 0; i < cnt; i++) SHAPES[i] = all.get(i);
    }

    // ------------------------------------------------------------------ утилиты над фигурами

    /** Сдвинуть к (0,0) и отсортировать клетки по строке, затем по столбцу. */
    public static int[][] normalize(int[][] shape) {
        int minR = Integer.MAX_VALUE, minC = Integer.MAX_VALUE;
        for (int[] p : shape) {
            if (p[0] < minR) minR = p[0];
            if (p[1] < minC) minC = p[1];
        }
        int[][] out = new int[shape.length][];
        for (int i = 0; i < shape.length; i++) out[i] = new int[] {shape[i][0] - minR, shape[i][1] - minC};
        java.util.Arrays.sort(out, new java.util.Comparator<int[]>() {
            @Override
            public int compare(int[] a, int[] b) {
                return a[0] != b[0] ? a[0] - b[0] : a[1] - b[1];
            }
        });
        return out;
    }

    public static int[][] rotate90(int[][] shape) {
        int[][] t = new int[shape.length][];
        for (int i = 0; i < shape.length; i++) t[i] = new int[] {shape[i][1], -shape[i][0]};
        return normalize(t);
    }

    public static String keyOf(int[][] shape) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < shape.length; i++) {
            if (i > 0) sb.append(';');
            sb.append(shape[i][0]).append(',').append(shape[i][1]);
        }
        return sb.toString();
    }

    private static boolean isConnected8(int[][] shape) {
        if (shape.length == 0) return false;
        Set<String> set = new HashSet<String>();
        for (int[] p : shape) set.add(p[0] + "," + p[1]);
        List<int[]> stack = new ArrayList<int[]>();
        stack.add(shape[0]);
        Set<String> seen = new HashSet<String>();
        seen.add(shape[0][0] + "," + shape[0][1]);
        while (!stack.isEmpty()) {
            int[] cur = stack.remove(stack.size() - 1);
            for (int dr = -1; dr <= 1; dr++) {
                for (int dc = -1; dc <= 1; dc++) {
                    if (dr == 0 && dc == 0) continue;
                    String k = (cur[0] + dr) + "," + (cur[1] + dc);
                    if (set.contains(k) && seen.add(k)) stack.add(new int[] {cur[0] + dr, cur[1] + dc});
                }
            }
        }
        return seen.size() == shape.length;
    }

    /** Уникальные повороты (до 4) нормализованной фигуры. */
    public static List<int[][]> variants(int[][] shape) {
        List<int[][]> out = new ArrayList<int[][]>();
        Set<String> seen = new HashSet<String>();
        int[][] cur = normalize(shape);
        for (int i = 0; i < 4; i++) {
            if (seen.add(keyOf(cur))) out.add(cur);
            cur = rotate90(cur);
        }
        return out;
    }

    public static int width(int[][] shape) {
        int m = 0;
        for (int[] p : shape) m = Math.max(m, p[1]);
        return m + 1;
    }

    public static int height(int[][] shape) {
        int m = 0;
        for (int[] p : shape) m = Math.max(m, p[0]);
        return m + 1;
    }

    // ------------------------------------------------------------------ поле (плоский массив 9×9, 0 — пусто)

    public static boolean canPlace(int[] board, int[][] shape, int r0, int c0) {
        for (int[] p : shape) {
            int rr = r0 + p[0], cc = c0 + p[1];
            if (rr < 0 || rr >= SIZE || cc < 0 || cc >= SIZE || board[rr * SIZE + cc] != 0) return false;
        }
        return true;
    }

    public static void place(int[] board, int[][] shape, int r0, int c0, int val) {
        for (int[] p : shape) board[(r0 + p[0]) * SIZE + c0 + p[1]] = val;
    }

    private static boolean rowFull(int[] b, int r) {
        for (int c = 0; c < SIZE; c++) if (b[r * SIZE + c] == 0) return false;
        return true;
    }

    private static boolean colFull(int[] b, int c) {
        for (int r = 0; r < SIZE; r++) if (b[r * SIZE + c] == 0) return false;
        return true;
    }

    private static boolean boxFull(int[] b, int r0, int c0) {
        for (int r = r0; r < r0 + BOX; r++) for (int c = c0; c < c0 + BOX; c++) if (b[r * SIZE + c] == 0) return false;
        return true;
    }

    /** Очистить заполненные строки, столбцы и квадраты 3×3; вернуть очки (9 за каждый). */
    public static int clearCompletedLines(int[] b) {
        boolean[] clear = new boolean[SIZE * SIZE];
        int lines = 0;
        boolean any = false;
        for (int r = 0; r < SIZE; r++) {
            if (rowFull(b, r)) {
                lines++;
                any = true;
                for (int c = 0; c < SIZE; c++) clear[r * SIZE + c] = true;
            }
        }
        for (int c = 0; c < SIZE; c++) {
            if (colFull(b, c)) {
                lines++;
                any = true;
                for (int r = 0; r < SIZE; r++) clear[r * SIZE + c] = true;
            }
        }
        for (int br = 0; br < SIZE; br += BOX) {
            for (int bc = 0; bc < SIZE; bc += BOX) {
                if (!boxFull(b, br, bc)) continue;
                lines++;
                any = true;
                for (int r = br; r < br + BOX; r++) for (int c = bc; c < bc + BOX; c++) clear[r * SIZE + c] = true;
            }
        }
        if (!any) return 0;
        for (int i = 0; i < clear.length; i++) if (clear[i]) b[i] = 0;
        return lines * 9;
    }

    public static int countScore(int[] b) {
        int pts = 0;
        for (int r = 0; r < SIZE; r++) if (rowFull(b, r)) pts += 9;
        for (int c = 0; c < SIZE; c++) if (colFull(b, c)) pts += 9;
        for (int r = 0; r < SIZE; r += BOX) for (int c = 0; c < SIZE; c += BOX) if (boxFull(b, r, c)) pts += 9;
        return pts;
    }

    public static int heuristic(int[] b) {
        int h = 0;
        for (int r = 0; r < SIZE; r++) {
            int n = 0;
            for (int c = 0; c < SIZE; c++) if (b[r * SIZE + c] != 0) n++;
            if (n == SIZE) h += 100;
            else if (n == SIZE - 1) h += 8;
            else if (n == SIZE - 2) h += 2;
        }
        for (int c = 0; c < SIZE; c++) {
            int n = 0;
            for (int r = 0; r < SIZE; r++) if (b[r * SIZE + c] != 0) n++;
            if (n == SIZE) h += 100;
            else if (n == SIZE - 1) h += 8;
            else if (n == SIZE - 2) h += 2;
        }
        return h;
    }

    public static final class Placement {
        public final int total, r, c;
        public final int[][] v;

        Placement(int total, int r, int c, int[][] v) {
            this.total = total;
            this.r = r;
            this.c = c;
            this.v = v;
        }
    }

    /** Лучшее место для фигуры (поле не меняется) или null, если фигура нигде не помещается. */
    public static Placement findBestPlacement(int[] board, int[][] shape) {
        return findBestPlacement(board, shape, true);
    }

    /** То же, но rotate=false — фигуру нельзя поворачивать (как в играх без поворота): берётся только исходное положение. */
    public static Placement findBestPlacement(int[] board, int[][] shape, boolean rotate) {
        Placement best = null;
        List<int[][]> vs;
        if (rotate) {
            vs = variants(shape);
        } else {
            vs = new ArrayList<int[][]>();
            vs.add(normalize(shape));
        }
        for (int[][] v : vs) {
            for (int r = 0; r <= SIZE; r++) {
                for (int c = 0; c <= SIZE; c++) {
                    if (!canPlace(board, v, r, c)) continue;
                    place(board, v, r, c, 1);
                    int sc = countScore(board);
                    int h = heuristic(board);
                    place(board, v, r, c, 0);
                    int total = sc * 1000 + h;
                    if (best == null || total > best.total) best = new Placement(total, r, c, v);
                }
            }
        }
        return best;
    }
}
