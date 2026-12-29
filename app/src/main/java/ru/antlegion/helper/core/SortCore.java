package ru.antlegion.helper.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Сортировка колб — логика (порт sort-core.js с сайта). Колба — строка цветов снизу вверх, цвет — буква 'a'..'n',
 * '?' — неизвестный цвет. Ход — {из, в, сколько}. Класс не знает ни про экран, ни про Android.
 */
public final class SortCore {
    private SortCore() {}

    public static final String KEYS = "abcdefghijklmn";
    public static final String[] NAMES = {"Красный", "Оранжевый", "Жёлтый", "Салатовый", "Зелёный", "Бирюзовый", "Голубой",
        "Синий", "Фиолетовый", "Розовый", "Коричневый", "Серый", "Белый", "Чёрный"};
    public static final int[] ARGB = {0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF9CCC3C, 0xFF2E9E4F, 0xFF14B8A6, 0xFF4FC3F7,
        0xFF2962FF, 0xFF7E3FF2, 0xFFF06292, 0xFF8D5A3B, 0xFF9E9E9E, 0xFFF5F5F5, 0xFF3A3A3F};
    public static final char UNKNOWN = '?';
    public static final int MIN_FLASKS = 3, MAX_FLASKS = 18, MIN_CAP = 3, MAX_CAP = 8;

    public static int index(char c) {
        return KEYS.indexOf(c);
    }

    public static String name(char c) {
        int i = index(c);
        return i < 0 ? "Неизвестный" : NAMES[i];
    }

    public static int argb(char c) {
        int i = index(c);
        return i < 0 ? 0xFF8A8A8A : ARGB[i];
    }

    // ------------------------------------------------------------------ вспомогательные

    public static String[] copy(String[] s) {
        return s.clone();
    }

    /**
     * Ключ сохраняет исходные индексы колб.
     * Сортировка строк здесь недопустима: найденные ходы содержат реальные
     * индексы источника и приёмника. Канонизация перестановкой колб могла
     * склеить два состояния с разным расположением и вернуть неверные индексы.
     */
    static String key(String[] p) {
        StringBuilder b = new StringBuilder();
        for (String s : p) b.append(s.length()).append(':').append(s).append('|');
        return b.toString();
    }

    /** Сколько одинаковых клеток подряд сверху. */
    public static int topRun(String f) {
        if (f.length() == 0) return 0;
        char c = f.charAt(f.length() - 1);
        int n = 1;
        while (n < f.length() && f.charAt(f.length() - 1 - n) == c) n++;
        return n;
    }

    public static char topColor(String f) {
        return f.length() == 0 ? 0 : f.charAt(f.length() - 1);
    }

    public static boolean uniform(String f) {
        return f.length() > 0 && topRun(f) == f.length();
    }

    // ------------------------------------------------------------------ ходы

    /** Все ходы по правилам: {из, в, сколько}. */
    public static List<int[]> legalMoves(String[] p, int cap) {
        ArrayList<int[]> out = new ArrayList<int[]>();
        for (int i = 0; i < p.length; i++) {
            String a = p[i];
            if (a.length() == 0) continue;
            int n = topRun(a);
            char c = topColor(a);
            if (c == UNKNOWN) continue;
            boolean uni = n == a.length();
            for (int j = 0; j < p.length; j++) {
                if (i == j) continue;
                String d = p[j];
                int free = cap - d.length();
                if (free <= 0) continue;
                if (d.length() > 0) {
                    if (topColor(d) != c) continue;
                    // зеркальные ходы одинаковых колб
                    if (uni && uniform(d) && (a.length() > d.length() || (a.length() == d.length() && i > j))) continue;
                } else if (uni) {
                    continue; // переливать целую однотонную колбу в пустую бессмысленно
                }
                out.add(new int[] {i, j, Math.min(n, free)});
            }
        }
        return out;
    }

    public static String[] apply(String[] p, int[] m) {
        String[] q = p.clone();
        String a = q[m[0]];
        q[m[1]] = q[m[1]] + a.substring(a.length() - m[2]);
        q[m[0]] = a.substring(0, a.length() - m[2]);
        return q;
    }

