package ru.antlegion.helper.ui;

import java.util.ArrayList;
import java.util.List;

import ru.antlegion.helper.core.SortCore;

/** «Сортировка колб»: поле, поиск решения по кускам (чтобы не вешать экран), просмотр плана, сохранения и история. */
public final class SortModel {
    public static final class Plan {
        public final String[] start;
        public final List<int[]> moves;
        public final boolean reveal;

        Plan(String[] start, List<int[]> moves, boolean reveal) {
            this.start = start;
            this.moves = moves;
            this.reveal = reveal;
        }
    }

    public static final class Entry {
        public long t;
        public int cap;
        public String[] start;
        public List<int[]> moves;
        public boolean reveal;
    }

    private final AppCore core;
    public int cap = 4;
    public String[] flasks = empty(9);
    public boolean erase;
    public char color = 'a';
    public Plan plan;
    public int k;
    public boolean playing;
    public boolean searching;
    public int expanded;
    public String status = "";
    public int delay = 900, limit = 200000;
    public boolean autosave = true;
    public final ArrayList<Entry> hist = new ArrayList<Entry>();
    public Entry saved, auto;

    private SortCore.Search search;
    private String[] searchStart;
    private boolean searchReveal;
    private final Runnable searchTick = new Runnable() {
        @Override
        public void run() {
            pump();
            core.invalidate();
        }
    };
    private final Runnable playTick = new Runnable() {
        @Override
        public void run() {
            if (!playing || plan == null) return;
            if (k < plan.moves.size()) k++;
            if (k >= plan.moves.size()) playing = false;
            else core.clock.post(this, delay);
            core.invalidate();
        }
    };

    SortModel(AppCore core) {
        this.core = core;
    }

    static String[] empty(int n) {
        String[] a = new String[n];
        for (int i = 0; i < n; i++) a[i] = "";
        return a;
    }

    // ------------------------------------------------------------------ сохранение

    void load() {
        AppCore.Store s = core.store;
        String[] set = s.get("sort.set", "").split("\\|");
        if (set.length >= 4) {
            cap = AppCore.clamp(AppCore.parse(set[0], 4), SortCore.MIN_CAP, SortCore.MAX_CAP);
            limit = AppCore.clamp(AppCore.parse(set[1], 200000), 10000, 2000000);
            autosave = !"0".equals(set[2]);
            delay = AppCore.clamp(AppCore.parse(set[3], 900), 200, 5000);
        }
        saved = decodeEntry(s.get("sort.save", ""));
        auto = decodeEntry(s.get("sort.auto", ""));
        String h = s.get("sort.hist", "");
        if (h.length() > 0) {
            for (String line : h.split("\n")) {
                Entry e = decodeEntry(line);
                if (e != null && e.moves != null) hist.add(e);
            }
        }
        if (auto != null && auto.start.length >= SortCore.MIN_FLASKS) {
            cap = auto.cap;
            flasks = normalize(auto.start);
            status = "Восстановлено автосохранённое поле.";
        }
    }

    private static String encodeEntry(Entry e) {
        return e.t + "|" + e.cap + "|" + (e.reveal ? 1 : 0) + "|" + SortCore.encode(e.start) + "|"
            + (e.moves == null ? "" : SortCore.encodeMoves(e.moves));
    }

    private static Entry decodeEntry(String s) {
        if (s == null || s.length() == 0) return null;
        try {
            String[] p = s.split("\\|", -1);
            if (p.length < 5) return null;
            Entry e = new Entry();
            e.t = Long.parseLong(p[0]);
            e.cap = AppCore.clamp(AppCore.parse(p[1], 4), SortCore.MIN_CAP, SortCore.MAX_CAP);
            e.reveal = "1".equals(p[2]);
            e.start = SortCore.decode(p[3]);
            e.moves = p[4].length() == 0 ? new ArrayList<int[]>() : SortCore.decodeMoves(p[4]);
            if (e.start == null || e.start.length < SortCore.MIN_FLASKS || e.start.length > SortCore.MAX_FLASKS) return null;
            return e;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    void saveSettings() {
        core.store.put("sort.set", cap + "|" + limit + "|" + (autosave ? 1 : 0) + "|" + delay);
    }

    private void saveHist() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < hist.size(); i++) sb.append(i > 0 ? "\n" : "").append(encodeEntry(hist.get(i)));
        core.store.put("sort.hist", sb.toString());
    }

