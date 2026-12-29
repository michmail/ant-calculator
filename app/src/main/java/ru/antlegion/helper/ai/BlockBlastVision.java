package ru.antlegion.helper.ai;

import java.util.ArrayList;
import java.util.List;

import ru.antlegion.helper.core.BlockBlastSolver;

/** Читает с кадра игры поле «Блокбаста» 8×10, блоки и следующий ряд. Чистая Java: проверяется на компьютере. */
public final class BlockBlastVision {
    private static final int W = BlockBlastSolver.W, H = BlockBlastSolver.H;

    private BlockBlastVision() {
    }

    public static final class Reading {
        public float left, top, cell;
        /** Ряды в формате решателя. */
        public final int[] rows = new int[H];
        /** Следующий ряд по полоскам под полем (0 — не видно). */
        public int next;
        /** Экран залит красным (игра предупреждает, что поле почти полное). */
        public boolean tinted;
        /** Цвет клетки 0xRRGGBB (для названия блока). */
        public final int[] colors = new int[W * H];
        /** Переливающаяся клетка: в ней много почти белых точек. */
        public final boolean[] pale = new boolean[W * H];
    }

    private static volatile Reading last;
    private static int[] clean;

    public static synchronized Reading read(int[] p, int w, int h) {
        Reading prev = last;
        float[] g = null;
        int[] empty = null;
        if (prev != null) {
            // во время красного мигания сетку по кадру не найти, а само поле никуда не сдвинулось
            empty = redEmpty(p, w, h, prev.left, prev.top, prev.cell);
            if (empty != null || edges(p, w, h, prev.left, prev.top, prev.cell) >= .9f) g = new float[] {prev.left, prev.top, prev.cell};
        }
        if (g == null) g = find(p, w, h);
        if (g == null) return null;
        Reading r = new Reading();
        r.left = g[0];
        r.top = g[1];
        r.cell = g[2];
        r.tinted = empty != null;
        // красный слой сначала вычитается из кадра, дальше поле читается как обычно
        int[] q = empty == null ? p : untint(p, w, h, r, empty);
        cells(q, w, h, r);
        next(q, w, h, r);
        last = r;
        return r;
    }

    private static float[] find(int[] p, int w, int h) {
        float min = w / 9.8f, max = Math.min(w / 8.1f, h / 11f);
        List<float[]> rough = new ArrayList<float[]>(); // {оценка, x, y, клетка}
        for (float c = min; c <= max; c += Math.max(.8f, c / 90f)) {
            float step = Math.max(2f, c / 7f);
            for (float y = h * .05f; y + c * H <= h; y += step) {
                for (float x = 0; x + c * W <= w; x += step) {
                    float s = centers(p, w, h, x, y, c);
                    if (s < .7f) continue;
                    keep(rough, s, x, y, c);
                }
            }
        }
        float best = .86f;
        float[] found = null;
        for (float[] sum : rough) {
            float[] f = {sum[0], sum[1] / sum[4], sum[2] / sum[4], sum[3] / sum[4]};
            float reach = f[3] / 5f;
            float top = 0, sx = 0, sy = 0;
            int ties = 0;
            float bc = 0;
            for (float c = f[3] - 1.2f; c <= f[3] + 1.2f; c += .3f) {
                for (float y = f[2] - reach; y <= f[2] + reach; y += 1) {
                    for (float x = f[1] - reach; x <= f[1] + reach; x += 1) {
                        float s = edges(p, w, h, x, y, c);
                        if (s > top + .0001f) {
                            top = s;
                            bc = c;
                            sx = x;
                            sy = y;
                            ties = 1;
                        } else if (s >= top - .0001f && s > 0 && c == bc) {
                            sx += x;
                            sy += y;
                            ties++;
                        }
                    }
                }
            }
            if (top > best) {
                best = top;
                found = new float[] {sx / ties, sy / ties, bc};
            }
        }
        return found;
    }

    /**
     * Кандидат — это {оценка, сумма x, сумма y, сумма клеток, сколько точек}: равные оценки образуют «площадку»
     * вокруг настоящего положения, поэтому берётся её середина.
     */
    private static void keep(List<float[]> list, float s, float x, float y, float c) {
        for (float[] f : list) {
            if (Math.abs(f[1] / f[4] - x) < c * .6f && Math.abs(f[2] / f[4] - y) < c * .6f && Math.abs(f[3] / f[4] - c) < c / 10) {
                if (s > f[0] + .001f) {
                    f[0] = s;
                    f[1] = x;
                    f[2] = y;
                    f[3] = c;
                    f[4] = 1;
                } else if (s >= f[0] - .001f) {
                    f[1] += x;
                    f[2] += y;
                    f[3] += c;
                    f[4]++;
                }
                return;
            }
        }
        float[] add = {s, x, y, c, 1};
        if (list.size() < 8) {
            list.add(add);
            return;
        }
        int worst = 0;
        for (int i = 1; i < list.size(); i++) if (list.get(i)[0] < list.get(worst)[0]) worst = i;
        if (s > list.get(worst)[0]) list.set(worst, add);
    }

