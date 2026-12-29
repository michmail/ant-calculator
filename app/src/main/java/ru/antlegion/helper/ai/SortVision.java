package ru.antlegion.helper.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import ru.antlegion.helper.core.SortCore;

/**
 * Распознавание Water Sort.
 *
 * Сначала ищет вертикальные стенки самих колб в двух областях игрового поля,
 * затем читает пиксели только внутри найденной геометрии. Верхние крышки,
 * подписи и палитра вне колб в распознавании цветов не участвуют.
 */
public final class SortVision {
    private SortVision() {}

    public static final class Flask {
        public float x, top, bottom, width;
        public String colors = "";
        public float confidence;
    }

    public static final class Reading {
        public final List<Flask> flasks = new ArrayList<Flask>();
        public int capacity = 4;
        public float confidence;

        public String[] state() {
            String[] out = new String[flasks.size()];
            for (int i = 0; i < out.length; i++) out[i] = flasks.get(i).colors;
            return out;
        }
    }

    // Старые позиции используются только как резерв, если контур стекла не найден.
    private static final float[] TOP_X = {.138f,.285f,.429f,.574f,.716f,.861f};
    private static final float[] BOTTOM_X = {.356f,.501f,.646f};

    private static int pixel(int[] p, int w, int h, int x, int y) {
        return p[Math.max(0, Math.min(h - 1, y)) * w + Math.max(0, Math.min(w - 1, x))];
    }

    private static int ch(int c, int shift) { return (c >> shift) & 255; }

    private static int dist(int a, int b) {
        int r = ch(a, 16) - ch(b, 16);
        int g = ch(a, 8) - ch(b, 8);
        int bl = ch(a, 0) - ch(b, 0);
        return r * r + g * g + bl * bl;
    }

    private static int gray(int c) {
        return (ch(c, 16) * 30 + ch(c, 8) * 59 + ch(c, 0) * 11) / 100;
    }

    private static int median(List<Integer> values) {
        if (values.isEmpty()) return 0;
        Collections.sort(values);
        return values.get(values.size() / 2);
    }

    private static int sample(int[] p, int w, int h, int cx, int cy, int rx, int ry) {
        ArrayList<Integer> rs = new ArrayList<Integer>();
        ArrayList<Integer> gs = new ArrayList<Integer>();
        ArrayList<Integer> bs = new ArrayList<Integer>();
        int sx = Math.max(1, rx / 3), sy = Math.max(1, ry / 3);
        for (int y = cy - ry; y <= cy + ry; y += sy) {
            for (int x = cx - rx; x <= cx + rx; x += sx) {
                int c = pixel(p, w, h, x, y);
                rs.add(ch(c, 16));
                gs.add(ch(c, 8));
                bs.add(ch(c, 0));
            }
        }
        return (median(rs) << 16) | (median(gs) << 8) | median(bs);
    }

    private static final class Candidate {
        final int left, right, center;
        final float score;
        Candidate(int l, int r, float s) {
            left = l;
            right = r;
            center = (l + r) / 2;
            score = s;
        }
        int width() { return right - left; }
    }

    private static final class Edge {
        final int x;
        final float score;
        Edge(int x, float score) { this.x = x; this.score = score; }
    }

