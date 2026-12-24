import ru.antlegion.helper.ui.*;

/** Проверка новых экранов v5.4: открыть, понажимать, снять картинки. */
public class Shots7 {
    static int bad = 0, ok = 0;
    static void need(boolean c, String what) { if (c) ok++; else { bad++; System.out.println("FAIL: " + what); } }
    static void sc(Harness h, String id, float off) { h.ui.scrollTo(id, off); h.frame(false); }
    static String cur = "home";
    static final String[] MODS = {"Ходы", "Загрузить поле", "Настройки", "Инструкция", "Мои наследия", "Советник", "Подбор янтаря", "Мои муравьи",
        "Справочник синергий", "Логика подбора", "Шансы", "Статистика", "Установить цель", "Настройки правил", "Поздравляем!", "Сундук открыт!", "Сбросить всё?"};
    static boolean tapVis(Harness h, String l) {
        h.frame(false);
        Ui.Hit best = null;
        for (Ui.Hit x : h.ui.hits) if (x.label.equals(l) && (x.y >= 52 || l.startsWith("icon")) && x.y < h.H - 4) best = x;
        if (best == null) return false;
        h.tap(best.x + best.w / 2, best.y + best.h / 2);
        return true;
    }
    static void tap(Harness h, String l) {
        boolean f = tapVis(h, l);
        for (int k = -1; !f && k < MODS.length; k++) {
            String id = k < 0 ? cur : "modal:" + MODS[k];
            for (int off = 0; !f && off <= 4000; off += 200) { h.ui.scrollTo(id, off); h.frame(false); f = tapVis(h, l); }
            if (!f) { h.ui.scrollTo(id, 0); h.frame(false); }
        }
        need(f, "tap " + l);
    }
    static void open(Harness h, String id, String title) {
        int want = id.equals("sort") ? Shell.SORT : id.equals("hex") ? Shell.HEX : id.equals("amber") ? Shell.AMBER : id.equals("legacy") ? Shell.LEGACY : Shell.ADV;
        cur = "home";
        for (int off = 0; off <= 3000 && h.shell.screen != want; off += 100) {
            h.shell.screen = Shell.HOME;
            h.ui.scrollTo("home", off); h.frame(false);
            Ui.Hit best = null;
            for (Ui.Hit x : h.ui.hits) if (x.label.equals(title) && x.y >= 60 && x.y + x.h <= h.H - 4) best = x;
            if (best != null) h.tap(best.x + best.w / 2, best.y + best.h / 2);
        }
        need(h.shell.screen == want, "open " + title);
        cur = id; h.ui.scrollTo(id, 0);
    }

    public static void main(String[] a) throws Exception {
        for (int dark = 1; dark >= 0; dark--) {
            String pf = dark == 1 ? "d" : "l";
            sort(new Harness(360, 720, false, dark == 1), pf);
            hex(new Harness(360, 720, false, dark == 1), pf);
            amber(new Harness(360, 720, false, dark == 1), pf);
            legacy(new Harness(360, 720, false, dark == 1), pf);
            adv(new Harness(360, 720, false, dark == 1), pf);
        }
        bars();
        models();
        // широкий экран и панель МОД
        sort(new Harness(720, 540, false, true), "w");
        hex(new Harness(720, 540, false, true), "w");
        Harness o = new Harness(300, 560, true, true);
        sort(o, "o");
        System.out.println("ok=" + ok + " bad=" + bad);
        if (bad > 0) System.exit(1);
    }

