package ru.antlegion.helper.ui;

import java.util.List;

import ru.antlegion.helper.core.HexCore;

/** Экран «Уничтожение блоков»: поле из шестиугольников, лоток, подсказка, симуляция и журнал. */
public final class HexScreen {
    private static final int M_NONE = 0, M_INSTR = 1, M_SET = 2, M_CHEST = 3;
    private static final double SQ3 = Math.sqrt(3);

    private final AppCore core;
    private final Shell.Platform pf;
    private int modal = M_NONE;
    private String goalTxt = "", burnTxt = "";

    HexScreen(AppCore core, Shell.Platform pf) {
        this.core = core;
        this.pf = pf;
    }

    boolean modalOpen() {
        return modal != M_NONE;
    }

    void closeModal(Ui ui) {
        if (modal == M_CHEST) core.hex.chestPending = false;
        modal = M_NONE;
        ui.blur();
    }

    private static final String[] INSTRUCTION = {
        "# Как играть",
        "1. Каждый ход вы получаете три группы плиток. Нажмите на группу в лотке, затем на пустую открытую клетку — группа встанет туда.",
        "2. В клетке лежит стопка: важен только верхний слой одного цвета. Если у соседних стопок сверху одинаковый цвет, плитки переходят туда, где слой больше.",
        "3. Когда сверху набирается 10 одинаковых плиток, весь слой сгорает и приносит очки. Рядом со сгоревшей стопкой открываются скрытые клетки (туман).",
        "4. Цель — набрать 80 очков: тогда откроется сундук. Когда использованы все три группы, лоток пополняется.",
        "# Редактор",
        "«Редактор поля» нужен, чтобы повторить вашу игру: переключайте клетки (открыта / туман / замок), добавляйте и убирайте плитки на поле и в лотке.",
        "# Подсказки",
        "«Подсказка» показывает лучший ход, «Ход за меня» делает его сам, «Симулировать» разыгрывает партию целиком. Все ходы пишутся в журнал.",
        "# Правила",
        "Число плиток для сгорания и цель по очкам меняются в «Настройках», если в вашей версии игры они другие.",
    };

