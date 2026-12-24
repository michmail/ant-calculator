package ru.antlegion.helper.ui;

import java.util.List;

import ru.antlegion.helper.ai.AiTask;
import ru.antlegion.helper.core.SortCore;

/** Экран «Сортировка колб»: рисование поля, решатель, пошаговый просмотр плана, анализ, сохранения и история. */
public final class SortScreen {
    private static final int M_NONE = 0, M_INSTR = 1, M_MOVES = 2, M_LOAD = 3, M_SET = 4;

    private final AppCore core;
    private final Shell shell;
    private int modal = M_NONE;

    SortScreen(AppCore core, Shell shell) {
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
        "1. Задайте число колб кнопками «−» и «+» (от 3 до 18) и вместимость колбы в «Настройках» (обычно 4).",
        "2. Выберите цвет и нажимайте на колбы — цвет добавляется сверху. «Стереть» убирает верхнюю клетку. Закрытые в игре клетки отмечайте значком «?».",
        "3. Нажмите «Решить». Если неизвестных клеток нет, решатель построит полный план. Если есть — найдёт ходы, после которых откроется скрытый цвет: впишите его и решайте заново.",
        "4. Листайте план кнопками «Назад» и «Вперёд» или запустите «Пуск». Колба-источник и колба-приёмник подсвечены. «Ходы» показывает весь список.",
        "5. «Анализ поля» подскажет ошибки (лишний цвет, переполненная колба), число возможных ходов и недостающие цвета.",
        "6. Наборы: «Стандарт», «12 колб, цвета неизвестны», «Сохранить» / «Загрузить» (есть и автосохранение). Найденные решения лежат в «Истории».",
        "# Правила",
        "Переливать можно верхний цвет в пустую колбу или на такой же цвет сверху, если есть место. Цель — чтобы в каждой колбе остался один цвет.",
        "# ИИ по скриншоту",
        "Кнопка «ИИ-подсказка по экрану» открывает ИИ-подсказки: ИИ прочитает колбы с экрана игры, решатель найдёт ходы, а поверх игры появятся стрелки «из какой колбы в какую». Нажимаете вы сами.",
    };