    private static int pixel(int[] p, int w, int h, float x, float y) {
        int ix = Math.max(0, Math.min(w - 1, (int) x)), iy = Math.max(0, Math.min(h - 1, (int) y));
        return p[iy * w + ix];
    }

    private static int value(int c) {
        return Math.max(c >> 16 & 255, Math.max(c >> 8 & 255, c & 255));
    }

    private static int green(int c) {
        return c >> 8 & 255;
    }

    /** Насколько середины пустых клеток похожи на шахматную доску: соседние отличаются по яркости в нужную сторону. */
    private static float centers(int[] p, int w, int h, float x, float y, float c) {
        int good = 0, all = 0;
        int[] g = new int[W * H];
        for (int k = 0; k < 4; k++) {
            float ox = (k & 1) == 0 ? .22f : .78f, oy = (k & 2) == 0 ? .22f : .78f;
            for (int r = 0; r < H; r++) {
                for (int col = 0; col < W; col++) {
                    int px = pixel(p, w, h, x + (col + ox) * c, y + (r + oy) * c);
                    g[r * W + col] = value(px) < 95 ? green(px) : -1;
                }
            }
            for (int r = 0; r < H; r++) {
                for (int col = 0; col < W; col++) {
                    int a = g[r * W + col];
                    if (a < 0) continue;
                    int sign = (r + col) % 2 == 0 ? 1 : -1;
                    if (col + 1 < W && g[r * W + col + 1] >= 0) {
                        all++;
                        if ((a - g[r * W + col + 1]) * sign >= 8) good++;
                    }
                    if (r + 1 < H && g[r * W + col + W] >= 0) {
                        all++;
                        if ((a - g[r * W + col + W]) * sign >= 8) good++;
                    }
                }
            }
        }
        return all < 160 ? 0 : good / (float) all;
    }

    /** То же по точкам вплотную к границам клеток: показывает точное положение сетки. */
    private static float edges(int[] p, int w, int h, float x, float y, float c) {
        if (x < -2 || y < 0 || x + c * W > w + 2 || y + c * H > h) return 0;
        float d = c * .035f;
        int good = 0, all = 0;
        for (int r = 0; r < H; r++) {
            for (int col = 0; col < W; col++) {
                int sign = (r + col) % 2 == 0 ? 1 : -1;
                if (col + 1 < W) {
                    float bx = x + (col + 1) * c;
                    for (float fy = .12f; fy < 1; fy += .76f) {
                        int a = pixel(p, w, h, bx - d, y + (r + fy) * c), b = pixel(p, w, h, bx + d, y + (r + fy) * c);
                        if (value(a) >= 95 || value(b) >= 95) continue;
                        all++;
                        if ((green(a) - green(b)) * sign >= 8) good++;
                    }
                }
                if (r + 1 < H) {
                    float by = y + (r + 1) * c;
                    for (float fx = .12f; fx < 1; fx += .76f) {
                        int a = pixel(p, w, h, x + (col + fx) * c, by - d), b = pixel(p, w, h, x + (col + fx) * c, by + d);
                        if (value(a) >= 95 || value(b) >= 95) continue;
                        all++;
                        if ((green(a) - green(b)) * sign >= 8) good++;
                    }
                }
            }
        }
        return all < 80 ? 0 : good / (float) all;
    }

    /** Тёмная пустая клетка поля без красного слоя. */
    private static final int EMPTY_R = 29, EMPTY_G = 36, EMPTY_B = 28;

    private static int sum(int c) {
        return (c >> 16 & 255) + (c >> 8 & 255) + (c & 255);
    }

