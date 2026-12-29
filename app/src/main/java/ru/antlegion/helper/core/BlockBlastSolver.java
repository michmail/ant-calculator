package ru.antlegion.helper.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

/**
 * «Блокбаст»: поле 8×10, блоки длиной 1–8 в один ряд. Ход — сдвинуть один блок по своему ряду, дальше блоки падают,
 * полные ряды исчезают и снизу поднимается следующий ряд (он виден полосками под полем).
 *
 * Ряд хранится одним числом: биты 0–7 — занятые клетки, биты 8–15 — «клетка склеена с соседней справа».
 * Ряд 0 — верхний.
 */
public final class BlockBlastSolver {
    public static final int W = 8, H = 10;
    private static final int BEAM = 60, DEPTH = 3;

    private BlockBlastSolver() {
    }

    /** Первый ход лучшей найденной цепочки. */
    public static final class Move {
        public int row, from, to, len;
        /** Сколько рядов исчезнет сразу после этого хода. */
        public int cleared;
        /** Поле после этого хода и подъёма ряда переполнится. */
        public boolean deadly;
    }

    private static final class Node {
        int[] rows;
        Move first;
        double gained, score;
    }

    public static boolean stable(int[] rows) {
        int[] copy = rows.clone();
        return !fall(copy);
    }

    /** Лучший ход или null, если сдвинуть нечего. next — следующий ряд (0, если полосок не видно). */
    public static Move best(int[] rows, int next) {
        List<Node> front = new ArrayList<Node>();
        Node root = new Node();
        root.rows = rows.clone();
        front.add(root);
        Move answer = null;
        for (int depth = 0; depth < DEPTH; depth++) {
            List<Node> after = new ArrayList<Node>();
            HashSet<String> seen = new HashSet<String>();
            for (Node n : front) expand(n, depth == 0 ? next : 0, depth, after, seen);
            if (after.isEmpty()) break;
            Collections.sort(after, new Comparator<Node>() {
                @Override
                public int compare(Node a, Node b) {
                    return Double.compare(b.score, a.score);
                }
            });
            answer = after.get(0).first;
            front = after.size() > BEAM ? new ArrayList<Node>(after.subList(0, BEAM)) : after;
        }
        return answer;
    }

    private static void expand(Node n, int next, int depth, List<Node> out, HashSet<String> seen) {
        for (int r = 0; r < H; r++) {
            int occ = n.rows[r] & 0xFF;
            for (int s = 0; s < W; ) {
                if ((occ >> s & 1) == 0) {
                    s++;
                    continue;
                }
                int len = length(n.rows[r], s);
                for (int dir = -1; dir <= 1; dir += 2) {
                    for (int to = s + dir; to >= 0 && to + len <= W; to += dir) {
                        int edge = dir < 0 ? to : to + len - 1;
                        if ((occ >> edge & 1) != 0) break;
                        int[] rows = n.rows.clone();
                        take(rows, r, s, len);
                        put(rows, r, to, len);
                        int cleared = settle(rows);
                        boolean dead = false;
                        if (next != 0) {
                            if ((rows[0] & 0xFF) != 0) {
                                dead = true;
                            } else {
                                System.arraycopy(rows, 1, rows, 0, H - 1);
                                rows[H - 1] = next;
                                cleared += settle(rows);
                            }
                        }
                        Node c = new Node();
                        c.rows = rows;
                        c.gained = n.gained + cleared * 120.0 / (1 + depth * .5) - (dead ? 1e9 : 0);
                        c.score = c.gained + value(rows);
                        if (n.first == null) {
                            Move m = new Move();
                            m.row = r;
                            m.from = s;
                            m.to = to;
                            m.len = len;
                            m.cleared = cleared;
                            m.deadly = dead;
                            c.first = m;
                        } else {
                            c.first = n.first;
                        }
                        // одинаковые позиции достаточно оставить один раз — с первым (лучшим) путём
                        String key = java.util.Arrays.toString(rows) + (int) c.gained;
                        if (seen.add(key)) out.add(c);
                    }
                }
                s += len;
            }
        }
    }

    private static int length(int row, int s) {
        int len = 1;
        while (s + len < W && (row >> (8 + s + len - 1) & 1) != 0 && (row >> (s + len) & 1) != 0) len++;
        return len;
    }

    private static int cells(int s, int len) {
        return ((1 << len) - 1) << s;
    }

    private static void take(int[] rows, int r, int s, int len) {
        rows[r] &= ~(cells(s, len) | cells(s, len) << 8);
    }

    private static void put(int[] rows, int r, int s, int len) {
        rows[r] |= cells(s, len) | cells(s, len - 1) << 8;
    }

    /** Падение всех блоков; true — хоть что-то сдвинулось. */
    private static boolean fall(int[] rows) {
        boolean any = false, moved = true;
        while (moved) {
            moved = false;
            for (int r = H - 2; r >= 0; r--) {
                for (int s = 0; s < W; ) {
                    if ((rows[r] >> s & 1) == 0) {
                        s++;
                        continue;
                    }
                    int len = length(rows[r], s);
                    if ((rows[r + 1] & cells(s, len)) == 0) {
                        take(rows, r, s, len);
                        put(rows, r + 1, s, len);
                        moved = any = true;
                    }
                    s += len;
                }
            }
        }
        return any;
    }

    /** Падение и исчезновение полных рядов, пока они есть. Возвращает число исчезнувших рядов. */
    private static int settle(int[] rows) {
        int cleared = 0;
        while (true) {
            fall(rows);
            int now = 0;
            for (int r = 0; r < H; r++) {
                if ((rows[r] & 0xFF) == 0xFF) {
                    rows[r] = 0;
                    now++;
                }
            }
            if (now == 0) return cleared;
            cleared += now;
        }
    }

    /** Чем ниже и ровнее поле, тем лучше; высокие блоки и закрытые пустоты опасны. */
    private static double value(int[] rows) {
        double v = 0;
        int above = 0, top = 0;
        for (int r = 0; r < H; r++) {
            int occ = rows[r] & 0xFF, height = H - r;
            if (occ != 0) top = Math.max(top, height);
            v -= Integer.bitCount(occ) * height * height * .25;
            v -= Integer.bitCount(above & ~occ) * 3.0;
            above |= occ;
            if (occ != 0) v += Integer.bitCount(occ) * Integer.bitCount(occ) * .15;
        }
        v -= top * top * 2.0;
        if (top >= 7) v -= (top - 6) * (top - 6) * 150.0;
        return v;
    }
}
