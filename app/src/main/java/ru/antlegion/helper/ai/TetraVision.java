package ru.antlegion.helper.ai;

import java.util.ArrayList;
import java.util.List;

/**
 * Чтение экрана «Тетрамино» именно из игры. Чистая Java, без сети и Android.
 *
 * Поле ищется по приметам игры: пустые клетки квадратов 3×3 идут в шахматном порядке (тёмный/светлый),
 * занятые клетки — яркие цветные блоки. Фигуры ищутся в тёмном лотке под полем.
 */
public final class TetraVision {
    public static final class Reading {
        public int left, top;
        public float cell;
        /** 81 клетка: 1 — занято. */
        public final int[] board = new int[81];
        /** null — слот пуст (фигура уже поставлена). */
        public final int[][][] pieces = new int[3][][];
        public final float[] slotX = new float[3], slotY = new float[3];
        /** false — в каком-то слоте есть блоки, но это не похоже ни на одну фигуру (идёт анимация, палец и т.п.). */
        public boolean piecesOk = true;
    }

    private TetraVision() {}

    /** Где поле было в прошлый раз: {ширина, высота кадра, x, y, клетка, доля щелей}. Поле не ездит — полный поиск не нужен. */
    private static volatile float[] last;

    /** null — поле игры на кадре не найдено. */
    public static Reading read(int[] px, int w, int h) {
        if (px == null || w < 200 || h < 300 || px.length < w * h) return null;
        Img img = new Img(px, w, h);
        Reading r = findBoard(img);
        if (r == null) return null;
        readPieces(img, r);
        return r;
    }

    /** Быстрый взгляд только туда, где поле было в прошлый раз (без полного поиска). null — там его сейчас нет. */
    public static Reading peek(int[] px, int w, int h) {
        float[] l = last;
        if (l == null || l[0] != w || l[1] != h) return null;
        Img img = new Img(px, w, h);
        if (score(img, l[2], l[3], l[4]) < .75f) return null;
        Reading r = board(img, l[2], l[3], l[4]);
        readPieces(img, r);
        return r;
    }

    /**
     * Нужна ли новая подсказка. false — поле то же самое, а из лотка разве что пропала фигура
     * (её как раз тащат пальцем): тогда прежняя обводка остаётся на месте.
     */
    public static boolean changed(Reading shown, Reading now) {
        if (!java.util.Arrays.equals(shown.board, now.board)) return true;
        for (int i = 0; i < 3; i++) {
            if (now.pieces[i] == null) continue;
            if (shown.pieces[i] == null || !java.util.Arrays.deepEquals(sorted(shown.pieces[i]), sorted(now.pieces[i]))) return true;
        }
        return false;
    }

    public static long stateHash(Reading r) {
        StringBuilder s = new StringBuilder(java.util.Arrays.toString(r.board));
        for (int[][] p : r.pieces) s.append(p == null ? "-" : java.util.Arrays.deepToString(sorted(p)));
        return s.toString().hashCode();
    }

    private static int[][] sorted(int[][] p) {
        return ru.antlegion.helper.core.TetraCore.normalize(p);
    }

    // ------------------------------------------------------------------ картинка

    private static int[] lumCache, blockCache;

    private static int[] cache(boolean lum, int size) {
        int[] a = lum ? lumCache : blockCache;
        if (a == null || a.length != size) {
            a = new int[size];
            if (lum) lumCache = a; else blockCache = a;
        }
        return a;
    }

    private static final class Img {
        final int[] px;
        final int w, h;
        final int[] lum, block;

        /** Основной кадр: таблицы переиспользуются — кадры читаются несколько раз в секунду из одного потока. */
        Img(int[] px, int w, int h) {
            this(px, w, h, cache(true, (w + 1) * (h + 1)), cache(false, (w + 1) * (h + 1)));
        }

        Img(int[] px, int w, int h, int[] lum, int[] block) {
            this.px = px;
            this.w = w;
            this.h = h;
            this.lum = lum;
            this.block = block;
            for (int y = 0; y < h; y++) {
                int sl = 0, sb = 0;
                for (int x = 0; x < w; x++) {
                    int p = px[y * w + x];
                    sl += luma(p) >> 1;
                    if (isBlock(p)) sb++;
                    int i = (y + 1) * (w + 1) + x + 1;
                    lum[i] = lum[i - w - 1] + sl;
                    block[i] = block[i - w - 1] + sb;
                }
            }
        }