    /**
     * Стенки колбы остаются почти вертикальными на большей части её корпуса.
     * Поэтому оценивается вертикальная устойчивость градиента по X, а не
     * отдельные горизонтальные крышки/ободки.
     */
    private static List<Candidate> detectFlasks(int[] p, int w, int h, float nt, float nb) {
        int top = Math.round(nt * h);
        int bottom = Math.round(nb * h);
        int inset = Math.max(4, (bottom - top) / 10);
        int y0 = top + inset, y1 = bottom - inset;
        int stepY = Math.max(2, (y1 - y0) / 12);
        int x0 = Math.round(w * .045f), x1 = Math.round(w * .955f);
        float[] scores = new float[x1 - x0 + 1];

        for (int x = x0; x <= x1; x++) {
            float sum = 0;
            int n = 0;
            for (int y = y0; y <= y1; y += stepY) {
                int a = gray(pixel(p, w, h, x - 2, y));
                int b = gray(pixel(p, w, h, x + 2, y));
                int c = gray(pixel(p, w, h, x - 4, y));
                int d = gray(pixel(p, w, h, x + 4, y));
                sum += Math.max(Math.abs(a - b), Math.abs(c - d) * .55f);
                n++;
            }
            scores[x - x0] = n == 0 ? 0 : sum / n;
        }

        ArrayList<Edge> edges = new ArrayList<Edge>();
        for (int i = 2; i < scores.length - 2; i++) {
            float s = scores[i];
            if (s < 13f || s < scores[i - 1] || s < scores[i + 1]) continue;
            int x = x0 + i;
            if (!edges.isEmpty() && x - edges.get(edges.size() - 1).x < Math.max(3, w / 180)) {
                Edge prev = edges.get(edges.size() - 1);
                if (s > prev.score) edges.set(edges.size() - 1, new Edge(x, s));
            } else {
                edges.add(new Edge(x, s));
            }
        }

        ArrayList<Candidate> pairs = new ArrayList<Candidate>();
        int minWidth = Math.max(8, Math.round(w * .026f));
        int maxWidth = Math.max(minWidth + 2, Math.round(w * .075f));
        for (int i = 0; i < edges.size(); i++) {
            Edge left = edges.get(i);
            for (int j = i + 1; j < edges.size(); j++) {
                Edge right = edges.get(j);
                int width = right.x - left.x;
                if (width > maxWidth) break;
                if (width < minWidth) continue;
                float balance = Math.min(left.score, right.score) / Math.max(left.score, right.score);
                if (balance < .30f) continue;
                pairs.add(new Candidate(left.x, right.x,
                    (left.score + right.score) * .5f * (.65f + .35f * balance)));
            }
        }

        Collections.sort(pairs, new Comparator<Candidate>() {
            @Override public int compare(Candidate a, Candidate b) {
                return Float.compare(b.score, a.score);
            }
        });

        ArrayList<Candidate> selected = new ArrayList<Candidate>();
        int minGap = Math.max(12, Math.round(w * .065f));
        for (Candidate c : pairs) {
            boolean overlaps = false;
            for (Candidate old : selected) {
                if (Math.abs(c.center - old.center) < minGap) {
                    overlaps = true;
                    break;
                }
            }
            if (!overlaps) selected.add(c);
            if (selected.size() >= SortCore.MAX_FLASKS) break;
        }
        Collections.sort(selected, new Comparator<Candidate>() {
            @Override public int compare(Candidate a, Candidate b) {
                return Integer.compare(a.center, b.center);
            }
        });
        return selected;
    }

    private static ArrayList<Candidate> fallback(float[] xs, int w) {
        ArrayList<Candidate> out = new ArrayList<Candidate>();
        int half = Math.max(5, Math.round(w * .022f));
        for (float nx : xs) {
            int cx = Math.round(nx * w);
            out.add(new Candidate(cx - half, cx + half, 1f));
        }
        return out;
    }

    private static final class Cell {
        final int rgb, flask, level;
        final boolean occupied;
        Cell(int rgb, int flask, int level, boolean occupied) {
            this.rgb = rgb;
            this.flask = flask;
            this.level = level;
            this.occupied = occupied;
        }
    }

    private static final class Cluster {
        double r, g, b;
        int n;
        Cluster(int c) {
            r = ch(c, 16); g = ch(c, 8); b = ch(c, 0); n = 1;
        }
        int rgb() {
            return ((int)Math.round(r) << 16) | ((int)Math.round(g) << 8) | (int)Math.round(b);
        }
        void add(int c) {
            n++;
            r += (ch(c, 16) - r) / n;
            g += (ch(c, 8) - g) / n;
            b += (ch(c, 0) - b) / n;
        }
    }

