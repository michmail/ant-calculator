package ru.antlegion.helper.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Логика «Цветочной доски» — перенос flower.js сайта: поле 7×5, комбинации из 3–4 цветков, поиск расстановки, пресеты, экспорт и импорт. */
public final class FlowerCore {
    public static final int ROWS = 5, COLS = 7, TOTAL = ROWS * COLS;

    public static final String[] COLOR_IDS = {"white", "blue", "purple", "yellow", "red"};
    public static final String[] COLOR_NAMES = {"Белый", "Синий", "Фиолетовый", "Жёлтый", "Красный"};
    public static final String[] COLOR_LETTERS = {"Б", "С", "Ф", "Ж", "К"};
    public static final int[] COLOR_RGB = {0xFFF5F5F5, 0xFF3B82F6, 0xFF8B5CF6, 0xFFF59E0B, 0xFFEF4444};
    public static final String[] SOLDIERS = {"scout", "fighter", "shooter"};
    public static final String[] SOLDIER_NAMES = {"Разведчик", "Боец", "Стрелок"};

    public static final class Combo {
        public final int id;
        public final boolean horizontal;
        public final int[] colors;
        public final String unit, bonusType, rarity, name, description;
        public final int power;

        Combo(int id, boolean horizontal, int[] colors, String unit, String bonusType, String rarity, String name, String description, int power) {
            this.id = id;
            this.horizontal = horizontal;
            this.colors = colors;
            this.unit = unit;
            this.bonusType = bonusType;
            this.rarity = rarity;
            this.name = name;
            this.description = description;
            this.power = power;
        }
    }

    public static final Combo[] COMBOS = {
        new Combo(1, true, new int[] {4, 3, 2}, "shooter", "health", "common", "Г - К Ж Ф", "Здоровье солдата-стрелка +10%", 2000),
        new Combo(2, true, new int[] {0, 3, 2}, "fighter", "health", "common", "Г - Б Ж Ф", "Здоровье солдата-бойца +10%", 2000),
        new Combo(3, true, new int[] {1, 3, 2}, "scout", "health", "common", "Г - С Ж Ф", "Здоровье солдата-разведчика +10%", 2000),
        new Combo(4, true, new int[] {4, 0, 1}, "army", "defense", "common", "Г - К Б С", "Защита армии +5%", 2000),
        new Combo(5, true, new int[] {1, 0, 4}, "army", "health", "common", "Г - С Б К", "Здоровье армии +5%", 2000),
        new Combo(6, false, new int[] {4, 3, 2}, "shooter", "defense", "common", "В - К Ж Ф", "Защита солдата-стрелка +10%", 2000),
        new Combo(7, false, new int[] {0, 3, 2}, "fighter", "defense", "common", "В - Б Ж Ф", "Защита солдата-бойца +10%", 2000),
        new Combo(8, false, new int[] {1, 3, 2}, "scout", "defense", "common", "В - С Ж Ф", "Защита солдата-разведчика +10%", 2000),
        new Combo(9, false, new int[] {4, 0, 1}, "army", "defense", "common", "В - К Б С", "Защита армии +5%", 2000),
        new Combo(10, false, new int[] {1, 0, 4}, "army", "health", "common", "В - С Б К", "Здоровье армии +5%", 2000),
        new Combo(11, true, new int[] {4, 4, 4, 4}, "shooter", "attack", "rare", "Г - К К К К", "Атака солдата-стрелка +20%", 5000),
        new Combo(12, true, new int[] {0, 0, 0, 0}, "fighter", "attack", "rare", "Г - Б Б Б Б", "Атака солдата-бойца +20%", 5000),
        new Combo(13, true, new int[] {1, 1, 1, 1}, "scout", "attack", "rare", "Г - С С С С", "Атака солдата-разведчика +20%", 5000),
        new Combo(14, true, new int[] {2, 2, 2, 2}, "army", "defense", "rare", "Г - Ф Ф Ф Ф", "Защита армии +20%", 5000),
        new Combo(15, true, new int[] {3, 3, 3, 3}, "army", "health", "rare", "Г - Ж Ж Ж Ж", "Здоровье армии +20%", 5000),
        new Combo(16, false, new int[] {4, 4, 4, 4}, "shooter", "attack", "rare", "В - К К К К", "Атака солдата-стрелка +20%", 5000),
        new Combo(17, false, new int[] {0, 0, 0, 0}, "fighter", "attack", "rare", "В - Б Б Б Б", "Атака солдата-бойца +20%", 5000),
        new Combo(18, false, new int[] {1, 1, 1, 1}, "scout", "attack", "rare", "В - С С С С", "Атака солдата-разведчика +20%", 5000),
        new Combo(19, false, new int[] {2, 2, 2, 2}, "army", "defense", "rare", "В - Ф Ф Ф Ф", "Защита армии +20%", 5000),
        new Combo(20, false, new int[] {3, 3, 3, 3}, "army", "health", "rare", "В - Ж Ж Ж Ж", "Здоровье армии +20%", 5000),
    };

