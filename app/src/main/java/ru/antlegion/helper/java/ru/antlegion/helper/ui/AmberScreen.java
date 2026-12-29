package ru.antlegion.helper.ui;

import ru.antlegion.helper.core.AmberCore;
import ru.antlegion.helper.core.AmberData;

/** Экран «Симулятор получения наследий»: янтарь, цель, статистика, шансы. */
public final class AmberScreen {
    private static final int M_NONE = 0, M_INSTR = 1, M_STATS = 2, M_RATES = 3, M_GOAL = 4, M_WIN = 5, M_RESET = 6;
    private static final String SIM_FMT = "%.1f";

    private final AppCore core;
    private int modal = M_NONE;
    private int goalSel = 3;
    private final String[][] rateTxt = new String[3][6];

    AmberScreen(AppCore core) {
        this.core = core;
    }

    boolean modalOpen() {
        return modal != M_NONE;
    }

    void closeModal(Ui ui) {
        modal = M_NONE;
        core.amber.win = null;
        ui.blur();
    }

    private static final String[] INSTRUCTION = {
        "# Как пользоваться",
        "1. Выберите муравья и тип янтаря: обычный, редкий или эпический.",
        "2. Если в игре у вас уже накоплен прогресс мифического, выставьте его кнопками «−» и «+».",
        "3. «Получить» открывает один янтарь и показывает качество наследия. Каждая попытка добавляет прогресс; на 100% выпадает мифическое.",
        "4. «Установить цель» задаёт нужное качество. «Авто» открывает янтарь, пока цель не будет достигнута, и показывает число попыток.",
        "5. «Статистика» собирает все попытки: сколько выпало каждого качества, средние значения и достигнутые цели.",
        "# Шансы",
        "Симулятор считает по таблице шансов из окна «Шансы». Если вы знаете настоящие значения игры — впишите их, и расчёт станет точным.",
    };

    void frame(Ui ui) {
        AmberModel m = core.amber;
        if (m.win != null && modal == M_NONE) modal = M_WIN;
        float areaH = ui.availH() - ui.y;
        ui.enabled = modal == M_NONE;
        ui.scrollBegin("amber", areaH);
        body(ui, m);
        ui.scrollEnd();
        ui.enabled = true;
        switch (modal) {
            case M_INSTR: {
                ui.modalBegin("Инструкция", 0);
                ui.doc(INSTRUCTION);
                ui.space(6);
                boolean ok = ui.button("Понятно", Ui.PRIMARY);
                if (ui.modalEnd() || ok) closeModal(ui);
                break;
            }
            case M_STATS: statsModal(ui, m); break;
            case M_RATES: ratesModal(ui, m); break;
            case M_GOAL: goalModal(ui, m); break;
            case M_WIN: {
                ui.modalBegin("Поздравляем!", 260f);
                if (m.win != null) {
                    Widgets.kv(ui, "Попыток", String.valueOf(m.win[0]), Theme.LEAF_INK);
                    Widgets.kv(ui, "Выпало", AmberData.QUALITIES[m.win[1]], Theme.INK);
                }
                ui.space(6);
                boolean ok = ui.button("Отлично", Ui.PRIMARY);
                if (ui.modalEnd() || ok) closeModal(ui);
                break;
            }
            case M_RESET: {
                int r = Widgets.confirm(ui, "Сбросить всё?", "Прогресс, цель и статистика будут обнулены. Шансы останутся.", "Сбросить", "Отмена");
                if (r == 1) {
                    m.resetAll();
                    closeModal(ui);
                } else if (r == -1) closeModal(ui);
                break;
            }
            default: break;
        }
    }

