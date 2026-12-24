package ru.antlegion.helper.ui;

import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;

import ru.antlegion.helper.ai.AiTask;
import ru.antlegion.helper.core.AdvCore;
import ru.antlegion.helper.core.AdvData;

/** Экран «Помощник Приключений»: строй врагов 3×3, подбор отряда из пяти, мои муравьи, синергии, логика. */
public final class AdvScreen {
    private static final int M_NONE = 0, M_INSTR = 1, M_ANTS = 2, M_SYN = 3, M_LOGIC = 4;
    private static final String[] LET = {"Б", "С", "Р"};
    private static final String[] TNAME = {"Боец", "Стрелок", "Разведчик"};
    private static final int[] TCOL = {0xFFE5533D, 0xFF3F83D6, 0xFF4FA83D};

    private final AppCore core;
    private final Shell shell;
    private int modal = M_NONE;
    private Map<Integer, AdvCore.Own> tmp = new TreeMap<Integer, AdvCore.Own>();
    private boolean tmpBoss = true;
    private int fTroop = -1, fRank = -1;

    AdvScreen(AppCore core, Shell shell) {
        this.core = core;
        this.shell = shell;
    }

    boolean modalOpen() {
        return modal != M_NONE;
    }

    void closeModal() {
        modal = M_NONE;
    }

    private static final String[] INSTRUCTION = {
        "# Как пользоваться",
        "1. Откройте «Мои муравьи»: отметьте тех, кто у вас есть, и выставьте звёзды. Лишних можно исключить кнопкой «Не использовать».",
        "2. В «Строе врагов» нажимайте на клетки и укажите тип врага в каждой. Если сражаетесь с боссом, включите «Режим босса».",
        "3. Нажмите «AI подбор» — помощник соберёт отряд из пяти муравьёв с учётом преимуществ по типам войск, рангов, звёзд и синергий.",
        "4. «Почему выбран каждый муравей» объясняет выбор, а «Справочник синергий» показывает, какие связки готовы, а каким нужна прокачка.",
        "5. «Логика подбора» описывает все правила подсчёта — их можно проверить вручную.",
        "# ИИ по скриншоту",
        "Кнопка «ИИ читает строй с экрана» открывает ИИ-подсказки: ИИ прочитает строй врагов с экрана игры, подбор сработает по вашим муравьям, а результат появится сообщением поверх игры.",
    };

    void frame(Ui ui) {
        AdvModel m = core.adv;
        float areaH = ui.availH() - ui.y;
        ui.enabled = modal == M_NONE;
        ui.scrollBegin("adv", areaH);
        body(ui, m);
        ui.scrollEnd();
        ui.enabled = true;
        switch (modal) {
            case M_INSTR: {
                ui.modalBegin("Инструкция", 0);
                ui.doc(INSTRUCTION);
                ui.space(6);
                boolean ok = ui.button("Понятно", Ui.PRIMARY);
                if (ui.modalEnd() || ok) modal = M_NONE;
                break;
            }
            case M_ANTS: antsModal(ui, m); break;
            case M_SYN: synModal(ui, m); break;
            case M_LOGIC: logicModal(ui); break;
            default: break;
        }
    }

    private void body(Ui ui, AdvModel m) {
        if (AdvData.DEMO) {
            Widgets.notice(ui, "Демонстрационные данные", "Подбор работает, но список муравьёв, синергии и таблица преимуществ пока примерные. Настоящие данные вписывают в данные приложения.");
        }
        ui.row(1f, 1.3f);
        ui.cell(0);
        if (ui.btn(ui.x, ui.y, ui.w, 38, "Инструкция", 0, Ui.SECONDARY, true, false, Ui.T_SMALL)) modal = M_INSTR;
        ui.cell(1);
        if (ui.btn(ui.x, ui.y, ui.w, 38, "Мои муравьи · " + m.owned.size(), 0, Ui.PRIMARY, true, false, Ui.T_SMALL)) openAnts(m);
        ui.y += 38;
        ui.rowEnd();
        ui.y += ui.gap;
        ui.row(1f, 1f);
        ui.cell(0);
        if (ui.btn(ui.x, ui.y, ui.w, 38, "Справочник синергий", 0, Ui.SECONDARY, true, false, Ui.T_SMALL)) modal = M_SYN;
        ui.cell(1);
        if (ui.btn(ui.x, ui.y, ui.w, 38, "Логика подбора", 0, Ui.SECONDARY, true, false, Ui.T_SMALL)) modal = M_LOGIC;
        ui.y += 38;
        ui.rowEnd();
        ui.y += ui.gap;

        formCard(ui, m);
        squadCard(ui, m);
        ui.cardBegin();
        ui.heading("ИИ по скриншоту");
        ui.body("ИИ прочитает строй врагов с экрана игры и сам подберёт отряд из ваших муравьёв. Результат придёт сообщением поверх игры.");
        if (ui.button("ИИ читает строй с экрана", Icons.STAR, Ui.SECONDARY, 46)) {
            core.ai.task = AiTask.ADV;
            shell.open(Shell.AI);
        }
        ui.cardEnd();
        ui.space(12);
    }

