package ru.antlegion.helper.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import ru.antlegion.helper.core.CalcCore;

/** Введённые значения калькулятора (как на сайте — строки, которые набрал пользователь). */
public final class CalcModel {
    public String troopType, mode, speedup, powerBuff, buildTime, food, leaves, water, mush;
    public int tier, lossTier, modalTier;
    public String cave, condensation, dailyPoints, troopCount;
    public List<CalcCore.Troop> troops = new ArrayList<CalcCore.Troop>();
    public CalcCore.ScorpionState sc = CalcCore.ScorpionState.initial();

    public CalcModel() {
        reset();
    }

    /** «Сбросить настройки»: всё — к значениям по умолчанию. */
    public void reset() {
        troopType = CalcCore.DEF_TROOP_TYPE;
        mode = CalcCore.DEF_MODE;
        tier = CalcCore.DEF_TIER;
        speedup = CalcCore.DEF_SPEEDUP_HOURS;
        powerBuff = CalcCore.DEF_POWER_BUFF;
        buildTime = CalcCore.DEF_BUILD_TIME;
        food = CalcCore.DEF_FOOD;
        leaves = CalcCore.DEF_LEAVES;
        water = CalcCore.DEF_WATER;
        mush = CalcCore.DEF_MUSHROOMS;
        lossTier = CalcCore.DEF_LOSS_TIER;
        modalTier = CalcCore.DEF_MODAL_TIER;
        cave = CalcCore.DEF_CAVE_CAPACITY;
        condensation = CalcCore.DEF_CONDENSATION;
        dailyPoints = CalcCore.DEF_DAILY_POINTS;
        troopCount = CalcCore.DEF_TROOP_COUNT;
        troops = new ArrayList<CalcCore.Troop>();
        sc = CalcCore.ScorpionState.initial();
    }

    private static int tierOf(String s, int def) {
        int t = AppCore.parse(s, def);
        return t < CalcCore.TIER_MIN || t > CalcCore.TIER_MAX ? def : t;
    }

    void load(AppCore.Store st) {
        Map<String, String> d = CalcCore.defaults();
        troopType = CalcCore.restore(st.get(CalcCore.K_TROOP_TYPE, null), d.get(CalcCore.K_TROOP_TYPE));
        mode = CalcCore.restore(st.get(CalcCore.K_MODE, null), d.get(CalcCore.K_MODE));
        if (!CalcCore.MODE_TIME.equals(mode) && !CalcCore.MODE_BUFF.equals(mode)) mode = CalcCore.DEF_MODE;
        tier = tierOf(st.get(CalcCore.K_TIER, null), CalcCore.DEF_TIER);
        speedup = CalcCore.restore(st.get(CalcCore.K_SPEEDUP_HOURS, null), d.get(CalcCore.K_SPEEDUP_HOURS));
        powerBuff = CalcCore.restore(st.get(CalcCore.K_POWER_BUFF, null), d.get(CalcCore.K_POWER_BUFF));
        buildTime = CalcCore.restore(st.get(CalcCore.K_BUILD_TIME, null), d.get(CalcCore.K_BUILD_TIME));
        food = CalcCore.restore(st.get(CalcCore.K_FOOD, null), d.get(CalcCore.K_FOOD));
        leaves = CalcCore.restore(st.get(CalcCore.K_LEAVES, null), d.get(CalcCore.K_LEAVES));
        water = CalcCore.restore(st.get(CalcCore.K_WATER, null), d.get(CalcCore.K_WATER));
        mush = CalcCore.restore(st.get(CalcCore.K_MUSHROOMS, null), d.get(CalcCore.K_MUSHROOMS));
        lossTier = tierOf(st.get(CalcCore.K_LOSS_TIER, null), CalcCore.DEF_LOSS_TIER);
        modalTier = tierOf(st.get(CalcCore.K_MODAL_TIER, null), CalcCore.DEF_MODAL_TIER);
        cave = CalcCore.restore(st.get(CalcCore.K_CAVE_CAPACITY, null), d.get(CalcCore.K_CAVE_CAPACITY));
        condensation = CalcCore.restore(st.get(CalcCore.K_CONDENSATION, null), d.get(CalcCore.K_CONDENSATION));
        dailyPoints = CalcCore.restore(st.get(CalcCore.K_DAILY_POINTS, null), d.get(CalcCore.K_DAILY_POINTS));
        troopCount = CalcCore.restore(st.get(CalcCore.K_TROOP_COUNT, null), d.get(CalcCore.K_TROOP_COUNT));
        troops = new ArrayList<CalcCore.Troop>(CalcCore.decodeTroops(st.get(CalcCore.K_TROOPS, "")));
        sc = CalcCore.ScorpionState.decode(st.get(CalcCore.K_SCORPION, ""));
    }

    /** Всё состояние одной строкой — чтобы понять, что что-то изменилось. */
    String encode() {
        return troopType + "|" + mode + "|" + tier + "|" + speedup + "|" + powerBuff + "|" + buildTime + "|" + food + "|"
            + leaves + "|" + water + "|" + mush + "|" + lossTier + "|" + modalTier + "|" + cave + "|" + condensation + "|"
            + dailyPoints + "|" + troopCount + "|" + CalcCore.encodeTroops(troops) + "|" + sc.encode();
    }

    void save(AppCore.Store st) {
        st.put(CalcCore.K_TROOP_TYPE, troopType);
        st.put(CalcCore.K_MODE, mode);
        st.put(CalcCore.K_TIER, String.valueOf(tier));
        st.put(CalcCore.K_SPEEDUP_HOURS, speedup);
        st.put(CalcCore.K_POWER_BUFF, powerBuff);
        st.put(CalcCore.K_BUILD_TIME, buildTime);
        st.put(CalcCore.K_FOOD, food);
        st.put(CalcCore.K_LEAVES, leaves);
        st.put(CalcCore.K_WATER, water);
        st.put(CalcCore.K_MUSHROOMS, mush);
        st.put(CalcCore.K_LOSS_TIER, String.valueOf(lossTier));
        st.put(CalcCore.K_MODAL_TIER, String.valueOf(modalTier));
        st.put(CalcCore.K_CAVE_CAPACITY, cave);
        st.put(CalcCore.K_CONDENSATION, condensation);
        st.put(CalcCore.K_DAILY_POINTS, dailyPoints);
        st.put(CalcCore.K_TROOP_COUNT, troopCount);
        st.put(CalcCore.K_TROOPS, CalcCore.encodeTroops(troops));
        st.put(CalcCore.K_SCORPION, sc.encode());
    }
}
