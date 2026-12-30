package ru.antlegion.helper.core;

import java.util.Arrays;
import java.util.Random;

/**
 * «Блокбаст»: поле 8×10, блоки длиной 1–8 в один ряд. Ход — сдвинуть один блок по своему ряду, дальше блоки падают,
 * полные ряды исчезают и снизу поднимается следующий ряд (он виден полосками под полем).
 *
 * Ряд хранится одним числом: биты 0–7 — занятые клетки, биты 8–15 — «клетка склеена с соседней справа».
 * Ряд 0 — верхний.
 *
 * Подбор хода: сначала все ходы оцениваются быстро, затем лучшие проверяются глубоко — на несколько ходов вперёд
 * с несколькими запасными вариантами на каждом шаге и разными случайными рядами.
 */
public final class BlockBlastSolver {
    public static final int W = 8, H = 10;
    /** Быстрый отбор: сколько вариантов будущих рядов и на сколько ходов вперёд. */
    private static final int QUICK_SAMPLES = 3, QUICK_DEPTH = 3;
    /** Глубокая проверка: сколько ходов отобрать, вариантов рядов, ходов вперёд и запасных цепочек. */
    private static final int FINALISTS = 12, SAMPLES = 14, DEPTH = 6, BEAM = 12;
    private static final double ROW = 40, DEATH = -20000;
    private static final int[] LENGTHS = {1, 1, 1, 2, 2, 2, 3, 3, 4};
    private static final int MAX_MOVES = 200;

    /** Веса оценки поля (подобраны прогонами на компьютере), по порядку: высота клеток, накрытые пустоты,
     * заполненность ряда, высота стопки, опасная высота, длинные блоки наверху, блоки с ходом, занятые клетки,
     * почти полные ряды. */
    static final double[] WEIGHTS = {.27, .33, .38, .7, 230, .24, 1.9, -.32, -3};

    /** Блоки каждого возможного ряда: по байту-маске на блок. */
    private static final long[] BLOCKS = new long[1 << 16];

    static {
        for (int row = 0; row < BLOCKS.length; row++) {
            long blocks = 0;
            int shift = 0;
            for (int s = 0; s < W; ) {
                if ((row >> s & 1) == 0) {
                    s++;
                    continue;
                }
                int len = length(row, s);
                blocks |= (long) cells(s, len) << shift;
                shift += 8;
                s += len;
            }
            BLOCKS[row] = blocks;
        }
    }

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

    public static boolean stable(int[] rows) {
        for (int r = 0; r < H - 1; r++) {
            for (long b = BLOCKS[rows[r]]; b != 0; b >>>= 8) {
                if ((rows[r + 1] & (int) (b & 255)) == 0) return false;
            }
        }
        return true;
    }

    /** Все поля после одного хода; одинаковые — по одному разу. */
    private static final class Children {
        final int[][] rows = new int[MAX_MOVES][H];
        final long[] key = new long[MAX_MOVES];
        /** ряд | откуда | куда | длина | исчезло рядов — по 4 бита. */
        final int[] move = new int[MAX_MOVES];
        int count;

        void expand(int[] from) {
            count = 0;
            for (int r = 0; r < H; r++) {
                int occ = from[r] & 0xFF;
                for (long b = BLOCKS[from[r]]; b != 0; b >>>= 8) {
                    int mask = (int) (b & 255);
                    int s = Integer.numberOfTrailingZeros(mask), len = Integer.bitCount(mask);
                    for (int dir = -1; dir <= 1; dir += 2) {
                        for (int to = s + dir; to >= 0 && to + len <= W && count < MAX_MOVES; to += dir) {
                            int edge = dir < 0 ? to : to + len - 1;
                            if ((occ >> edge & 1) != 0) break;
                            int[] next = rows[count];
                            System.arraycopy(from, 0, next, 0, H);
                            take(next, r, s, len);
                            put(next, r, to, len);
                            int cleared = settle(next);
                            long k = hash(next) * 31 + cleared;
                            boolean seen = false;
                            for (int i = 0; i < count && !seen; i++) seen = key[i] == k;
                            if (seen) continue;
                            key[count] = k;
                            move[count] = r | s << 4 | to << 8 | len << 12 | cleared << 16;
                            count++;
                        }
                    }
                }
            }
        }
    }

