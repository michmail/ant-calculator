package ru.antlegion.helper.ui;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import ru.antlegion.helper.ai.AdvLink;
import ru.antlegion.helper.core.AdvCore;
import ru.antlegion.helper.core.AdvData;

/** «Помощник Приключений»: строй врагов 3×3, мои муравьи со звёздами, подбор отряда из пяти. */
public final class AdvModel implements AdvLink.Source {
    private final AppCore core;
    public boolean boss = true, planOn;
    public final int[] form = {0, 1, 0, 1, 0, 1, 2, 1, 2};
    public final Map<Integer, AdvCore.Own> owned = new TreeMap<Integer, AdvCore.Own>();
    private final Random rnd = new Random();
    private String saved = "", planKey = "";
    private AdvCore.Plan plan;

    AdvModel(AppCore core) {
        this.core = core;
    }

    void load() {
        String[] p = core.store.get("adv.st", "").split("\\|", -1);
        if (p.length >= 4 && p[1].length() == 9) {
            boss = !"0".equals(p[0]);
            for (int i = 0; i < 9; i++) {
                char c = p[1].charAt(i);
                form[i] = c >= '0' && c <= '2' ? c - '0' : -1;
            }
            if (form[4] < 0) form[4] = 0;
            planOn = "1".equals(p[2]);
            owned.clear();
            if (p[3].length() > 0) {
                for (String e : p[3].split(",")) {
                    String[] q = e.split(":");
                    if (q.length < 3) continue;
                    int id = AppCore.parse(q[0], -1);
                    if (AdvData.ant(id) == null) continue;
                    owned.put(id, new AdvCore.Own(AppCore.clamp(AppCore.parse(q[1], 1), 1, 5), "1".equals(q[2])));
                }
            }
        }
        saved = sig();
        AdvLink.source = this;
    }

    private String sig() {
        StringBuilder f = new StringBuilder();
        for (int v : form) f.append(v < 0 ? '.' : (char) ('0' + v));
        StringBuilder o = new StringBuilder();
        for (Map.Entry<Integer, AdvCore.Own> e : owned.entrySet()) {
            if (o.length() > 0) o.append(',');
            o.append(e.getKey()).append(':').append(e.getValue().stars).append(':').append(e.getValue().excl ? 1 : 0);
        }
        return (boss ? 1 : 0) + "|" + f + "|" + (planOn ? 1 : 0) + "|" + o;
    }

    void saveIfChanged(AppCore.Store s) {
        String g = sig();
        if (g.equals(saved)) return;
        saved = g;
        s.put("adv.st", g);
    }

    /** Подбор по текущим данным; пересчитывается только при изменении входа. */
    public AdvCore.Plan plan() {
        String k = sig();
        if (plan == null || !k.equals(planKey)) {
            plan = AdvCore.plan(owned, form, boss);
            planKey = k;
        }
        return plan;
    }

    public int available() {
        int n = 0;
        for (AdvCore.Own o : owned.values()) if (!o.excl) n++;
        return n;
    }

    public void cycle(int i) {
        int v = form[i] + 1;
        if (v > 2) v = -1;
        if (i == 4 && v < 0) v = 0;
        form[i] = v;
    }

    public void randomForm() {
        for (int i = 0; i < 9; i++) form[i] = rnd.nextDouble() < 0.12 && i != 4 ? -1 : rnd.nextInt(3);
    }

    public void clearForm() {
        for (int i = 0; i < 9; i++) form[i] = -1;
        form[4] = 0;
    }

    @Override
    public Map<Integer, AdvCore.Own> owned() {
        return owned;
    }

    @Override
    public void apply(int[] f, boolean b) {
        for (int i = 0; i < 9; i++) form[i] = i < f.length && f[i] >= 0 && f[i] <= 2 ? f[i] : -1;
        if (form[4] < 0) form[4] = 0;
        boss = b;
        core.invalidate();
    }

    public Map<Integer, AdvCore.Own> copyOwned() {
        HashMap<Integer, AdvCore.Own> c = new HashMap<Integer, AdvCore.Own>();
        for (Map.Entry<Integer, AdvCore.Own> e : owned.entrySet()) c.put(e.getKey(), new AdvCore.Own(e.getValue().stars, e.getValue().excl));
        return c;
    }
}
