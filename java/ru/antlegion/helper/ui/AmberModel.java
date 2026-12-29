package ru.antlegion.helper.ui;

import java.util.ArrayList;
import java.util.Random;

import ru.antlegion.helper.ai.AppLink;
import ru.antlegion.helper.core.AmberCore;
import ru.antlegion.helper.core.AmberData;

/** «Симулятор получения наследий»: янтарь, прогресс мифического, цели, статистика. Шансы можно править. */
public final class AmberModel implements AppLink.Amber {
    private final AppCore core;
    private final Random rnd = new Random();
    public int ant, type, goal = -1, att, total, mythic, since, dry, pityHits, lastGoal = -1;
    public double progress;
    public final int[] counts = new int[5], byType = new int[3];
    /** {муравей, тип, качество, номер попытки, гарантия} — новые сверху. */
    public final ArrayList<int[]> last = new ArrayList<int[]>();
    /** {цель, попыток, тип, выпало}. */
    public final ArrayList<int[]> goals = new ArrayList<int[]>();
    public double[][] rates = new double[3][];
    public double[] pity = new double[3];
    public boolean edited;
    public String status = "Нажмите «Получить», чтобы открыть янтарь, или задайте цель и запустите «Авто».";
    /** Окно победы: {попыток, выпало}; null — нет. */
    public int[] win;
    private String saved = "";

    // оценка попыток до цели (кэш)
    private String estKey = "";
    public double estAvg, estMax;

    AmberModel(AppCore core) {
        this.core = core;
        defaults();
    }

    private void defaults() {
        for (int i = 0; i < 3; i++) {
            rates[i] = AmberData.RATES[i].clone();
            pity[i] = AmberData.PITY[i];
        }
        edited = false;
    }

    void load() {
        AppCore.Store s = core.store;
        String r = s.get("amber.rates", "");
        if (r.length() > 0) {
            try {
                String[] p = r.split(";");
                double[][] nr = new double[3][5];
                for (int i = 0; i < 3; i++) {
                    String[] v = p[i].split(",");
                    for (int k = 0; k < 5; k++) nr[i][k] = Math.max(0, Double.parseDouble(v[k]));
                }
                String[] pv = p[3].split(",");
                for (int i = 0; i < 3; i++) pity[i] = Math.max(0, Math.min(100, Double.parseDouble(pv[i])));
                rates = nr;
                edited = true;
            } catch (RuntimeException e) {
                defaults();
            }
        }
        String st = s.get("amber.st", "");
        if (st.length() > 0) {
            try {
                String[] p = st.split("\\|", -1);
                ant = AppCore.clamp(AppCore.parse(p[0], 0), 0, AmberData.ANTS.length - 1);
                type = AppCore.clamp(AppCore.parse(p[1], 0), 0, 2);
                progress = Math.max(0, Math.min(99, Double.parseDouble(p[2])));
                goal = AppCore.clamp(AppCore.parse(p[3], -1), -1, 4);
                att = AppCore.parse(p[4], 0);
                total = AppCore.parse(p[5], 0);
                mythic = AppCore.parse(p[6], 0);
                since = AppCore.parse(p[7], 0);
                dry = AppCore.parse(p[8], 0);
                pityHits = AppCore.parse(p[9], 0);
                lastGoal = AppCore.clamp(AppCore.parse(p[10], -1), -1, 4);
                String[] c = p[11].split(",");
                for (int i = 0; i < 5 && i < c.length; i++) counts[i] = AppCore.parse(c[i], 0);
                String[] b = p[12].split(",");
                for (int i = 0; i < 3 && i < b.length; i++) byType[i] = AppCore.parse(b[i], 0);
                last.clear();
                for (String e : p[13].split(";")) {
                    int[] v = ints(e, 5);
                    if (v != null) last.add(v);
                }
                goals.clear();
                for (String e : p[14].split(";")) {
                    int[] v = ints(e, 4);
                    if (v != null) goals.add(v);
                }
            } catch (RuntimeException e) {
                resetStats();
            }
        }
        saved = signature();
        AppLink.amber = this;
    }

    @Override
    public String apply(int t, int p) {
        type = AppCore.clamp(t, 0, 2);
        progress = Math.max(0, Math.min(99, p));
        estKey = "";
        double[] e = AmberCore.estimate(progress, pity[type], rates[type], 4, rnd, 1000);
        double[] nr = AmberCore.normalize(rates[type]);
        double rarePlus = nr[2] + nr[3] + nr[4];
        status = "ИИ прочитал с экрана: " + AmberData.TYPE_NAMES[type] + " янтарь, прогресс " + Math.round(progress) + "%.";
        core.invalidate();
        StringBuilder sb = new StringBuilder("Янтарь: " + AmberData.TYPE_NAMES[type] + ", прогресс " + Math.round(progress) + "%. ");
        if (e[0] > 0) sb.append("До мифического в среднем ≈ ").append(Math.round(e[0])).append(" попыток (до ").append(Math.round(e[1])).append("). ");
        sb.append("Шанс редкого и выше за попытку — ").append(AmberScreen.trim(rarePlus)).append("%");
        sb.append(edited ? "." : " (шансы пока примерные).");
        return sb.toString();
    }

    private static int[] ints(String s, int n) {
        if (s.length() == 0) return null;
        String[] p = s.split(",");
        if (p.length < n) return null;
        int[] v = new int[n];
        for (int i = 0; i < n; i++) v[i] = AppCore.parse(p[i], 0);
        return v;
    }

