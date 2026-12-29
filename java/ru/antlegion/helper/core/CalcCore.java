package ru.antlegion.helper.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ant Legion Helper — «Калькулятор постройки войск»: вся математика и все выводимые строки страницы
 * buff-calculator (buff.js) без интерфейса. Точный перенос: те же формулы, то же округление, те же тексты.
 *
 * Без Android, без AWT, без внешних библиотек, без статического изменяемого состояния, Java 8.
 * Все значения полей ввода передаются СЫРЫМИ строками, как возвращает DOM {@code input.value}
 * (разбор — parseFloat/parseInt как в JS, пусто/мусор → 0, см. {@link Fmt}).
 * Результаты — неизменяемые объекты для отрисовки; цвета — константы TONE_* (соответствие CSS-классам сайта).
 */
public final class CalcCore {
    private CalcCore() { }

    // ================================================================== тона (CSS-классы → int)

    /** обычный текст (--ink) */
    public static final int TONE_NORMAL = 0;
    /** зелёный: .buff-efficiency-high/-medium (--leaf-ink), .success / is-medium (--st-ready-tx) */
    public static final int TONE_GOOD = 1;
    /** жёлто-коричневый: .buff-efficiency-low, .warning / is-low (--st-test-tx) */
    public static final int TONE_WARN = 2;
    /** красно-коричневый: .buff-efficiency-very-low, .missing / is-vlow (--st-dev-tx) */
    public static final int TONE_BAD = 3;
    /** акцент янтарь/оранжевый: .buff-total-power (--accent-text), значок is-high / .buff-eff-high */
    public static final int TONE_ACCENT = 4;
    /** приглушённый (--muted): подсказки, мелкий текст */
    public static final int TONE_MUTED = 5;

    // ================================================================== константы страницы

    public static final String MODE_TIME = "time";
    public static final String MODE_BUFF = "buff";
    public static final int TIER_MIN = 1;
    public static final int TIER_MAX = 13;
    public static final int LEVEL_MIN = 1;
    public static final int LEVEL_MAX = 10;
    public static final int DAILY_POINTS_MAX = 195;

    // цвета точек у заголовков блоков результата (buff.css --res-*), ARGB
    public static final int COLOR_RES_FOOD = 0xFFD9822B;
    public static final int COLOR_RES_LEAVES = 0xFF4AA023;
    public static final int COLOR_RES_WATER = 0xFF2F86C4;
    public static final int COLOR_RES_MUSH = 0xFFA0522D;
    public static final int COLOR_RES_TIME = 0xFF6F4BCF;
    public static final int COLOR_RES_POWER = 0xFFE0A000;

    // ---------------------------------------------------------------- значения по умолчанию («Сбросить настройки»)
    public static final String DEF_TROOP_TYPE = "fighter";
    public static final String DEF_MODE = MODE_TIME;
    public static final int DEF_TIER = 1;
    public static final String DEF_SPEEDUP_HOURS = "24";
    public static final String DEF_POWER_BUFF = "15000000";
    public static final String DEF_BUILD_TIME = "30";
    public static final String DEF_FOOD = "100";
    public static final String DEF_LEAVES = "50";
    public static final String DEF_WATER = "30";
    public static final String DEF_MUSHROOMS = "20";
    public static final int DEF_LOSS_TIER = 1;
    public static final int DEF_MODAL_TIER = 1;
    public static final String DEF_CAVE_CAPACITY = "1000000";
    public static final String DEF_CONDENSATION = "7500";
    public static final String DEF_DAILY_POINTS = "195";
    public static final String DEF_TROOP_COUNT = "1000";
    public static final int DEF_SC_CURRENT = 1;
    public static final int DEF_SC_TARGET = 2;

    // ---------------------------------------------------------------- ключи сохраняемых полей
    public static final String K_TROOP_TYPE = "troopType";
    public static final String K_MODE = "mode";
    public static final String K_TIER = "tier";
    public static final String K_SPEEDUP_HOURS = "speedupHours";
    public static final String K_POWER_BUFF = "powerBuff";
    public static final String K_BUILD_TIME = "buildTime";
    public static final String K_FOOD = "foodCost";
    public static final String K_LEAVES = "leavesCost";
    public static final String K_WATER = "waterCost";
    public static final String K_MUSHROOMS = "mushroomsCost";
    public static final String K_LOSS_TIER = "lossTier";
    public static final String K_MODAL_TIER = "modalTier";
    public static final String K_CAVE_CAPACITY = "caveCapacity";
    public static final String K_CONDENSATION = "condensationRate";
    public static final String K_DAILY_POINTS = "dailyQuestsPoints";
    public static final String K_TROOP_COUNT = "troopCount";
    /** список войск для восстановления: {@link #encodeTroops(List)} */
    public static final String K_TROOPS = "troopsForRecovery";
    /** состояние скорпиона: {@link ScorpionState#encode()} */
    public static final String K_SCORPION = "scorpionState";

    /**
     * Все сохраняемые поля со значениями по умолчанию (ключ → строка), в порядке страницы.
     * Тиры — десятичная строка. K_TROOPS и K_SCORPION — значения по умолчанию в закодированном виде.
     * Новая карта при каждом вызове.
     */
    public static Map<String, String> defaults() {
        Map<String, String> m = new LinkedHashMap<String, String>();
        m.put(K_TROOP_TYPE, DEF_TROOP_TYPE);
        m.put(K_MODE, DEF_MODE);
        m.put(K_TIER, String.valueOf(DEF_TIER));
        m.put(K_SPEEDUP_HOURS, DEF_SPEEDUP_HOURS);
        m.put(K_POWER_BUFF, DEF_POWER_BUFF);
        m.put(K_BUILD_TIME, DEF_BUILD_TIME);
        m.put(K_FOOD, DEF_FOOD);
        m.put(K_LEAVES, DEF_LEAVES);
        m.put(K_WATER, DEF_WATER);
        m.put(K_MUSHROOMS, DEF_MUSHROOMS);
        m.put(K_LOSS_TIER, String.valueOf(DEF_LOSS_TIER));
        m.put(K_MODAL_TIER, String.valueOf(DEF_MODAL_TIER));
        m.put(K_CAVE_CAPACITY, DEF_CAVE_CAPACITY);
        m.put(K_CONDENSATION, DEF_CONDENSATION);
        m.put(K_DAILY_POINTS, DEF_DAILY_POINTS);
        m.put(K_TROOP_COUNT, DEF_TROOP_COUNT);
        m.put(K_TROOPS, encodeTroops(Collections.<Troop>emptyList()));
        m.put(K_SCORPION, ScorpionState.initial().encode());
        return m;
    }