    /**
     * Если поле залито красным, возвращает цвет пустой клетки в каждом столбце (это самая тёмная клетка столбца),
     * иначе null. Обычная пустая клетка зелёная, поэтому красный перевес бывает только во время мигания.
     */
    private static int[] redEmpty(int[] p, int w, int h, float x, float y, float c) {
        if (x < -2 || y < 0 || x + c * W > w + 2 || y + c * H > h) return null;
        int[] out = new int[W];
        int darkest = 0xFFFFFF, red = 0;
        for (int col = 0; col < W; col++) {
            int best = 0xFFFFFF;
            for (int row = 0; row < H; row++) {
                int[] q = new int[5];
                for (int i = 0; i < 5; i++) {
                    q[i] = pixel(p, w, h, x + (col + (i == 4 ? .5f : i % 2 == 0 ? .38f : .62f)) * c,
                        y + (row + (i == 4 ? .5f : i < 2 ? .38f : .62f)) * c);
                }
                int mid = median(q);
                if (sum(mid) < sum(best)) best = mid;
            }
            out[col] = best;
            if (sum(best) < sum(darkest)) darkest = best;
        }
        for (int col = 0; col < W; col++) {
            // столбец без единой пустой клетки: берём самую тёмную клетку всего поля
            if (sum(out[col]) > sum(darkest) * 3 / 2) out[col] = darkest;
            int e = out[col], r = e >> 16 & 255, g = e >> 8 & 255, b = e & 255;
            if (r > g + 15 && r > b + 15 && g < 75 && b < 75) red++;
        }
        return red >= 6 ? out : null;
    }

    private static int median(int[] q) {
        for (int i = 1; i < q.length; i++) {
            for (int j = i; j > 0 && sum(q[j]) < sum(q[j - 1]); j--) {
                int t = q[j];
                q[j] = q[j - 1];
                q[j - 1] = t;
            }
        }
        return q[q.length / 2];
    }

    /**
     * Копия кадра без красного слоя. По пустой клетке столбца видно, насколько слой приглушил цвета (по зелёному)
     * и сколько добавил красного.
     */
    private static int[] untint(int[] p, int w, int h, Reading r, int[] empty) {
        if (clean == null || clean.length < w * h) clean = new int[w * h];
        System.arraycopy(p, 0, clean, 0, w * h);
        int x0 = Math.max(0, (int) r.left), x1 = Math.min(w, (int) (r.left + W * r.cell) + 1);
        int y0 = Math.max(0, (int) r.top), y1 = Math.min(h, (int) (r.top + (H + 1) * r.cell) + 1);
        for (int col = 0; col < W; col++) {
            int e = empty[col];
            float keep = Math.max(.2f, Math.min(1f, (e >> 8 & 255) / (float) EMPTY_G));
            float addR = (e >> 16 & 255) - EMPTY_R * keep, addG = (e >> 8 & 255) - EMPTY_G * keep, addB = (e & 255) - EMPTY_B * keep;
            int from = col == 0 ? x0 : Math.max(x0, (int) (r.left + col * r.cell));
            int to = col == W - 1 ? x1 : Math.min(x1, (int) (r.left + (col + 1) * r.cell));
            for (int y = y0; y < y1; y++) {
                for (int x = from; x < to; x++) {
                    int px = p[y * w + x];
                    int red = channel(((px >> 16 & 255) - addR) / keep);
                    int green = channel(((px >> 8 & 255) - addG) / keep);
                    int blue = channel(((px & 255) - addB) / keep);
                    clean[y * w + x] = 0xFF000000 | red << 16 | green << 8 | blue;
                }
            }
        }
        return clean;
    }

    private static int channel(float v) {
        return v <= 0 ? 0 : v >= 255 ? 255 : (int) (v + .5f);
    }

    private static void cells(int[] p, int w, int h, Reading r) {
        float c = r.cell;
        for (int row = 0; row < H; row++) {
            int bits = 0;
            for (int col = 0; col < W; col++) {
                int hit = 0, white = 0, sr = 0, sg = 0, sb = 0;
                for (int i = 0; i < 5; i++) {
                    for (int j = 0; j < 5; j++) {
                        int px = pixel(p, w, h, r.left + (col + .3f + .1f * i) * c, r.top + (row + .3f + .1f * j) * c);
                        int v = value(px), low = Math.min(px >> 16 & 255, Math.min(px >> 8 & 255, px & 255));
                        // насыщенный цвет или очень светлый: у радужного блока середина почти белая
                        boolean vivid = (v - low) * 100 >= v * 40;
                        if (v >= 140 || v >= 100 && vivid) {
                            hit++;
                            if (!vivid) white++;
                            sr += px >> 16 & 255;
                            sg += px >> 8 & 255;
                            sb += px & 255;
                        }
                    }
                }
                if (hit < 15) continue;
                bits |= 1 << col;
                r.colors[row * W + col] = (sr / hit) << 16 | (sg / hit) << 8 | (sb / hit);
                r.pale[row * W + col] = white * 3 >= hit;
            }
            for (int col = 0; col + 1 < W; col++) {
                if ((bits >> col & 3) != 3) continue;
                if (!seam(p, w, h, r.left + (col + 1) * c, r.top + row * c, c)) bits |= 1 << (8 + col);
            }
            r.rows[row] = bits;
        }
    }

