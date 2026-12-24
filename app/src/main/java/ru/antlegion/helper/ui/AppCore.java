package ru.antlegion.helper.ui;

import java.util.ArrayList;

import ru.antlegion.helper.ai.AiAccess;
import ru.antlegion.helper.ai.AiHelper;
import ru.antlegion.helper.ai.NetCheck;
import ru.antlegion.helper.ai.Scheduler;

/**
 * Общее состояние приложения: настройки и модели калькулятора и игр сайта. Одно на процесс — его используют и окно
 * приложения, и плавающая панель МОД, поэтому данные в них всегда одинаковые.
 */
public final class AppCore {
    public interface Clock {
        void post(Runnable r, long delayMs);

        void cancel(Runnable r);

        long now();
    }

    public interface Store {
        String get(String key, String def);

        void put(String key, String value);
    }

    /** Настройки МОД (панель, шарик, тема). */
    public static final class Settings {
        public boolean dark = true;
        /** 0 — компактная, 1 — средняя, 2 — большая панель. */
        public int panelSize = 1;
        /** Прозрачность (непрозрачность) шарика и панели, проценты. */
        public int bubbleAlpha = 62;
        public int panelAlpha = 95;
        /** Размер шарика, dp. */
        public int bubbleSize = 56;
        /** Положение шарика (dp от левого верхнего угла), -1 — по умолчанию. */
        public int bubbleX = -1, bubbleY = -1;

        void load(Store s) {
            dark = !"0".equals(s.get("mod.dark", "1"));
            panelSize = clamp(parse(s.get("mod.panelSize", "1"), 1), 0, 2);
            bubbleAlpha = clamp(parse(s.get("mod.bubbleAlpha", "62"), 62), 25, 100);
            panelAlpha = clamp(parse(s.get("mod.panelAlpha", "95"), 95), 50, 100);
            bubbleSize = clamp(parse(s.get("mod.bubbleSize", "56"), 56), 40, 80);
            bubbleX = parse(s.get("mod.bubbleX", "-1"), -1);
            bubbleY = parse(s.get("mod.bubbleY", "-1"), -1);
        }

        String encode() {
            return (dark ? 1 : 0) + "," + panelSize + "," + bubbleAlpha + "," + panelAlpha + "," + bubbleSize + "," + bubbleX + "," + bubbleY;
        }

        void save(Store s) {
            s.put("mod.dark", dark ? "1" : "0");
            s.put("mod.panelSize", String.valueOf(panelSize));
            s.put("mod.bubbleAlpha", String.valueOf(bubbleAlpha));
            s.put("mod.panelAlpha", String.valueOf(panelAlpha));
            s.put("mod.bubbleSize", String.valueOf(bubbleSize));
            s.put("mod.bubbleX", String.valueOf(bubbleX));
            s.put("mod.bubbleY", String.valueOf(bubbleY));
        }
    }

    public final Store store;
    public final Clock clock;
    public final NetCheck net;
    public final Settings settings = new Settings();
    public final CalcModel calc = new CalcModel();
    public final TetraModel tetra;
    public final TrapModel trap = new TrapModel();
    public final FlowerModel flower = new FlowerModel();
    public final SortModel sort;
    public final HexModel hex;
    public final AmberModel amber;
    public final LegacyModel legacy;
    public final AdvModel adv;
    /** ИИ-подсказки: по картинке экрана показывают поверх игры, что и куда нажать (нажимает пользователь). */
    public final AiHelper ai;

    private final ArrayList<Runnable> listeners = new ArrayList<Runnable>();
    private String savedSettings = "", savedCalc = "";

    public AppCore(Store store, Clock clock) {
        this.store = store;
        this.clock = clock;
        ai = new AiHelper(new Scheduler() {
            @Override
            public void post(Runnable r, long delayMs) {
                AppCore.this.clock.post(r, delayMs);
            }

            @Override
            public void cancel(Runnable r) {
                AppCore.this.clock.cancel(r);
            }
        }, new AiAccess(new AiAccess.Store() {
            @Override
            public String get(String key, String def) {
                return AppCore.this.store.get(key, def);
            }

            @Override
            public void put(String key, String value) {
                AppCore.this.store.put(key, value);
            }
        }, AiAccess.systemDay()));
        net = new NetCheck(Config.AI_SERVER_URL, new Scheduler() {
            @Override
            public void post(Runnable r, long delayMs) {
                AppCore.this.clock.post(r, delayMs);
            }

            @Override
            public void cancel(Runnable r) {
                AppCore.this.clock.cancel(r);
            }
        }, new Runnable() {
            @Override
            public void run() {
                invalidate();
            }
        });
        ai.addListener(new Runnable() {
            @Override
            public void run() {
                invalidate();
            }
        });
        settings.load(store);
        Theme.apply(settings.dark);
        calc.load(store);
        tetra = new TetraModel(this);
        tetra.load(store);
        trap.load(store);
        flower.load(store);
        sort = new SortModel(this);
        hex = new HexModel(this);
        amber = new AmberModel(this);
        legacy = new LegacyModel(this);
        adv = new AdvModel(this);
        sort.load();
        hex.load();
        amber.load();
        legacy.load();
        adv.load();
        savedSettings = settings.encode();
        savedCalc = calc.encode();
    }

    public void addListener(Runnable r) {
        if (!listeners.contains(r)) listeners.add(r);
    }

    public void removeListener(Runnable r) {
        listeners.remove(r);
    }

    /** Попросить все открытые виды перерисоваться. */
    public void invalidate() {
        for (int i = 0; i < listeners.size(); i++) listeners.get(i).run();
    }

    /** Сохранить изменившиеся настройки и данные калькулятора (вызывается после каждого кадра). */
    public void saveIfChanged() {
        String s = settings.encode();
        if (!s.equals(savedSettings)) {
            savedSettings = s;
            settings.save(store);
        }
        String c = calc.encode();
        if (!c.equals(savedCalc)) {
            savedCalc = c;
            calc.save(store);
        }
        tetra.saveIfChanged(store);
        trap.saveIfChanged(store);
        flower.saveIfChanged(store);
        hex.saveIfChanged(store);
        amber.saveIfChanged(store);
        legacy.saveIfChanged(store);
        adv.saveIfChanged(store);
    }

    public void applyTheme() {
        Theme.apply(settings.dark);
    }

    static int parse(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