    private void body(Ui ui, AmberModel m) {
        if (AmberData.DEMO && !m.edited) {
            Widgets.notice(ui, "Шансы примерные", "Пока здесь стоят ориентировочные значения. Впишите настоящие в окне «Шансы» — они сохранятся на телефоне.");
        }
        ui.row(1f, 1f, 1f, 1f);
        String[] names = {"Инструкция", "Статистика", "Шансы", "Сбросить"};
        for (int i = 0; i < 4; i++) {
            ui.cell(i);
            if (ui.btn(ui.x, ui.y, ui.w, 38, names[i], 0, Ui.SECONDARY, true, false, Ui.T_SMALL)) {
                if (i == 0) modal = M_INSTR;
                else if (i == 1) modal = M_STATS;
                else if (i == 2) openRates(m);
                else modal = M_RESET;
            }
            if (i == 3) ui.y += 38;
        }
        ui.rowEnd();
        ui.y += ui.gap;

        ui.cardBegin();
        float hy = ui.y;
        ui.textMid("Янтарь", ui.x, hy + 14, Ui.T_BIG, true, Theme.INK);
        String pill = m.goal < 0 ? "Цель не задана" : "Цель: " + AmberData.QUALITIES[m.goal] + (m.goal < 4 ? " и выше" : "");
        float pw = ui.textW(pill, Ui.T_SMALL, true) + 18;
        ui.fillRRect(ui.x + ui.w - pw, hy + 2, pw, 24, 12, m.goal < 0 ? Theme.PANEL3 : Widgets.qBg(m.goal));
        ui.textC(pill, ui.x + ui.w - pw / 2f, hy + 14, Ui.T_SMALL, true, Theme.INK);
        ui.y += 34;
        ui.label("Муравей", Ui.T_SMALL, true, Theme.MUTED);
        float bs = 42f;
        if (ui.btn(ui.x, ui.y, bs, bs, "<", 0, Ui.SECONDARY, true, false, Ui.T_BIG)) {
            m.ant = (m.ant + AmberData.ANTS.length - 1) % AmberData.ANTS.length;
        }
        ui.textC(AmberData.ANTS[m.ant], ui.x + ui.w / 2f, ui.y + bs / 2f, Ui.T_BIG, true, Theme.INK);
        if (ui.btn(ui.x + ui.w - bs, ui.y, bs, bs, ">", 0, Ui.SECONDARY, true, false, Ui.T_BIG)) m.ant = (m.ant + 1) % AmberData.ANTS.length;
        ui.y += bs + ui.gap;
        ui.label("Тип янтаря", Ui.T_SMALL, true, Theme.MUTED);
        int t = ui.segmented(AmberData.TYPE_NAMES, m.type);
        if (t != m.type) {
            m.type = t;
        }
        ui.label("Прогресс мифического", Ui.T_SMALL, true, Theme.MUTED);
        if (ui.btn(ui.x, ui.y, bs, bs, "−", 0, Ui.SECONDARY, m.progress > 0, false, Ui.T_BIG)) m.addProgress(-5);
        float bx = ui.x + bs + 10, bw = ui.w - 2 * (bs + 10);
        ui.fillRRect(bx, ui.y + bs / 2f - 7, bw, 14, 7, Theme.PANEL3);
        ui.fillRRect(bx, ui.y + bs / 2f - 7, Math.max(10f, bw * (float) (m.progress / 100.0)), 14, 7, Widgets.Q_COL[4]);
        ui.textC(Math.round(m.progress) + "%", bx + bw / 2f, ui.y + bs / 2f, Ui.T_SMALL, true, Theme.INK);
        if (ui.btn(ui.x + ui.w - bs, ui.y, bs, bs, "+", 0, Ui.SECONDARY, m.progress < 99, false, Ui.T_BIG)) m.addProgress(5);
        ui.y += bs + ui.gap;
        ui.hint("Каждая попытка добавляет прогресс; на 100% выпадает мифическое. Если у вас в игре уже накоплено — выставьте число.");
        ui.row(1f, 1f);
        ui.cell(0);
        if (ui.btn(ui.x, ui.y, ui.w, 48, "Получить", 0, Ui.PRIMARY, true, false, Ui.T_BODY)) m.pullOne();
        ui.cell(1);
        if (ui.btn(ui.x, ui.y, ui.w, 48, "Авто", 0, Ui.SECONDARY, true, false, Ui.T_BODY)) {
            if (!m.auto()) openGoal(m);
        }
        ui.y += 48;
        ui.rowEnd();
        ui.y += ui.gap;
        if (ui.button("Установить цель", Ui.SECONDARY)) openGoal(m);
        Widgets.kv(ui, "Попыток до цели", m.goal < 0 ? "—" : String.valueOf(m.att), Theme.INK);
        Widgets.kv(ui, "Всего попыток", String.valueOf(m.total), Theme.INK);
        ui.cardEnd();

        ui.cardBegin(Theme.PANEL2, Theme.AMBER_EDGE);
        ui.label(m.status, Ui.T_BODY, true, Theme.INK);
        ui.cardEnd();

        ui.cardBegin();
        ui.heading("Последние результаты");
        if (m.last.isEmpty()) ui.hint("Пока ничего не открывали.");
        for (int[] r : m.last) {
            float by = ui.y;
            ui.fillCircle(ui.x + 9, by + 20, 8, Widgets.Q_COL[r[2]]);
            ui.text(AmberData.QUALITIES[r[2]], ui.x + 26, by + 6, Ui.T_BODY, true, Theme.INK);
            ui.text(AmberData.ANTS[Math.min(r[0], AmberData.ANTS.length - 1)] + " · " + AmberData.TYPE_NAMES[r[1]] + " янтарь · попытка " + r[3]
                + (r[4] == 1 ? " · гарантия" : ""), ui.x + 26, by + 25, Ui.T_SMALL, false, Theme.MUTED);
            ui.y += 46;
            ui.fillRect(ui.x, ui.y - 1, ui.w, 1f, Theme.alpha(Theme.LINE, 150));
        }
        ui.cardEnd();

        ui.cardBegin();
        ui.heading("Шансы выбранного янтаря");
        double[] rr = AmberCore.normalize(m.rates[m.type]);
        for (int i = 0; i < 5; i++) {
            Widgets.kv(ui, AmberData.QUALITIES[i], String.format(java.util.Locale.ROOT, SIM_FMT, rr[i]).replace(".0", "") + "%", Theme.INK);
        }
        Widgets.kv(ui, "Прогресс за попытку", "+" + trim(m.pity[m.type]) + "%", Theme.ACCENT_TEXT);
        ui.cardEnd();
        ui.space(12);
    }