    void frame(Ui ui) {
        SortModel m = core.sort;
        float areaH = ui.availH() - ui.y;
        ui.enabled = modal == M_NONE;
        ui.scrollBegin("sort", areaH);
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
            case M_MOVES: movesModal(ui, m); break;
            case M_LOAD: loadModal(ui, m); break;
            case M_SET: setModal(ui, m); break;
            default: break;
        }
    }

    private void body(Ui ui, SortModel m) {
        ui.row(1f, 1f, 1f, 1f);
        String[] names = {"Инструкция", "Сохранить", "Загрузить", "Настройки"};
        for (int i = 0; i < 4; i++) {
            ui.cell(i);
            if (ui.btn(ui.x, ui.y, ui.w, 38, names[i], 0, Ui.SECONDARY, true, false, Ui.T_SMALL)) {
                if (i == 0) modal = M_INSTR;
                else if (i == 1) {
                    m.saveSlot();
                } else if (i == 2) modal = M_LOAD;
                else modal = M_SET;
            }
            if (i == 3) ui.y += 38;
        }
        ui.rowEnd();
        ui.y += ui.gap;
        ui.row(1f, 1.2f);
        ui.cell(0);
        if (ui.btn(ui.x, ui.y, ui.w, 40, "Стандарт: 9 колб", 0, Ui.CHIP, m.plan == null && !m.searching, false, Ui.T_SMALL)) m.preset(7, 2, false);
        ui.cell(1);
        if (ui.btn(ui.x, ui.y, ui.w, 40, "12 колб, цвета неизвестны", 0, Ui.CHIP, m.plan == null && !m.searching, false, Ui.T_SMALL)) m.preset(10, 2, true);
        ui.y += 40;
        ui.rowEnd();
        ui.y += ui.gap;

        fieldCard(ui, m);
        if (m.status.length() > 0) {
            ui.cardBegin(Theme.PANEL2, Theme.AMBER_EDGE);
            ui.label(m.searching ? m.status + " " + m.expanded + " позиций" : m.status, Ui.T_BODY, true, Theme.INK);
            ui.cardEnd();
        }
        analysisCard(ui, m);
        solutionCard(ui, m);
        historyCard(ui, m);
        ui.cardBegin();
        ui.heading("ИИ по скриншоту");
        ui.body("ИИ прочитает колбы с экрана игры, решатель найдёт ходы, а поверх игры появятся стрелки «из какой колбы в какую».");
        if (ui.button("ИИ-подсказка по экрану", Icons.STAR, Ui.SECONDARY, 46)) {
            core.ai.task = AiTask.SORT;
            shell.open(Shell.AI);
        }
        ui.cardEnd();
        ui.space(12);
    }

    // ------------------------------------------------------------------ поле

    private void fieldCard(Ui ui, SortModel m) {
        boolean view = m.plan != null;
        ui.cardBegin();
        float hy = ui.y;
        ui.textMid("Поле", ui.x, hy + 14, Ui.T_BIG, true, Theme.INK);
        String pill = view ? "Просмотр решения" : "Редактирование";
        float pw = ui.textW(pill, Ui.T_SMALL, true) + 18;
        ui.fillRRect(ui.x + ui.w - pw, hy + 2, pw, 24, 12, view ? Theme.ST_READY_BG : Theme.ST_TEST_BG);
        ui.textC(pill, ui.x + ui.w - pw / 2f, hy + 14, Ui.T_SMALL, true, view ? Theme.ST_READY_TX : Theme.ST_TEST_TX);
        ui.y += 32;
        if (!view) {
            // число колб
            float bs = 40f;
            ui.text("Колб:", ui.x, ui.y + 12, Ui.T_BODY, false, Theme.MUTED);
            float x0 = ui.x + 60;
            if (ui.btn(x0, ui.y, bs, bs, "−", 0, Ui.SECONDARY, !m.searching, false, Ui.T_BIG)) m.addFlask(-1);
            ui.textC(String.valueOf(m.flasks.length), x0 + bs + 28, ui.y + bs / 2f, Ui.T_BIG, true, Theme.INK);
            if (ui.btn(x0 + bs + 56, ui.y, bs, bs, "+", 0, Ui.SECONDARY, !m.searching, false, Ui.T_BIG)) m.addFlask(1);
            ui.record("sortN", x0 + bs, ui.y, 56, bs);
            ui.y += bs + ui.gap;
            int sel = ui.segmented(new String[] {"Кисть", "Стереть"}, m.erase ? 1 : 0);
            m.erase = sel == 1;
            ui.label("Цвет кисти", Ui.T_SMALL, true, Theme.MUTED);
            palette(ui, m);
        }
        flasks(ui, m);
        if (!view) {
            ui.hint("Нажмите на колбу, чтобы добавить выбранный цвет. Цвета идут снизу вверх.");
            ui.row(1.3f, 1f);
            ui.cell(0);
            if (ui.btn(ui.x, ui.y, ui.w, 46, m.searching ? "Стоп" : "Решить", 0, Ui.PRIMARY, true, false, Ui.T_BODY)) m.solve();
            ui.cell(1);
            if (ui.btn(ui.x, ui.y, ui.w, 46, "Очистить", 0, Ui.GHOST, !m.searching, false, Ui.T_BODY)) m.clearField();
            ui.y += 46;
            ui.rowEnd();
            ui.y += ui.gap;
        }
        ui.cardEnd();
    }

    private void palette(Ui ui, SortModel m) {
        int n = SortCore.KEYS.length() + 1;
        int perRow = 8;
        float gap = 6f, s = (ui.w - gap * (perRow - 1)) / perRow;
        if (s > 40f) s = 40f;
        for (int i = 0; i < n; i++) {
            char c = i < SortCore.KEYS.length() ? SortCore.KEYS.charAt(i) : SortCore.UNKNOWN;
            float cx = ui.x + (i % perRow) * (s + gap), cy = ui.y + (i / perRow) * (s + gap);
            if (ui.enabled && ui.hitTap(cx, cy, s, s)) {
                ui.consumeTap();
                m.color = c;
                m.erase = false;
                core.invalidate();
            }
            boolean sel = m.color == c && !m.erase;
            float r = s / 2f - 2f;
            if (c == SortCore.UNKNOWN) {
                ui.fillCircle(cx + s / 2f, cy + s / 2f, r, Theme.PANEL3);
                ui.strokeCircle(cx + s / 2f, cy + s / 2f, r, 1.5f, Theme.LINE_STRONG);
                ui.textC("?", cx + s / 2f, cy + s / 2f, Ui.T_BIG, true, Theme.INK2);
            } else {
                ui.fillCircle(cx + s / 2f, cy + s / 2f, r, SortCore.argb(c));
            }
            if (sel) ui.strokeCircle(cx + s / 2f, cy + s / 2f, r + 2.5f, 3f, Theme.AMBER);
            ui.record("sw" + c, cx, cy, s, s);
        }
        ui.y += ((n + perRow - 1) / perRow) * (s + gap) + 2;
    }

    private void flasks(Ui ui, SortModel m) {
        String[] v = m.view();
        int n = v.length;
        int cols = Math.min(n, ui.w >= 480 ? 9 : 6);
        float gap = 8f;
        float fw = (ui.w - gap * (cols - 1)) / cols;
        if (fw > 64f) fw = 64f;
        float cellH = Math.min(fw * 0.62f, 30f), pad = 5f;
        float fh = m.cap * cellH + pad * 2 + 2;
        float rowH = fh + 22 + gap;
        int rows = (n + cols - 1) / cols;
        float totalW = cols * fw + (cols - 1) * gap;
        float x0 = ui.x + (ui.w - totalW) / 2f;
        int[] nx = m.plan != null && m.k < m.plan.moves.size() ? m.plan.moves.get(m.k) : null;
        for (int i = 0; i < n; i++) {
            float fx = x0 + (i % cols) * (fw + gap), fy = ui.y + (i / cols) * rowH;
            if (m.plan == null && ui.enabled && ui.hitTap(fx, fy, fw, fh + 18)) {
                ui.consumeTap();
                m.tapFlask(i);
                core.invalidate();
            }
            String f = v[i];
            boolean full = f.length() == m.cap && SortCore.uniform(f) && f.charAt(0) != SortCore.UNKNOWN;
            int edge = Theme.LINE_STRONG;
            float sw = 2f;
            if (nx != null && nx[0] == i) {
                edge = Theme.AMBER;
                sw = 3.5f;
            } else if (nx != null && nx[1] == i) {
                edge = Theme.LEAF_HI;
                sw = 3.5f;
            } else if (full) {
                edge = Theme.LEAF;
            }
            ui.fillRRect(fx, fy, fw, fh, 10f, Theme.PANEL2);
            if (nx != null && (nx[0] == i || nx[1] == i)) ui.strokeRRect(fx - 2, fy - 2, fw + 4, fh + 4, 12f, 2f, Theme.alpha(edge, 90));
            ui.strokeRRect(fx + 1f, fy + 1f, fw - 2f, fh - 2f, 10f, sw, edge);
            for (int s = 0; s < m.cap; s++) {
                float cy = fy + fh - pad - 1 - (s + 1) * cellH;
                if (s < f.length()) {
                    char c = f.charAt(s);
                    if (c == SortCore.UNKNOWN) {
                        ui.fillRRect(fx + pad + 1, cy + 2, fw - 2 * pad - 2, cellH - 3, 6f, Theme.PANEL3);
                        ui.textC("?", fx + fw / 2f, cy + cellH / 2f + 1, Ui.T_BODY, true, Theme.INK2);
                    } else {
                        ui.fillRRect(fx + pad + 1, cy + 2, fw - 2 * pad - 2, cellH - 3, 6f, SortCore.argb(c));
                    }
                } else {
                    ui.strokeRRect(fx + pad + 1, cy + 2, fw - 2 * pad - 2, cellH - 3, 6f, 1f, Theme.alpha(Theme.LINE, 140));
                }
            }
            ui.textC(String.valueOf(i + 1), fx + fw / 2f, fy + fh + 11, Ui.T_SMALL, true, Theme.MUTED);
            ui.record("flask" + i, fx, fy, fw, fh);
        }
        ui.y += rows * rowH;
    }

    // ------------------------------------------------------------------ анализ

    private void analysisCard(Ui ui, SortModel m) {
        String[] v = m.view();
        SortCore.Analysis a = SortCore.analyze(v, m.cap);
        ui.cardBegin();
        ui.heading("Анализ поля");
        Widgets.kv(ui, "Колб", String.valueOf(a.flasks), Theme.INK);
        Widgets.kv(ui, "Пустых", String.valueOf(a.empty), Theme.INK);
        Widgets.kv(ui, "Готовых колб", String.valueOf(a.solved), Theme.LEAF_INK);
        Widgets.kv(ui, "Возможных ходов", String.valueOf(a.moves), Theme.INK);
        Widgets.kv(ui, "Неизвестных клеток", String.valueOf(a.unknown), a.unknown > 0 ? Theme.WARN_TX : Theme.INK);
        Widgets.kv(ui, "Заполнено", a.total + "/" + (a.flasks * m.cap), Theme.INK);
        for (String e : a.errors) ui.label("! " + e, Ui.T_BODY, true, Theme.WARN_TX);
        boolean any = false;
        for (int i = 0; i < SortCore.KEYS.length(); i++) {
            int n = a.counts[i];
            if (n == 0) continue;
            if (!any) {
                ui.space(4);
                ui.label("Распределение цветов", Ui.T_SMALL, true, Theme.MUTED);
                any = true;
            }
            float by = ui.y;
            ui.fillCircle(ui.x + 8, by + 12, 7, SortCore.ARGB[i]);
            float bx = ui.x + 24, bw = ui.w - 24 - 36;
            ui.fillRRect(bx, by + 8, bw, 8, 4, Theme.PANEL3);
            ui.fillRRect(bx, by + 8, Math.max(4f, bw * Math.min(1f, n / (float) m.cap)), 8, 4, SortCore.ARGB[i]);
            ui.textRight("×" + n, ui.x + ui.w, by + 12, Ui.T_SMALL + 1, true, n == m.cap ? Theme.LEAF_INK : Theme.INK2);
            ui.y += 24;
        }
        if (a.unknown > 0) {
            ui.space(4);
            ui.label("Предположительно скрыто", Ui.T_SMALL, true, Theme.MUTED);
            for (int[] p : a.predicted) {
                ui.label(SortCore.NAMES[p[0]] + " ×" + p[2], Ui.T_BODY, false, Theme.INK2);
            }
            Widgets.kv(ui, "Скрытых клеток", String.valueOf(a.unknown), Theme.INK);
            Widgets.kv(ui, "Не хватает до полных цветов", String.valueOf(a.missingSum), Theme.INK);
            if (a.newColors > 0) Widgets.kv(ui, "Ещё новых цветов", "≈ " + a.newColors, Theme.INK);
        }
        if (!any && a.unknown == 0) ui.hint("Поле пока пустое.");
        ui.cardEnd();
    }

    // ------------------------------------------------------------------ решение

    private void solutionCard(Ui ui, SortModel m) {
        ui.cardBegin();
        ui.heading("Решение");
        if (m.plan == null) {
            ui.body("Расставьте цвета и нажмите «Решить» — здесь появится пошаговый план.");
            ui.cardEnd();
            return;
        }
        int n = m.plan.moves.size();
        Widgets.kv(ui, "Ход", m.k + " / " + n, Theme.INK);
        Widgets.kv(ui, "Всего ходов", String.valueOf(n), Theme.INK);
        Widgets.kv(ui, "Цель", m.plan.reveal ? "Открыть цвет" : "Всё по цветам", Theme.INK);
        ui.space(4);
        if (m.k < n) {
            String[] st = SortCore.applyAll(m.plan.start, m.plan.moves, m.k);
            int[] mv = m.plan.moves.get(m.k);
            float by = ui.y;
            ui.fillRRect(ui.x, by, ui.w, 58, 12, Theme.PANEL2);
            ui.fillCircle(ui.x + 22, by + 29, 9, SortModel.moveColor(st, mv));
            ui.text("Ход " + (m.k + 1) + ": " + SortModel.moveTitle(mv), ui.x + 40, by + 10, Ui.T_BODY, true, Theme.INK);
            ui.text(SortModel.moveSub(st, mv), ui.x + 40, by + 32, Ui.T_SMALL + 1, false, Theme.MUTED);
            ui.y += 58 + ui.gap;
        } else {
            ui.label(n > 0 ? (m.plan.reveal ? "Готово: верхняя клетка открыта" : "Готово: все колбы отсортированы") : "Ходов не нужно",
                Ui.T_BODY, true, Theme.LEAF_INK);
            if (m.plan.reveal && n > 0) ui.hint("Впишите открывшийся цвет и нажмите «Решить» ещё раз.");
        }
        ui.row(1f, 1f, 1.1f, 1f);
        ui.cell(0);
        if (ui.btn(ui.x, ui.y, ui.w, 44, "В начало", 0, Ui.SECONDARY, m.k > 0, false, Ui.T_SMALL)) m.gotoStep(0);
        ui.cell(1);
        if (ui.btn(ui.x, ui.y, ui.w, 44, "Назад", 0, Ui.SECONDARY, m.k > 0, false, Ui.T_SMALL)) m.step(-1);
        ui.cell(2);
        if (ui.btn(ui.x, ui.y, ui.w, 44, m.playing ? "Пауза" : "Пуск", 0, Ui.PRIMARY, m.k < n || m.playing, false, Ui.T_SMALL)) m.togglePlay();
        ui.cell(3);
        if (ui.btn(ui.x, ui.y, ui.w, 44, "Вперёд", 0, Ui.SECONDARY, m.k < n, false, Ui.T_SMALL)) m.step(1);
        ui.y += 44;
        ui.rowEnd();
        ui.y += ui.gap;
        ui.label("Пауза между ходами", Ui.T_SMALL, true, Theme.MUTED);
        int[] ds = {300, 600, 900, 1500, 2500};
        String[] dn = {"0,3 с", "0,6 с", "0,9 с", "1,5 с", "2,5 с"};
        float bw = (ui.w - 4 * 6f) / 5f;
        for (int i = 0; i < 5; i++) {
            if (ui.btn(ui.x + i * (bw + 6f), ui.y, bw, 36, dn[i], 0, Ui.CHIP, true, m.delay == ds[i], Ui.T_SMALL)) {
                m.delay = ds[i];
                m.saveSettings();
            }
        }
        ui.y += 36 + ui.gap;
        ui.row(1f, 1f);
        ui.cell(0);
        if (ui.btn(ui.x, ui.y, ui.w, 44, "Ходы", 0, Ui.SECONDARY, true, false, Ui.T_BODY)) modal = M_MOVES;
        ui.cell(1);
        if (ui.btn(ui.x, ui.y, ui.w, 44, "Изменить поле", 0, Ui.GHOST, true, false, Ui.T_BODY)) m.editPlan();
        ui.y += 44;
        ui.rowEnd();
        ui.y += ui.gap;
        ui.cardEnd();
    }

    // ------------------------------------------------------------------ история

    private static String when(long t) {
        return new java.text.SimpleDateFormat("HH:mm · dd.MM", java.util.Locale.ROOT).format(new java.util.Date(t));
    }

    private void historyCard(Ui ui, SortModel m) {
        ui.cardBegin();
        float hy = ui.y;
        ui.textMid("История решений", ui.x, hy + 14, Ui.T_BIG, true, Theme.INK);
        if (m.hist.size() > 0 && ui.btn(ui.x + ui.w - 90, hy, 90, 30, "Очистить", 0, Ui.GHOST, true, false, Ui.T_SMALL)) m.clearHistory();
        ui.y += 34;
        if (m.hist.isEmpty()) {
            ui.hint("Пока пусто. Каждое найденное решение попадёт сюда.");
        } else {
            ui.hint("Найденные решения сохраняются — вернуться к забытому можно в один клик.");
            int shown = Math.min(8, m.hist.size());
            for (int i = 0; i < shown; i++) {
                SortModel.Entry e = m.hist.get(i);
                String t = e.start.length + " колб · " + e.moves.size() + " " + SortModel.movesWord(e.moves.size()) + (e.reveal ? " · до раскрытия" : "");
                float by = ui.y;
                if (ui.btn(ui.x, by, ui.w, 48, null, 0, Ui.SECONDARY, true, false, Ui.T_BODY)) {
                    m.showHistory(i);
                    ui.scrollTo("sort", 0);
                }
                ui.tagLast("hist" + i);
                ui.text(t, ui.x + 12, by + 8, Ui.T_BODY, true, Theme.INK);
                ui.text(when(e.t), ui.x + 12, by + 28, Ui.T_SMALL, false, Theme.MUTED);
                ui.y += 48 + 6;
            }
        }
        ui.cardEnd();
    }

    // ------------------------------------------------------------------ окна

    private void movesModal(Ui ui, SortModel m) {
        ui.modalBegin("Ходы", 0);
        if (m.plan == null || m.plan.moves.isEmpty()) {
            ui.body("Ходов нет.");
        } else {
            List<int[]> mv = m.plan.moves;
            String[] st = SortCore.copy(m.plan.start);
            for (int i = 0; i < mv.size(); i++) {
                int[] x = mv.get(i);
                float by = ui.y;
                boolean cur = i == m.k;
                if (ui.btn(ui.x, by, ui.w, 44, null, 0, cur ? Ui.PRIMARY : Ui.SECONDARY, true, false, Ui.T_BODY)) {
                    m.gotoStep(i);
                    modal = M_NONE;
                }
                ui.tagLast("mv" + i);
                int fg = cur ? Theme.ON_AMBER : Theme.INK;
                ui.fillCircle(ui.x + 20, by + 22, 8, SortModel.moveColor(st, x));
                ui.text((i + 1) + ". " + SortModel.moveTitle(x), ui.x + 38, by + 6, Ui.T_BODY, true, fg);
                ui.text(SortModel.moveSub(st, x), ui.x + 38, by + 25, Ui.T_SMALL, false, cur ? Theme.ON_AMBER : Theme.MUTED);
                ui.y += 44 + 6;
                st = SortCore.apply(st, x);
            }
        }
        ui.space(6);
        boolean ok = ui.button("Закрыть", Ui.PRIMARY);
        if (ui.modalEnd() || ok) modal = M_NONE;
    }

    private void loadModal(Ui ui, SortModel m) {
        ui.modalBegin("Загрузить поле", 0);
        SortModel.Entry[] es = {m.saved, m.auto};
        String[] names = {"Сохранённое", "Автосохранённое"};
        for (int i = 0; i < 2; i++) {
            SortModel.Entry e = es[i];
            ui.cardBegin();
            ui.label(names[i], Ui.T_BODY, true, Theme.INK);
            ui.label(e == null ? "нет данных" : e.start.length + " колб · вместимость " + e.cap + " · " + when(e.t), Ui.T_SMALL, false, Theme.MUTED);
            if (ui.buttonOn("Загрузить", Ui.SECONDARY, e != null)) {
                m.loadEntry(e);
                modal = M_NONE;
            }
            ui.cardEnd();
        }
        boolean ok = ui.button("Закрыть", Ui.PRIMARY);
        if (ui.modalEnd() || ok) modal = M_NONE;
    }

    private void setModal(Ui ui, SortModel m) {
        ui.modalBegin("Настройки", 0);
        ui.label("Вместимость колбы", Ui.T_BODY, true, Theme.INK);
        float bw = (ui.w - 5 * 6f) / 6f;
        for (int c = SortCore.MIN_CAP; c <= SortCore.MAX_CAP; c++) {
            if (ui.btn(ui.x + (c - SortCore.MIN_CAP) * (bw + 6f), ui.y, bw, 40, String.valueOf(c), 0, Ui.CHIP, true, m.cap == c, Ui.T_BODY)) m.setCap(c);
        }
        ui.y += 40 + ui.gap;
        ui.hint("Если уменьшить, верхние клетки переполненных колб будут отброшены.");
        ui.label("Лимит поиска", Ui.T_BODY, true, Theme.INK);
        int[] ls = {60000, 200000, 500000};
        String[] ln = {"Быстро (60 тыс. позиций)", "Обычно (200 тыс.)", "Глубоко (500 тыс.)"};
        for (int i = 0; i < 3; i++) {
            if (ui.btn(ui.x, ui.y, ui.w, 40, ln[i], 0, Ui.CHIP, true, m.limit == ls[i], Ui.T_BODY)) {
                m.limit = ls[i];
                m.saveSettings();
            }
            ui.y += 40 + 6;
        }
        boolean a = ui.toggle("Автосохранение поля", m.autosave);
        if (a != m.autosave) {
            m.autosave = a;
            m.saveSettings();
        }
        ui.space(6);
        boolean ok = ui.button("Готово", Ui.PRIMARY);
        if (ui.modalEnd() || ok) modal = M_NONE;
    }
}