    static void bars() throws Exception {
        String[] titles = {"Калькулятор постройки войск", "Мудрость муравьев: тетрамино", "Муравьи в ловушке", "Цветочная Доска", "Наследия Ant Legion",
            "AI-помощник Приключений", "Сортировка Колб", "Уничтожение блоков", "Симулятор получения наследий"};
        int[] scr = {Shell.CALC, Shell.TETRA, Shell.TRAP, Shell.FLOWER, Shell.LEGACY, Shell.ADV, Shell.SORT, Shell.HEX, Shell.AMBER};
        String[] ids = {"calc", "tetra", "trap", "flower", "legacy", "adv", "sort", "hex", "amber"};
        for (int dk = 0; dk < 2; dk++) {
            for (int i = 0; i < titles.length; i++) {
                Harness h = dk == 0 ? new Harness(360, 720, false, true) : new Harness(300, 560, true, false);
                boolean done = false;
                for (int off = 0; off <= 3000 && h.shell.screen != scr[i]; off += 100) {
                    h.shell.screen = Shell.HOME;
                    h.ui.scrollTo("home", off); h.frame(false);
                    Ui.Hit best = null;
                    for (Ui.Hit x : h.ui.hits) if (x.label.equals(titles[i]) && x.y >= 60 && x.y + x.h <= h.H - 4) best = x;
                    if (best != null) h.tap(best.x + best.w / 2, best.y + best.h / 2);
                }
                need(h.shell.screen == scr[i], "bars open " + titles[i]);
                h.frame(false);
                boolean has = false;
                for (Ui.Hit x : h.ui.hits) if (x.label.equals("aibar")) has = true;
                need(has, "aibar on " + ids[i]);
                if (dk == 0 && i == 0) h.save("s7_bar_calc");
                if (dk == 0 && i == 7) h.save("s7_bar_hex");
                if (dk == 1 && i == 8) h.save("s7_bar_amber_o");
                ru.antlegion.helper.ai.AiTask want = ru.antlegion.helper.ai.AiTask.byId(ids[i]);
                for (Ui.Hit x : h.ui.hits) if (x.label.equals("aibar")) { h.tap(x.x + x.w / 2, x.y + x.h / 2); break; }
                need(h.shell.screen == Shell.AI && h.core.ai.task == want, "aibar opens AI for " + ids[i] + " -> " + h.core.ai.task.id);
            }
        }
    }

    static void models() throws Exception {
        Harness h = new Harness(360, 720, false, true);
        String r = h.core.amber.apply(1, 40);
        need(r.startsWith("Янтарь: Редкий, прогресс 40%"), "amber advice: " + r);
        need(h.core.amber.type == 1 && Math.round(h.core.amber.progress) == 40, "amber applied");
        java.util.List<String> names = new java.util.ArrayList<String>();
        names.add(ru.antlegion.helper.core.LegacyData.LEGACIES[0].name.toUpperCase());
        names.add("несуществующее наследие");
        r = h.core.legacy.apply(names);
        need(r.startsWith("Отмечено полученными: 1"), "legacy apply: " + r);
        need(h.core.legacy.own.contains(ru.antlegion.helper.core.LegacyData.LEGACIES[0].id), "legacy owned");
        need(h.core.legacy.apply(java.util.Collections.singletonList("zzzz")).startsWith("Не нашёл"), "legacy none");
    }

    static void sort(Harness h, String p) throws Exception {
        open(h, "sort", "Сортировка Колб");
        h.save("s7_sort_" + p + "0");
        tap(h, "Стандарт: 9 колб");
        h.save("s7_sort_" + p + "1");
        tap(h, "Решить");
        for (int i = 0; i < 400 && h.core.sort.searching; i++) h.advance(5);
        need(h.core.sort.plan != null, "sort plan found: " + h.core.sort.status);
        h.save("s7_sort_" + p + "2");
        sc(h, "sort", 520); h.save("s7_sort_" + p + "3");
        sc(h, "sort", 0);
        tap(h, "Вперёд"); tap(h, "Вперёд");
        need(h.core.sort.k == 2, "sort step k=" + h.core.sort.k);
        tap(h, "Пуск"); h.advance(3000);
        need(h.core.sort.k > 2, "sort autoplay k=" + h.core.sort.k);
        tap(h, "Ходы"); h.save("s7_sort_" + p + "4"); tap(h, "Закрыть");
        tap(h, "Изменить поле");
        need(h.core.sort.plan == null, "sort edit");
        tap(h, "12 колб, цвета неизвестны");
        need(h.core.sort.flasks.length == 12, "sort 12 flasks");
        tap(h, "Решить");
        for (int i = 0; i < 400 && h.core.sort.searching; i++) h.advance(5);
        h.save("s7_sort_" + p + "5");
        tap(h, "Настройки"); h.save("s7_sort_" + p + "6"); tap(h, "Готово");
        tap(h, "Инструкция"); tap(h, "Понятно");
        tap(h, "Загрузить"); h.save("s7_sort_" + p + "7"); tap(h, "Закрыть");
        // ручное рисование
        h.core.sort.clearField();
        h.frame(false);
        tap(h, "sortN");
        tap(h, "flask0"); tap(h, "flask0"); tap(h, "swb"); tap(h, "flask1");
        need(h.core.sort.flasks[0].length() == 2, "sort paint " + h.core.sort.flasks[0]);
    }

