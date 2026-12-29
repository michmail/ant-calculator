package ru.antlegion.helper.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

/**
 * «Блокбаст»: поле 8×10, блоки длиной 1–8 в один ряд. Ход — сдвинуть один блок по своему ряду, дальше блоки падают,
 * полные ряды исчезают и снизу поднимается следующий ряд (он виден полосками под полем).
 *
 * Ряд хранится одним числом: биты 0–7 — занятые клетки, биты 8–15 — «клетка склеена с соседней справа».
 * Ряд 0 — верхний.
 */
public final class BlockBlastSolver {
    public static final int W = 8, H = 10;
    private static final int SAMPLES = 10, STEPS = 4;
    private static final double ROW = 40, DEATH = -20000;
    private static final int[] LENGTHS = {1, 1, 1, 2, 2, 2, 3, 3, 4};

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
        Move move;
        double score;
    }

    public static boolean stable(int[] rows) {
        int[] copy = rows.clone();
        return !fall(copy);
    }

    /** Лучший ход или null, если сдвинуть нечего. next — следующий ряд (0, если полосок не видно). */
    public static Move best(int[] rows, int next) {
        List<Node> roots = children(rows);
        if (roots.isEmpty()) return null;
        // Одни и те же «будущие ряды» для всех ходов: так сравнение ходов честное, а ответ для позиции не меняется.
        Random random = new Random(Arrays.hashCode(rows) * 31L + next);
        int[][] future = new int[SAMPLES][STEPS + 1];
        for (int[] line : future) {
            for (int i = 0; i < line.length; i++) line[i] = randomRow(random);
        }
        Node best = null;
        for (Node n : roots) {
            double sum = 0, worst = 0;
            int runs = 0, deaths = 0;
            for (int[] line : future) {
                int[] board = n.rows.clone();
                int first = next != 0 ? next : line[STEPS];
                int rose = rise(board, first);
                double v = rose < 0 ? DEATH : rose * ROW + rollout(board, line);
                if (v < DEATH / 2) deaths++;
                sum += v;
                worst = runs == 0 ? v : Math.min(worst, v);
                runs++;
            }
            // средний исход с поправкой на самый плохой: осторожность важнее красивого, но рискованного хода
            n.score = n.move.cleared * ROW + sum / runs * .8 + worst * .2;
            n.move.deadly = deaths == runs;
            if (best == null || n.score > best.score) best = n;
        }
        return best.move;
    }

    /** Все поля после одного хода (блоки упали, полные ряды исчезли); одинаковые — по одному разу. */
    private static List<Node> children(int[] from) {
        List<Node> out = new ArrayList<Node>();
        HashSet<String> seen = new HashSet<String>();
        for (int r = 0; r < H; r++) {
            int occ = from[r] & 0xFF;
            for (int s = 0; s < W; ) {
                if ((occ >> s & 1) == 0) {
                    s++;
                    continue;
                }
                int len = length(from[r], s);
                for (int dir = -1; dir <= 1; dir += 2) {
                    for (int to = s + dir; to >= 0 && to + len <= W; to += dir) {
                        int edge = dir < 0 ? to : to + len - 1;
                        if ((occ >> edge & 1) != 0) break;
                        int[] rows = from.clone();
                        take(rows, r, s, len);
                        put(rows, r, to, len);
                        int cleared = settle(rows);
                        if (!seen.add(Arrays.toString(rows) + cleared)) continue;
                        Node n = new Node();
                        n.rows = rows;
                        Move m = new Move();
                        m.row = r;
                        m.from = s;
                        m.to = to;
                        m.len = len;
                        m.cleared = cleared;
                        n.move = m;
                        out.add(n);
                    }
                }
                s += len;
            }
        }
        return out;
    }

    /** Снизу поднимается ряд. Возвращает, сколько рядов после этого исчезло, или -1 — поле переполнено. */
    private static int rise(int[] rows, int row) {
        if ((rows[0] & 0xFF) != 0) return -1;
        System.arraycopy(rows, 1, rows, 0, H - 1);
        rows[H - 1] = row;
        return settle(rows);
    }

    /** Доигрывает несколько ходов вперёд: на каждом берётся лучший ход при известном следующем ряде, как в игре. */
    private static double rollout(int[] board, int[] line) {
        double gained = 0;
        for (int step = 0; step < STEPS; step++) {
            int[] bestRows = null;
            double bestScore = 0, bestGain = 0;
            for (Node n : children(board)) {
                int[] rows = n.rows;
                int rose = rise(rows, line[step]);
                if (rose < 0) continue;
                double gain = (n.move.cleared + rose) * ROW;
                double score = gain + value(rows);
                if (bestRows == null || score > bestScore) {
                    bestRows = rows;
                    bestScore = score;
                    bestGain = gain;
                }
            }
            if (bestRows == null) {
                // ходить нечем или любой ход проигрывает: чем раньше это случится, тем хуже
                return DEATH * (1 - step * .1) + gained;
            }
            board = bestRows;
            gained += bestGain * Math.pow(.9, step);
        }
        return gained + value(board);
    }

    /** Случайный следующий ряд, похожий на игровые: блоки длиной 1–4 и хотя бы один просвет. */
    static int randomRow(Random random) {
        while (true) {
            int row = 0;
            for (int s = 0; s < W; ) {
                if (random.nextInt(100) < 30) {
                    s++;
                    continue;
                }
                int len = Math.min(W - s, LENGTHS[random.nextInt(LENGTHS.length)]);
                row |= cells(s, len) | cells(s, len - 1) << 8;
                s += len;
            }
            int occ = row & 0xFF;
            if (occ != 0 && occ != 0xFF) return row;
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
