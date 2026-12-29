package ru.antlegion.helper.core;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Local planner for triple-match Mahjong boards.
 * Tile types are visual identities assigned by the recognizer; coordinates are frame pixels.
 * A tile is selectable when no remaining tile on a higher layer overlaps it sufficiently.
 */
public final class MahjongCore {
    private MahjongCore() {}

    public static final class Tile {
        public final int type;
        public final float x, y, w, h;
        public final int layer;

        public Tile(int type, float x, float y, float w, float h, int layer) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.layer = layer;
        }
    }

    public static final class Plan {
        /** Index of the first tile to select, or -1 if no safe move was found. */
        public final int firstMove;
        public final int movesPlanned;
        public final boolean solved;
        public final int trayUsed;

        private Plan(int firstMove, int movesPlanned, boolean solved, int trayUsed) {
            this.firstMove = firstMove;
            this.movesPlanned = movesPlanned;
            this.solved = solved;
            this.trayUsed = trayUsed;
        }
    }

    private static final int BEAM_WIDTH = 240;
    private static final int MAX_EXPANSIONS = 1800;
    private static final float COVER_RATIO = 0.16f;

    private static final class State {
        final BitSet left;
        final int[] tray;
        final int[] path;
        final double score;

        State(BitSet left, int[] tray, int[] path, double score) {
            this.left = left;
            this.tray = tray;
            this.path = path;
            this.score = score;
        }
    }

    /** Find a safe sequence using a bounded beam search; never assumes unknown tile identities. */
    public static Plan plan(List<Tile> tiles, int trayCapacity) {
        return plan(tiles, Collections.<Integer>emptyList(), trayCapacity);
    }

    /** Plan using the types already occupying the player's tray. */
    public static Plan plan(List<Tile> tiles, List<Integer> initialTray, int trayCapacity) {
        if (tiles == null || tiles.isEmpty() || initialTray == null || initialTray.size() > trayCapacity
            || trayCapacity < 3 || trayCapacity > 12 || tiles.size() > 160) {
            return new Plan(-1, 0, false, 0);
        }
        for (Tile t : tiles) {
            if (t == null || t.type < 0 || t.w <= 0 || t.h <= 0) return new Plan(-1, 0, false, 0);
        }

        BitSet initial = new BitSet(tiles.size());
        initial.set(0, tiles.size());
        int[] trayStart = new int[trayCapacity];
        for (Integer type : initialTray) {
            if (type == null || type.intValue() < 0) return new Plan(-1, 0, false, 0);
            int slot = findType(trayStart, type.intValue());
            if (slot < 0) slot = firstEmpty(trayStart);
            if (slot < 0) return new Plan(-1, 0, false, 0);
            int count = trayStart[slot] == 0 ? 0 : count(trayStart[slot]);
            trayStart[slot] = count == 2 ? 0 : encode(type.intValue(), count + 1);
        }
        List<State> beam = new ArrayList<State>();
        beam.add(new State(initial, trayStart, new int[0], 0));
        int expanded = 0;
        State best = beam.get(0);

        while (!beam.isEmpty() && expanded < MAX_EXPANSIONS) {
            List<State> next = new ArrayList<State>();
            Set<String> seen = new HashSet<String>();
            for (State s : beam) {
                if (s.left.isEmpty()) return new Plan(s.path.length == 0 ? -1 : s.path[0], s.path.length, true, used(s.tray));
                if (better(s, best)) best = s;

                for (int i = s.left.nextSetBit(0); i >= 0; i = s.left.nextSetBit(i + 1)) {
                    if (!available(i, s.left, tiles)) continue;
                    int[] tray = s.tray.clone();
                    int slot = findType(tray, tiles.get(i).type);
                    if (slot < 0) slot = firstEmpty(tray);
                    if (slot < 0) continue;
                    int count = tray[slot] == 0 ? 0 : count(tray[slot]);
                    tray[slot] = count == 2 ? 0 : encode(tiles.get(i).type, count + 1);

                    BitSet left = (BitSet) s.left.clone();
                    left.clear(i);
                    int[] path = append(s.path, i);
                    double score = score(left, tray, tiles);
                    String key = key(left, tray);
                    if (seen.add(key)) next.add(new State(left, tray, path, score));
                    expanded++;
                    if (expanded >= MAX_EXPANSIONS) break;
                }
                if (expanded >= MAX_EXPANSIONS) break;
            }
            if (next.isEmpty()) break;
            Collections.sort(next, new Comparator<State>() {
                @Override public int compare(State a, State b) {
                    return Double.compare(a.score, b.score);
                }
            });
            if (next.size() > BEAM_WIDTH) next = new ArrayList<State>(next.subList(0, BEAM_WIDTH));
            beam = next;
        }
        return new Plan(best.path.length == 0 ? -1 : best.path[0], best.path.length, false, used(best.tray));
    }

    /** Подсказка: какие плитки нажать по порядку. */
    public static final class Advice {
        public final int[] moves;
        /** true — эти нажатия точно собирают тройку. */
        public final boolean triple;
        private Advice(int[] moves, boolean triple) { this.moves = moves; this.triple = triple; }
    }

    /**
     * Все переданные плитки поля доступны для нажатия (закрытые не видны и неизвестны).
     * reveal — насколько плитка что-то закрывает; preferred — тип, который уже начали собирать, или -1.
     */
    public static Advice advise(List<Tile> tiles, List<Integer> tray, float[] reveal, int capacity, int preferred) {
        int slots = capacity - tray.size();
        int types = 0;
        for (Tile t : tiles) types = Math.max(types, t.type + 1);
        for (int t : tray) types = Math.max(types, t + 1);
        int[] held = new int[types], free = new int[types];
        for (int t : tray) held[t]++;
        for (Tile t : tiles) free[t.type]++;

        // 1. Готовая тройка: сначала та, где нажатий меньше.
        int best = -1;
        double bestScore = -1;
        for (int t = 0; t < types; t++) {
            int need = 3 - held[t] % 3;
            if (free[t] < need || need > slots) continue;
            double score = (3 - need) * 100 + (t == preferred ? 50 : 0);
            for (int i : pick(tiles, reveal, t, need)) score += reveal[i];
            if (score > bestScore) { bestScore = score; best = t; }
        }
        if (best >= 0) return new Advice(pick(tiles, reveal, best, 3 - held[best] % 3), true);

        // 2. Тройки нет: открываем новые плитки, не забивая лоток.
        if (slots <= 1) return new Advice(new int[0], false);
        int move = -1;
        bestScore = -1;
        for (int i = 0; i < tiles.size(); i++) {
            int t = tiles.get(i).type;
            double score = held[t] * 3 + Math.min(free[t], 3) + reveal[i] * 6;
            if (score > bestScore) { bestScore = score; move = i; }
        }
        return new Advice(move < 0 ? new int[0] : new int[] {move}, false);
    }

    private static int[] pick(List<Tile> tiles, float[] reveal, int type, int n) {
        int[] out = new int[n];
        boolean[] used = new boolean[tiles.size()];
        for (int k = 0; k < n; k++) {
            int best = -1;
            for (int i = 0; i < tiles.size(); i++)
                if (!used[i] && tiles.get(i).type == type && (best < 0 || reveal[i] > reveal[best])) best = i;
            used[best] = true;
            out[k] = best;
        }
        return out;
    }

    private static boolean better(State a, State b) {
        if (a.left.cardinality() != b.left.cardinality()) return a.left.cardinality() < b.left.cardinality();
        return a.score < b.score;
    }

    private static double score(BitSet left, int[] tray, List<Tile> tiles) {
        int occupied = 0, pairs = 0, singles = 0;
        for (int value : tray) {
            if (value != 0) occupied++;
            int n = count(value);
            if (n == 2) pairs++;
            if (n == 1) singles++;
        }
        // Prefer completing pairs/triples and keeping tray capacity available.
        return occupied * 3.0 + singles * 1.4 - pairs * 0.8 + left.cardinality() * 0.001;
    }

    private static boolean available(int index, BitSet left, List<Tile> tiles) {
        Tile target = tiles.get(index);
        float area = target.w * target.h;
        for (int j = left.nextSetBit(0); j >= 0; j = left.nextSetBit(j + 1)) {
            if (j == index) continue;
            Tile cover = tiles.get(j);
            if (cover.layer <= target.layer) continue;
            float overlapW = Math.max(0, Math.min(target.x + target.w, cover.x + cover.w) - Math.max(target.x, cover.x));
            float overlapH = Math.max(0, Math.min(target.y + target.h, cover.y + cover.h) - Math.max(target.y, cover.y));
            if (overlapW * overlapH >= area * COVER_RATIO) return false;
        }
        return true;
    }

    private static int findType(int[] tray, int type) {
        for (int i = 0; i < tray.length; i++) if (tray[i] != 0 && type(tray[i]) == type) return i;
        return -1;
    }

    private static int encode(int type, int count) { return (type + 1) * 4 + count; }
    private static int count(int value) { return value & 3; }
    private static int type(int value) { return (value >>> 2) - 1; }

    private static int firstEmpty(int[] tray) {
        for (int i = 0; i < tray.length; i++) if (tray[i] == 0) return i;
        return -1;
    }

    private static int used(int[] tray) {
        int n = 0;
        for (int value : tray) if (value != 0) n++;
        return n;
    }

    private static int[] append(int[] a, int value) {
        int[] out = new int[a.length + 1];
        System.arraycopy(a, 0, out, 0, a.length);
        out[a.length] = value;
        return out;
    }

    private static String key(BitSet left, int[] tray) {
        StringBuilder s = new StringBuilder(left.toString()).append('|');
        for (int v : tray) s.append(v).append(',');
        return s.toString();
    }
}
