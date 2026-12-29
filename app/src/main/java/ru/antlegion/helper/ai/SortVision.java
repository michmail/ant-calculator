package ru.antlegion.helper.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import ru.antlegion.helper.core.SortCore;

/**
 * Локальное распознавание головоломки Water Sort.
 *
 * Сначала ищет вертикальные столбцы жидкости по цветовым/яркостным сигналам,
 * затем объединяет соседние столбцы одной колбы и считывает слои снизу вверх.
 * Неуверенные кадры не превращаются в выдуманное решение: вызывающий код проверяет
 * баланс цветов и геометрию через SortCore.analyze().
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

    private static int pixel(int[] p, int w, int h, int x, int y) {
        return p[Math.max(0, Math.min(h - 1, y)) * w + Math.max(0, Math.min(w - 1, x))];
    }

    private static int rgbDistance(int a, int b) {
        int dr = (a >> 16 & 255) - (b >> 16 & 255);
        int dg = (a >> 8 & 255) - (b >> 8 & 255);
        int db = (a & 255) - (b & 255);
        return dr * dr + dg * dg + db * db;
    }

    private static boolean liquidPixel(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        int hi = Math.max(r, Math.max(g, b)), lo = Math.min(r, Math.min(g, b));
        return hi - lo > 24 || hi < 72 || (hi > 224 && lo > 205);
    }

    private static int background(int[] p, int w, int h, int y) {
        int a=p[Math.max(0,Math.min(h-1,y))*w+Math.max(0,w/50)];
        int b=p[Math.max(0,Math.min(h-1,y))*w+Math.max(0,w-1-w/50)];
        return (((a>>16&255)+(b>>16&255))/2)<<16
            | (((a>>8&255)+(b>>8&255))/2)<<8
            | ((a&255)+(b&255))/2;
    }

    private static boolean fluid(int[] p,int w,int h,int x,int y) {
        int c=pixel(p,w,h,x,y), bg=background(p,w,h,y);
        return liquidPixel(c) || rgbDistance(c,bg)>3*34*34;
    }

    private static char classify(int rgb) {
        int best = Integer.MAX_VALUE, at = -1;
        for (int i = 0; i < SortCore.ARGB.length; i++) {
            int d = rgbDistance(rgb, SortCore.ARGB[i]);
            if (d < best) { best = d; at = i; }
        }
        // Допуск широкий: оттенки в разных играх отличаются от палитры.
        return best > 3 * 105 * 105 ? SortCore.UNKNOWN : SortCore.KEYS.charAt(at);
    }

    private static int median(List<Integer> values) {
        if (values.isEmpty()) return 0;
        Collections.sort(values);
        return values.get(values.size() / 2);
    }

    public static Reading read(int[] p, int w, int h) {
        if (p == null || w < 100 || h < 180 || p.length < w * h) return null;
        int y0 = (int)(h * .18f), y1 = (int)(h * .82f);
        int stepY = Math.max(2, h / 420);
        int[] score = new int[w];
        for (int x = (int)(w * .06f); x < w * .94f; x += 1) {
            for (int y = y0; y < y1; y += stepY) if (fluid(p,w,h,x,y)) score[x]++;
        }
        int threshold = Math.max(3, (y1 - y0) / stepY / 16);
        ArrayList<int[]> bands = new ArrayList<int[]>();
        for (int x = (int)(w * .06f); x < w * .94f;) {
            if (score[x] < threshold) { x++; continue; }
            int start = x;
            while (x < w * .94f && score[x] >= threshold) x++;
            int end = x - 1;
            if (end - start >= Math.max(5, w / 100) && end - start <= w / 7) bands.add(new int[]{start,end});
        }
        if (bands.size() < SortCore.MIN_FLASKS) return null;

        // Соседние цветовые полосы внутри одной широкой колбы объединяются.
        ArrayList<int[]> merged = new ArrayList<int[]>();
        for (int[] b : bands) {
            if (!merged.isEmpty() && b[0] - merged.get(merged.size()-1)[1] <= Math.max(5,w/90)) {
                merged.get(merged.size()-1)[1] = b[1];
            } else merged.add(new int[]{b[0],b[1]});
        }
        if (merged.size() < SortCore.MIN_FLASKS || merged.size() > SortCore.MAX_FLASKS) return null;

        ArrayList<Integer> thicknesses = new ArrayList<Integer>();
        for (int[] b : merged) {
            int cx = (b[0] + b[1]) / 2;
            int first = -1, last = -1;
            for (int y = y0; y < y1; y += stepY) {
                if (fluid(p,w,h,cx,y)) {
                    if (first < 0) first = y;
                    last = y;
                }
            }
            if (first >= 0 && last - first > h / 12) thicknesses.add(Math.max(1,(last-first+1) / 3));
        }
        int cellH = thicknesses.isEmpty() ? 0 : Collections.max(thicknesses);
        if (cellH < h / 35) return null;

        Reading out = new Reading();
        int accepted = 0;
        for (int[] b : merged) {
            int cx = (b[0] + b[1]) / 2;
            ArrayList<Integer> ys = new ArrayList<Integer>();
            for (int y = y0; y < y1; y += stepY) if (fluid(p,w,h,cx,y)) ys.add(y);
            if (ys.isEmpty()) continue;
            int bottom = ys.get(ys.size()-1);
            // Округление высоты к целому числу слоёв; пустая верхняя часть не учитывается.
            int count = Math.min(4, Math.max(1, (bottom - ys.get(0) + cellH) / cellH));
            StringBuilder layers = new StringBuilder();
            int good = 0;
            for (int level = 0; level < count; level++) {
                int cy = bottom - Math.round((level + .5f) * cellH);
                int sr=0, sg=0, sb=0, n=0;
                for (int dx=-2; dx<=2; dx++) for (int dy=-2; dy<=2; dy++) {
                    int c=pixel(p,w,h,cx+dx,cy+dy);
                    if (fluid(p,w,h,cx+dx,cy+dy)) { sr+=c>>16&255; sg+=c>>8&255; sb+=c&255; n++; }
                }
                if (n == 0) { layers.append(SortCore.UNKNOWN); continue; }
                char color=classify((sr/n)<<16 | (sg/n)<<8 | (sb/n));
                layers.append(color);
                if (color != SortCore.UNKNOWN) good++;
            }
            Flask f = new Flask();
            f.x=cx; f.top=bottom-cellH*4; f.bottom=bottom; f.width=b[1]-b[0]+1;
            f.colors=layers.toString();
            f.confidence=good/(float)Math.max(1,count);
            out.flasks.add(f);
            accepted += good;
        }
        if (out.flasks.size() < SortCore.MIN_FLASKS) return null;
        out.capacity=4;
        out.confidence=accepted/(float)Math.max(1,out.flasks.size()*4);
        return out.confidence >= .55f ? out : null;
    }
}