    private static final Object[][] PRESET_DATA = {
        {"shooter", new int[] {4, 4, 4, 4, 1, 0, 4, 4, 3, 3, 3, 3, 2, 0, 4, 3, 2, 2, 2, 2, 1, 4, 3, 4, 0, 1, 2, 0, 1, 3, 2, 0, 3, 2, 4}},
        {"scout", new int[] {1, 1, 1, 1, 3, 2, 1, 1, 3, 3, 3, 3, 2, 0, 1, 0, 4, 2, 3, 2, 4, 1, 3, 3, 0, 3, 2, 0, 2, 2, 2, 2, 4, 0, 1}},
        {"fighter", new int[] {0, 0, 0, 0, 4, 0, 1, 0, 3, 3, 3, 3, 2, 0, 0, 3, 2, 2, 2, 2, 4, 0, 3, 1, 0, 4, 2, 0, 4, 3, 2, 1, 3, 2, 1}},
    };

    /** Пресет «лучшая расстановка» для типа войск: 35 цветов (индексы) построчно. */
    public static int[] preset(String soldier) {
        for (Object[] p : PRESET_DATA) if (p[0].equals(soldier)) return (int[]) p[1];
        return (int[]) PRESET_DATA[1][1];
    }

    public static String fmt(int n) {
        if (n >= 1000000) return String.format(java.util.Locale.ROOT, "%.1f", n / 1000000.0) + "M";
        if (n >= 1000) return String.format(java.util.Locale.ROOT, "%.1f", n / 1000.0) + "K";
        return String.valueOf(n);
    }

    // ------------------------------------------------------------------ состояние

    /** Поле: -1 — пусто, иначе индекс цвета. */
    public final int[] board = new int[TOTAL];
    public final int[] counts = new int[5];
    public List<String> soldiers = new ArrayList<String>(Arrays.asList("scout"));
    /** «combos» или «power» (на расчёт не влияет, как и на сайте). */
    public String mode = "combos";
    /** Найденные комбинации (id) в порядке сайта. */
    public final List<Integer> used = new ArrayList<Integer>();

    public FlowerCore() {
        Arrays.fill(board, -1);
        recalc();
    }

    public String soldier() {
        return soldiers.isEmpty() ? null : soldiers.get(0);
    }

    public int placed() {
        int n = 0;
        for (int c : board) if (c >= 0) n++;
        return n;
    }

    public static Combo comboById(int id) {
        for (Combo c : COMBOS) if (c.id == id) return c;
        return null;
    }

    public int totalPower() {
        int t = 0;
        for (int id : used) {
            Combo c = comboById(id);
            if (c != null) t += c.power;
        }
        return t;
    }

    /** Нажатие на клетку: заполненная очищается, пустая получает белый цветок (как на сайте). */
    public void tapCell(int i) {
        if (board[i] >= 0) board[i] = -1;
        else board[i] = 0;
        recalc();
    }

    public void reset() {
        Arrays.fill(board, -1);
        recalc();
    }

    public void loadPreset(String soldier) {
        int[] p = preset(soldier == null ? "scout" : soldier);
        System.arraycopy(p, 0, board, 0, TOTAL);
        recalc();
    }

    private static boolean same(int[] a, int[] b) {
        return Arrays.equals(a, b);
    }

    /** Пересчёт найденных комбинаций: сначала горизонтальные, затем вертикальные; длина 4 раньше 3. */
    public void recalc() {
        used.clear();
        int[] lengths = {4, 3};
        for (int row = 0; row < ROWS; row++) {
            for (int start = 0; start < COLS; start++) {
                for (int len : lengths) {
                    if (start + len > COLS) continue;
                    int[] colors = new int[len];
                    boolean all = true;
                    for (int i = 0; i < len; i++) {
                        colors[i] = board[row * COLS + start + i];
                        if (colors[i] < 0) all = false;
                    }
                    if (all) addCombo(true, colors);
                }
            }
        }
        for (int col = 0; col < COLS; col++) {
            for (int start = 0; start < ROWS; start++) {
                for (int len : lengths) {
                    if (start + len > ROWS) continue;
                    int[] colors = new int[len];
                    boolean all = true;
                    for (int i = 0; i < len; i++) {
                        colors[i] = board[(start + i) * COLS + col];
                        if (colors[i] < 0) all = false;
                    }
                    if (all) addCombo(false, colors);
                }
            }
        }
    }

    private void addCombo(boolean horizontal, int[] colors) {
        for (Combo c : COMBOS) {
            if (c.horizontal == horizontal && c.colors.length == colors.length && same(c.colors, colors)) {
                if (!used.contains(c.id)) used.add(c.id);
                return;
            }
        }
    }

    // ------------------------------------------------------------------ «Найти»: расстановка по количеству цветков

    private static final class Place {
        final Combo combo;
        final int[] pattern;

        Place(Combo combo, int[] pattern) {
            this.combo = combo;
            this.pattern = pattern;
        }
    }