    private static void readRow(int[] p, int w, int h, Reading out,
                                List<Cell> cells, List<Candidate> candidates,
                                float nt, float nb) {
        int rowTop = Math.round(nt * h);
        int rowBottom = Math.round(nb * h);
        int rowHeight = rowBottom - rowTop;
        int cell = Math.max(4, rowHeight / out.capacity);

        for (Candidate candidate : candidates) {
            int cx = candidate.center;
            int tubeWidth = candidate.width();
            int halfWidth = Math.max(2, Math.round(tubeWidth * .23f));
            int top = rowTop + Math.max(2, rowHeight / 14); // ниже крышки и верхнего ободка
            int bottom = rowBottom - Math.max(2, rowHeight / 18);
            Flask f = new Flask();
            f.x = cx;
            f.top = top;
            f.bottom = bottom;
            f.width = tubeWidth;
            int fi = out.flasks.size();

            for (int level = 0; level < out.capacity; level++) {
                int cy = bottom - Math.round((level + .5f) * ((bottom - top) / (float)out.capacity));
                int ry = Math.max(2, cell / 5);
                int rgb = sample(p, w, h, cx, cy, halfWidth, ry);
                int sideOffset = Math.max(halfWidth + 3, Math.round(tubeWidth * .62f));
                int sideRadius = Math.max(1, Math.round(tubeWidth * .07f));
                int left = sample(p, w, h, cx - sideOffset, cy, sideRadius, ry);
                int right = sample(p, w, h, cx + sideOffset, cy, sideRadius, ry);
                int bg = (((ch(left, 16) + ch(right, 16)) / 2) << 16)
                    | (((ch(left, 8) + ch(right, 8)) / 2) << 8)
                    | ((ch(left, 0) + ch(right, 0)) / 2);
                // Порог мягче прежнего: распознаёт светлые/пастельные оттенки,
                // но не считает стеклянный контур цветной жидкостью.
                boolean occupied = dist(rgb, bg) > 24 * 24 * 3;
                cells.add(new Cell(rgb, fi, level, occupied));
            }
            out.flasks.add(f);
        }
    }

    /** Калибровка только по ячейкам внутри уже найденных колб. */
    private static boolean assignColors(Reading out, List<Cell> cells) {
        ArrayList<Cluster> palette = new ArrayList<Cluster>();
        int[] assigned = new int[cells.size()];
        final int threshold = 31 * 31 * 3;

        for (int i = 0; i < cells.size(); i++) {
            Cell c = cells.get(i);
            if (!c.occupied) {
                assigned[i] = -1;
                continue;
            }
            int best = -1, bestD = Integer.MAX_VALUE;
            for (int k = 0; k < palette.size(); k++) {
                int d = dist(c.rgb, palette.get(k).rgb());
                if (d < bestD) { bestD = d; best = k; }
            }
            if (best < 0 || bestD > threshold) {
                if (palette.size() >= SortCore.KEYS.length()) return false;
                palette.add(new Cluster(c.rgb));
                best = palette.size() - 1;
            } else {
                palette.get(best).add(c.rgb);
            }
            assigned[i] = best;
        }

        char[][] states = new char[out.flasks.size()][out.capacity];
        boolean[][] occupied = new boolean[out.flasks.size()][out.capacity];
        for (int i = 0; i < cells.size(); i++) {
            Cell c = cells.get(i);
            occupied[c.flask][c.level] = c.occupied;
            if (assigned[i] >= 0) states[c.flask][c.level] = SortCore.KEYS.charAt(assigned[i]);
        }

        float confidenceSum = 0;
        for (int fi = 0; fi < out.flasks.size(); fi++) {
            StringBuilder state = new StringBuilder();
            boolean gap = false;
            int filled = 0;
            for (int level = 0; level < out.capacity; level++) {
                if (occupied[fi][level]) {
                    if (gap) return false; // жидкость не может висеть над пустой нижней ячейкой
                    state.append(states[fi][level]);
                    filled++;
                } else {
                    gap = true;
                }
            }
            Flask flask = out.flasks.get(fi);
            flask.colors = state.toString();
            flask.confidence = .90f + .10f * (filled / (float)out.capacity);
            confidenceSum += flask.confidence;
        }
        out.confidence = out.flasks.isEmpty() ? 0f : confidenceSum / out.flasks.size();
        return true;
    }

    public static Reading read(int[] p, int w, int h) {
        if (p == null || w < 240 || h < 400 || p.length < w * h) return null;
        Reading out = new Reading();
        ArrayList<Cell> cells = new ArrayList<Cell>();

        List<Candidate> top = detectFlasks(p, w, h, .306f, .444f);
        List<Candidate> bottom = detectFlasks(p, w, h, .522f, .660f);

        // Резерв для старого макета: динамический поиск имеет приоритет.
        if (top.size() == 0) top = fallback(TOP_X, w);
        if (bottom.size() == 0) bottom = fallback(BOTTOM_X, w);

        if (top.size() + bottom.size() < SortCore.MIN_FLASKS
                || top.size() + bottom.size() > SortCore.MAX_FLASKS) return null;

        readRow(p, w, h, out, cells, top, .306f, .444f);
        readRow(p, w, h, out, cells, bottom, .522f, .660f);

        if (!assignColors(out, cells)) return null;
        int total = 0;
        for (Flask f : out.flasks) total += f.colors.length();
        if (total == 0) return null;
        return out;
    }
}