    static String trim(double v) {
        String s = String.format(java.util.Locale.ROOT, "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    // ------------------------------------------------------------------ окна

    private void openGoal(AmberModel m) {
        goalSel = m.goal >= 0 ? m.goal : (m.lastGoal >= 0 ? m.lastGoal : 3);
        modal = M_GOAL;
    }

    private void goalModal(Ui ui, AmberModel m) {
        ui.modalBegin("Установить цель", 0);
        ui.body("Выберите минимальное качество наследия. Цель считается достигнутой, когда выпадет оно или лучше.");
        goalSel = Widgets.chips(ui, AmberData.QUALITIES, goalSel);
        m.estimate(goalSel);
        ui.cardBegin();
        ui.label("Оценка для выбранного янтаря", Ui.T_SMALL, true, Theme.MUTED);
        if (m.estAvg > 0) {
            ui.label("В среднем около " + Math.round(m.estAvg) + " попыток (самая долгая из 1500 проб — " + Math.round(m.estMax) + "). Прогресс "
                + Math.round(m.progress) + "%.", Ui.T_BODY, false, Theme.INK);
        } else {
            ui.label("Цель недостижима при таких шансах — проверьте таблицу шансов.", Ui.T_BODY, false, Theme.WARN_TX);
        }
        ui.cardEnd();
        ui.row(1f, 1f);
        ui.cell(0);
        boolean off = ui.button("Убрать цель", Ui.SECONDARY);
        ui.cell(1);
        boolean ok = ui.button("Установить", Ui.PRIMARY);
        ui.rowEnd();
        boolean close = ui.modalEnd();
        if (ok) {
            m.setGoal(goalSel);
            closeModal(ui);
        } else if (off) {
            m.setGoal(-1);
            closeModal(ui);
        } else if (close) closeModal(ui);
    }

    private void statsModal(Ui ui, AmberModel m) {
        ui.modalBegin("Статистика", 0);
        Widgets.kv(ui, "Попыток", String.valueOf(m.total), Theme.INK);
        Widgets.kv(ui, "Мифических", String.valueOf(m.mythic), Theme.LEAF_INK);
        Widgets.kv(ui, "Срабатываний гарантии", String.valueOf(m.pityHits), Theme.INK);
        Widgets.kv(ui, "В среднем до мифического", m.mythic > 0 ? String.format(java.util.Locale.ROOT, "%.1f", m.total / (double) m.mythic) : "—", Theme.INK);
        Widgets.kv(ui, "Самая долгая серия без мифического", String.valueOf(m.dry), Theme.INK);
        ui.space(4);
        ui.label("По качеству", Ui.T_SMALL, true, Theme.MUTED);
        for (int i = 0; i < 5; i++) {
            float p = m.total > 0 ? m.counts[i] * 100f / m.total : 0;
            float by = ui.y;
            ui.fillCircle(ui.x + 8, by + 12, 7, Widgets.Q_COL[i]);
            ui.text(AmberData.QUALITIES[i], ui.x + 22, by + 4, Ui.T_BODY, false, Theme.INK2);
            ui.textRight(m.counts[i] + " · " + trim(p) + "%", ui.x + ui.w, by + 12, Ui.T_BODY, true, Theme.INK);
            ui.fillRRect(ui.x + 22, by + 24, ui.w - 22, 5, 2.5f, Theme.PANEL3);
            ui.fillRRect(ui.x + 22, by + 24, Math.max(2f, (ui.w - 22) * p / 100f), 5, 2.5f, Widgets.Q_COL[i]);
            ui.y += 36;
        }
        ui.label("По типу янтаря", Ui.T_SMALL, true, Theme.MUTED);
        for (int i = 0; i < 3; i++) Widgets.kv(ui, AmberData.TYPE_NAMES[i], String.valueOf(m.byType[i]), Theme.INK);
        ui.space(4);
        ui.label("Достигнутые цели", Ui.T_SMALL, true, Theme.MUTED);
        if (m.goals.isEmpty()) ui.hint("Пока нет достигнутых целей.");
        for (int i = m.goals.size() - 1, c = 0; i >= 0 && c < 10; i--, c++) {
            int[] g = m.goals.get(i);
            Widgets.kv(ui, AmberData.QUALITIES[g[0]] + " · " + AmberData.TYPE_NAMES[g[2]], g[1] + " поп.", Theme.INK);
        }
        ui.space(6);
        ui.row(1f, 1f);
        ui.cell(0);
        boolean clear = ui.button("Обнулить", Ui.DANGER);
        ui.cell(1);
        boolean ok = ui.button("Закрыть", Ui.PRIMARY);
        ui.rowEnd();
        if (ui.modalEnd() || ok) closeModal(ui);
        else if (clear) m.resetStats();
    }

    private void openRates(AmberModel m) {
        for (int i = 0; i < 3; i++) {
            for (int k = 0; k < 5; k++) rateTxt[i][k] = trim(m.rates[i][k]);
            rateTxt[i][5] = trim(m.pity[i]);
        }
        modal = M_RATES;
    }

    private void ratesModal(Ui ui, AmberModel m) {
        ui.modalBegin("Шансы", 0);
        ui.body("Шансы в процентах по каждому качеству. Сумма в строке приводится к 100%. «Прогресс» — сколько процентов к мифическому добавляет каждая попытка.");
        for (int i = 0; i < 3; i++) {
            ui.cardBegin();
            ui.label(AmberData.TYPE_NAMES[i] + " янтарь", Ui.T_BODY, true, Theme.INK);
            for (int k = 0; k < 5; k++) {
                ui.label(AmberData.QUALITIES[k], Ui.T_SMALL, false, Theme.MUTED);
                rateTxt[i][k] = ui.numField("ar" + i + "_" + k, rateTxt[i][k], "%", true, 5);
            }
            ui.label("Прогресс за попытку", Ui.T_SMALL, false, Theme.MUTED);
            rateTxt[i][5] = ui.numField("ap" + i, rateTxt[i][5], "%", true, 5);
            ui.cardEnd();
        }
        ui.row(1f, 1f);
        ui.cell(0);
        boolean def = ui.button("Вернуть примерные", Ui.SECONDARY);
        ui.cell(1);
        boolean ok = ui.button("Сохранить", Ui.PRIMARY);
        ui.rowEnd();
        boolean close = ui.modalEnd();
        if (ok) {
            for (int i = 0; i < 3; i++) {
                for (int k = 0; k < 5; k++) m.rates[i][k] = Math.max(0, parse(rateTxt[i][k]));
                m.pity[i] = Math.max(0, Math.min(100, parse(rateTxt[i][5])));
            }
            m.saveRates();
            m.status = "Шансы сохранены.";
            closeModal(ui);
        } else if (def) {
            m.restoreRates();
            openRates(m);
        } else if (close) closeModal(ui);
    }

    private static double parse(String s) {
        try {
            return Double.parseDouble(s.trim().replace(',', '.'));
        } catch (RuntimeException e) {
            return 0;
        }
    }
}