    /**
     * Как восстанавливает сохранённое значение сайт: {@code if (saved) el.value = saved} —
     * пустая/отсутствующая строка не восстанавливается, остаётся значение по умолчанию.
     */
    public static String restore(String saved, String def) {
        return (saved == null || saved.length() == 0) ? def : saved;
    }

    // ================================================================== таблицы тиров

    private static final int[] POWER = {0, 4, 6, 8, 12, 15, 20, 25, 33, 45, 60, 80, 100, 125};
    private static final int[] SECRETION = {0, 4, 6, 8, 10, 12, 14, 16, 18, 20, 24, 32, 40, 50};
    private static final int[] MM = {0, 5, 10, 15, 22, 30, 40, 55, 70, 85, 110, 125, 150, 160};
    private static final double[] DIAMOND_COST = {
        0, 0.01613, 0.03390, 0.03509, 0.03509, 0.05128, 0.07143, 0.08696, 0.10526, 0.14286,
        0.16667, 0.23392, 0.28571, 0.40000
    };
    private static final String[] DIAMOND_DESC = {
        "",
        "124 Т1 войск = 2 алмаза", "59 Т2 войск = 2 алмаза", "57 Т3 войск = 2 алмаза", "57 Т4 войск = 2 алмаза",
        "39 Т5 войск = 2 алмаза", "28 Т6 войск = 2 алмаза", "23 Т7 войск = 2 алмаза", "19 Т8 войск = 2 алмаза",
        "14 Т9 войск = 2 алмаза", "12 Т10 войск = 2 алмаза", "9 Т11 войск = 2 алмаза", "7 Т12 войск = 2 алмаза",
        "5 Т13 войск = 2 алмаза"
    };
    /** tierEfficiency: (ММ / мощь).toFixed(2), напр. "2.20" */
    private static final String[] EFF = new String[TIER_MAX + 1];

    static {
        EFF[0] = null;
        for (int t = 1; t <= TIER_MAX; t++) {
            EFF[t] = Fmt.toFixed((double) MM[t] / (double) POWER[t], 2);
        }
    }

    private static boolean validTier(int tier) {
        return tier >= TIER_MIN && tier <= TIER_MAX;
    }

    /** Мощь одного юнита тира (tierPower[tier] || 0). */
    public static int power(int tier) {
        return validTier(tier) ? POWER[tier] : 0;
    }

    /** Секреций на юнит (tierSecretion[tier] || 0). */
    public static int secretion(int tier) {
        return validTier(tier) ? SECRETION[tier] : 0;
    }

    /** ММ юнита (tierMM[tier] || 0). */
    public static int mm(int tier) {
        return validTier(tier) ? MM[tier] : 0;
    }

    /** Алмазов на юнит; для неизвестного тира 0.4 (как в buff.js). */
    public static double diamondCostPerUnit(int tier) {
        return validTier(tier) ? DIAMOND_COST[tier] : 0.4;
    }

    /** «124 Т1 войск = 2 алмаза» или null для неизвестного тира. */
    public static String diamondDescription(int tier) {
        return validTier(tier) ? DIAMOND_DESC[tier] : null;
    }

    /** Эффективность строкой с двумя знаками: «2.20» (для неизвестного тира «0.00»). */
    public static String efficiency(int tier) {
        return validTier(tier) ? EFF[tier] : "0.00";
    }

    /** Значок эффективности: ★ ✓ ! × (для неизвестного тира «—»). */
    public static String effSymbol(int tier) {
        if (!validTier(tier)) return "\u2014";
        double e = Fmt.parseFloat(EFF[tier]);
        if (e != e) return "\u2014";
        if (e >= 2.1) return "\u2605";
        if (e >= 2.0) return "\u2713";
        if (e >= 1.8) return "!";
        return "\u00D7";
    }

    /** CSS-суффикс значка эффективности: high, medium, low, very-low, none (buff-eff-*). */
    public static String effClass(int tier) {
        if (!validTier(tier)) return "none";
        double e = Fmt.parseFloat(EFF[tier]);
        if (e != e) return "none";
        if (e >= 2.1) return "high";
        if (e >= 2.0) return "medium";
        if (e >= 1.8) return "low";
        return "very-low";
    }

    /** Тон значка на кнопке тира: high → ACCENT (янтарь), medium → GOOD, low → WARN, остальные → BAD. */
    public static int effBadgeTone(int tier) {
        String c = effClass(tier);
        if ("high".equals(c)) return TONE_ACCENT;
        if ("medium".equals(c)) return TONE_GOOD;
        if ("low".equals(c)) return TONE_WARN;
        return TONE_BAD;
    }

    /** Тон числа «Коэффициент эффективности» (buff-efficiency-*): ≥2.0 GOOD, ≥1.8 WARN, ниже BAD. */
    public static int effValueTone(String effString) {
        double e = Fmt.parseFloat(effString);
        if (e != e) return TONE_NORMAL;
        if (e >= 2.1) return TONE_GOOD;
        if (e >= 2.0) return TONE_GOOD;
        if (e >= 1.8) return TONE_WARN;
        return TONE_BAD;
    }

    /** «Т7» */
    public static String tierLabel(int tier) {
        return CalcTexts.F_TIER_PREFIX + tier;
    }

    /** Подсказка кнопки тира: «Т7: Мощь=25, ММ=55, Эффективность=2.2 ★». */
    public static String tierTooltip(int tier) {
        return CalcTexts.F_TIER_PREFIX + tier + CalcTexts.F_TIP_POWER + power(tier)
            + CalcTexts.F_TIP_MM + mm(tier)
            + CalcTexts.F_TIP_EFF + Fmt.cleanDecimal(efficiency(tier))
            + " " + effSymbol(tier);
    }

    /** Кнопка тира (13 штук в трёх местах страницы: основной расчёт, потери, добавление войск). */
    public static final class TierInfo {
        public final int tier;
        public final String label;
        public final String symbol;
        public final String effClass;
        public final int tone;
        public final String tooltip;
        public final int power;
        public final int mm;
        public final String efficiency;

        TierInfo(int t) {
            this.tier = t;
            this.label = tierLabel(t);
            this.symbol = effSymbol(t);
            this.effClass = CalcCore.effClass(t);
            this.tone = effBadgeTone(t);
            this.tooltip = tierTooltip(t);
            this.power = CalcCore.power(t);
            this.mm = CalcCore.mm(t);
            this.efficiency = CalcCore.efficiency(t);
        }
    }

    private static final List<TierInfo> TIERS;