    private static long hash(int[] rows) {
        long h = 0xcbf29ce484222325L;
        for (int row : rows) h = (h ^ row) * 0x100000001b3L;
        return h ^ h >>> 29;
    }

    /** Память поиска: заводится один раз на вызов. */
    private static final class Search {
        final Children children = new Children();
        final int[][] beam = new int[BEAM][H], fresh = new int[BEAM][H];
        final double[] beamGain = new double[BEAM], freshGain = new double[BEAM], freshScore = new double[BEAM];
        final long[] freshKey = new long[BEAM];
        final int[] tmp = new int[H];

        /**
         * Насколько хорошо можно доиграть поле, если ряды будут подниматься такими: на каждом шаге оставляется
         * несколько лучших цепочек, чтобы находить ходы, выгодные не сразу.
         */
        double playOut(int[] start, int[] line, int depth, int width) {
            System.arraycopy(start, 0, beam[0], 0, H);
            beamGain[0] = 0;
            int size = 1;
            double reached = 0, discount = 1;
            for (int step = 0; step < depth; step++, discount *= .9) {
                int found = 0;
                for (int b = 0; b < size; b++) {
                    children.expand(beam[b]);
                    for (int i = 0; i < children.count; i++) {
                        System.arraycopy(children.rows[i], 0, tmp, 0, H);
                        int rose = rise(tmp, line[step]);
                        if (rose < 0) continue;
                        double gain = beamGain[b] + ((children.move[i] >> 16) + rose) * ROW * discount;
                        double score = gain + value(tmp);
                        long key = hash(tmp);
                        int at = -1;
                        for (int k = 0; k < found && at < 0; k++) if (freshKey[k] == key) at = k;
                        if (at >= 0) {
                            if (score <= freshScore[at]) continue;
                        } else if (found < width) {
                            at = found++;
                        } else {
                            at = 0;
                            for (int k = 1; k < width; k++) if (freshScore[k] < freshScore[at]) at = k;
                            if (score <= freshScore[at]) continue;
                        }
                        System.arraycopy(tmp, 0, fresh[at], 0, H);
                        freshScore[at] = score;
                        freshGain[at] = gain;
                        freshKey[at] = key;
                    }
                }
                if (found == 0) {
                    // ходить нечем или любой ход проигрывает: чем раньше это случится, тем хуже
                    return DEATH * (1 - step * .08) + reached;
                }
                reached = 0;
                for (int k = 0; k < found; k++) {
                    System.arraycopy(fresh[k], 0, beam[k], 0, H);
                    beamGain[k] = freshGain[k];
                    reached = Math.max(reached, freshGain[k]);
                }
                size = found;
            }
            double best = -Double.MAX_VALUE;
            for (int k = 0; k < size; k++) best = Math.max(best, freshScore[k]);
            return best;
        }
    }

    /** Лучший ход или null, если сдвинуть нечего. next — следующий ряд (0, если полосок не видно). */
    public static Move best(int[] rows, int next) {
        Children roots = new Children();
        roots.expand(rows);
        int n = roots.count;
        if (n == 0) return null;
        // Одни и те же «будущие ряды» для всех ходов: так сравнение ходов честное, а ответ для позиции не меняется.
        Random random = new Random(Arrays.hashCode(rows) * 31L + next);
        int[][] future = new int[SAMPLES][DEPTH + 1];
        for (int[] line : future) {
            for (int i = 0; i < line.length; i++) line[i] = randomRow(random);
        }
        Search search = new Search();
        double[] score = new double[n];
        boolean[] deadly = new boolean[n];
        for (int i = 0; i < n; i++) score[i] = rate(search, roots, i, next, future, QUICK_SAMPLES, QUICK_DEPTH, 1, deadly);
        // лучшие по быстрой оценке — на глубокую проверку
        int finalists = Math.min(FINALISTS, n);
        int[] order = new int[n];
        for (int i = 0; i < n; i++) order[i] = i;
        for (int i = 0; i < finalists; i++) {
            for (int j = i + 1; j < n; j++) {
                if (score[order[j]] > score[order[i]]) {
                    int t = order[i];
                    order[i] = order[j];
                    order[j] = t;
                }
            }
        }
        int best = -1;
        double top = 0;
        for (int i = 0; i < finalists; i++) {
            int root = order[i];
            double s = rate(search, roots, root, next, future, SAMPLES, DEPTH, BEAM, deadly);
            if (best < 0 || s > top) {
                best = root;
                top = s;
            }
        }
        int m = roots.move[best];
        Move move = new Move();
        move.row = m & 15;
        move.from = m >> 4 & 15;
        move.to = m >> 8 & 15;
        move.len = m >> 12 & 15;
        move.cleared = m >> 16;
        move.deadly = deadly[best];
        return move;
    }

