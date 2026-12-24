package ru.antlegion.helper.core;

import java.util.Random;

/** Симулятор получения наследий — расчёты (порт amber-core.js). Шансы и прибавки передаются массивами. */
public final class AmberCore {
    private AmberCore() {}

    public static double[] normalize(double[] r) {
        double s = 0;
        double[] o = new double[r.length];
        for (int i = 0; i < r.length; i++) {
            o[i] = r[i] > 0 ? r[i] : 0;
            s += o[i];
        }
        if (s <= 0) return new double[] {100, 0, 0, 0, 0};
        for (int i = 0; i < o.length; i++) o[i] = o[i] / s * 100;
        return o;
    }

    public static int roll(double[] rates, Random rnd) {
        double[] r = normalize(rates);
        double x = rnd.nextDouble() * 100, acc = 0;
        for (int i = 0; i < r.length; i++) {
            acc += r[i];
            if (x < acc) return i;
        }
        return r.length - 1;
    }

    public static final class Pull {
        public int q;
        public boolean pity;
        public double progress;
    }

    /** Одна попытка: прогресс мифического копится на каждой попытке. progress — in/out. */
    public static Pull pull(double progress, double pityStep, double[] rates, Random rnd) {
        Pull p = new Pull();
        double pr = Math.min(100, progress + pityStep);
        if (pr >= 100) {
            p.q = 4;
            p.pity = true;
            pr = 0;
        } else {
            p.q = roll(rates, rnd);
            if (p.q == 4) pr = 0;
        }
        p.progress = pr;
        return p;
    }

    public static int attemptsToGoal(double progress, double pityStep, double[] rates, int goalQ, Random rnd, int max) {
        double pr = progress;
        for (int n = 1; n <= max; n++) {
            Pull p = pull(pr, pityStep, rates, rnd);
            pr = p.progress;
            if (p.q >= goalQ) return n;
        }
        return -1;
    }

    /** {среднее, максимум, удачных запусков}; среднее −1, если цель недостижима. */
    public static double[] estimate(double progress, double pityStep, double[] rates, int goalQ, Random rnd, int runs) {
        double sum = 0, mx = 0;
        int ok = 0;
        for (int i = 0; i < runs; i++) {
            int n = attemptsToGoal(progress, pityStep, rates, goalQ, rnd, 5000);
            if (n > 0) {
                sum += n;
                ok++;
                if (n > mx) mx = n;
            }
        }
        return new double[] {ok > 0 ? sum / ok : -1, mx, ok};
    }
}