    static {
        List<TierInfo> l = new ArrayList<TierInfo>();
        for (int t = TIER_MIN; t <= TIER_MAX; t++) l.add(new TierInfo(t));
        TIERS = Collections.unmodifiableList(l);
    }

    /** Тиры 1..13 в порядке кнопок. */
    public static List<TierInfo> tiers() {
        return TIERS;
    }

    // ================================================================== группы «Эффективность тиров»

    /** Группа блока «Эффективность тиров (ММ / Мощь)»: значок, название, диапазон, цвет, чипы «Т7 · 2.20». */
    public static final class EffGroup {
        public final String symbol;
        public final String name;
        public final String range;
        public final int tone;
        public final List<String> chips;

        EffGroup(String symbol, String name, String range, int tone, List<String> chips) {
            this.symbol = symbol;
            this.name = name;
            this.range = range;
            this.tone = tone;
            this.chips = chips;
        }
    }

    private static final String CHIP_SEP = " \u00B7 ";

    /** Четыре группы по эффективности; внутри — по убыванию эффективности, при равенстве по номеру тира. */
    public static List<EffGroup> effGroups() {
        String[] classes = {"high", "medium", "low", "very-low"};
        int[] tones = {TONE_ACCENT, TONE_GOOD, TONE_WARN, TONE_BAD};
        List<EffGroup> out = new ArrayList<EffGroup>();
        for (int g = 0; g < 4; g++) {
            List<Integer> members = new ArrayList<Integer>();
            for (int t = TIER_MIN; t <= TIER_MAX; t++) {
                if (classes[g].equals(effClass(t))) members.add(Integer.valueOf(t));
            }
            // сортировка вставками: устойчивая
            for (int i = 1; i < members.size(); i++) {
                Integer cur = members.get(i);
                double ce = Fmt.parseFloat(efficiency(cur.intValue()));
                int j = i - 1;
                while (j >= 0 && Fmt.parseFloat(efficiency(members.get(j).intValue())) < ce) {
                    members.set(j + 1, members.get(j));
                    j--;
                }
                members.set(j + 1, cur);
            }
            List<String> chips = new ArrayList<String>();
            for (int i = 0; i < members.size(); i++) {
                int t = members.get(i).intValue();
                chips.add(tierLabel(t) + CHIP_SEP + efficiency(t));
            }
            out.add(new EffGroup(CalcTexts.EFF_GROUP_SYMBOLS[g], CalcTexts.EFF_GROUP_NAMES[g],
                CalcTexts.EFF_GROUP_RANGES[g], tones[g], Collections.unmodifiableList(chips)));
        }
        return Collections.unmodifiableList(out);
    }

    // ================================================================== общие типы результата

    /** Строка «подпись — значение» с тоном значения. */
    public static final class Row {
        public final String label;
        public final String value;
        public final int tone;

        public Row(String label, String value, int tone) {
            this.label = label;
            this.value = value;
            this.tone = tone;
        }
    }

    /** Блок результата: заголовок, цвет точки (ARGB, 0 — без точки), строки. */
    public static final class Group {
        public final String title;
        public final int color;
        public final List<Row> rows;

        public Group(String title, int color, List<Row> rows) {
            this.title = title;
            this.color = color;
            this.rows = rows;
        }
    }

    private static <T> List<T> immutable(List<T> l) {
        return Collections.unmodifiableList(new ArrayList<T>(l));
    }

    // ================================================================== 1. основной расчёт

    /**
     * Результат «Рассчитать строительство».
     * modeTitle — заголовок результата целиком («По времени: 24ч»), modeValue — выделенная часть («24»).
     * stats — четыре плитки (Юнитов, Мощь, Часов, Дней); groups — «Ресурсы», «Время строительства», «Мощь и эффективность».
     */
    public static final class MainResult {
        public final String modeTitle;
        public final String modeValue;
        public final List<Row> stats;
        public final List<Group> groups;
        public final String error;

        MainResult(String modeTitle, String modeValue, List<Row> stats, List<Group> groups) {
            this.modeTitle = modeTitle;
            this.modeValue = modeValue;
            this.stats = stats;
            this.groups = groups;
            this.error = null;
        }
    }

    /**
     * Заголовок результата при вводе (updateModeTitle): «По времени: 24ч» / «По бафу: 15M».
     * Нужен отдельно, потому что на сайте он обновляется сразу при вводе, до расчёта.
     */
    public static String modeTitle(String mode, String speedupHours, String powerBuff) {
        if (MODE_TIME.equals(mode)) {
            return CalcTexts.F_TITLE_TIME_PREFIX + Fmt.jsToString(Fmt.num0(speedupHours)) + CalcTexts.F_TITLE_TIME_SUFFIX;
        }
        return CalcTexts.F_TITLE_BUFF_PREFIX + Fmt.formatNumber(Fmt.num0(powerBuff));
    }