    // ------------------------------------------------------------------ строй врагов

    private void formCard(Ui ui, AdvModel m) {
        ui.cardBegin();
        ui.heading("Строй врагов");
        ui.hint("Нажимайте на клетки, чтобы указать тип врага: пусто → Боец → Стрелок → Разведчик. В центре стоит босс.");
        float gap = 8f, cs = Math.min(76f, (ui.w - 2 * gap) / 3f);
        float gw = 3 * cs + 2 * gap, gx = ui.x + (ui.w - gw) / 2f;
        for (int i = 0; i < 9; i++) {
            float cx = gx + (i % 3) * (cs + gap), cy = ui.y + (i / 3) * (cs + gap);
            if (ui.enabled && ui.hitTap(cx, cy, cs, cs)) {
                ui.consumeTap();
                m.cycle(i);
                core.invalidate();
            }
            int t = m.form[i];
            boolean b = i == 4;
            ui.fillRRect(cx, cy, cs, cs, 14, t >= 0 ? Theme.mix(Theme.PANEL2, TCOL[t], 0.35f) : Theme.PANEL2);
            ui.strokeRRect(cx + 1, cy + 1, cs - 2, cs - 2, 14, b ? 3.5f : 1.5f, b ? Theme.AMBER : (t >= 0 ? TCOL[t] : Theme.LINE_STRONG));
            ui.textC(t >= 0 ? LET[t] : "+", cx + cs / 2f, cy + cs / 2f, cs * 0.42f, true, t >= 0 ? Theme.INK : Theme.MUTED);
            if (b) ui.textC("БОСС", cx + cs / 2f, cy + cs - 11, 10f, true, Theme.ACCENT_TEXT);
            ui.record("adv" + i, cx, cy, cs, cs);
        }
        ui.y += 3 * cs + 2 * gap + ui.gap;
        float lw = ui.w / 3f;
        for (int i = 0; i < 3; i++) {
            ui.fillCircle(ui.x + i * lw + 10, ui.y + 12, 7, TCOL[i]);
            ui.text(LET[i] + " — " + TNAME[i], ui.x + i * lw + 22, ui.y + 4, Ui.T_SMALL, false, Theme.INK2);
        }
        ui.y += 28;
        boolean nb = ui.toggle("Режим босса (враг в центре весит втрое)", m.boss);
        m.boss = nb;
        ui.row(1f, 1f);
        ui.cell(0);
        if (ui.btn(ui.x, ui.y, ui.w, 40, "Случайный строй", 0, Ui.SECONDARY, true, false, Ui.T_SMALL)) m.randomForm();
        ui.cell(1);
        if (ui.btn(ui.x, ui.y, ui.w, 40, "Очистить", 0, Ui.GHOST, true, false, Ui.T_SMALL)) m.clearForm();
        ui.y += 40;
        ui.rowEnd();
        ui.y += ui.gap;
        ui.cardEnd();
    }

    // ------------------------------------------------------------------ отряд