    /** Средний исход хода по всем вариантам будущих рядов; проигрышные варианты сильно тянут оценку вниз. */
    private static double rate(Search search, Children roots, int i, int next, int[][] future,
                               int samples, int depth, int width, boolean[] deadly) {
        double sum = 0;
        int deaths = 0;
        int[] board = new int[H];
        for (int k = 0; k < samples; k++) {
            int[] line = future[k];
            System.arraycopy(roots.rows[i], 0, board, 0, H);
            int rose = rise(board, next != 0 ? next : line[DEPTH]);
            double v = rose < 0 ? DEATH : rose * ROW + search.playOut(board, line, depth, width);
            if (v < DEATH / 2) deaths++;
            sum += v;
        }
        deadly[i] = deaths == samples;
        return (roots.move[i] >> 16) * ROW + sum / samples;
    }

    /** Снизу поднимается ряд. Возвращает, сколько рядов после этого исчезло, или -1 — поле переполнено. */
    static int rise(int[] rows, int row) {
        if ((rows[0] & 0xFF) != 0) return -1;
        System.arraycopy(rows, 1, rows, 0, H - 1);
        rows[H - 1] = row;
        return settle(rows);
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

    static void take(int[] rows, int r, int s, int len) {
        rows[r] &= ~(cells(s, len) | cells(s, len) << 8);
    }

    static void put(int[] rows, int r, int s, int len) {
        rows[r] |= cells(s, len) | cells(s, len - 1) << 8;
    }

    /** Падение всех блоков. */
    private static void fall(int[] rows) {
        boolean moved = true;
        while (moved) {
            moved = false;
            for (int r = H - 2; r >= 0; r--) {
                int row = rows[r];
                if (row == 0) continue;
                int below = rows[r + 1];
                for (long b = BLOCKS[row]; b != 0; b >>>= 8) {
                    int mask = (int) (b & 255);
                    if ((below & mask) == 0) {
                        row &= ~(mask | mask << 8);
                        below |= mask | (mask & mask >> 1) << 8;
                        moved = true;
                    }
                }
                rows[r] = row;
                rows[r + 1] = below;
            }
        }
    }

    /** Падение и исчезновение полных рядов, пока они есть. Возвращает число исчезнувших рядов. */
    static int settle(int[] rows) {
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
    static double value(int[] rows) {
        double[] k = WEIGHTS;
        double v = 0;
        int above = 0, top = 0, longCells = 0, filled = 0, near = 0;
        for (int r = 0; r < H; r++) {
            int occ = rows[r] & 0xFF;
            if (occ == 0) {
                v -= Integer.bitCount(above) * k[1];
                continue;
            }
            int height = H - r, n = Integer.bitCount(occ);
            if (top == 0) top = height;
            filled += n;
            if (n >= 6) near++;
            v -= n * height * height * k[0];
            v -= Integer.bitCount(above & ~occ) * k[1];
            above |= occ;
            v += n * n * k[2];
            for (long b = BLOCKS[rows[r]]; b != 0; b >>>= 8) {
                int len = Integer.bitCount((int) (b & 255));
                // длинный блок мешает тем сильнее, чем он выше
                if (len >= 3) longCells += (len - 2) * height;
                // блоку есть куда сдвинуться — это запас ходов
                int mask = (int) (b & 255);
                if (((mask << 1 & ~occ & 255) != 0) || ((mask >> 1 & ~occ) != 0)) v += k[6];
            }
        }
        v -= top * top * k[3];
        if (top >= 7) v -= (top - 6) * (top - 6) * k[4];
        v -= longCells * k[5];
        v -= filled * k[7];
        v += near * k[8];
        return v;
    }
}