    /**
     * calculate() сайта. mode — MODE_TIME или MODE_BUFF, tier — 1..13, остальное — сырые строки полей.
     */
    public static MainResult computeMain(String mode, int tier, String speedupHours, String powerBuff,
                                         String buildTime, String food, String leaves, String water, String mushrooms) {
        double foodCost = Fmt.num0(food);
        double leavesCost = Fmt.num0(leaves);
        double waterCost = Fmt.num0(water);
        double mushroomsCost = Fmt.num0(mushrooms);
        double buildTimePerUnit = Fmt.num0(buildTime);
        double powerPerUnit = power(tier);
        boolean timeMode = MODE_TIME.equals(mode);

        double unitsForBuff;
        if (timeMode) {
            double speedupSeconds = Fmt.num0(speedupHours) * 3600;
            unitsForBuff = buildTimePerUnit > 0 ? Math.floor(speedupSeconds / buildTimePerUnit) : 0;
        } else {
            double pb = Fmt.num0(powerBuff);
            unitsForBuff = pb > 0 && powerPerUnit > 0 ? Math.ceil(pb / powerPerUnit) : 0;
        }

        double totalFood = Fmt.jsRound(foodCost * unitsForBuff);
        double totalLeaves = Fmt.jsRound(leavesCost * unitsForBuff);
        double totalWater = Fmt.jsRound(waterCost * unitsForBuff);
        double totalMushrooms = Fmt.jsRound(mushroomsCost * unitsForBuff);
        double totalSeconds = Fmt.jsRound(buildTimePerUnit * unitsForBuff);
        double totalHours = totalSeconds / 3600;
        double totalDays = totalHours / 24;
        double totalPowerValue = unitsForBuff * powerPerUnit;
        int mmPerUnit = mm(tier);
        String eff = efficiency(tier);

        List<Row> stats = new ArrayList<Row>();
        stats.add(new Row(CalcTexts.STAT_LABELS[0], Fmt.formatNumber(unitsForBuff), TONE_NORMAL));
        stats.add(new Row(CalcTexts.STAT_LABELS[1], Fmt.formatNumber(totalPowerValue), TONE_NORMAL));
        stats.add(new Row(CalcTexts.STAT_LABELS[2], Fmt.cleanDecimal(Fmt.toFixed(totalHours, 1)), TONE_NORMAL));
        stats.add(new Row(CalcTexts.STAT_LABELS[3], Fmt.cleanDecimal(Fmt.toFixed(totalDays, 1)), TONE_NORMAL));

        List<Row> res = new ArrayList<Row>();
        res.add(new Row(CalcTexts.RES_LABELS[0], Fmt.formatNumber(totalFood), TONE_NORMAL));
        res.add(new Row(CalcTexts.RES_LABELS[1], Fmt.formatNumber(totalLeaves), TONE_NORMAL));
        res.add(new Row(CalcTexts.RES_LABELS[2], Fmt.formatNumber(totalWater), TONE_NORMAL));
        res.add(new Row(CalcTexts.RES_LABELS[3], Fmt.formatNumber(totalMushrooms), TONE_NORMAL));

        List<Row> time = new ArrayList<Row>();
        time.add(new Row(CalcTexts.ROWS_TIME[0], Fmt.cleanDecimal(Fmt.jsToString(buildTimePerUnit)) + CalcTexts.F_UNIT_SEC, TONE_NORMAL));
        time.add(new Row(CalcTexts.ROWS_TIME[1], Fmt.formatNumber(totalSeconds) + CalcTexts.F_UNIT_SEC, TONE_NORMAL));
        time.add(new Row(CalcTexts.ROWS_TIME[2], Fmt.cleanDecimal(Fmt.toFixed(totalHours, 1)) + CalcTexts.F_UNIT_HOUR, TONE_NORMAL));
        time.add(new Row(CalcTexts.ROWS_TIME[3], Fmt.cleanDecimal(Fmt.toFixed(totalDays, 1)) + CalcTexts.F_UNIT_DAY, TONE_NORMAL));

        String buffPower = timeMode ? Fmt.formatNumber(totalPowerValue) : Fmt.formatNumber(Fmt.num0(powerBuff));
        List<Row> pw = new ArrayList<Row>();
        pw.add(new Row(CalcTexts.ROWS_POWER[0], Fmt.jsToString(powerPerUnit), TONE_NORMAL));
        pw.add(new Row(CalcTexts.ROWS_POWER[1], String.valueOf(mmPerUnit), TONE_NORMAL));
        pw.add(new Row(CalcTexts.ROWS_POWER[2], Fmt.cleanDecimal(eff), effValueTone(eff)));
        pw.add(new Row(CalcTexts.ROWS_POWER[3], buffPower, TONE_NORMAL));
        pw.add(new Row(CalcTexts.ROWS_POWER[4], Fmt.formatNumber(totalPowerValue), TONE_NORMAL));
        pw.add(new Row(CalcTexts.ROWS_POWER[5], Fmt.formatNumber(unitsForBuff), TONE_NORMAL));

        List<Group> groups = new ArrayList<Group>();
        groups.add(new Group(CalcTexts.BLOCK_TITLES[0], COLOR_RES_FOOD, immutable(res)));
        groups.add(new Group(CalcTexts.BLOCK_TITLES[1], COLOR_RES_TIME, immutable(time)));
        groups.add(new Group(CalcTexts.BLOCK_TITLES[2], COLOR_RES_POWER, immutable(pw)));

        String title = modeTitle(mode, speedupHours, powerBuff);
        String value;
        if (timeMode) value = Fmt.jsToString(Fmt.num0(speedupHours));
        else value = Fmt.formatNumber(Fmt.num0(powerBuff));
        return new MainResult(title, value, immutable(stats), immutable(groups));
    }

    // ================================================================== 2. потери для бафа

    /** Результат окна «Потери для бафа»: 5 строк (последняя — «Всего мощи», акцент). */
    public static final class LossResult {
        public final List<Row> rows;
        public final String error;

        LossResult(List<Row> rows) {
            this.rows = rows;
            this.error = null;
        }
    }

    /** calculateLoss(): tier — выбранный в окне тир 1..13, caveCapacity — сырая строка поля. */
    public static LossResult computeLoss(int tier, String caveCapacity) {
        double cave = Fmt.num0(caveCapacity);
        double powerPerUnit = power(tier);
        int mmPerUnit = mm(tier);
        String eff = efficiency(tier);
        double lossUnits = Math.floor(cave);
        double lossTotalPower = lossUnits * powerPerUnit;

        List<Row> rows = new ArrayList<Row>();
        rows.add(new Row(CalcTexts.LOSS_ROWS[0], Fmt.formatNumber(lossUnits), TONE_NORMAL));
        rows.add(new Row(CalcTexts.LOSS_ROWS[1], Fmt.jsToString(powerPerUnit), TONE_NORMAL));
        rows.add(new Row(CalcTexts.LOSS_ROWS[2], String.valueOf(mmPerUnit), TONE_NORMAL));
        rows.add(new Row(CalcTexts.LOSS_ROWS[3], Fmt.cleanDecimal(eff), effValueTone(eff)));
        rows.add(new Row(CalcTexts.LOSS_ROWS[4], Fmt.formatNumber(lossTotalPower), TONE_ACCENT));
        return new LossResult(immutable(rows));
    }

    // ================================================================== 3. восстановление войск

    /** Запись списка войск: тир и количество (число JS — может быть очень большим, поэтому double). */
    public static final class Troop {
        public final int tier;
        public final double count;

        public Troop(int tier, double count) {
            this.tier = tier;
            this.count = count;
        }
    }