    /** Есть ли на границе клеток тёмный зазор между двумя блоками. */
    private static boolean seam(int[] p, int w, int h, float x, float y, float c) {
        int dark = 0;
        for (float fy = .35f; fy <= .66f; fy += .15f) {
            for (float dx = -c * .08f; dx <= c * .08f; dx += 1) {
                if (value(pixel(p, w, h, x + dx, y + fy * c)) < 90) {
                    dark++;
                    break;
                }
            }
        }
        return dark >= 2;
    }

    private static boolean orange(int px) {
        int red = px >> 16 & 255, g = px >> 8 & 255, b = px & 255;
        return red > 130 && g > 80 && g < 180 && b < 80 && red - g > 25;
    }

    private static void next(int[] p, int w, int h, Reading r) {
        float c = r.cell, bottom = r.top + H * c;
        float line = -1;
        int most = (int) (c * .4f);
        for (float y = bottom + c * .12f; y < bottom + c * .7f && y < h; y += 2) {
            int n = 0;
            for (float x = r.left; x < r.left + W * c; x += 2) if (orange(pixel(p, w, h, x, y))) n += 2;
            if (n > most) {
                most = n;
                line = y;
            }
        }
        r.next = 0;
        if (line < 0) return;
        int bits = 0;
        for (int col = 0; col < W; col++) {
            int hit = 0;
            for (int i = 0; i < 8; i++) if (orange(pixel(p, w, h, r.left + (col + .2f + .6f * i / 7f) * c, line))) hit++;
            if (hit >= 5) bits |= 1 << col;
        }
        for (int col = 0; col + 1 < W; col++) {
            if ((bits >> col & 3) != 3) continue;
            boolean joined = true;
            for (float dx = -c * .05f; dx <= c * .05f; dx += 1) joined &= orange(pixel(p, w, h, r.left + (col + 1) * c + dx, line));
            if (joined) bits |= 1 << (8 + col);
        }
        // сплошного полного ряда игра не выдаёт: значит, это не полоски
        r.next = (bits & 0xFF) == 0xFF && bits >> 8 == 0x7F ? 0 : bits;
    }

    private static String name(int rgb) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        int max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        if (max == min) return "";
        float hue = max == r ? 60f * (g - b) / (max - min) : max == g ? 120 + 60f * (b - r) / (max - min) : 240 + 60f * (r - g) / (max - min);
        if (hue < 0) hue += 360;
        if (hue < 18 || hue >= 345) return "красный ";
        if (hue < 65) return "жёлтый ";
        if (hue < 160) return "зелёный ";
        if (hue < 225) return "голубой ";
        if (hue < 290) return "фиолетовый ";
        return "розовый ";
    }

    /** Название цвета блока; радужный — если клетки разного цвета или много белёсых точек. */
    private static String blockName(Reading r, int row, int from, int len) {
        String first = name(r.colors[row * W + from]);
        for (int i = 0; i < len; i++) {
            if (r.pale[row * W + from + i] || !first.equals(name(r.colors[row * W + from + i]))) return "радужный ";
        }
        return first;
    }

    /** Ход для показа: рамка на блоке и рамки клеток, куда его сдвинуть. */
    public static AiDecision decide(Reading r) {
        if (r == null) return AiDecision.waitAndLook("Блокбаст: ищу поле 8×10.");
        if (!BlockBlastSolver.stable(r.rows)) return AiDecision.waitAndLook("Блоки ещё падают…");
        BlockBlastSolver.Move m = BlockBlastSolver.best(r.rows, r.next);
        if (m == null) return AiDecision.waitAndLook("Двигать пока нечего.");
        float c = r.cell, in = c * .18f;
        float y = r.top + m.row * c, x = r.left + m.from * c, tx = r.left + m.to * c;
        int shift = m.to - m.from;
        String text = "Сдвиньте " + blockName(r, m.row, m.from, m.len) + "блок (ряд " + (H - m.row) + " снизу) "
            + (shift > 0 ? "вправо" : "влево") + " на " + Math.abs(shift);
        if (m.cleared > 0) text += " — исчезнет рядов: " + m.cleared;
        if (m.deadly) text += ". Безопасного хода нет";
        AiAction a = AiAction.swipe(x + m.len * c / 2, y + c / 2, tx + m.len * c / 2, y + c / 2, 300, text);
        a.cells = new float[m.len][];
        for (int i = 0; i < m.len; i++) a.cells[i] = new float[] {tx + i * c, y, c};
        a.source = new float[] {x + in, y + in, m.len * c - 2 * in, c - 2 * in};
        return AiDecision.act(text, a);
    }
}