    public static String[] applyAll(String[] start, List<int[]> moves, int upTo) {
        String[] s = start.clone();
        int n = Math.min(upTo, moves.size());
        for (int i = 0; i < n; i++) s = apply(s, moves.get(i));
        return s;
    }

    // ------------------------------------------------------------------ цель

    public static boolean isSolved(String[] p) {
        boolean[] seen = new boolean[128];
        for (String f : p) {
            if (f.length() == 0) continue;
            if (!uniform(f) || f.charAt(0) == UNKNOWN) return false;
            char c = f.charAt(0);
            if (seen[c & 127]) return false;
            seen[c & 127] = true;
        }
        return true;
    }

    public static boolean hasReveal(String[] p) {
        for (String f : p) if (f.length() > 0 && topColor(f) == UNKNOWN) return true;
        return false;
    }

    static int heur(String[] p) {
        int h = 0;
        int[] where = new int[128];
        for (String f : p) {
            int runs = 0;
            char prev = 0;
            boolean[] here = new boolean[128];
            for (int k = 0; k < f.length(); k++) {
                char c = f.charAt(k);
                if (c != prev) {
                    runs++;
                    prev = c;
                }
                if (!here[c & 127]) {
                    here[c & 127] = true;
                    where[c & 127]++;
                }
            }
            if (runs > 1) h += runs - 1;
        }
        for (int c = 0; c < 128; c++) if (where[c] > 1) h += where[c] - 1;
        return h;
    }

    // ------------------------------------------------------------------ проверка поля

    public static final class Analysis {
        public int flasks, empty, unknown, total, solved, moves, missingSum, newColors, extra;
        public final int[] counts = new int[KEYS.length()];
        public final List<String> errors = new ArrayList<String>();
        /** Для цветов, которых видно меньше cap: {индекс цвета, сколько видно, сколько не хватает}. */
        public final List<int[]> predicted = new ArrayList<int[]>();
    }

    public static Analysis analyze(String[] st, int cap) {
        Analysis a = new Analysis();
        a.flasks = st.length;
        for (int idx = 0; idx < st.length; idx++) {
            String f = st[idx];
            if (f.length() == 0) a.empty++;
            if (f.length() > cap) a.errors.add("В колбе " + (idx + 1) + " больше " + cap + " клеток");
            for (int k = 0; k < f.length(); k++) {
                a.total++;
                char c = f.charAt(k);
                if (c == UNKNOWN) a.unknown++;
                else if (index(c) >= 0) a.counts[index(c)]++;
            }
            if (f.length() == cap && uniform(f) && f.charAt(0) != UNKNOWN) a.solved++;
        }
        for (int i = 0; i < KEYS.length(); i++) {
            int n = a.counts[i];
            if (n > cap) a.errors.add(NAMES[i] + ": " + n + " клеток, а колба вмещает " + cap);
            if (n > 0 && n < cap) {
                a.predicted.add(new int[] {i, n, cap - n});
                a.missingSum += cap - n;
            }
        }
        a.extra = a.unknown - a.missingSum;
        a.newColors = a.extra > 0 ? (a.extra + cap - 1) / cap : 0;
        a.moves = legalMoves(st, cap).size();
        return a;
    }

    // ------------------------------------------------------------------ поиск решения

    private static final class Node {
        final String[] s;
        final int g, parent;
        final int[] m;

        Node(String[] s, int g, int parent, int[] m) {
            this.s = s;
            this.g = g;
            this.parent = parent;
            this.m = m;
        }
    }

    private static final class Entry {
        final double f;
        final int idx;

        Entry(double f, int idx) {
            this.f = f;
            this.idx = idx;
        }
    }

    public static final int RUNNING = 0, FOUND = 1, FAIL = 2, LIMIT = 3;

    /** Поиск решения по частям: run(budget) раскрывает до budget позиций за вызов. */
    public static final class Search {
        public int status = RUNNING;
        public List<int[]> moves = new ArrayList<int[]>();
        public int expanded;