    /** Закодировать список войск для сохранения: «7:1000;3:50» (количество — как String(число) в JS). */
    public static String encodeTroops(List<Troop> troops) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < troops.size(); i++) {
            if (i > 0) sb.append(';');
            sb.append(troops.get(i).tier).append(':').append(Fmt.jsToString(troops.get(i).count));
        }
        return sb.toString();
    }

    /** Обратное к {@link #encodeTroops(List)}; битые записи пропускаются. */
    public static List<Troop> decodeTroops(String s) {
        List<Troop> out = new ArrayList<Troop>();
        if (s == null || s.length() == 0) return Collections.unmodifiableList(out);
        int pos = 0;
        while (pos <= s.length()) {
            int semi = s.indexOf(';', pos);
            String part = semi == -1 ? s.substring(pos) : s.substring(pos, semi);
            int colon = part.indexOf(':');
            if (colon > 0) {
                double t = Fmt.parseInt(part.substring(0, colon));
                double c = Fmt.parseFloat(part.substring(colon + 1));
                if (t == t && t >= TIER_MIN && t <= TIER_MAX && c == c && c > 0) out.add(new Troop((int) t, c));
            }
            if (semi == -1) break;
            pos = semi + 1;
        }
        return Collections.unmodifiableList(out);
    }

    /** Итог добавления войск: новый список, либо error (alert страницы) и прежний список. */
    public static final class AddTroopResult {
        public final List<Troop> troops;
        public final String error;

        AddTroopResult(List<Troop> troops, String error) {
            this.troops = troops;
            this.error = error;
        }
    }

    /**
     * addTroopToRecovery(): count — сырая строка поля «Количество войска», tier — выбранный в окне тир.
     * parseInt(...)||0, не больше нуля → error «Укажите количество войск» (на сайте alert).
     */
    public static AddTroopResult addTroop(List<Troop> troops, int tier, String countRaw) {
        double count = Fmt.int0(countRaw);
        if (count <= 0) return new AddTroopResult(immutable(troops), CalcTexts.MSG_TROOP_COUNT);
        List<Troop> l = new ArrayList<Troop>(troops);
        l.add(new Troop(tier, count));
        return new AddTroopResult(Collections.unmodifiableList(l), null);
    }

    /** Кнопка «×» у записи списка. Неверный индекс — список без изменений. */
    public static List<Troop> removeTroop(List<Troop> troops, int index) {
        List<Troop> l = new ArrayList<Troop>(troops);
        if (index >= 0 && index < l.size()) l.remove(index);
        return Collections.unmodifiableList(l);
    }

    /** Запись списка войск для отрисовки: «★ Т7 войск: 1K» и «Алмазов: 87 | Эффективность: 2.2». */
    public static final class TroopEntry {
        public final int tier;
        public final String symbol;
        /** «Т7 войск: 1K» */
        public final String title;
        /** «Алмазов: 87 | Эффективность: 2.2» */
        public final String meta;

        TroopEntry(int tier, String symbol, String title, String meta) {
            this.tier = tier;
            this.symbol = symbol;
            this.title = title;
            this.meta = meta;
        }

        /** Текст первой строки целиком, как на сайте: «★ Т7 войск: 1K». */
        public String firstLine() {
            return symbol + " " + title;
        }
    }

    /** updateTroopList(): записи списка. Пустой список — пустой результат (показать REC_TROOPS_EMPTY). */
    public static List<TroopEntry> troopEntries(List<Troop> troops) {
        List<TroopEntry> out = new ArrayList<TroopEntry>();
        for (int i = 0; i < troops.size(); i++) {
            Troop t = troops.get(i);
            String sym = effSymbol(t.tier);
            if (sym.length() == 0) sym = "\u00D7";
            String title = tierLabel(t.tier) + CalcTexts.F_TROOP_TITLE_MID + Fmt.formatNumber(t.count);
            double cost = diamondCostPerUnit(t.tier);
            String meta = CalcTexts.F_TROOP_DIAMONDS + Fmt.formatNumber(t.count * cost)
                + CalcTexts.F_TROOP_EFF + Fmt.cleanDecimal(efficiency(t.tier));
            out.add(new TroopEntry(t.tier, sym, title, meta));
        }
        return Collections.unmodifiableList(out);
    }

    /** Строка «Ставки алмазов»: «Т7:» и «23 Т7 войск = 2 алмаза». */
    public static final class DiamondRate {
        public final String tierLabel;
        public final String text;

        DiamondRate(String tierLabel, String text) {
            this.tierLabel = tierLabel;
            this.text = text;
        }
    }

    /** updateDiamondRatesInfo(): по одной строке на каждый тир списка (в порядке первого появления). Пустой список → пусто. */
    public static List<DiamondRate> diamondRates(List<Troop> troops) {
        List<Integer> unique = new ArrayList<Integer>();
        for (int i = 0; i < troops.size(); i++) {
            Integer t = Integer.valueOf(troops.get(i).tier);
            if (!unique.contains(t)) unique.add(t);
        }
        List<DiamondRate> out = new ArrayList<DiamondRate>();
        for (int j = 0; j < unique.size(); j++) {
            int tv = unique.get(j).intValue();
            String d = diamondDescription(tv);
            if (d != null) out.add(new DiamondRate(tierLabel(tv) + ":", d));
        }
        return Collections.unmodifiableList(out);
    }

    /** Нет войск: блок результата и ставки скрыты. */
    public static final int REC_EMPTY = 0;
    /** Конденсация ≤ 0: сайт ничего не меняет — оставить то, что показано сейчас (если что-то показано). */
    public static final int REC_KEEP = 1;
    /** Посчитано: rows (5 строк) показать. */
    public static final int REC_OK = 2;

    /**
     * Результат calculateRecovery(). rates — ставки алмазов для текущего списка (пусто, когда список пуст;
     * показывать блок «Ставки алмазов», когда список не пуст).
     */
    public static final class RecoveryResult {
        public final int state;
        public final List<Row> rows;
        public final List<DiamondRate> rates;
        public final String error;

        RecoveryResult(int state, List<Row> rows, List<DiamondRate> rates) {
            this.state = state;
            this.rows = rows;
            this.rates = rates;
            this.error = null;
        }
    }

    /**
     * calculateRecovery(): troops — список, condensationRate и dailyPoints — сырые строки полей
     * («Конденсация (секр/час)» и «Ежедневные секреции»).
     */
    public static RecoveryResult computeRecovery(List<Troop> troops, String condensationRate, String dailyPoints) {
        List<DiamondRate> rates = diamondRates(troops);
        if (troops.size() == 0) {
            return new RecoveryResult(REC_EMPTY, Collections.<Row>emptyList(), rates);
        }
        double rate = Fmt.num0(condensationRate);
        if (rate <= 0) {
            return new RecoveryResult(REC_KEEP, Collections.<Row>emptyList(), rates);
        }

        double totalSecretion = 0;
        double totalDiamonds = 0;
        for (int i = 0; i < troops.size(); i++) {
            Troop troop = troops.get(i);
            totalSecretion += troop.count * secretion(troop.tier);
            totalDiamonds += troop.count * diamondCostPerUnit(troop.tier);
        }
        totalDiamonds = Math.ceil(totalDiamonds * 100) / 100;

        double points = Fmt.int0(dailyPoints);
        if (points > DAILY_POINTS_MAX) points = DAILY_POINTS_MAX;
        if (points < 0) points = 0;

        double dailyFromQuests = points * 1000;
        double dailyCondensation = rate * 24;
        double dailyTotal = dailyFromQuests + dailyCondensation;

        double recoveryHours;
        double recoveryDays;
        if (dailyTotal > 0) {
            recoveryDays = totalSecretion / dailyTotal;
            recoveryHours = recoveryDays * 24;
        } else {
            recoveryHours = totalSecretion / rate;
            recoveryDays = recoveryHours / 24;
        }

        List<Row> rows = new ArrayList<Row>();
        rows.add(new Row(CalcTexts.REC_ROWS[0], Fmt.formatNumber(totalSecretion), TONE_NORMAL));
        rows.add(new Row(CalcTexts.REC_ROWS[1], Fmt.formatNumber(dailyTotal) + CalcTexts.F_PER_DAY, TONE_NORMAL));
        rows.add(new Row(CalcTexts.REC_ROWS[2], Fmt.cleanDecimal(Fmt.toFixed(recoveryHours, 1)), TONE_NORMAL));
        rows.add(new Row(CalcTexts.REC_ROWS[3], Fmt.cleanDecimal(Fmt.toFixed(recoveryDays, 1)), TONE_NORMAL));
        rows.add(new Row(CalcTexts.REC_ROWS[4], Fmt.formatNumber(totalDiamonds), TONE_ACCENT));
        return new RecoveryResult(REC_OK, immutable(rows), rates);
    }

    // ---------------------------------------------------------------- «Ежедневные секреции» (очки 0..195)

    private static final int[] QUICK_POINTS = {0, 50, 100, 150, 195};

    /** Значения кнопок быстрого выбора очков (подписи — CalcTexts.REC_QUICK_LABELS). */
    public static int[] quickPoints() {
        return QUICK_POINTS.clone();
    }

    /**
     * Что останется в поле очков после ввода (handleDailyPointsChange): больше 195 → «195», меньше 0 → «0»,
     * иначе строка как введена.
     */
    public static String dailyPointsFieldValue(String raw) {
        double p = Fmt.int0(raw);
        if (p > DAILY_POINTS_MAX) return String.valueOf(DAILY_POINTS_MAX);
        if (p < 0) return "0";
        return raw;
    }

    /** Подпись «= 195K секр/день» без обрамления: число (formatNumber(очки×1000)) при вводе. */
    public static String dailyQuestsTotal(String raw) {
        double p = Fmt.int0(raw);
        if (p > DAILY_POINTS_MAX) p = DAILY_POINTS_MAX;
        if (p < 0) p = 0;
        return Fmt.formatNumber(p * 1000);
    }

    /** Подпись «= 195K секр/день» целиком. */
    public static String dailyQuestsTotalLine(String raw) {
        return CalcTexts.REC_DAILY_TOTAL_PARTS[0] + dailyQuestsTotal(raw) + CalcTexts.REC_DAILY_TOTAL_PARTS[1];
    }

    /**
     * То же при запуске страницы: там пустое/нулевое значение даёт 195 (в boot() стоит {@code || 195}).
     * Это особенность сайта: сохранённое «0» при загрузке показывает «195K», хотя в поле 0.
     */
    public static String dailyQuestsTotalAtBoot(String raw) {
        double p = Fmt.int0(raw);
        if (p == 0) p = DAILY_POINTS_MAX;
        if (p > DAILY_POINTS_MAX) p = DAILY_POINTS_MAX;
        if (p < 0) p = 0;
        return Fmt.formatNumber(p * 1000);
    }

    // ================================================================== 4. компоненты скорпиона

    private static final String[] LEVEL_NAME = {
        "", "Зеленый", "Синий", "Фиолетовый", "Желтый", "Красный 5", "Красный 6", "Красный 7", "Красный 8",
        "Красный 9", "Красный 10"
    };
    private static final String[] LEVEL_SHORT = {"", "З", "С", "Ф", "Ж", "К5", "К6", "К7", "К8", "К9", "К10"};
    private static final int[] LEVEL_COLOR = {
        0, 0xFF10B981, 0xFF3B82F6, 0xFF8B5CF6, 0xFFF59E0B, 0xFFEF4444, 0xFFEF4444, 0xFFEF4444, 0xFFEF4444,
        0xFFEF4444, 0xFFEF4444
    };
    private static final int[] GREEN = {0, 1, 3, 9, 27, 81, 243, 729, 2187, 6561, 19683};

    private static boolean validLevel(int l) {
        return l >= LEVEL_MIN && l <= LEVEL_MAX;
    }

    /** «Зеленый», «Красный 7» … */
    public static String levelName(int level) {
        return validLevel(level) ? LEVEL_NAME[level] : "";
    }

    /** «З», «К7» … */
    public static String levelShort(int level) {
        return validLevel(level) ? LEVEL_SHORT[level] : "";
    }

    /** Цвет компонента, ARGB (#10b981 → 0xFF10B981). */
    public static int levelColor(int level) {
        return validLevel(level) ? LEVEL_COLOR[level] : 0;
    }

    /** Сколько зелёных в одном компоненте уровня (1, 3, 9, … 19683). */
    public static int greenValue(int level) {
        return validLevel(level) ? GREEN[level] : 0;
    }

    /** Подсказка кнопки уровня: «Фиолетовый (Уровень 3)». */
    public static String levelTooltip(int level) {
        return levelName(level) + CalcTexts.F_LEVEL_NAME_OPEN + level + ")";
    }

    /** «Уровень 3» */
    public static String levelTitle(int level) {
        return CalcTexts.F_LEVEL + level;
    }

    /**
     * Состояние калькулятора скорпиона: текущий и целевой уровень (1..10) и количества компонентов по уровням.
     * Неизменяемый: операции возвращают новый объект.
     */
    public static final class ScorpionState {
        public final int current;
        public final int target;
        private final double[] comps; // индексы 1..10

        private ScorpionState(int current, int target, double[] comps) {
            this.current = current;
            this.target = target;
            this.comps = comps;
        }

        /** Уровень 1 → 2, компонентов нет (как после «Сбросить»). */
        public static ScorpionState initial() {
            return new ScorpionState(DEF_SC_CURRENT, DEF_SC_TARGET, new double[LEVEL_MAX + 1]);
        }

        /**
         * Восстановление сохранённого (loadScorpionState): уровни ограничиваются 1..10, цель не ниже текущего+1.
         * comps — по индексам 1..10 (допускается короче/null).
         */
        public static ScorpionState restore(double current, double target, double[] comps) {
            int c = DEF_SC_CURRENT;
            int t = DEF_SC_TARGET;
            if (current == current && current != 0) c = (int) Math.max(Math.min(current, 1000), -1000);
            if (target == target && target != 0) t = (int) Math.max(Math.min(target, 1000), -1000);
            if (c < 1) c = 1;
            if (c > 10) c = 10;
            if (t < 1) t = 2;
            if (t > 10) t = 10;
            if (t <= c) t = Math.min(c + 1, 10);
            double[] a = new double[LEVEL_MAX + 1];
            if (comps != null) {
                for (int i = 1; i <= LEVEL_MAX && i < comps.length; i++) {
                    double v = comps[i];
                    a[i] = (v == v) ? v : 0;
                }
            }
            return new ScorpionState(c, t, a);
        }

        /** Количество компонентов уровня (userComponents[level] || 0). */
        public double component(int level) {
            return validLevel(level) ? comps[level] : 0;
        }

        /** setCurrentLevel: цель подтягивается, если не выше текущего. */
        public ScorpionState withCurrent(int level) {
            if (level < 1 || level > 10) return this;
            int t = target;
            if (level >= t) t = Math.min(level + 1, 10);
            return new ScorpionState(level, t, comps);
        }

        /** setTargetLevel: цель всегда выше текущего (кроме текущего = 10). */
        public ScorpionState withTarget(int level) {
            if (level < 1 || level > 10) return this;
            int l = level;
            if (l <= current) l = current + 1;
            return new ScorpionState(current, Math.min(l, 10), comps);
        }

        private ScorpionState withComp(int level, double v) {
            double[] a = comps.clone();
            a[level] = v;
            return new ScorpionState(current, target, a);
        }

        /** Ввод числа в карточке компонента: parseInt(...)||0, отрицательные игнорируются (на сайте так же). */
        public ScorpionState withComponentInput(int level, String raw) {
            if (!validLevel(level)) return this;
            double v = Fmt.int0(raw);
            if (v >= 0) return withComp(level, v);
            return this;
        }

        /** Кнопки «−» и «+» карточки: не ниже нуля. */
        public ScorpionState changeComponent(int level, int change) {
            if (!validLevel(level)) return this;
            double nv = Math.max(0, comps[level] + change);
            return withComp(level, nv);
        }

        /** «+100 зелёных»: к уровню 1 прибавляется 100. */
        public ScorpionState addGreen100() {
            return withComp(1, comps[1] + 100);
        }

        /** «Очистить»: все количества в ноль (уровни остаются). */
        public ScorpionState cleared() {
            return new ScorpionState(current, target, new double[LEVEL_MAX + 1]);
        }

        /** «Сбросить»: уровни 1 → 2 и компонентов нет. */
        public ScorpionState reset() {
            return initial();
        }

        /** «текущий,целевой,к1,к2,…,к10» — для сохранения. */
        public String encode() {
            StringBuilder sb = new StringBuilder();
            sb.append(current).append(',').append(target);
            for (int i = 1; i <= LEVEL_MAX; i++) sb.append(',').append(Fmt.jsToString(comps[i]));
            return sb.toString();
        }

        /** Обратное к {@link #encode()}; при любой ошибке — начальное состояние. */
        public static ScorpionState decode(String s) {
            if (s == null || s.length() == 0) return initial();
            String[] p = s.split(",", -1);
            if (p.length < 2) return initial();
            double[] a = new double[LEVEL_MAX + 1];
            for (int i = 1; i <= LEVEL_MAX && i + 1 < p.length; i++) {
                double v = Fmt.parseFloat(p[i + 1]);
                a[i] = (v == v && v >= 0) ? v : 0;
            }
            double c = Fmt.parseFloat(p[0]);
            double t = Fmt.parseFloat(p[1]);
            return restore(c == c ? c : 0, t == t ? t : 0, a);
        }
    }

    /** Карточка компонента в списке «Ваши компоненты». */
    public static final class ComponentCard {
        public final int level;
        public final String shortName;
        /** «Ур.3» */
        public final String levelLabel;
        public final int color;
        public final double quantity;
        /** количество строкой (как значение поля ввода) */
        public final String quantityText;
        /** «= 3 зеленых» */
        public final String equivalent;

        ComponentCard(int level, double quantity) {
            this.level = level;
            this.shortName = levelShort(level);
            this.levelLabel = CalcTexts.F_LEVEL_SHORT + level;
            this.color = levelColor(level);
            this.quantity = quantity;
            this.quantityText = Fmt.jsToString(quantity);
            this.equivalent = CalcTexts.F_EQUALS + Fmt.formatNumber(quantity * greenValue(level)) + CalcTexts.F_GREEN;
        }
    }

    /** Верхняя часть окна скорпиона: выбранные уровни, сводка, карточки компонентов и их итоги. */
    public static final class ScorpionView {
        public final int current;
        public final int target;
        /** «Уровень 1» / «Зеленый» / цвет — для блоков «текущий» и «целевой» */
        public final String currentTitle;
        public final String currentName;
        public final int currentColor;
        public final String targetTitle;
        public final String targetName;
        public final int targetColor;
        /** «Уровней для улучшения», «Компонентов нужно», «Макс. уровень компонента» */
        public final String levelsCount;
        public final String componentsCount;
        public final String maxComponentLevel;
        /** карточки уровней 1..(цель−1); пусто, если компоненты не нужны */
        public final List<ComponentCard> cards;
        /** сообщение вместо карточек (null, когда карточки есть) */
        public final String noComponentsMessage;
        /** «Всего: N компонентов (M зелёных)» — числа */
        public final String totalCount;
        public final String totalGreen;

        ScorpionView(ScorpionState s) {
            this.current = s.current;
            this.target = s.target;
            this.currentTitle = levelTitle(s.current);
            this.currentName = levelName(s.current);
            this.currentColor = levelColor(s.current);
            this.targetTitle = levelTitle(s.target);
            this.targetName = levelName(s.target);
            this.targetColor = levelColor(s.target);

            int levelsToUpgrade = s.target - s.current;
            long totalNeeded = 0;
            long multiplier = 1;
            for (int i = 0; i < levelsToUpgrade; i++) {
                totalNeeded += 3 * multiplier;
                multiplier *= 3;
            }
            this.levelsCount = String.valueOf(levelsToUpgrade);
            this.componentsCount = String.valueOf(totalNeeded);
            this.maxComponentLevel = String.valueOf(s.target - 1);

            int maxLevel = s.target - 1;
            List<ComponentCard> cs = new ArrayList<ComponentCard>();
            for (int level = 1; level <= maxLevel; level++) cs.add(new ComponentCard(level, s.component(level)));
            this.cards = Collections.unmodifiableList(cs);
            this.noComponentsMessage = maxLevel < 1 ? CalcTexts.F_NO_COMPONENTS : null;

            double totalComponents = 0;
            double totalGreenEquivalent = 0;
            for (int level = 1; level <= maxLevel; level++) {
                double q = s.component(level);
                totalComponents += q;
                totalGreenEquivalent += q * greenValue(level);
            }
            this.totalCount = Fmt.jsToString(totalComponents);
            this.totalGreen = Fmt.formatNumber(totalGreenEquivalent);
        }
    }

    /** Данные для окна скорпиона до расчёта (уровни, сводка, карточки). */
    public static ScorpionView scorpionView(ScorpionState s) {
        return new ScorpionView(s);
    }

    /** Строка списка «Необходимые компоненты». */
    public static final class NeedItem {
        public final int level;
        /** «Зеленый (Ур.1)» */
        public final String name;
        public final int color;
        /** «Использовано: 3 из 3» */
        public final String usedText;
        /** «= 3 зеленых» */
        public final String greenText;

        NeedItem(int level, String name, int color, String usedText, String greenText) {
            this.level = level;
            this.name = name;
            this.color = color;
            this.usedText = usedText;
            this.greenText = greenText;
        }
    }

    /**
     * Результат «Рассчитать» скорпиона. hidden — блок результата скрыт (целевой уровень не выше текущего).
     * enough — достаточно компонентов (finalTone GOOD) или нет (WARN).
     * finalDescription — две строки, разделённые \n.
     */
    public static final class ScorpionResult {
        public final boolean hidden;
        /** «Уровень 1 → Уровень 2» */
        public final String path;
        /** «Всего нужно: 3 зеленых» */
        public final String totalNeeded;
        public final List<NeedItem> used;
        /** сообщение вместо пустого списка (null, когда список не пуст) */
        public final String noNeedsMessage;
        /** три строки «Для улучшения нужно / Можно получить / Не хватает|Излишек» */
        public final List<Row> calc;
        public final boolean enough;
        public final String finalTitle;
        public final String finalDescription;
        public final int finalTone;
        public final String error;

        ScorpionResult(boolean hidden, String path, String totalNeeded, List<NeedItem> used, String noNeedsMessage,
                       List<Row> calc, boolean enough, String finalTitle, String finalDescription, int finalTone) {
            this.hidden = hidden;
            this.path = path;
            this.totalNeeded = totalNeeded;
            this.used = used;
            this.noNeedsMessage = noNeedsMessage;
            this.calc = calc;
            this.enough = enough;
            this.finalTitle = finalTitle;
            this.finalDescription = finalDescription;
            this.finalTone = finalTone;
            this.error = null;
        }
    }

    /** calculateScorpionResults(). */
    public static ScorpionResult computeScorpion(ScorpionState s) {
        int levelsToUpgrade = s.target - s.current;
        if (levelsToUpgrade <= 0) {
            return new ScorpionResult(true, "", "", Collections.<NeedItem>emptyList(), null,
                Collections.<Row>emptyList(), false, "", "", TONE_NORMAL);
        }

        String path = levelTitle(s.current) + CalcTexts.F_PATH_ARROW + s.target;

        double totalGreenAllAvailable = 0;
        for (int lv = 1; lv <= 9; lv++) {
            double qty = s.component(lv);
            totalGreenAllAvailable += qty * greenValue(lv);
        }

        double totalGreenRequired = greenValue(s.target) - greenValue(s.current);

        double remainingGreen = totalGreenAllAvailable;
        double[] usedComponents = new double[10];
        for (int lv2 = 9; lv2 >= 1; lv2--) {
            double available = s.component(lv2);
            if (available > 0) {
                double greenVal = greenValue(lv2);
                double maxCanUse = Math.min(available, Math.floor(remainingGreen / greenVal));
                if (maxCanUse > 0) {
                    usedComponents[lv2] = maxCanUse;
                    remainingGreen -= maxCanUse * greenVal;
                }
            }
        }

        List<NeedItem> used = new ArrayList<NeedItem>();
        for (int lv3 = 9; lv3 >= 1; lv3--) {
            if (usedComponents[lv3] != 0) {
                double u = usedComponents[lv3];
                double avail = s.component(lv3);
                double gv = u * greenValue(lv3);
                used.add(new NeedItem(lv3,
                    levelName(lv3) + CalcTexts.F_LEVEL_SHORT_OPEN + lv3 + ")",
                    levelColor(lv3),
                    CalcTexts.F_USED + Fmt.jsToString(u) + CalcTexts.F_OF + Fmt.jsToString(avail),
                    CalcTexts.F_EQUALS + Fmt.formatNumber(gv) + CalcTexts.F_GREEN));
            }
        }
        String noNeeds = used.size() == 0 ? CalcTexts.F_NO_NEEDS : null;

        String totalNeeded = CalcTexts.F_TOTAL_NEEDED + Fmt.formatNumber(totalGreenRequired) + CalcTexts.F_GREEN;

        double greenMissing = totalGreenRequired - (totalGreenAllAvailable - remainingGreen);

        List<Row> calc = new ArrayList<Row>();
        calc.add(new Row(CalcTexts.F_CALC_NEED, Fmt.formatNumber(totalGreenRequired), TONE_NORMAL));
        calc.add(new Row(CalcTexts.F_CALC_AVAILABLE, Fmt.formatNumber(totalGreenAllAvailable), TONE_NORMAL));
        calc.add(new Row(greenMissing > 0 ? CalcTexts.F_CALC_MISSING : CalcTexts.F_CALC_SURPLUS,
            Fmt.formatNumber(Math.abs(greenMissing)), greenMissing > 0 ? TONE_BAD : TONE_NORMAL));

        boolean enough = greenMissing <= 0;
        String title;
        String desc;
        int tone;
        if (enough) {
            title = CalcTexts.F_FINAL_OK_TITLE;
            desc = CalcTexts.F_FINAL_OK_1 + s.current + CalcTexts.F_FINAL_OK_2 + s.target + CalcTexts.F_FINAL_OK_3
                + "\n" + CalcTexts.F_FINAL_OK_USED + Fmt.formatNumber(totalGreenAllAvailable - remainingGreen);
            tone = TONE_GOOD;
        } else {
            title = CalcTexts.F_FINAL_BAD_TITLE;
            desc = CalcTexts.F_FINAL_BAD_1 + Fmt.formatNumber(greenMissing) + CalcTexts.F_GREEN
                + "\n" + CalcTexts.F_FINAL_BAD_2;
            tone = TONE_WARN;
        }
        return new ScorpionResult(false, path, totalNeeded, immutable(used), noNeeds, immutable(calc), enough, title, desc, tone);
    }
}