    private void squadCard(Ui ui, AdvModel m) {
        int avail = m.available();
        ui.cardBegin();
        float hy = ui.y;
        ui.textMid("Рекомендованный отряд", ui.x, hy + 14, Ui.T_BIG, true, Theme.INK);
        AdvCore.Plan r = m.planOn ? m.plan() : null;
        int n = r == null ? 0 : r.squad.size();
        String pill = n + "/5";
        float pw = ui.textW(pill, Ui.T_SMALL, true) + 18;
        ui.fillRRect(ui.x + ui.w - pw, hy + 2, pw, 24, 12, n == 5 ? Theme.ST_READY_BG : Theme.ST_TEST_BG);
        ui.textC(pill, ui.x + ui.w - pw / 2f, hy + 14, Ui.T_SMALL, true, n == 5 ? Theme.ST_READY_TX : Theme.ST_TEST_TX);
        ui.y += 34;
        if (ui.btn(ui.x, ui.y, ui.w, 48, "AI подбор (по правилам)", 0, Ui.PRIMARY, true, false, Ui.T_BODY)) {
            m.planOn = true;
            m.plan();
        }
        ui.y += 48 + ui.gap;
        if (r == null) {
            for (int i = 0; i < 5; i++) emptySlot(ui, "пусто");
            ui.hint(avail > 0 ? "Нажмите «AI подбор», чтобы собрать отряд из " + avail + " доступных муравьёв."
                : "Сначала отметьте своих муравьёв в «Мои муравьи».");
        } else {
            for (int i = 0; i < r.squad.size(); i++) {
                AdvCore.Pick c = r.squad.get(i);
                float by = ui.y;
                ui.fillRRect(ui.x, by, ui.w, 56, 12, Theme.PANEL2);
                ui.fillRRect(ui.x, by + 8, 4, 40, 2, c.ant.troop < 3 ? TCOL[c.ant.troop] : Theme.MUTED);
                ui.fillCircle(ui.x + 26, by + 28, 12, Theme.AMBER);
                ui.textC(String.valueOf(i + 1), ui.x + 26, by + 28, Ui.T_BODY, true, Theme.ON_AMBER);
                ui.text(c.ant.name, ui.x + 48, by + 8, Ui.T_BODY, true, Theme.INK);
                ui.text(AdvData.TROOPS[c.ant.troop] + " · " + AdvData.RANK_NAMES[c.ant.rank] + " · " + c.stars + "★", ui.x + 48, by + 29, Ui.T_SMALL, false, Theme.MUTED);
                ui.textRight(String.format(java.util.Locale.ROOT, "%.1f", c.score), ui.x + ui.w - 10, by + 28, Ui.T_BODY, true, Theme.ACCENT_TEXT);
                ui.y += 56 + 6;
            }
            for (int k = r.squad.size(); k < 5; k++) emptySlot(ui, "пусто — не хватает муравьёв");
            if (r.squad.isEmpty()) {
                ui.hint("Нет доступных муравьёв — отметьте их в «Мои муравьи».");
            } else {
                Widgets.kv(ui, "Оценка отряда", String.format(java.util.Locale.ROOT, "%.1f", r.total), Theme.LEAF_INK);
                Widgets.kv(ui, "Синергий активно", String.valueOf(r.active.size()), Theme.INK);
                if (!r.active.isEmpty()) {
                    String[] t = new String[r.active.size()];
                    int[] bg = new int[t.length], fg = new int[t.length];
                    for (int i = 0; i < t.length; i++) {
                        t[i] = r.active.get(i).name + " +" + r.active.get(i).bonus;
                        bg[i] = Theme.ST_READY_BG;
                        fg[i] = Theme.ST_READY_TX;
                    }
                    Widgets.pills(ui, t, bg, fg);
                }
            }
        }
        ui.cardEnd();
        if (r != null && !r.squad.isEmpty()) {
            ui.cardBegin();
            ui.heading("Почему выбран каждый муравей");
            for (AdvCore.Pick c : r.squad) {
                ui.label(c.ant.name, Ui.T_BODY, true, Theme.INK);
                for (String w : c.why) ui.label("• " + w, Ui.T_SMALL + 0.5f, false, Theme.INK2);
                ui.space(4);
            }
            ui.cardEnd();
        }
    }

    private void emptySlot(Ui ui, String text) {
        ui.fillRRect(ui.x, ui.y, ui.w, 44, 12, Theme.alpha(Theme.PANEL2, 140));
        ui.strokeRRect(ui.x + 0.5f, ui.y + 0.5f, ui.w - 1, 43, 12, 1f, Theme.LINE);
        ui.textC(text, ui.x + ui.w / 2f, ui.y + 22, Ui.T_SMALL + 0.5f, false, Theme.MUTED);
        ui.y += 44 + 6;
    }

    // ------------------------------------------------------------------ окна

    private void openAnts(AdvModel m) {
        tmp = m.copyOwned();
        tmpBoss = m.boss;
        fTroop = -1;
        fRank = -1;
        modal = M_ANTS;
    }

