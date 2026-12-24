package ru.antlegion.helper.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Помощник Приключений — расчёты (порт adventures-core.js). Подбор по правилам, без нейросети:
 * оценка муравья × выигрыш против врагов + бонусы синергий. Муравьи владельца: id → {звёзды, не использовать}.
 */
public final class AdvCore {
    private AdvCore() {}

    public static final double[] RANK_BASE = {10, 8, 6, 4};
    public static final double STAR_STEP = 0.12, PEACE_MULT = 0.7, FRONT_BONUS = 1.5, BOSS_W = 3;
    public static final int SIZE = 5, PEACE = 3;

    /** Что есть у игрока про одного муравья. */
    public static final class Own {
        public int stars = 1;
        public boolean excl;

        public Own(int stars, boolean excl) {
            this.stars = stars;
            this.excl = excl;
        }
    }

    /** Состав врагов: счётчик по типам войск (0..3) с весами. */
    public static double[] enemyMix(int[] formation, boolean boss) {
        double[] mix = new double[4];
        for (int i = 0; i < formation.length; i++) {
            int t = formation[i];
            if (t < 0 || t > 3) continue;
            mix[t] += (i == 4 && boss) ? BOSS_W : 1;
        }
        return mix;
    }

    static double total(double[] mix) {
        double s = 0;
        for (double v : mix) s += v;
        return s;
    }

    public static double matchup(int troop, double[] mix) {
        double tot = total(mix);
        if (tot <= 0) return 1;
        double s = 0;
        for (int t = 0; t < 4; t++) s += mix[t] * AdvData.COUNTERS[troop][t];
        return s / tot;
    }

    public static double antScore(AdvData.Ant a, int stars, double[] mix) {
        double base = AdvData.RANK_BASE_OF(a.rank) * (1 + STAR_STEP * (stars - 1));
        return base * (a.troop == PEACE ? PEACE_MULT : matchup(a.troop, mix));
    }

    public static final int READY = 0, UPGRADE = 1, MISSING = 2;

    public static final class SynState {
        public int state;
        public final List<String> missing = new ArrayList<String>(), low = new ArrayList<String>();
    }

    public static SynState synergyState(AdvData.Syn s, java.util.Map<Integer, Own> owned) {
        SynState st = new SynState();
        for (int id : s.need) {
            Own o = owned.get(id);
            AdvData.Ant a = AdvData.ant(id);
            String nm = a == null ? "#" + id : a.name;
            if (o == null) st.missing.add(nm);
            else if (o.stars < s.minStars) st.low.add(nm + " (нужно " + s.minStars + "★, сейчас " + o.stars + "★)");
        }
        st.state = !st.missing.isEmpty() ? MISSING : (!st.low.isEmpty() ? UPGRADE : READY);
        return st;
    }

    public static final class Pick {
        public final AdvData.Ant ant;
        public final int stars;
        public final double score, matchup;
        public final List<String> why = new ArrayList<String>();

        Pick(AdvData.Ant ant, int stars, double score, double matchup) {
            this.ant = ant;
            this.stars = stars;
            this.score = score;
            this.matchup = matchup;
        }
    }

    public static final class Plan {
        public final List<Pick> squad = new ArrayList<Pick>();
        public final List<AdvData.Syn> active = new ArrayList<AdvData.Syn>();
        public double total;
    }

    private static final class Cand {
        final AdvData.Ant ant;
        final int stars;
        final double score;

        Cand(AdvData.Ant a, int s, double sc) {
            ant = a;
            stars = s;
            score = sc;
        }
    }

    public static Plan plan(java.util.Map<Integer, Own> owned, int[] formation, boolean boss) {
        double[] mix = enemyMix(formation, boss);
        ArrayList<Cand> cand = new ArrayList<Cand>();
        for (AdvData.Ant a : AdvData.ANTS) {
            Own o = owned.get(a.id);
            if (o != null && !o.excl) cand.add(new Cand(a, o.stars, antScore(a, o.stars, mix)));
        }
        ArrayList<AdvData.Syn> ready = new ArrayList<AdvData.Syn>();
        for (AdvData.Syn s : AdvData.SYNS) {
            if (synergyState(s, owned).state != READY) continue;
            boolean ok = true;
            for (int id : s.need) if (owned.get(id).excl) ok = false;
            if (ok) ready.add(s);
        }
        if (cand.size() <= SIZE) return finish(cand, ready, mix);
        Collections_sort(cand);
        ArrayList<Cand> pool = new ArrayList<Cand>(cand.subList(0, Math.min(16, cand.size())));
        for (AdvData.Syn s : ready) {
            for (int id : s.need) {
                boolean in = false;
                for (Cand c : pool) if (c.ant.id == id) in = true;
                if (in || pool.size() >= 26) continue;
                for (Cand c : cand) if (c.ant.id == id) pool.add(c);
            }
        }
        final int n = pool.size();
        int[] idx = new int[SIZE];
        double[] bestV = {-1};
        int[][] best = new int[1][];
        search(pool, ready, 0, 0, idx, bestV, best);
        ArrayList<Cand> sel = new ArrayList<Cand>();
        for (int i : best[0]) sel.add(pool.get(i));
        return finish(sel, ready, mix);
    }