        private final int cap, maxNodes;
        private final double w;
        private final boolean reveal;
        private final ArrayList<Node> nodes = new ArrayList<Node>();
        private final HashMap<String, Integer> seen = new HashMap<String, Integer>();
        private final PriorityQueue<Entry> heap = new PriorityQueue<Entry>(256, new java.util.Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                int c = Double.compare(a.f, b.f);
                return c != 0 ? c : Integer.compare(b.idx, a.idx);
            }
        });

        Search(String[] start, int cap, boolean reveal, double w, int maxNodes) {
            this.cap = cap;
            this.reveal = reveal;
            this.w = w;
            this.maxNodes = maxNodes;
            nodes.add(new Node(start, 0, -1, null));
            seen.put(key(start), 0);
            heap.add(new Entry(heur(start) * w, 0));
        }

        public int run(int budget) {
            if (status != RUNNING) return status;
            int n = 0;
            while (!heap.isEmpty() && n < budget) {
                int idx = heap.poll().idx;
                Node nd = nodes.get(idx);
                if (reveal ? hasReveal(nd.s) : isSolved(nd.s)) {
                    ArrayList<int[]> mv = new ArrayList<int[]>();
                    int t = idx;
                    while (nodes.get(t).parent >= 0) {
                        mv.add(nodes.get(t).m);
                        t = nodes.get(t).parent;
                    }
                    java.util.Collections.reverse(mv);
                    moves = mv;
                    status = FOUND;
                    return status;
                }
                expanded++;
                n++;
                if (expanded > maxNodes) {
                    status = LIMIT;
                    return status;
                }
                List<int[]> list = legalMoves(nd.s, cap);
                for (int[] m : list) {
                    String[] ns = apply(nd.s, m);
                    String k = key(ns);
                    int g = nd.g + 1;
                    Integer pr = seen.get(k);
                    if (pr != null && pr <= g) continue;
                    seen.put(k, g);
                    nodes.add(new Node(ns, g, idx, m));
                    heap.add(new Entry(g + w * heur(ns), nodes.size() - 1));
                }
            }
            if (heap.isEmpty()) status = FAIL;
            return status;
        }
    }

    public static Search createSearch(String[] state, int cap, boolean reveal, int maxNodes) {
        return new Search(state.clone(), cap, reveal, 2.5, maxNodes);
    }

    public static final class Solution {
        public final boolean ok;
        public final int status;
        public final List<int[]> moves;
        public final int nodes;

        Solution(boolean ok, int status, List<int[]> moves, int nodes) {
            this.ok = ok;
            this.status = status;
            this.moves = moves;
            this.nodes = nodes;
        }
    }

    /** Решить целиком (для тестов и ИИ-подсказок). */
    public static Solution solve(String[] state, int cap, boolean reveal, int maxNodes) {
        if (reveal ? hasReveal(state) : isSolved(state)) return new Solution(true, FOUND, new ArrayList<int[]>(), 0);
        Search s = createSearch(state, cap, reveal, maxNodes);
        int st;
        while ((st = s.run(20000)) == RUNNING) { /* ждём */ }
        return new Solution(st == FOUND, st, st == FOUND ? s.moves : new ArrayList<int[]>(), s.expanded);
    }

    /** Идёт ли план по правилам и приводит ли к цели. */
    public static boolean verify(String[] state, List<int[]> moves, int cap, boolean reveal) {
        String[] p = state.clone();
        for (int[] m : moves) {
            if (m[0] == m[1] || m[0] < 0 || m[1] < 0 || m[0] >= p.length || m[1] >= p.length) return false;
            String a = p[m[0]], d = p[m[1]];
            if (a.length() == 0) return false;
            int r = topRun(a);
            char c = topColor(a);
            if (c == UNKNOWN || m[2] < 1 || m[2] > r) return false;
            if (d.length() > 0 && topColor(d) != c) return false;
            if (d.length() + m[2] > cap) return false;
            p = apply(p, m);
        }
        return reveal ? hasReveal(p) : isSolved(p);
    }

    // ------------------------------------------------------------------ случайные поля

    private static final class Rng {
        long s;

        Rng(long seed) {
            s = (seed & 0xFFFFFFFFL) == 0 ? 1 : (seed & 0xFFFFFFFFL);
        }

        double next() {
            s = (s * 1664525L + 1013904223L) & 0xFFFFFFFFL;
            return s / 4294967296.0;
        }
    }

    /** Случайное решаемое поле: nColors цветов по cap клеток и nEmpty пустых колб (null — не удалось). */
    public static String[] randomPuzzle(int nColors, int nEmpty, int cap, long seed) {
        Rng rnd = new Rng(seed);
        for (int tries = 0; tries < 40; tries++) {
            ArrayList<Character> cells = new ArrayList<Character>();
            for (int i = 0; i < nColors; i++) for (int k = 0; k < cap; k++) cells.add(KEYS.charAt(i % KEYS.length()));
            for (int i = cells.size() - 1; i > 0; i--) {
                int j = (int) Math.floor(rnd.next() * (i + 1));
                Character t = cells.get(i);
                cells.set(i, cells.get(j));
                cells.set(j, t);
            }
            String[] s = new String[nColors + nEmpty];
            for (int i = 0; i < nColors; i++) {
                StringBuilder b = new StringBuilder();
                for (int k = 0; k < cap; k++) b.append(cells.get(i * cap + k));
                s[i] = b.toString();
            }
            for (int i = 0; i < nEmpty; i++) s[nColors + i] = "";
            if (solve(s, cap, false, 60000).ok) return s;
        }
        return null;
    }

    /** Скрыть все клетки, кроме верхней, в части колб (как в игре с неизвестными цветами). */
    public static String[] hideUnder(String[] state, double share, long seed) {
        Rng rnd = new Rng(seed);
        String[] out = new String[state.length];
        for (int i = 0; i < state.length; i++) {
            String f = state[i];
            if (f.length() < 2 || rnd.next() > share) {
                out[i] = f;
                continue;
            }
            StringBuilder b = new StringBuilder();
            for (int k = 0; k < f.length(); k++) b.append(k < f.length() - 1 ? UNKNOWN : f.charAt(k));
            out[i] = b.toString();
        }
        return out;
    }

    // ------------------------------------------------------------------ запись/чтение для сохранения

    /** "abca,.,dd" — колбы через запятую, пустая колба — точка. */
    public static String encode(String[] st) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < st.length; i++) {
            if (i > 0) b.append(',');
            b.append(st[i].length() == 0 ? "." : st[i]);
        }
        return b.toString();
    }

    public static String[] decode(String s) {
        if (s == null || s.length() == 0) return null;
        String[] parts = s.split(",", -1);
        if (parts.length < MIN_FLASKS || parts.length > MAX_FLASKS) return null;
        String[] out = new String[parts.length];
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i].equals(".") ? "" : parts[i];
            for (int k = 0; k < p.length(); k++) {
                char c = p.charAt(k);
                if (c != UNKNOWN && index(c) < 0) return null;
            }
            if (p.length() > MAX_CAP) return null;
            out[i] = p;
        }
        return out;
    }

    /** "0>3x2;4>1x1" — план ходов. */
    public static String encodeMoves(List<int[]> mv) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < mv.size(); i++) {
            if (i > 0) b.append(';');
            int[] m = mv.get(i);
            b.append(m[0]).append('>').append(m[1]).append('x').append(m[2]);
        }
        return b.toString();
    }

    public static List<int[]> decodeMoves(String s) {
        ArrayList<int[]> out = new ArrayList<int[]>();
        if (s == null || s.length() == 0) return out;
        try {
            for (String t : s.split(";")) {
                int g = t.indexOf('>'), x = t.indexOf('x');
                out.add(new int[] {Integer.parseInt(t.substring(0, g)), Integer.parseInt(t.substring(g + 1, x)), Integer.parseInt(t.substring(x + 1))});
            }
        } catch (RuntimeException e) {
            return new ArrayList<int[]>();
        }
        return out;
    }
}
