package ru.antlegion.helper.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import ru.antlegion.helper.core.LegacyData;

/** «Наследия Ant Legion»: каталог с фильтрами, отметки «получено», основной тип войск. */
public final class LegacyModel {
    private final AppCore core;
    public final Set<Integer> own = new HashSet<Integer>();
    /** Основной тип войск: 0 Боец, 1 Стрелок, 2 Разведчик. */
    public int mainTroop;
    // фильтры
    public boolean antsView, excl, size, missing;
    public int troop = -1, rar = -1;
    /** "", "combat", "peace". */
    public String kind = "";
    public String army = "";
    private String saved = "";

    LegacyModel(AppCore core) {
        this.core = core;
    }

    void load() {
        String o = core.store.get("legacy.own", "");
        if (o.length() > 0) for (String s : o.split(",")) own.add(AppCore.parse(s, -1));
        mainTroop = AppCore.clamp(AppCore.parse(core.store.get("legacy.troop", "0"), 0), 0, 2);
        saved = sig();
    }

    private String sig() {
        List<Integer> l = new ArrayList<Integer>(own);
        Collections.sort(l);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < l.size(); i++) sb.append(i > 0 ? "," : "").append(l.get(i));
        return sb + "|" + mainTroop;
    }

    void saveIfChanged(AppCore.Store s) {
        String g = sig();
        if (g.equals(saved)) return;
        saved = g;
        s.put("legacy.own", g.substring(0, g.lastIndexOf('|')));
        s.put("legacy.troop", String.valueOf(mainTroop));
    }

    public void resetFilters() {
        troop = -1;
        rar = -1;
        kind = "";
        army = "";
        excl = size = missing = false;
    }

    public boolean match(LegacyData.Legacy l) {
        if (troop >= 0 && !l.troop.equals(LegacyData.TROOPS[troop])) return false;
        if (rar >= 0 && l.rarity != rar) return false;
        if (kind.length() > 0 && !l.kind.equals(kind)) return false;
        if (army.length() > 0 && !army.equals(l.army)) return false;
        if (excl && !l.exclusive) return false;
        if (size && !l.size) return false;
        if (missing && own.contains(l.id)) return false;
        return true;
    }

    public List<LegacyData.Legacy> list() {
        ArrayList<LegacyData.Legacy> out = new ArrayList<LegacyData.Legacy>();
        for (LegacyData.Legacy l : LegacyData.LEGACIES) if (match(l)) out.add(l);
        Collections.sort(out, new Comparator<LegacyData.Legacy>() {
            @Override
            public int compare(LegacyData.Legacy a, LegacyData.Legacy b) {
                if (a.rarity != b.rarity) return b.rarity - a.rarity;
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        return out;
    }

    public int ownedCount() {
        int n = 0;
        for (LegacyData.Legacy l : LegacyData.LEGACIES) if (own.contains(l.id)) n++;
        return n;
    }

    public void toggle(int id) {
        if (!own.remove(id)) own.add(id);
    }

    /** Наследия основного типа и мирные. */
    public static boolean forTroop(LegacyData.Legacy l, int troop) {
        return l.troop.equals(LegacyData.TROOPS[troop]) || l.troop.equals("Мирный");
    }

    /** Недостающие наследия основного типа по убыванию ценности. */
    public List<LegacyData.Legacy> advice() {
        final int t = mainTroop;
        ArrayList<LegacyData.Legacy> miss = new ArrayList<LegacyData.Legacy>();
        for (LegacyData.Legacy l : LegacyData.LEGACIES) if (!own.contains(l.id) && forTroop(l, t)) miss.add(l);
        Collections.sort(miss, new Comparator<LegacyData.Legacy>() {
            @Override
            public int compare(LegacyData.Legacy a, LegacyData.Legacy b) {
                return score(b, t) - score(a, t);
            }
        });
        return miss;
    }

    static int score(LegacyData.Legacy l, int t) {
        return l.rarity * 10 + ("combat".equals(l.kind) && l.troop.equals(LegacyData.TROOPS[t]) ? 6 : 0) + (l.size ? 3 : 0) + (l.exclusive ? 2 : 0);
    }

    public static String why(LegacyData.Legacy l, int t) {
        StringBuilder sb = new StringBuilder(LegacyData.RARITIES[l.rarity].toLowerCase() + " наследие");
        if ("combat".equals(l.kind) && l.troop.equals(LegacyData.TROOPS[t])) sb.append(", боевое для вашего типа");
        else if (l.peace()) sb.append(", мирное: помогает развитию");
        if (l.size) sb.append(", прибавка к размеру армии");
        if (l.exclusive) sb.append(", эксклюзив");
        return sb.toString();
    }
}