    private Entry entryOf(String[] st) {
        Entry e = new Entry();
        e.t = core.clock.now();
        e.cap = cap;
        e.start = SortCore.copy(st);
        e.moves = new ArrayList<int[]>();
        return e;
    }

    void doAutosave() {
        if (!autosave || plan != null) return;
        auto = entryOf(flasks);
        core.store.put("sort.auto", encodeEntry(auto));
    }

    public void saveSlot() {
        saved = entryOf(plan != null ? plan.start : flasks);
        core.store.put("sort.save", encodeEntry(saved));
        status = "Поле сохранено.";
    }

    public void loadEntry(Entry e) {
        if (e == null) return;
        cap = e.cap;
        saveSettings();
        setFlasks(e.start);
        status = "Поле загружено.";
    }

    public void showHistory(int i) {
        if (i < 0 || i >= hist.size()) return;
        Entry e = hist.get(i);
        stopPlay();
        cancelSearch();
        cap = e.cap;
        flasks = SortCore.copy(e.start);
        plan = new Plan(SortCore.copy(e.start), e.moves, e.reveal);
        k = 0;
        status = "Показано сохранённое решение.";
    }

    public void clearHistory() {
        hist.clear();
        saveHist();
    }

    // ------------------------------------------------------------------ поле

    String[] normalize(String[] fl) {
        String[] r = new String[fl.length];
        for (int i = 0; i < fl.length; i++) r[i] = fl[i].length() > cap ? fl[i].substring(0, cap) : fl[i];
        return r;
    }

    public void setFlasks(String[] fl) {
        stopPlay();
        cancelSearch();
        plan = null;
        k = 0;
        flasks = normalize(SortCore.copy(fl));
        doAutosave();
    }

    public String[] view() {
        return plan != null ? SortCore.applyAll(plan.start, plan.moves, k) : flasks;
    }

    public void tapFlask(int i) {
        if (plan != null || searching || i < 0 || i >= flasks.length) return;
        String f = flasks[i];
        if (erase) {
            if (f.length() > 0) flasks[i] = f.substring(0, f.length() - 1);
        } else {
            if (f.length() >= cap) {
                status = "Колба " + (i + 1) + " уже полная.";
                return;
            }
            flasks[i] = f + color;
        }
        doAutosave();
    }

    public void addFlask(int d) {
        if (plan != null || searching) return;
        int n = flasks.length + d;
        if (n < SortCore.MIN_FLASKS || n > SortCore.MAX_FLASKS) return;
        String[] r = new String[n];
        for (int i = 0; i < n; i++) r[i] = i < flasks.length ? flasks[i] : "";
        flasks = r;
        doAutosave();
    }

    public void clearField() {
        setFlasks(empty(flasks.length));
        status = "Поле очищено.";
    }

    public void setCap(int c) {
        if (c < SortCore.MIN_CAP || c > SortCore.MAX_CAP || c == cap) return;
        cap = c;
        saveSettings();
        flasks = normalize(flasks);
        if (plan != null) editPlan();
        doAutosave();
    }

    public void preset(int nColors, int nEmpty, boolean hidden) {
        long seed = System.currentTimeMillis() & 0xffffff;
        String[] p = SortCore.randomPuzzle(nColors, nEmpty, cap, seed);
        if (p == null) {
            status = "Не удалось собрать поле — попробуйте ещё раз.";
            return;
        }
        if (hidden) p = SortCore.hideUnder(p, 0.6, seed & 0xffff);
        setFlasks(p);
        status = hidden ? "Поле на " + p.length + " колб: часть цветов скрыта. Нажмите «Решить» — решатель найдёт ходы до раскрытия цвета."
            : "Поле на " + p.length + " колб. Нажмите «Решить».";
    }

    public void editPlan() {
        if (plan == null) return;
        stopPlay();
        flasks = SortCore.copy(plan.start);
        plan = null;
        k = 0;
        status = "Можно менять поле.";
        doAutosave();
    }

    // ------------------------------------------------------------------ поиск