    private static String join(ArrayList<int[]> l) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < l.size(); i++) {
            if (i > 0) sb.append(';');
            int[] v = l.get(i);
            for (int k = 0; k < v.length; k++) sb.append(k > 0 ? "," : "").append(v[k]);
        }
        return sb.toString();
    }

    private String signature() {
        StringBuilder sb = new StringBuilder();
        sb.append(ant).append('|').append(type).append('|').append(progress).append('|').append(goal).append('|').append(att).append('|')
            .append(total).append('|').append(mythic).append('|').append(since).append('|').append(dry).append('|').append(pityHits).append('|')
            .append(lastGoal).append('|');
        for (int i = 0; i < 5; i++) sb.append(i > 0 ? "," : "").append(counts[i]);
        sb.append('|');
        for (int i = 0; i < 3; i++) sb.append(i > 0 ? "," : "").append(byType[i]);
        sb.append('|').append(join(last)).append('|').append(join(goals));
        return sb.toString();
    }

    private String ratesSig() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 3; i++) {
            for (int k = 0; k < 5; k++) sb.append(k > 0 ? "," : "").append(rates[i][k]);
            sb.append(';');
        }
        for (int i = 0; i < 3; i++) sb.append(i > 0 ? "," : "").append(pity[i]);
        return sb.toString();
    }

    void saveIfChanged(AppCore.Store s) {
        String sig = signature();
        if (!sig.equals(saved)) {
            saved = sig;
            s.put("amber.st", sig);
        }
    }

    void saveRates() {
        edited = true;
        core.store.put("amber.rates", ratesSig());
        estKey = "";
    }

    public void restoreRates() {
        defaults();
        core.store.put("amber.rates", "");
        estKey = "";
    }

    // ------------------------------------------------------------------ действия

    private AmberCore.Pull record() {
        AmberCore.Pull res = AmberCore.pull(progress, pity[type], rates[type], rnd);
        progress = res.progress;
        total++;
        counts[res.q]++;
        byType[type]++;
        if (res.pity) pityHits++;
        if (res.q == 4) {
            mythic++;
            dry = Math.max(dry, since + 1);
            since = 0;
        } else {
            since++;
        }
        if (goal >= 0) att++;
        last.add(0, new int[] {ant, type, res.q, total, res.pity ? 1 : 0});
        while (last.size() > 12) last.remove(last.size() - 1);
        return res;
    }

    private boolean checkGoal(AmberCore.Pull res) {
        if (goal < 0 || res.q < goal) return false;
        goals.add(new int[] {goal, att, type, res.q});
        if (goals.size() > 50) goals.remove(0);
        win = new int[] {att, res.q};
        lastGoal = goal;
        goal = -1;
        att = 0;
        return true;
    }

    public void pullOne() {
        AmberCore.Pull res = record();
        checkGoal(res);
        status = "Выпало: " + AmberData.QUALITIES[res.q] + (res.pity ? " (сработала гарантия)" : "") + ".";
        estKey = "";
    }

    /** false — цели нет (нужно её задать). */
    public boolean auto() {
        if (goal < 0) {
            status = "Сначала установите цель.";
            return false;
        }
        int n = 0;
        boolean hit = false;
        AmberCore.Pull lastRes = null;
        while (n < 20000 && !hit) {
            n++;
            lastRes = record();
            if (lastRes.q >= goal) hit = true;
        }
        if (!hit) {
            status = "Цель не достигнута за 20 000 попыток — проверьте шансы.";
            return true;
        }
        int a = att;
        checkGoal(lastRes);
        status = "Цель достигнута за " + a + " попыток.";
        estKey = "";
        return true;
    }

    public void setGoal(int q) {
        goal = q;
        att = 0;
        status = q < 0 ? "Цель убрана." : "Цель установлена: " + AmberData.QUALITIES[q] + (q < 4 ? " и выше" : "") + ".";
    }

    public void addProgress(int d) {
        progress = Math.max(0, Math.min(99, progress + d));
        estKey = "";
    }

    public void resetStats() {
        total = mythic = since = dry = pityHits = att = 0;
        for (int i = 0; i < 5; i++) counts[i] = 0;
        for (int i = 0; i < 3; i++) byType[i] = 0;
        goals.clear();
        last.clear();
    }

    public void resetAll() {
        resetStats();
        type = 0;
        progress = 0;
        goal = -1;
        status = "Всё сброшено.";
        estKey = "";
    }

    /** Оценка «попыток до цели» для качества q при текущем прогрессе (кэшируется). */
    public void estimate(int q) {
        String key = type + "|" + q + "|" + Math.round(progress) + "|" + ratesSig();
        if (key.equals(estKey)) return;
        estKey = key;
        double[] e = AmberCore.estimate(progress, pity[type], rates[type], q, rnd, 1500);
        estAvg = e[0];
        estMax = e[1];
    }

    /** Оценка для каталога наследий: прогресс 0, тип янтаря по редкости. */
    public double[] estimateFor(int rarity) {
        int t = rarity <= 1 ? 0 : (rarity == 2 ? 1 : 2);
        return AmberCore.estimate(0, pity[t], rates[t], rarity, rnd, 1200);
    }

    public static int amberFor(int rarity) {
        return rarity <= 1 ? 0 : (rarity == 2 ? 1 : 2);
    }
}