    private void antsModal(Ui ui, AdvModel m) {
        ui.modalBegin("Мои муравьи", 0);
        tmpBoss = ui.toggle("Режим босса", tmpBoss);
        ui.label("Тип войск", Ui.T_SMALL, true, Theme.MUTED);
        String[] tr = new String[AdvData.TROOPS.length + 1];
        tr[0] = "Все";
        for (int i = 0; i < AdvData.TROOPS.length; i++) tr[i + 1] = AdvData.TROOPS[i];
        fTroop = Widgets.chips(ui, tr, fTroop + 1) - 1;
        ui.label("Ранг", Ui.T_SMALL, true, Theme.MUTED);
        String[] rk = new String[AdvData.RANKS.length + 1];
        rk[0] = "Все";
        for (int i = 0; i < AdvData.RANKS.length; i++) rk[i + 1] = AdvData.RANKS[i];
        fRank = Widgets.chips(ui, rk, fRank + 1) - 1;
        ui.label("Выбрано: " + tmp.size(), Ui.T_SMALL, true, Theme.MUTED);
        ui.hint("★ — звёзды муравья (1–5). «Не брать» исключает его из подбора.");
        ArrayList<AdvData.Ant> list = new ArrayList<AdvData.Ant>();
        for (AdvData.Ant a : AdvData.ANTS) {
            if (fTroop >= 0 && a.troop != fTroop) continue;
            if (fRank >= 0 && a.rank != fRank) continue;
            list.add(a);
        }
        if (list.isEmpty()) ui.hint("Нет муравьёв по этим фильтрам.");
        for (AdvData.Ant a : list) {
            AdvCore.Own o = tmp.get(a.id);
            boolean on = o != null;
            float h = on ? 92f : 52f, by = ui.y;
            ui.fillRRect(ui.x, by, ui.w, h, 12, on ? Theme.PANEL2 : Theme.PANEL);
            ui.strokeRRect(ui.x + 0.5f, by + 0.5f, ui.w - 1, h - 1, 12, 1f, on ? Theme.LEAF : Theme.LINE);
            if (ui.btn(ui.x + 6, by + 6, ui.w - 12, 40, null, 0, Ui.GHOST, true, false, Ui.T_BODY)) {
                if (on) tmp.remove(a.id);
                else tmp.put(a.id, new AdvCore.Own(1, false));
            }
            ui.tagLast("ant" + a.id);
            ui.strokeRRect(ui.x + 14, by + 15, 22, 22, 6, 2f, on ? Theme.LEAF_HI : Theme.LINE_STRONG);
            if (on) Icons.draw(ui, Icons.CHECK, ui.x + 25, by + 26, 16, Theme.LEAF_HI);
            ui.text(a.name, ui.x + 46, by + 8, Ui.T_BODY, true, Theme.INK);
            ui.text(AdvData.TROOPS[a.troop] + " · " + AdvData.RANK_NAMES[a.rank], ui.x + 46, by + 28, Ui.T_SMALL, false, Theme.MUTED);
            if (on) {
                float y2 = by + 50;
                if (ui.btn(ui.x + 10, y2, 38, 34, "−", 0, Ui.SECONDARY, o.stars > 1, false, Ui.T_BIG)) o.stars--;
                ui.tagLast("stm" + a.id);
                ui.textC(o.stars + "★", ui.x + 70, y2 + 17, Ui.T_BIG, true, Theme.ACCENT_TEXT);
                if (ui.btn(ui.x + 92, y2, 38, 34, "+", 0, Ui.SECONDARY, o.stars < 5, false, Ui.T_BIG)) o.stars++;
                ui.tagLast("stp" + a.id);
                if (ui.btn(ui.x + 142, y2, ui.w - 152, 34, o.excl ? "Не брать: да" : "Не брать", 0, o.excl ? Ui.DANGER : Ui.CHIP, true, o.excl, Ui.T_SMALL)) o.excl = !o.excl;
                ui.tagLast("exc" + a.id);
            }
            ui.y += h + 6;
        }
        ui.space(6);
        ui.row(1f, 1f, 1f);
        ui.cell(0);
        boolean clear = ui.button("Очистить", Ui.GHOST);
        ui.cell(1);
        boolean cancel = ui.button("Отмена", Ui.SECONDARY);
        ui.cell(2);
        boolean apply = ui.button("Применить", Ui.PRIMARY);
        ui.rowEnd();
        boolean close = ui.modalEnd();
        if (clear) tmp.clear();
        if (apply) {
            m.owned.clear();
            m.owned.putAll(tmp);
            m.boss = tmpBoss;
            modal = M_NONE;
        } else if (cancel || close) modal = M_NONE;
    }

