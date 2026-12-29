package ru.antlegion.helper.ui;

import ru.antlegion.helper.core.TrapCore;

/** Экран «Муравьи в ловушке»: поле 5×5, 16 ходов, режимы «Избегать» и «Создать», подсказка, инструкция. */
public final class TrapScreen {
    private static final int M_NONE = 0, M_INSTR = 1, M_CONFIRM = 2;
    private static final int N = TrapCore.SIZE;

    private final AppCore core;
    private int modal = M_NONE;
    private String pendingMode = TrapCore.AVOID;

    /** Для проверок на компьютере. */
    public float boardX, boardY, boardSide;

    TrapScreen(AppCore core) {
        this.core = core;
    }

    boolean modalOpen() {
        return modal != M_NONE;
    }

    void closeModal() {
        modal = M_NONE;
    }

    private static final String[] INSTRUCTION = {
        "# Основные правила",
        "Поле: 5×5 клеток (25). Ходы: 16 — открываете 16 клеток.",
        "# Режим «Избегать»",
        "Не собрать ни одной линии из 5 клеток. Линия — 5 подряд по горизонтали, вертикали или диагонали. Всего 12 возможных линий: 5 горизонтальных, 5 вертикальных, 2 диагонали.",
        "# Режим «Создать»",
        "Собрать 5 линий из 5 клеток по одной из 8 схем. Схема выбирается случайно.",
        "# Подсказка",
        "Кнопка «Подсказка» подсвечивает клетку: в режиме «Избегать» — безопасную, в режиме «Создать» — приближающую к схеме.",
    };

    void frame(Ui ui) {
        TrapCore g = core.trap.g;
        float areaH = ui.availH() - ui.y;
        ui.enabled = modal == M_NONE;
        ui.scrollBegin("trap", areaH);
        body(ui, g, areaH);
        ui.scrollEnd();
        ui.enabled = true;
        if (modal == M_INSTR) {
            ui.modalBegin("Инструкция — Муравьи в ловушке", 0);
            ui.doc(INSTRUCTION);
            ui.space(6);
            boolean ok = ui.button("Закрыть", Ui.PRIMARY);
            if (ui.modalEnd() || ok) closeModal();
        } else if (modal == M_CONFIRM) {
            int r = Widgets.confirm(ui, "Сменить режим?", "Сменить режим? Прогресс будет потерян.", "Сменить", "Отмена");
            if (r == 1) {
                g.switchMode(pendingMode);
                closeModal();
            } else if (r == -1) closeModal();
        }
    }

    private void body(Ui ui, TrapCore g, float areaH) {
        float ox = ui.x, ow = ui.w, oy = ui.y;
        boolean wide = ow >= 470f && ow > areaH * 1.3f;
        if (!wide) {
            counters(ui, g);
            float side = Math.min(ow, 420f);
            board(ui, g, ox + (ow - side) / 2f, ui.y, side);
            ui.y += side + ui.gap;
            actions(ui, g);
            modeCard(ui, g);
            statsCard(ui, g);
        } else {
            float side = Math.max(200f, Math.min(Math.min(areaH - 8f, ow * 0.5f), 420f));
            board(ui, g, ox, oy, side);
            ui.x = ox + side + 14;
            ui.w = ow - side - 14;
            counters(ui, g);
            actions(ui, g);
            modeCard(ui, g);
            statsCard(ui, g);
            ui.x = ox;
            ui.w = ow;
            ui.y = Math.max(ui.y, oy + side + ui.gap);
        }
        ui.space(12);
    }

    private void badge(Ui ui, float x, float y, String text, int bg, int fg) {
        float w = ui.textW(text, Ui.T_BODY, true) + 22;
        ui.fillRRect(x, y, w, 28, 14, bg);
        ui.textC(text, x + w / 2f, y + 14, Ui.T_BODY, true, fg);
    }