    /** Жадный подбор. Возвращает false, если цветков нет (поле не меняется). */
    public boolean buildFromCounts() {
        int total = 0;
        for (int c : counts) total += c;
        if (total <= 0) return false;
        int[] nb = new int[TOTAL];
        Arrays.fill(nb, -1);
        int[] remaining = counts.clone();
        List<Integer> usedIds = new ArrayList<Integer>();
        List<Place> places = new ArrayList<Place>();
        for (Combo combo : COMBOS) {
            int len = combo.colors.length;
            if (combo.horizontal) {
                for (int r = 0; r < ROWS; r++) {
                    for (int sc = 0; sc + len <= COLS; sc++) {
                        int[] pat = new int[len];
                        for (int i = 0; i < len; i++) pat[i] = r * COLS + sc + i;
                        places.add(new Place(combo, pat));
                    }
                }
            } else {
                for (int c = 0; c < COLS; c++) {
                    for (int sr = 0; sr + len <= ROWS; sr++) {
                        int[] pat = new int[len];
                        for (int i = 0; i < len; i++) pat[i] = (sr + i) * COLS + c;
                        places.add(new Place(combo, pat));
                    }
                }
            }
        }
        Collections.sort(places, new Comparator<Place>() {
            @Override
            public int compare(Place a, Place b) {
                return score(b) - score(a);
            }
        });
        for (Place p : places) {
            if (usedIds.contains(p.combo.id)) continue;
            int[] need = new int[5];
            boolean ok = true;
            for (int i = 0; i < p.pattern.length; i++) {
                int cell = p.pattern[i], color = p.combo.colors[i];
                if (nb[cell] < 0) need[color]++;
                else if (nb[cell] != color) {
                    ok = false;
                    break;
                }
            }
            if (!ok) continue;
            for (int c = 0; c < 5; c++) if (remaining[c] < need[c]) {
                ok = false;
                break;
            }
            if (!ok) continue;
            for (int i = 0; i < p.pattern.length; i++) {
                int cell = p.pattern[i];
                if (nb[cell] < 0) {
                    nb[cell] = p.combo.colors[i];
                    remaining[p.combo.colors[i]]--;
                }
            }
            usedIds.add(p.combo.id);
        }
        System.arraycopy(nb, 0, board, 0, TOTAL);
        recalc();
        return true;
    }

    private int score(Place p) {
        return ("rare".equals(p.combo.rarity) ? 1000 : 0) + p.combo.colors.length * 100 + (soldiers.contains(p.combo.unit) ? 500 : 0);
    }

    // ------------------------------------------------------------------ экспорт / импорт

    public String exportJson() {
        StringBuilder sb = new StringBuilder();
        for (int c : board) sb.append(c < 0 ? '.' : COLOR_IDS[c].charAt(0));
        StringBuilder s = new StringBuilder("[");
        for (int i = 0; i < soldiers.size(); i++) {
            if (i > 0) s.append(',');
            s.append('"').append(soldiers.get(i)).append('"');
        }
        s.append(']');
        return "{\"v\":\"3.0\",\"s\":" + s + ",\"b\":\"" + sb + "\"}";
    }

    /** Импорт из текста экспорта. true — получилось. */
    public boolean importJson(String json) {
        if (json == null) return false;
        try {
            String b = field(json, "b");
            if (b == null || b.length() != TOTAL) return false;
            int[] nb = new int[TOTAL];
            for (int i = 0; i < TOTAL; i++) {
                char ch = b.charAt(i);
                nb[i] = ch == '.' ? -1 : letterColor(ch);
            }
            List<String> s = soldierList(json);
            System.arraycopy(nb, 0, board, 0, TOTAL);
            if (s != null) soldiers = s;
            recalc();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static int letterColor(char ch) {
        switch (ch) {
            case 'b': return 1;
            case 'p': return 2;
            case 'y': return 3;
            case 'r': return 4;
            default: return 0;
        }
    }

    private static String field(String json, String name) {
        int k = json.indexOf("\"" + name + "\"");
        if (k < 0) return null;
        int c = json.indexOf(':', k);
        if (c < 0) return null;
        int q1 = json.indexOf('"', c + 1);
        if (q1 < 0) return null;
        int q2 = json.indexOf('"', q1 + 1);
        if (q2 < 0) return null;
        return json.substring(q1 + 1, q2);
    }

    private static List<String> soldierList(String json) {
        int k = json.indexOf("\"s\"");
        if (k < 0) return null;
        int a = json.indexOf('[', k), z = json.indexOf(']', k);
        if (a < 0 || z < a) return null;
        List<String> out = new ArrayList<String>();
        String body = json.substring(a + 1, z);
        int i = 0;
        while (true) {
            int q1 = body.indexOf('"', i);
            if (q1 < 0) break;
            int q2 = body.indexOf('"', q1 + 1);
            if (q2 < 0) break;
            out.add(body.substring(q1 + 1, q2));
            i = q2 + 1;
        }
        return out;
    }
}