    void frame(Ui ui) {
        HexModel m = core.hex;
        if (m.chestPending && modal == M_NONE) {
            modal = M_CHEST;
            m.chestPending = false;
        }
        float areaH = ui.availH() - ui.y;
        ui.enabled = modal == M_NONE;
        ui.scrollBegin("hex", areaH);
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
            case M_SET: setModal(ui, m); break;
            case M_CHEST: {
                ui.modalBegin("Сундук открыт!", 260f);
                ui.body("Набрано " + m.points + " очков за " + m.turns + " ходов. Цель " + m.goal + " достигнута — сундук ваш!");
                ui.space(6);
                ui.row(1f, 1f);
                ui.cell(0);
                boolean cont = ui.button("Продолжить", Ui.SECONDARY);
                ui.cell(1);
                boolean nw = ui.button("Новая игра", Ui.PRIMARY);
                ui.rowEnd();
                boolean close = ui.modalEnd();
                if (nw) {
                    m.newGame();
                    closeModal(ui);
                } else if (cont || close) closeModal(ui);
                break;
            }
            default: break;
        }
    }

    private void body(Ui ui, HexModel m) {
        ui.row(1f, 1f, 1f, 1f);
        String[] names = {"Инструкция", "Новая игра", "Отменить", "Настройки"};
        for (int i = 0; i < 4; i++) {
            ui.cell(i);
            boolean on = i != 2 || !m.hist.isEmpty();
            if (ui.btn(ui.x, ui.y, ui.w, 38, names[i], 0, i == 1 ? Ui.PRIMARY : Ui.SECONDARY, on, false, Ui.T_SMALL)) {
                if (i == 0) modal = M_INSTR;
                else if (i == 1) m.newGame();
                else if (i == 2) m.undo();
                else {
                    goalTxt = String.valueOf(m.goal);
                    burnTxt = String.valueOf(m.burn);
                    modal = M_SET;
                }
            }
            if (i == 3) ui.y += 38;
        }
        ui.rowEnd();
        ui.y += ui.gap;
        if (ui.btn(ui.x, ui.y, ui.w, 40, m.edit ? "Редактор поля: включён" : "Редактор поля", 0, m.edit ? Ui.PRIMARY : Ui.GHOST, true, false, Ui.T_BODY)) {
            m.edit = !m.edit;
            m.sel = -1;
            m.hintG = m.hintCell = -1;
            m.status = m.edit ? "Редактор: отметьте на поле то, что видите в игре." : "Режим игры.";
        }
        ui.y += 40 + ui.gap;

        boardCard(ui, m);
        trayCard(ui, m);
        ui.cardBegin(Theme.PANEL2, Theme.AMBER_EDGE);
        ui.label(m.status, Ui.T_BODY, true, Theme.INK);
        ui.cardEnd();
        gameCard(ui, m);
        simCard(ui, m);
        logCard(ui, m);
        ui.space(12);
    }

    // ------------------------------------------------------------------ рисование стопок

    private static float[] hexPts(float cx, float cy, float s) {
        float[] p = new float[12];
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 180 * (60 * i - 30);
            p[i * 2] = cx + s * (float) Math.cos(a);
            p[i * 2 + 1] = cy + s * (float) Math.sin(a);
        }
        return p;
    }

    private static float[] closed(float[] p) {
        float[] q = new float[p.length + 2];
        System.arraycopy(p, 0, q, 0, p.length);
        q[p.length] = p[0];
        q[p.length + 1] = p[1];
        return q;
    }

    private static boolean light(int argb) {
        int r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        return (r * 299 + g * 587 + b * 114) / 1000 > 150;
    }

    private void stack(Ui ui, int[] s, int n, float cx, float cy, float size, float dy) {
        for (int i = 0; i < n; i++) {
            float y = cy - i * dy;
            ui.polygon(hexPts(cx, y + dy * 0.6f, size), 0x47000000);
            ui.polygon(hexPts(cx, y, size), HexCore.ARGB[s[i]]);
            ui.polyline(closed(hexPts(cx, y, size)), 1.2f, 0x66000000);
        }
        if (n > 0) {
            int c = s[n - 1], run = 1;
            while (run < n && s[n - 1 - run] == c) run++;
            float y = cy - (n - 1) * dy;
            ui.polygon(hexPts(cx, y - 1, size * 0.62f), 0x38FFFFFF);
            if (run >= 2 || n >= 2) ui.textC(String.valueOf(run), cx, y + 1, size * 0.62f, true, light(HexCore.ARGB[c]) ? 0xFF2B1B05 : 0xFFFFFFFF);
        }
    }

    private void boardCard(Ui ui, HexModel m) {
        ui.cardBegin();
        float hy = ui.y;
        ui.textMid("Поле", ui.x, hy + 14, Ui.T_BIG, true, Theme.INK);
        String pill = m.edit ? "Редактор" : "Игра";
        float pw = ui.textW(pill, Ui.T_SMALL, true) + 18;
        ui.fillRRect(ui.x + ui.w - pw, hy + 2, pw, 24, 12, m.edit ? Theme.ST_READY_BG : Theme.ST_TEST_BG);
        ui.textC(pill, ui.x + ui.w - pw / 2f, hy + 14, Ui.T_SMALL, true, m.edit ? Theme.ST_READY_TX : Theme.ST_TEST_TX);
        ui.y += 32;
        if (m.edit) editTools(ui, m);

        float S = Math.min(30f, ui.w / 12.6f);
        float ox = ui.x + ui.w / 2f, oy = ui.y + S * 1.6f + 4.5f * S;
        HexCore.Board b = m.board;
        for (int i = 0; i < b.cells.length; i++) {
            HexCore.Cell c = b.cells[i];
            float cx = ox + (float) (S * SQ3 * (c.q + c.r / 2.0)), cy = oy + 1.5f * S * c.r;
            float hw = (float) (SQ3 * S) / 2f;
            if (ui.enabled && ui.hitTap(cx - hw, cy - S * 0.75f, hw * 2, S * 1.5f)) {
                ui.consumeTap();
                m.tapCell(i);
                core.invalidate();
            }
        }
        // слой 1: основания и стопки; ряды рисуем сверху вниз, чтобы верхние стопки не перекрывали нижние ряды
        for (int i = 0; i < b.cells.length; i++) {
            HexCore.Cell c = b.cells[i];
            float cx = ox + (float) (S * SQ3 * (c.q + c.r / 2.0)), cy = oy + 1.5f * S * c.r;
            float[] pts = hexPts(cx, cy, S * 0.96f);
            int fill = c.st == HexCore.OPEN ? Theme.PANEL3 : (c.st == HexCore.HIDDEN ? Theme.mix(Theme.PANEL3, 0xFF6B7A99, 0.45f) : Theme.mix(Theme.PANEL3, 0xFF000000, 0.35f));
            ui.polygon(pts, fill);
            ui.polyline(closed(pts), 1.5f, Theme.LINE_STRONG);
            if (c.st == HexCore.HIDDEN) {
                ui.textC("?", cx, cy + 1, 18f, true, Theme.INK2);
            } else if (c.st == HexCore.LOCKED) {
                ui.fillRRect(cx - 7, cy - 1, 14, 11, 2, Theme.INK2);
                float[] arc = new float[14];
                for (int k = 0; k < 7; k++) {
                    double a = Math.PI + Math.PI * k / 6.0;
                    arc[k * 2] = cx + 4f * (float) Math.cos(a);
                    arc[k * 2 + 1] = cy - 2f + 4f * (float) Math.sin(a);
                }
                ui.polyline(arc, 2.4f, Theme.INK2);
            } else {
                stack(ui, c.s, c.n, cx, cy, S * 0.84f, Math.max(3f, S * 0.14f));
            }
            if (m.hintCell == i) {
                ui.polyline(closed(hexPts(cx, cy, S * 1.0f)), 3f, Theme.LEAF_HI);
            }
            ui.record("hex" + i, cx - S * 0.8f, cy - S * 0.75f, S * 1.6f, S * 1.5f);
        }
        ui.y = oy + 4.5f * S + S + 10;
        ui.cardEnd();
    }

    private void editTools(Ui ui, HexModel m) {
        int sel = ui.segmented(new String[] {"Клетка", "+ Плитка", "− Плитка"}, m.tool);
        m.tool = sel;
        ui.label("Цвет плитки", Ui.T_SMALL, true, Theme.MUTED);
        float gap = 6f, s = (ui.w - gap * 5) / 6f;
        if (s > 44f) s = 44f;
        for (int i = 0; i < HexCore.NCOL; i++) {
            float cx = ui.x + i * (s + gap);
            if (ui.enabled && ui.hitTap(cx, ui.y, s, s)) {
                ui.consumeTap();
                m.color = i;
                if (m.tool == HexModel.TOOL_CELL || m.tool == HexModel.TOOL_DEL) m.tool = HexModel.TOOL_ADD;
                core.invalidate();
            }
            ui.fillCircle(cx + s / 2f, ui.y + s / 2f, s / 2f - 2f, HexCore.ARGB[i]);
            if (m.color == i) ui.strokeCircle(cx + s / 2f, ui.y + s / 2f, s / 2f, 3f, Theme.AMBER);
            ui.record("hc" + i, cx, ui.y, s, s);
        }
        ui.y += s + ui.gap;
        ui.hint("«Клетка» переключает: открыта → скрыта (туман) → закрыта (замок). Плитки добавляются и в клетки поля, и в группы лотка.");
        ui.row(1f, 1f);
        ui.cell(0);
        if (ui.btn(ui.x, ui.y, ui.w, 40, "Очистить плитки", 0, Ui.SECONDARY, true, false, Ui.T_SMALL)) m.wipe();
        ui.cell(1);
        if (ui.btn(ui.x, ui.y, ui.w, 40, "Новый лоток", 0, Ui.SECONDARY, true, false, Ui.T_SMALL)) m.newTrayNow();
        ui.y += 40;
        ui.rowEnd();
        ui.y += ui.gap;
    }

    // ------------------------------------------------------------------ лоток

    private void trayCard(Ui ui, HexModel m) {
        ui.cardBegin();
        ui.heading("Лоток — выберите группу, затем клетку");
        float gap = 8f, bw = (ui.w - 2 * gap) / 3f, bh = 96f;
        for (int i = 0; i < 3; i++) {
            float bx = ui.x + i * (bw + gap), by = ui.y;
            if (ui.enabled && ui.hitTap(bx, by, bw, bh)) {
                ui.consumeTap();
                m.tapGroup(i);
                core.invalidate();
            }
            int[] g = m.tray[i];
            boolean sel = m.sel == i, hint = m.hintG == i;
            ui.fillRRect(bx, by, bw, bh, 12, g == null ? Theme.alpha(Theme.PANEL2, 140) : Theme.PANEL2);
            ui.strokeRRect(bx + 1, by + 1, bw - 2, bh - 2, 12, sel || hint ? 3f : 1.5f, sel ? Theme.AMBER : hint ? Theme.LEAF_HI : Theme.LINE);
            if (g == null) {
                ui.textC("пусто", bx + bw / 2f, by + bh / 2f, Ui.T_SMALL, false, Theme.MUTED);
            } else {
                stack(ui, g, g.length, bx + bw / 2f, by + bh - 24, 13f, 5f);
            }
            ui.textC(String.valueOf(i + 1), bx + bw / 2f, by + bh - 9, Ui.T_SMALL, true, Theme.MUTED);
            ui.record("tray" + i, bx, by, bw, bh);
        }
        ui.y += bh + ui.gap;
        ui.cardEnd();
    }

    // ------------------------------------------------------------------ партия

    private void gameCard(Ui ui, HexModel m) {
        ui.cardBegin();
        float hy = ui.y;
        ui.textMid("Партия", ui.x, hy + 14, Ui.T_BIG, true, Theme.INK);
        boolean won = m.points >= m.goal;
        String pill = won ? "Сундук открыт" : "Сундук закрыт";
        float pw = ui.textW(pill, Ui.T_SMALL, true) + 18;
        ui.fillRRect(ui.x + ui.w - pw, hy + 2, pw, 24, 12, won ? Theme.ST_READY_BG : Theme.ST_TEST_BG);
        ui.textC(pill, ui.x + ui.w - pw / 2f, hy + 14, Ui.T_SMALL, true, won ? Theme.ST_READY_TX : Theme.ST_TEST_TX);
        ui.y += 32;
        ui.text(m.points + " / " + m.goal, ui.x, ui.y, Ui.T_BIG, true, Theme.ACCENT_TEXT);
        ui.y += 24;
        float t = Math.min(1f, m.points / (float) m.goal);
        ui.fillRRect(ui.x, ui.y, ui.w, 10, 5, Theme.PANEL3);
        ui.fillRRect(ui.x, ui.y, Math.max(8f, ui.w * t), 10, 5, Theme.AMBER);
        ui.y += 10 + ui.gap + 4;
        ui.row(1f, 1f);
        ui.cell(0);
        if (ui.btn(ui.x, ui.y, ui.w, 46, "Подсказка", 0, Ui.SECONDARY, !m.edit, false, Ui.T_BODY)) m.hint(false);
        ui.cell(1);
        if (ui.btn(ui.x, ui.y, ui.w, 46, "Ход за меня", 0, Ui.PRIMARY, !m.edit, false, Ui.T_BODY)) m.hint(true);
        ui.y += 46;
        ui.rowEnd();
        ui.y += ui.gap;
        Widgets.kv(ui, "Очки", String.valueOf(m.points), Theme.INK);
        Widgets.kv(ui, "Ходов", String.valueOf(m.turns), Theme.INK);
        Widgets.kv(ui, "Свободно клеток", String.valueOf(HexCore.freeCells(m.board).size()), Theme.INK);
        int[] counts = new int[HexCore.NCOL];
        for (HexCore.Cell c : m.board.cells) for (int k = 0; k < c.n; k++) counts[c.s[k]]++;
        ui.space(4);
        ui.label("Что на поле", Ui.T_SMALL, true, Theme.MUTED);
        boolean any = false;
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] == 0) continue;
            any = true;
            float by = ui.y;
            ui.fillCircle(ui.x + 8, by + 12, 7, HexCore.ARGB[i]);
            float bx = ui.x + 24, bw = ui.w - 24 - 40;
            ui.fillRRect(bx, by + 8, bw, 8, 4, Theme.PANEL3);
            ui.fillRRect(bx, by + 8, Math.max(4f, bw * Math.min(1f, counts[i] / (float) Math.max(m.burn * 2, 20))), 8, 4, HexCore.ARGB[i]);
            ui.textRight("×" + counts[i], ui.x + ui.w, by + 12, Ui.T_SMALL + 1, true, Theme.INK2);
            ui.y += 24;
        }
        if (!any) ui.hint("Плиток на поле пока нет.");
        ui.cardEnd();
    }

    // ------------------------------------------------------------------ симуляция и журнал

    private void simCard(Ui ui, HexModel m) {
        ui.cardBegin();
        ui.heading("Симуляция ИИ");
        ui.body("Алгоритм перебирает все ходы, оценивает поле после слияний и сгораний и разыгрывает партию до цели. Работает на вашем телефоне, без интернета.");
        ui.label("Ходов не больше", Ui.T_SMALL, true, Theme.MUTED);
        int[] ts = {20, 40, 80, 150};
        float bw = (ui.w - 3 * 6f) / 4f;
        for (int i = 0; i < 4; i++) {
            if (ui.btn(ui.x + i * (bw + 6f), ui.y, bw, 38, String.valueOf(ts[i]), 0, Ui.CHIP, true, m.simTurns == ts[i], Ui.T_BODY)) m.simTurns = ts[i];
        }
        ui.y += 38 + ui.gap;
        if (ui.button("Симулировать", Ui.PRIMARY)) m.simulate();
        if (m.lastSim != null) {
            Widgets.kv(ui, "Очки", String.valueOf(m.lastSim.points), Theme.LEAF_INK);
            Widgets.kv(ui, "Ходов", String.valueOf(m.lastSim.turns), Theme.INK);
            Widgets.kv(ui, "Итог", m.lastSim.won ? "цель достигнута" : (m.lastSim.stuck ? "нет ходов" : "лимит ходов"), Theme.INK);
        }
        ui.cardEnd();
    }

    private void logCard(Ui ui, HexModel m) {
        ui.cardBegin();
        ui.heading("Журнал");
        if (m.log.isEmpty()) {
            ui.hint("Журнал пуст.");
        } else {
            List<String> tail = m.logTail(40);
            for (String ln : tail) ui.label(ln, Ui.T_SMALL, false, Theme.INK2);
            if (m.log.size() > tail.size()) ui.hint("Показаны последние " + tail.size() + " строк. «Копировать» берёт весь журнал.");
        }
        ui.row(1f, 1f);
        ui.cell(0);
        if (ui.btn(ui.x, ui.y, ui.w, 40, "Копировать", 0, Ui.SECONDARY, !m.log.isEmpty(), false, Ui.T_SMALL)) {
            pf.copyText(m.logText());
            pf.toast("Журнал скопирован");
        }
        ui.cell(1);
        if (ui.btn(ui.x, ui.y, ui.w, 40, "Очистить", 0, Ui.GHOST, !m.log.isEmpty(), false, Ui.T_SMALL)) m.log.clear();
        ui.y += 40;
        ui.rowEnd();
        ui.y += ui.gap;
        ui.cardEnd();
    }

    private void setModal(Ui ui, HexModel m) {
        ui.modalBegin("Настройки правил", 0);
        ui.label("Цель по очкам (10–500)", Ui.T_BODY, true, Theme.INK);
        goalTxt = ui.numField("hexGoal", goalTxt, "", false, 3);
        ui.label("Плиток подряд для сгорания (4–20)", Ui.T_BODY, true, Theme.INK);
        burnTxt = ui.numField("hexBurn", burnTxt, "", false, 2);
        ui.hint("Если в вашей версии игры другие числа — поменяйте здесь.");
        ui.space(6);
        ui.row(1f, 1f);
        ui.cell(0);
        boolean cancel = ui.button("Отмена", Ui.SECONDARY);
        ui.cell(1);
        boolean ok = ui.button("Применить", Ui.PRIMARY);
        ui.rowEnd();
        boolean close = ui.modalEnd();
        if (ok) {
            m.goal = AppCore.clamp(AppCore.parse(goalTxt, HexCore.GOAL), 10, 500);
            m.burn = AppCore.clamp(AppCore.parse(burnTxt, HexCore.BURN), 4, 20);
            m.status = "Правила обновлены: цель " + m.goal + ", сгорание от " + m.burn + ".";
            closeModal(ui);
        } else if (cancel || close) closeModal(ui);
    }
}
