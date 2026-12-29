package ru.antlegion.helper.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Расчёт всей партии тройного маджонга вперёд (лучевой поиск) по видимым плиткам,
 * включая затемнённые: известно, какая плитка чем накрыта.
 */
public final class MahjongSolver {
    private MahjongSolver() {}

    public static final class Plan {
        /** Номера плиток в порядке нажатия. */
        public final int[] moves;
        /** true — все видимые плитки убираются без переполнения лотка. */
        public final boolean complete;
        private Plan(int[] moves, boolean complete) { this.moves = moves; this.complete = complete; }
    }

    private static final class State implements Comparable<State> {
        long a, b;            // убранные плитки
        byte[] tray;          // сколько каждого типа в лотке
        int held;
        State parent;
        int move;
        double score;
        boolean gone(int i) { return ((i < 64 ? a >>> i : b >>> (i - 64)) & 1L) != 0; }
        @Override public int compareTo(State o) { return Double.compare(score, o.score); }
    }

    /**
     * @param type     тип каждой плитки (с нуля)
     * @param blockers какие плитки накрывают каждую
     * @param open     true — плитка светлая (нажимается сейчас); затемнённая без известных накрывающих недоступна
     */
    public static Plan solve(int[] type, List<int[]> blockers, boolean[] open, List<Integer> tray,
                             int capacity, long budgetMs) {
        int n = type.length;
        if (n == 0 || n > 128 || tray.size() >= capacity) return new Plan(new int[0], false);
        int types = 1;
        for (int t : type) types = Math.max(types, t + 1);
        for (int t : tray) types = Math.max(types, t + 1);
        long end = System.currentTimeMillis() + budgetMs;
        Plan best = new Plan(new int[0], false);
        for (int width = 200; width <= 12800; width *= 4) {
            Plan p = beam(type, blockers, open, tray, types, capacity, width, end);
            if (p.complete) return p;
            if (p.moves.length > best.moves.length) best = p;
            if (System.currentTimeMillis() >= end) break;
        }
        return best;
    }

    private static Plan beam(int[] type, List<int[]> blockers, boolean[] open, List<Integer> tray,
                             int types, int capacity, int width, long end) {
        int n = type.length;
        State start = new State();
        start.tray = new byte[types];
        for (int t : tray) { start.tray[t] = (byte) ((start.tray[t] + 1) % 3); }
        for (byte c : start.tray) start.held += c;
        List<State> level = new ArrayList<State>();
        level.add(start);
        State deepest = start;
        for (int depth = 0; depth < n; depth++) {
            List<State> next = new ArrayList<State>();
            Set<Long> seen = new HashSet<Long>();
            for (State s : level) {
                for (int i = 0; i < n; i++) {
                    if (s.gone(i) || !available(s, i, blockers, open)) continue;
                    int t = type[i];
                    int held = s.held + (s.tray[t] == 2 ? -2 : 1);
                    if (held >= capacity) continue;
                    State c = new State();
                    c.a = i < 64 ? s.a | (1L << i) : s.a;
                    c.b = i >= 64 ? s.b | (1L << (i - 64)) : s.b;
                    if (!seen.add(c.a * 0x9E3779B97F4A7C15L + c.b * 0xC2B2AE3D27D4EB4FL)) continue;
                    c.tray = s.tray.clone();
                    c.tray[t] = (byte) (s.tray[t] == 2 ? 0 : s.tray[t] + 1);
                    c.held = held;
                    c.parent = s;
                    c.move = i;
                    c.score = score(c, type, blockers, open, capacity);
                    next.add(c);
                }
            }
            if (next.isEmpty()) break;
            Collections.sort(next);
            if (next.size() > width) next = new ArrayList<State>(next.subList(0, width));
            level = next;
            deepest = level.get(0);
            if ((depth & 7) == 0 && System.currentTimeMillis() >= end) break;
        }
        int len = 0;
        for (State s = deepest; s.parent != null; s = s.parent) len++;
        int[] moves = new int[len];
        for (State s = deepest; s.parent != null; s = s.parent) moves[--len] = s.move;
        return new Plan(moves, moves.length == n);
    }

    private static boolean available(State s, int i, List<int[]> blockers, boolean[] open) {
        if (open[i]) return true;
        int[] over = blockers.get(i);
        if (over.length == 0) return false;
        for (int j : over) if (!s.gone(j)) return false;
        return true;
    }

    /** Чем меньше, тем лучше: пустой лоток, много доступных плиток, нужные для лотка под рукой. */
    private static double score(State s, int[] type, List<int[]> blockers, boolean[] open, int capacity) {
        int[] free = new int[s.tray.length];
        int count = 0;
        for (int i = 0; i < type.length; i++) {
            if (s.gone(i) || !available(s, i, blockers, open)) continue;
            free[type[i]]++;
            count++;
        }
        double v = s.held * s.held * 2.0 - count * 1.5;
        for (int t = 0; t < free.length; t++) {
            if (s.tray[t] > 0) v += free[t] >= 3 - s.tray[t] ? -3 : 4;
        }
        if (s.held >= capacity - 1) v += 40;
        return v;
    }
}