        /** Среднее по квадрату; часть за краем кадра не учитывается. -1 — квадрат целиком вне кадра. */
        float mean(int[] s, float cx, float cy, float half) {
            int x0 = Math.max(0, (int) (cx - half)), x1 = Math.min(w, (int) (cx + half) + 1);
            int y0 = Math.max(0, (int) (cy - half)), y1 = Math.min(h, (int) (cy + half) + 1);
            if (x1 <= x0 || y1 <= y0) return -1;
            int k = w + 1;
            return (s[y1 * k + x1] - s[y0 * k + x1] - s[y1 * k + x0] + s[y0 * k + x0]) / (float) ((x1 - x0) * (y1 - y0));
        }
    }

    static int luma(int c) {
        return (((c >> 16) & 255) * 299 + ((c >> 8) & 255) * 587 + (c & 255) * 114) / 1000;
    }

    /** Пиксель цветного блока: яркий и насыщенный (пустое поле и фон тёмные и тусклые). */
    static boolean isBlock(int c) {
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        int max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        return max >= 90 && (max - min) * 100 >= max * 30;
    }

    // ------------------------------------------------------------------ поле

    private static Reading findBoard(Img img) {
        float[] l = last;
        if (l != null && l[0] == img.w && l[1] == img.h
            && score(img, l[2], l[3], l[4]) >= .86f && gaps(img, l[2], l[3], l[4]) >= l[5] - .06f) {
            return board(img, l[2], l[3], l[4]);
        }
        // Три прохода: редкая сетка на уменьшенной вдвое картинке, подгонка там же, точная подгонка на полной.
        Img small = half(img);
        List<float[]> rough = new ArrayList<float[]>(); // {оценка, x, y, клетка} в координатах уменьшенной картинки
        float minCell = Math.max(10, Math.min(small.w, small.h) / 16f), maxCell = Math.min(small.w / 8.7f, small.h / 12f);
        float floor = .74f;
        for (float cell = minCell; cell <= maxCell; cell += Math.max(.6f, cell / 45f)) {
            float side = cell * 9;
            float step = Math.max(2, (int) (cell / 10));
            for (float y = small.h * .04f; y + side <= small.h - cell * 2; y += step) {
                for (float x = -cell * .2f; x + side <= small.w + cell * .2f; x += step) {
                    float s = score(small, x, y, cell);
                    if (s <= floor) continue;
                    keep(rough, 12, s, x, y, cell);
                    if (rough.size() == 12) floor = Math.max(floor, lowest(rough));
                }
            }
        }
        List<float[]> found = new ArrayList<float[]>(); // в координатах полной картинки
        for (float[] f : rough) {
            float bt = 0, bx = 0, by = 0, bc = 0;
            // редкая сетка останавливается где-то рядом с полем: ищем щели в окрестности ±четверти клетки
            float reach = (int) (f[3] / 4) + 1;
            for (float c = f[3] - 1.8f; c <= f[3] + 1.8f; c += .6f) {
                for (float y = f[2] - reach; y <= f[2] + reach; y += 2) {
                    for (float x = f[1] - reach; x <= f[1] + reach; x += 2) {
                        float g = gaps(small, x, y, c);
                        if (1 + 2 * g <= bt) continue;
                        float s = score(small, x, y, c);
                        if (s < .78f || s + 2 * g <= bt) continue;
                        bt = s + 2 * g;
                        bx = x;
                        by = y;
                        bc = c;
                    }
                }
            }
            if (bt > 0) keep(found, 6, bt, bx * 2, by * 2, bc * 2);
        }
        float top = 0, rx = 0, ry = 0, rc = 0;
        for (float[] f : found) {
            for (float c = f[3] - 1.6f; c <= f[3] + 1.6f; c += .4f) {
                for (float y = f[2] - 4; y <= f[2] + 4; y += 1) {
                    for (float x = f[1] - 4; x <= f[1] + 4; x += 1) {
                        float s = score(img, x, y, c);
                        if (s < .80f || s + 2 <= top) continue;
                        float total = s + 2 * gaps(img, x, y, c);
                        if (total > top) {
                            top = total;
                            rx = x;
                            ry = y;
                            rc = c;
                        }
                    }
                }
            }
        }
        if (top == 0) return null;
        last = new float[] {img.w, img.h, rx, ry, rc, gaps(img, rx, ry, rc)};
        return board(img, rx, ry, rc);
    }

    /** Несколько лучших и непохожих друг на друга кандидатов. */
    private static void keep(List<float[]> found, int max, float total, float x, float y, float cell) {
        for (float[] f : found) {
            if (Math.abs(f[1] - x) < cell / 3 && Math.abs(f[2] - y) < cell / 3 && Math.abs(f[3] - cell) < cell / 12) {
                if (total > f[0]) { f[0] = total; f[1] = x; f[2] = y; f[3] = cell; }
                return;
            }
        }
        if (found.size() < max) {
            found.add(new float[] {total, x, y, cell});
            return;
        }
        float[] worst = found.get(0);
        for (float[] f : found) if (f[0] < worst[0]) worst = f;
        if (total > worst[0]) { worst[0] = total; worst[1] = x; worst[2] = y; worst[3] = cell; }
    }