    private void synModal(Ui ui, AdvModel m) {
        ui.modalBegin("Справочник синергий", 0);
        for (AdvData.Syn s : AdvData.SYNS) {
            AdvCore.SynState st = AdvCore.synergyState(s, m.owned);
            String pill = st.state == AdvCore.READY ? "Готов" : st.state == AdvCore.UPGRADE ? "Требует прокачки" : "Не хватает муравьёв";
            int col = st.state == AdvCore.READY ? Theme.LEAF_INK : st.state == AdvCore.UPGRADE ? Theme.WARN_TX : Theme.tone(3);
            ui.cardBegin();
            ui.label(s.name + "  +" + s.bonus + " к отряду", Ui.T_BODY, true, Theme.INK);
            ui.label(pill, Ui.T_SMALL, true, col);
            ui.label(s.desc, Ui.T_SMALL + 0.5f, false, Theme.INK2);
            StringBuilder names = new StringBuilder();
            for (int id : s.need) {
                AdvData.Ant a = AdvData.ant(id);
                names.append(names.length() > 0 ? ", " : "").append(a == null ? "#" + id : a.name);
            }
            ui.label("Состав: " + names + " · от " + s.minStars + "★", Ui.T_SMALL + 0.5f, false, Theme.MUTED);
            if (st.state == AdvCore.UPGRADE) ui.label(join(st.low), Ui.T_SMALL + 0.5f, false, Theme.WARN_TX);
            else if (st.state == AdvCore.MISSING) ui.label("Нет: " + join(st.missing), Ui.T_SMALL + 0.5f, false, Theme.WARN_TX);
            ui.cardEnd();
        }
        boolean ok = ui.button("Закрыть", Ui.PRIMARY);
        if (ui.modalEnd() || ok) modal = M_NONE;
    }

    private static String join(java.util.List<String> l) {
        StringBuilder sb = new StringBuilder();
        for (String s : l) sb.append(sb.length() > 0 ? "; " : "").append(s);
        return sb.toString();
    }

    private void logicModal(Ui ui) {
        ui.modalBegin("Логика подбора", 0);
        StringBuilder base = new StringBuilder();
        for (int i = 0; i < AdvData.RANKS.length; i++) base.append(i > 0 ? ", " : "").append(AdvData.RANKS[i]).append(" — ").append((int) AdvCore.RANK_BASE[i]);
        ui.doc(new String[] {
            "Подбор идёт по понятным правилам, без нейросети: каждый шаг можно проверить руками.",
            "# 1. Оценка муравья",
            "База по рангу: " + base + ". Каждая звезда сверх первой даёт +" + Math.round(AdvCore.STAR_STEP * 100) + "% к оценке. Мирные муравьи в бою слабее (×" + AdvCore.PEACE_MULT + ").",
            "# 2. Преимущество над врагами",
            "Оценка умножается на средний множитель против типов врагов в строю. Босс в центре при включённом «Режиме босса» весит ×" + (int) AdvCore.BOSS_W + ".",
        });
        String[] tn = {"Боец", "Стрелок", "Разведчик"};
        for (int a = 0; a < 3; a++) {
            StringBuilder sb = new StringBuilder(tn[a] + ": ");
            for (int b = 0; b < 3; b++) sb.append(b > 0 ? ", " : "").append("против ").append(tn[b].toLowerCase()).append(" ×").append(AmberScreen.trim(AdvData.COUNTERS[a][b]));
            ui.label(sb.toString(), Ui.T_SMALL + 0.5f, false, Theme.INK2);
        }
        ui.doc(new String[] {
            "# 3. Синергии",
            "Если в отряде собрана вся связка и у каждого достаточно звёзд, к оценке отряда добавляется бонус синергии. Связки, которые у вас не собраны, не учитываются.",
            "# 4. Выбор пятёрки",
            "Перебираются сочетания из лучших муравьёв и участников готовых синергий; побеждает отряд с наибольшей суммой.",
        });
        if (AdvData.DEMO) ui.hint("Сейчас используются примерные числа (демонстрационные данные).");
        boolean ok = ui.button("Понятно", Ui.PRIMARY);
        if (ui.modalEnd() || ok) modal = M_NONE;
    }
}