    private void counters(Ui ui, TrapCore g) {
        float x = ui.x, y = ui.y;
        String a = g.movesText(), b = g.linesText();
        float wa = ui.textW(a, Ui.T_BODY, true) + 22;
        badge(ui, x, y, a, Theme.ST_TEST_BG, Theme.ST_TEST_TX);
        badge(ui, x + wa + 8, y, b, Theme.ST_READY_BG, Theme.ST_READY_TX);
        ui.y += 28 + ui.gap;
    }

    // ------------------------------------------------------------------ поле

    private static int lineColor(int t) {
        return t == TrapCore.T_D ? 0xFFD97A45 : t == TrapCore.T_V ? 0xFF7FA3B8 : Theme.AMBER;
    }

    private void board(Ui ui, TrapCore g, float bx, float by, float side) {
        boardX = bx;
        boardY = by;
        boardSide = side;
        float pad = 12f, gap = 6f, cs = (side - 2 * pad - gap * (N - 1)) / N;
        ui.fillRRect(bx, by, side, side, 14f, Theme.PANEL);
        ui.strokeRRect(bx + 0.5f, by + 0.5f, side - 1f, side - 1f, 14f, 1f, Theme.LINE);
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                int i = r * N + c;
                float cx = bx + pad + c * (cs + gap), cy = by + pad + r * (cs + gap);
                if (ui.enabled && ui.hitTap(cx, cy, cs, cs)) {
                    ui.consumeTap();
                    g.click(r, c);
                    core.invalidate();
                }
                tile(ui, g, i, cx, cy, cs);
                ui.record("trap" + i, cx, cy, cs, cs);
            }
        }
    }

    private void tile(Ui ui, TrapCore g, int i, float x, float y, float s) {
        boolean open = g.opened[i];
        float rr = Math.max(6f, s * 0.14f);
        if (!open) {
            ui.fillRRect(x, y, s, s, rr, Theme.PANEL2);
            ui.strokeRRect(x + 1f, y + 1f, s - 2f, s - 2f, rr, 2f, Theme.LINE);
            // «плитка»: две полоски
            ui.line(x + s * 0.2f, y + s * 0.7f, x + s * 0.8f, y + s * 0.7f, 2.5f, Theme.alpha(Theme.LINE_STRONG, 160));
            ui.line(x + s * 0.3f, y + s * 0.8f, x + s * 0.7f, y + s * 0.8f, 2.5f, Theme.alpha(Theme.LINE_STRONG, 160));
            ui.fillCircle(x + s / 2f, y + s * 0.42f, s * 0.2f, Theme.alpha(Theme.AMBER_LO, 70));
            ui.strokeCircle(x + s / 2f, y + s * 0.42f, s * 0.2f, 2f, Theme.alpha(Theme.AMBER, 150));
        } else {
            int edge = Theme.AMBER_LO;
            int line = -1;
            for (TrapCore.Line l : g.completed) {
                for (int cell : l.cells) {
                    if (cell == i) {
                        // приоритет как в CSS сайта: диагональ > вертикаль > горизонталь
                        if (line < 0 || l.type > line) line = l.type;
                    }
                }
            }
            if (line >= 0) edge = lineColor(line);
            ui.fillRRect(x, y, s, s, rr, Theme.PANEL3);
            if (line >= 0) ui.strokeRRect(x - 2f, y - 2f, s + 4f, s + 4f, rr + 2f, 3f, Theme.alpha(edge, 90));
            ui.strokeRRect(x + 1f, y + 1f, s - 2f, s - 2f, rr, 2.5f, edge);
            ui.fillCircle(x + s / 2f, y + s / 2f, s * 0.3f, Theme.AMBER);
            ui.strokeCircle(x + s / 2f, y + s / 2f, s * 0.3f, 2f, Theme.AMBER_EDGE);
            Icons.draw(ui, Icons.STAR, x + s / 2f, y + s / 2f, s * 0.36f, Theme.ON_AMBER);
        }
        if (g.hint == i && !g.gameOver) {
            int hc = TrapCore.CREATE.equals(g.mode) ? Theme.AMBER : 0xFFD9822B;
            ui.strokeRRect(x - 4f, y - 4f, s + 8f, s + 8f, rr + 4f, 5f, Theme.alpha(hc, 70));
            ui.strokeRRect(x - 3f, y - 3f, s + 6f, s + 6f, rr + 3f, 2f, hc);
        }
    }

    // ------------------------------------------------------------------ кнопки, режим, статистика

    private void actions(Ui ui, TrapCore g) {
        ui.row(1.2f, 1f, 1f);
        ui.cell(0);
        if (ui.btn(ui.x, ui.y, ui.w, 46, "Новая игра", 0, Ui.PRIMARY, true, false, Ui.T_BODY)) {
            g.reset();
            core.invalidate();
        }
        ui.cell(1);
        if (ui.btn(ui.x, ui.y, ui.w, 46, "Подсказка", 0, Ui.SECONDARY, !g.gameOver, false, Ui.T_BODY)) {
            g.provideHint();
            core.invalidate();
        }
        ui.cell(2);
        if (ui.btn(ui.x, ui.y, ui.w, 46, "Инструкция", 0, Ui.GHOST, true, false, Ui.T_BODY)) modal = M_INSTR;
        ui.y += 46;
        ui.rowEnd();
        ui.y += ui.gap;
    }

    private void kvLine(Ui ui, String key, String val) {
        float kw = ui.textW(key, Ui.T_BODY, true) + 6f;
        ui.text(key, ui.x, ui.y, Ui.T_BODY, true, Theme.ACCENT_TEXT);
        float ox = ui.x, ow = ui.w;
        ui.x += kw;
        ui.w -= kw;
        ui.label(val, Ui.T_BODY, false, Theme.INK2);
        ui.x = ox;
        ui.w = ow;
    }

    private void switchTo(TrapCore g, String mode) {
        if (g.moves > 0) {
            pendingMode = mode;
            modal = M_CONFIRM;
        } else {
            g.switchMode(mode);
            core.invalidate();
        }
    }

    private void modeCard(Ui ui, TrapCore g) {
        ui.cardBegin();
        ui.heading("Настройки");
        ui.label("Режим игры", Ui.T_SMALL, true, Theme.MUTED);
        boolean avoid = TrapCore.AVOID.equals(g.mode);
        float bw = (ui.w - ui.gap) / 2f;
        if (ui.btn(ui.x, ui.y, bw, 42, "Избегать", 0, Ui.CHIP, true, avoid, Ui.T_BODY)) switchTo(g, TrapCore.AVOID);
        if (ui.btn(ui.x + bw + ui.gap, ui.y, bw, 42, "Создать", 0, Ui.CHIP, true, !avoid, Ui.T_BODY)) switchTo(g, TrapCore.CREATE);
        ui.y += 42 + ui.gap;
        if (avoid) {
            kvLine(ui, "Цель:", "Не создать ни одной линии из 5 клеток.");
            kvLine(ui, "Подсказка:", "подсвечивает безопасные клетки.");
            kvLine(ui, "Проигрыш:", "при создании любой линии.");
        } else {
            kvLine(ui, "Цель:", "Собрать 5 линий по одной из 8 схем.");
            if (g.scheme != null) {
                kvLine(ui, "Схема:", g.scheme.name + " (" + String.format(java.util.Locale.ROOT, "%.1f", g.schemeProgress) + "%)");
            }
            kvLine(ui, "Подсказка:", "подсвечивает клетки для схемы.");
        }
        ui.cardEnd();
    }

    private void statsCard(Ui ui, TrapCore g) {
        ui.cardBegin();
        ui.heading("Статистика");
        Widgets.kv(ui, "Открыто", g.openedCells + "/25", Theme.INK);
        Widgets.kv(ui, "Линии", g.completedCount + "/5", Theme.INK);
        Widgets.kv(ui, "Готово", g.statusText(), g.gameOver ? Theme.ACCENT_TEXT : Theme.INK);
        ui.cardEnd();
    }
}
