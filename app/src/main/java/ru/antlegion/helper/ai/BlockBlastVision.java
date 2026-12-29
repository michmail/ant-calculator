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
        /** Цвет клетки 0xRRGGBB (для названия блока). */
        public final int[] colors = new int[W * H];
    }

    private static volatile Reading last;

    public static synchronized Reading read(int[] p, int w, int h) {
        Reading prev = last;
        float[] g = null;
        if (prev != null && edges(p, w, h, prev.left, prev.top, prev.cell) >= .9f) g = new float[] {prev.left, prev.top, prev.cell};
        if (g == null) g = find(p, w, h);
        if (g == null) return null;
        Reading r = new Reading();
        r.left = g[0];
        r.top = g[1];
        r.cell = g[2];
        cells(p, w, h, r);
        next(p, w, h, r);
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

    private static void cells(int[] p, int w, int h, Reading r) {
        float c = r.cell;
        for (int row = 0; row < H; row++) {
            int bits = 0;
            for (int col = 0; col < W; col++) {
                int hit = 0, sr = 0, sg = 0, sb = 0;
                for (int i = 0; i < 5; i++) {
                    for (int j = 0; j < 5; j++) {
                        int px = pixel(p, w, h, r.left + (col + .3f + .1f * i) * c, r.top + (row + .3f + .1f * j) * c);
                        int red = px >> 16 & 255, gr = px >> 8 & 255, blue = px & 255;
                        int v = Math.max(red, Math.max(gr, blue));
                        int low = Math.min(red, Math.min(gr, blue));
                        // Любой достаточно выраженный оттенок: включая пастельные радужные блоки.
                        if (v >= 65 && v - low >= Math.max(18, v * 12 / 100)) {
                            hit++;
                            sr += red;
                            sg += gr;
                            sb += blue;
                        }
                    }
                }
                if (hit < 10) continue;
                bits |= 1 << col;
                r.colors[row * W + col] = (sr / hit) << 16 | (sg / hit) << 8 | (sb / hit);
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

    /** Цветной пиксель: любой заметный оттенок, а не только оранжевый. */
    private static boolean chromatic(int px) {
        int red = px >> 16 & 255, gr = px >> 8 & 255, blue = px & 255;
        int max = Math.max(red, Math.max(gr, blue));
        int min = Math.min(red, Math.min(gr, blue));
        return max >= 68 && max - min >= Math.max(18, max * 12 / 100);
    }

    /** Считывает полоски следующего ряда несколькими горизонтальными сэмплами. */
    private static void next(int[] p, int w, int h, Reading r) {
        float c = r.cell, bottom = r.top + H * c;
        float line = -1; int most = 0;
        // Полоски расположены сразу под сеткой; кнопки ниже не захватываем.
        float scanEnd = Math.min(h, bottom + c * .68f);
        for (float y = bottom + c * .06f; y < scanEnd; y += 1.5f) {
            int n = 0;
            for (float x = r.left; x < r.left + W * c; x += 2) if (chromatic(pixel(p,w,h,x,y))) n++;
            if (n > most) { most = n; line = y; }
        }
        r.next = 0;
        if (line < 0 || most < Math.max(7,(int)(c*.8f))) return;
        int bits = 0;
        for (int col=0; col<W; col++) {
            int hit=0, samples=0;
            for (int iy=-3; iy<=3; iy++) {
                float y=line+iy*Math.max(1f,c*.018f);
                for (int ix=0; ix<11; ix++) {
                    float x=r.left+(col+.12f+.76f*ix/10f)*c; samples++;
                    if (chromatic(pixel(p,w,h,x,y))) hit++;
                }
            }
            if (hit>=samples*.28f) bits|=1<<col;
        }
        // Соседние клетки объединяются только при отсутствии тёмного зазора.
        for (int col=0; col+1<W; col++) {
            if ((bits>>col&3)!=3) continue;
            int dark=0,samples=0; float bx=r.left+(col+1)*c;
            for (int iy=-3; iy<=3; iy++) {
                float y=line+iy*Math.max(1f,c*.018f);
                for (int ix=-3; ix<=3; ix++) {
                    int px=pixel(p,w,h,bx+ix*Math.max(1f,c*.018f),y); samples++;
                    if (value(px)<92) dark++;
                }
            }
            if (dark<samples*.38f) bits|=1<<(8+col);
        }
        r.next=bits;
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

    /** Ход для показа: рамка на блоке и рамки клеток, куда его сдвинуть. */
    public static AiDecision decide(Reading r) {
        if (r == null) return AiDecision.waitAndLook("Блокбаст: ищу поле 8×10.");
        if (!BlockBlastSolver.stable(r.rows)) return AiDecision.waitAndLook("Блоки ещё падают…");
        BlockBlastSolver.Move m = BlockBlastSolver.best(r.rows, r.next);
        if (m == null) return AiDecision.waitAndLook("Двигать пока нечего.");
        float c = r.cell, in = c * .18f;
        float y = r.top + m.row * c, x = r.left + m.from * c, tx = r.left + m.to * c;
        int shift = m.to - m.from;
        String text = "Перетащите блок в рамке (ряд " + (H - m.row) + " снизу) "
            + (shift > 0 ? "вправо" : "влево") + " на " + Math.abs(shift)
            + " клеток. Рамка — откуда брать; подсвеченные клетки — куда поставить";
        if (m.cleared > 0) text += " — исчезнет рядов: " + m.cleared;
        if (r.next == 0) text += ". Следующий ряд не распознан — расчёт без него";
        if (m.deadly) text += ". Внимание: после хода поле может переполниться";
        AiAction a = AiAction.swipe(x + m.len * c / 2, y + c / 2, tx + m.len * c / 2, y + c / 2, 300, text);
        a.cells = new float[m.len][];
        for (int i = 0; i < m.len; i++) a.cells[i] = new float[] {tx + i * c, y, c};
        a.source = new float[] {x + in, y + in, m.len * c - 2 * in, c - 2 * in};
        return AiDecision.act(text, a);
    }
}