    public void solve() {
        if (searching) {
            cancelSearch();
            status = "Поиск остановлен.";
            return;
        }
        SortCore.Analysis a = SortCore.analyze(flasks, cap);
        if (!a.errors.isEmpty()) {
            status = "Исправьте ошибки: " + a.errors.get(0);
            return;
        }
        if (a.total == 0) {
            status = "Поле пустое — добавьте цвета.";
            return;
        }
        if (SortCore.isSolved(flasks) && a.unknown == 0) {
            status = "Колбы уже отсортированы — ходов не нужно.";
            return;
        }
        searchReveal = a.unknown > 0;
        searchStart = SortCore.copy(flasks);
        search = SortCore.createSearch(flasks, cap, searchReveal, limit);
        searching = true;
        expanded = 0;
        status = searchReveal ? "Ищу ходы до раскрытия скрытого цвета…" : "Ищу решение…";
        core.clock.post(searchTick, 0);
    }

    private void pump() {
        if (!searching || search == null) return;
        int st = search.run(6000);
        expanded = search.expanded;
        if (st == SortCore.RUNNING) {
            core.clock.post(searchTick, 0);
            return;
        }
        SortCore.Search sr = search;
        boolean reveal = searchReveal;
        String[] start = searchStart;
        searching = false;
        search = null;
        if (st == SortCore.FOUND) {
            plan = new Plan(start, new ArrayList<int[]>(sr.moves), reveal);
            k = 0;
            Entry e = new Entry();
            e.t = core.clock.now();
            e.cap = cap;
            e.start = start;
            e.moves = plan.moves;
            e.reveal = reveal;
            hist.add(0, e);
            while (hist.size() > 30) hist.remove(hist.size() - 1);
            saveHist();
            status = plan.moves.isEmpty() ? "Ходов не нужно." : "Найдено: " + plan.moves.size() + " " + movesWord(plan.moves.size()) + ".";
        } else if (st == SortCore.LIMIT) {
            status = "За лимит поиска решения не найдено. Увеличьте лимит в «Настройках» или проверьте цвета.";
        } else {
            SortCore.Analysis a = SortCore.analyze(start, cap);
            status = a.empty == 0 ? "Решения нет: нет ни одной пустой колбы, переливать некуда."
                : (reveal ? "Не нашёл ходов, открывающих скрытый цвет. Проверьте поле." : "Решения нет. Проверьте цвета: возможно, где-то ошибка.");
        }
    }

    static String movesWord(int n) {
        int m = n % 100, d = n % 10;
        if (m >= 11 && m <= 14) return "ходов";
        return d == 1 ? "ход" : (d >= 2 && d <= 4) ? "хода" : "ходов";
    }

    private void cancelSearch() {
        searching = false;
        search = null;
        core.clock.cancel(searchTick);
    }

    // ------------------------------------------------------------------ просмотр плана

    public void stopPlay() {
        playing = false;
        core.clock.cancel(playTick);
    }

    public void togglePlay() {
        if (plan == null) return;
        if (playing) {
            stopPlay();
            return;
        }
        if (k >= plan.moves.size()) return;
        playing = true;
        core.clock.cancel(playTick);
        core.clock.post(playTick, Math.min(delay, 500));
    }

    public void step(int d) {
        if (plan == null) return;
        stopPlay();
        k = Math.max(0, Math.min(plan.moves.size(), k + d));
    }

    public void gotoStep(int i) {
        if (plan == null) return;
        stopPlay();
        k = Math.max(0, Math.min(plan.moves.size(), i));
    }

    // ------------------------------------------------------------------ тексты

    public static String moveTitle(int[] m) {
        return "Колба " + (m[0] + 1) + " → колба " + (m[1] + 1);
    }

    public static String moveSub(String[] st, int[] m) {
        String f = st[m[0]];
        char c = f.length() == 0 ? '?' : f.charAt(f.length() - 1);
        return SortCore.name(c) + (m[2] > 1 ? " ×" + m[2] : "");
    }

    public static int moveColor(String[] st, int[] m) {
        String f = st[m[0]];
        return SortCore.argb(f.length() == 0 ? '?' : f.charAt(f.length() - 1));
    }
}