    private static float lowest(List<float[]> found) {
        float low = Float.MAX_VALUE;
        for (float[] f : found) low = Math.min(low, f[0]);
        return low;
    }

    private static int[] halfPixels;

    private static Img half(Img img) {
        int w = img.w / 2, h = img.h / 2;
        if (halfPixels == null || halfPixels.length != w * h) halfPixels = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * 2 * img.w + x * 2;
                int a = img.px[i], b = img.px[i + 1], c = img.px[i + img.w], d = img.px[i + img.w + 1];
                int r = (((a >> 16) & 255) + ((b >> 16) & 255) + ((c >> 16) & 255) + ((d >> 16) & 255)) >> 2;
                int g = (((a >> 8) & 255) + ((b >> 8) & 255) + ((c >> 8) & 255) + ((d >> 8) & 255)) >> 2;
                int bl = ((a & 255) + (b & 255) + (c & 255) + (d & 255)) >> 2;
                halfPixels[y * w + x] = 0xff000000 | r << 16 | g << 8 | bl;
            }
        }
        return new Img(halfPixels, w, h, new int[(w + 1) * (h + 1)], new int[(w + 1) * (h + 1)]);
    }

    private static Reading board(Img img, float rx, float ry, float rc) {
        Reading out = new Reading();
        out.left = Math.round(rx);
        out.top = Math.round(ry);
        out.cell = rc;
        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) {
                float f = img.mean(img.block, rx + (c + .5f) * rc, ry + (r + .5f) * rc, rc * .28f);
                out.board[r * 9 + c] = f > .55f ? 1 : 0;
            }
        }
        return out;
    }

    /** Доля клеток, согласующихся с шахматным рисунком квадратов 3×3. */
    private static float score(Img img, float x, float y, float cell) {
        // Two scalar passes avoid allocating two temporary arrays for every search candidate.
        int nl = 0, nd = 0, filled = 0;
        float sumLight = 0, sumDark = 0;
        float half = cell * .28f;
        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) {
                float cx = x + (c + .5f) * cell, cy = y + (r + .5f) * cell;
                if (img.mean(img.block, cx, cy, half) > .55f) {
                    filled++;
                    continue;
                }
                float v = img.mean(img.lum, cx, cy, half);
                if (((r / 3 + c / 3) & 1) == 1) { sumLight += v; nl++; }
                else { sumDark += v; nd++; }
            }
        }
        if (nl < 8 || nd < 8) return 0;
        float ml = sumLight / nl, md = sumDark / nd;
        if (ml - md < 4 || ml > 55 || md < 5) return 0;
        float thr = (ml + md) / 2, tol = (ml - md) * .9f;
        int ok = filled;
        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) {
                float cx = x + (c + .5f) * cell, cy = y + (r + .5f) * cell;
                if (img.mean(img.block, cx, cy, half) > .55f) continue;
                float v = img.mean(img.lum, cx, cy, half);
                if (((r / 3 + c / 3) & 1) == 1) {
                    if (v > thr && v < ml + tol) ok++;
                } else if (v < thr && v > md - tol) ok++;
            }
        }
        return ok / 81f;
    }

    /** Доля точек на линиях сетки (включая внешнюю рамку), где щель темнее клеток по обе стороны. */
    private static float gaps(Img img, float x, float y, float cell) {
        int hit = 0, all = 0;
        float off = cell * .12f;
        for (int k = 0; k <= 9; k++) {
            for (int j = 0; j < 9; j++) {
                float along = (j + .5f) * cell;
                for (int dir = 0; dir < 2; dir++) {
                    float cx = dir == 0 ? x + k * cell : x + along, cy = dir == 0 ? y + along : y + k * cell;
                    float ox = dir == 0 ? off : 0, oy = dir == 0 ? 0 : off;
                    float mid = img.mean(img.lum, cx, cy, 1);
                    float a = img.mean(img.lum, cx - ox, cy - oy, 1), b = img.mean(img.lum, cx + ox, cy + oy, 1);
                    if (mid < 0 || a < 0 || b < 0) continue;
                    all++;
                    if (Math.min(a, b) - mid >= 1.25f) hit++;
                }
            }
        }
        return all == 0 ? 0 : hit / (float) all;
    }

    // ------------------------------------------------------------------ фигуры в лотке

    private static void readPieces(Img img, Reading r) {
        float cell = r.cell;
        int y0 = Math.max(0, Math.round(r.top + cell * 9.4f));
        int y1 = Math.min(img.h, Math.round(r.top + cell * 12.35f));
        int x0 = Math.max(0, r.left), x1 = Math.min(img.w, Math.round(r.left + cell * 9));
        int w = x1 - x0, h = y1 - y0;
        if (w <= 0 || h <= 0) {
            r.piecesOk = false;
            return;
        }
        boolean[] seen = new boolean[w * h];
        List<List<float[]>> slots = new ArrayList<List<float[]>>();
        for (int i = 0; i < 3; i++) slots.add(new ArrayList<float[]>());
        int[] stack = new int[w * h];
        for (int s = 0; s < w * h; s++) {
            if (seen[s] || !isBlock(img.px[(y0 + s / w) * img.w + x0 + s % w])) continue;
            int n = 0, count = 0, minX = w, minY = h, maxX = 0, maxY = 0;
            stack[n++] = s;
            seen[s] = true;
            while (n > 0) {
                int p = stack[--n], x = p % w, y = p / w;
                count++;
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minY = Math.min(minY, y);
                maxY = Math.max(maxY, y);
                if (x > 0) {
                    int q = p - 1;
                    if (!seen[q] && isBlock(img.px[(y0 + q / w) * img.w + x0 + q % w])) { seen[q] = true; stack[n++] = q; }
                }
                if (x < w - 1) {
                    int q = p + 1;
                    if (!seen[q] && isBlock(img.px[(y0 + q / w) * img.w + x0 + q % w])) { seen[q] = true; stack[n++] = q; }
                }
                if (y > 0) {
                    int q = p - w;
                    if (!seen[q] && isBlock(img.px[(y0 + q / w) * img.w + x0 + q % w])) { seen[q] = true; stack[n++] = q; }
                }
                if (y < h - 1) {
                    int q = p + w;
                    if (!seen[q] && isBlock(img.px[(y0 + q / w) * img.w + x0 + q % w])) { seen[q] = true; stack[n++] = q; }
                }
            }
            int bw = maxX - minX + 1, bh = maxY - minY + 1;
            // блок лотка — квадрат ~0.5 клетки поля; надписи ниже, стрелки и значки не сплошные
            // то, что обрезано нижним краем лотка, — это кнопки «Удалить/Очистить», а не фигуры
            if (maxY == h - 1 || bw < cell * .4f || bh < cell * .4f || count < bw * bh * .72f) continue;
            float cx = x0 + (minX + maxX + 1) / 2f, cy = y0 + (minY + maxY + 1) / 2f;
            int slot = Math.max(0, Math.min(2, (int) ((cx - r.left) / (cell * 3))));
            // слипшиеся соседние блоки (сжатая картинка) делим на части
            int nx = Math.max(1, Math.round(bw / (cell * .53f))), ny = Math.max(1, Math.round(bh / (cell * .53f)));
            float ratio = (bw / (float) nx) / (bh / (float) ny);
            if (ratio < .75f || ratio > 1.33f) continue;
            for (int i = 0; i < nx; i++) {
                for (int j = 0; j < ny; j++) {
                    float px = x0 + minX + (i + .5f) * bw / nx, py = y0 + minY + (j + .5f) * bh / ny;
                    if (nx * ny == 1) {
                        px = cx;
                        py = cy;
                    }
                    if (img.mean(img.block, px, py, cell * .12f) > .6f) slots.get(slot).add(new float[] {px, py});
                }
            }
        }
        float pitch = cell * .555f;
        for (int i = 0; i < 3; i++) {
            List<float[]> b = slots.get(i);
            r.slotX[i] = r.left + cell * (1.5f + 3 * i);
            r.slotY[i] = r.top + cell * 10.8f;
            if (b.isEmpty()) continue;
            float minX = 1e9f, minY = 1e9f, maxX = 0, maxY = 0;
            for (float[] p : b) {
                minX = Math.min(minX, p[0]);
                minY = Math.min(minY, p[1]);
                maxX = Math.max(maxX, p[0]);
                maxY = Math.max(maxY, p[1]);
            }
            int[][] shape = new int[b.size()][];
            for (int k = 0; k < b.size(); k++) {
                shape[k] = new int[] {Math.round((b.get(k)[1] - minY) / pitch), Math.round((b.get(k)[0] - minX) / pitch)};
            }
            if (!known(shape)) {
                r.piecesOk = false;
                continue;
            }
            r.pieces[i] = shape;
            r.slotX[i] = (minX + maxX) / 2;
            r.slotY[i] = (minY + maxY) / 2;
        }
    }

    private static boolean known(int[][] shape) {
        String key = ru.antlegion.helper.core.TetraCore.keyOf(ru.antlegion.helper.core.TetraCore.normalize(shape));
        for (int[][] s : SiteTetraShapes.ALL) {
            if (ru.antlegion.helper.core.TetraCore.keyOf(ru.antlegion.helper.core.TetraCore.normalize(s)).equals(key)) return true;
        }
        return false;
    }
}