    static void hex(Harness h, String p) throws Exception {
        open(h, "hex", "Уничтожение блоков");
        h.save("s7_hex_" + p + "0");
        tap(h, "tray0"); tap(h, "hex18");
        need(h.core.hex.turns == 1, "hex place turns=" + h.core.hex.turns);
        h.save("s7_hex_" + p + "1");
        tap(h, "Ход за меня"); tap(h, "Ход за меня");
        need(h.core.hex.turns == 3, "hex auto turns=" + h.core.hex.turns);
        tap(h, "Подсказка");
        tap(h, "Отменить");
        need(h.core.hex.turns == 2, "hex undo turns=" + h.core.hex.turns);
        sc(h, "hex", 700); h.save("s7_hex_" + p + "2");
        tap(h, "Симулировать");
        need(h.core.hex.lastSim != null, "hex sim");
        sc(h, "hex", 1300); h.save("s7_hex_" + p + "3");
        sc(h, "hex", 0);
        tap(h, "Редактор поля");
        h.save("s7_hex_" + p + "4");
        tap(h, "hex0"); tap(h, "hex1");
        tap(h, "Настройки"); h.save("s7_hex_" + p + "5"); tap(h, "Применить");
        tap(h, "Инструкция"); tap(h, "Понятно");
        tap(h, "Новая игра");
        need(h.core.hex.turns == 0, "hex new");
    }

    static void amber(Harness h, String p) throws Exception {
        open(h, "amber", "Симулятор получения наследий");
        h.save("s7_amb_" + p + "0");
        tap(h, "Получить"); tap(h, "Получить");
        need(h.core.amber.total == 2, "amber total");
        tap(h, "Установить цель"); h.save("s7_amb_" + p + "1");
        tap(h, "Редкое"); tap(h, "Установить");
        need(h.core.amber.goal == 2, "amber goal " + h.core.amber.goal);
        tap(h, "Авто");
        need(h.core.amber.total > 2, "amber auto");
        h.save("s7_amb_" + p + "2");
        tap(h, "Отлично");
        sc(h, "amber", 500); h.save("s7_amb_" + p + "3"); sc(h, "amber", 0);
        tap(h, "Статистика"); h.save("s7_amb_" + p + "4"); tap(h, "Закрыть");
        tap(h, "Шансы"); h.save("s7_amb_" + p + "5"); tap(h, "Сохранить");
        tap(h, "Инструкция"); tap(h, "Понятно");
    }

    static void legacy(Harness h, String p) throws Exception {
        open(h, "legacy", "Наследия Ant Legion");
        h.save("s7_leg_" + p + "0");
        tap(h, "own1");
        need(h.core.legacy.own.size() == 1, "legacy own");
        sc(h, "legacy", 300); h.save("s7_leg_" + p + "1"); sc(h, "legacy", 0);
        tap(h, "Муравьи"); h.save("s7_leg_" + p + "2"); tap(h, "Наследия");
        tap(h, "Боец");
        tap(h, "Ещё фильтры"); h.save("s7_leg_" + p + "3");
        tap(h, "Сбросить фильтры");
        tap(h, "Советник"); h.save("s7_leg_" + p + "4"); tap(h, "Закрыть");
        tap(h, "Подбор янтаря"); h.save("s7_leg_" + p + "5"); tap(h, "Закрыть");
        tap(h, "Мои наследия · 1"); h.save("s7_leg_" + p + "6"); tap(h, "Сохранить");
    }

    static void adv(Harness h, String p) throws Exception {
        open(h, "adv", "AI-помощник Приключений");
        h.save("s7_adv_" + p + "0");
        tap(h, "Мои муравьи · 0");
        tap(h, "ant1"); tap(h, "ant2"); tap(h, "ant7"); tap(h, "ant8"); tap(h, "ant13"); tap(h, "ant14"); tap(h, "ant3");
        tap(h, "stp1");
        h.save("s7_adv_" + p + "1");
        tap(h, "Применить");
        need(h.core.adv.owned.size() == 7, "adv owned " + h.core.adv.owned.size());
        tap(h, "adv0"); tap(h, "adv1");
        tap(h, "AI подбор (по правилам)");
        need(h.core.adv.plan().squad.size() == 5, "adv squad");
        h.save("s7_adv_" + p + "2");
        sc(h, "adv", 600); h.save("s7_adv_" + p + "3"); sc(h, "adv", 0);
        tap(h, "Справочник синергий"); h.save("s7_adv_" + p + "4"); tap(h, "Закрыть");
        tap(h, "Логика подбора"); h.save("s7_adv_" + p + "5"); tap(h, "Понятно");
        tap(h, "Случайный строй");
    }
}