    private static void Collections_sort(ArrayList<Cand> c) {
        java.util.Collections.sort(c, new Comparator<Cand>() {
            @Override
            public int compare(Cand a, Cand b) {
                return Double.compare(b.score, a.score);
            }
        });
    }

    private static void search(ArrayList<Cand> pool, ArrayList<AdvData.Syn> ready, int start, int depth, int[] idx, double[] bestV, int[][] best) {
        if (depth == SIZE) {
            double v = value(pool, ready, idx);
            if (v > bestV[0]) {
                bestV[0] = v;
                best[0] = idx.clone();
            }
            return;
        }
        for (int i = start; i <= pool.size() - (SIZE - depth); i++) {
            idx[depth] = i;
            search(pool, ready, i + 1, depth + 1, idx, bestV, best);
        }
    }

    private static double value(ArrayList<Cand> pool, ArrayList<AdvData.Syn> ready, int[] idx) {
        double v = 0;
        boolean front = false;
        ArrayList<Integer> ids = new ArrayList<Integer>();
        for (int i : idx) {
            Cand c = pool.get(i);
            v += c.score;
            ids.add(c.ant.id);
            if (c.ant.troop == 0) front = true;
        }
        for (AdvData.Syn s : ready) {
            boolean all = true;
            for (int id : s.need) if (!ids.contains(id)) all = false;
            if (all) v += s.bonus;
        }
        return v + (front ? FRONT_BONUS : 0);
    }

    private static Plan finish(List<Cand> sel0, List<AdvData.Syn> ready, double[] mix) {
        ArrayList<Cand> sel = new ArrayList<Cand>(sel0);
        Collections_sort(sel);
        Plan p = new Plan();
        ArrayList<Integer> ids = new ArrayList<Integer>();
        for (Cand c : sel) {
            ids.add(c.ant.id);
            p.total += c.score;
        }
        for (AdvData.Syn s : ready) {
            boolean all = true;
            for (int id : s.need) if (!ids.contains(id)) all = false;
            if (all) {
                p.total += s.bonus;
                p.active.add(s);
            }
        }
        boolean front = false;
        for (Cand c : sel) if (c.ant.troop == 0) front = true;
        if (front) p.total += FRONT_BONUS;
        double tot = total(mix);
        for (Cand c : sel) {
            double m = c.ant.troop == PEACE ? 1 : matchup(c.ant.troop, mix);
            Pick pk = new Pick(c.ant, c.stars, c.score, m);
            pk.why.add(AdvData.RANK_NAMES[c.ant.rank] + " · " + c.stars + "★");
            if (c.ant.troop == PEACE) {
                pk.why.add("мирный: в бою слабее, берём ради синергии");
            } else if (tot > 0) {
                StringBuilder good = new StringBuilder(), bad = new StringBuilder();
                for (int t = 0; t < 4; t++) {
                    if (mix[t] <= 0) continue;
                    double k = AdvData.COUNTERS[c.ant.troop][t];
                    if (k > 1.05) good.append(good.length() > 0 ? ", " : "").append(AdvData.TROOPS[t]);
                    else if (k < 0.95) bad.append(bad.length() > 0 ? ", " : "").append(AdvData.TROOPS[t]);
                }
                if (good.length() > 0) pk.why.add("сильна против: " + good);
                if (bad.length() > 0) pk.why.add("слабее против: " + bad);
                if (good.length() == 0 && bad.length() == 0) pk.why.add("нейтральна против врагов");
            } else {
                pk.why.add("строй врагов не задан");
            }
            for (AdvData.Syn s : p.active) if (Arrays.binarySearch(sortedCopy(s.need), c.ant.id) >= 0) pk.why.add("в синергии «" + s.name + "» (+" + s.bonus + ")");
            p.squad.add(pk);
        }
        return p;
    }

    private static int[] sortedCopy(int[] a) {
        int[] b = a.clone();
        Arrays.sort(b);
        return b;
    }

    /** Тип врага по слову от ИИ: 0 Боец, 1 Стрелок, 2 Разведчик, −1 пусто. */
    public static int troopOf(String s) {
        if (s == null) return -1;
        String t = s.toLowerCase().trim();
        if (t.equals("fighter") || t.equals("боец") || t.equals("b")) return 0;
        if (t.equals("shooter") || t.equals("стрелок") || t.equals("s")) return 1;
        if (t.equals("scout") || t.equals("разведчик") || t.equals("r")) return 2;
        return -1;
    }
}
