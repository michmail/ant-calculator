package ru.antlegion.helper.ui;

import ru.antlegion.helper.core.TetraCore;

/**
 * Экран «Тетрамино» — как страница сайта: поле 9×9 (рисуется пальцем), три фигуры в колоде (выбор из 61 или рисование),
 * кнопки «Новая игра», «Повтор» и «Расставить», настройки (автопауза, скорость, колонок в окне выбора, масштаб).
 */
public final class TetraScreen {
    private static final int M_NONE = 0, M_PICK = 1, M_SET = 2;
    private static final int N = TetraCore.SIZE, D = TetraModel.D;

    private final AppCore core;
    private int modal = M_NONE;

    /** Для проверок на компьютере: где сейчас нарисованы поле и слоты. */
    public float boardX, boardY, boardSide;
    public final float[][] slotRect = new float[3][4];

    TetraScreen(AppCore core) {
        this.core = core;
    }

    boolean modalOpen() {
        return modal != M_NONE;
    }

    void closeModal() {
        if (modal == M_PICK) core.tetra.closePick();
        modal = M_NONE;
    }

    void frame(Ui ui) {
        TetraModel m = core.tetra;
        float areaH = ui.availH() - ui.y;
        ui.enabled = modal == M_NONE;
        ui.scrollBegin("tetra", areaH);
        body(ui, m, areaH);
        ui.scrollEnd();
        ui.enabled = true;
        if (modal == M_PICK) pickModal(ui, m);
        else if (modal == M_SET) settingsModal(ui, m);
    }

    // ------------------------------------------------------------------ страница

    private void body(Ui ui, TetraModel m, float areaH) {
        float ox = ui.x, ow = ui.w, oy = ui.y, gap = ui.gap;
        boolean wide = ow >= 470f && ow > areaH * 1.3f;
        if (!wide) {
            topBar(ui, m);
            float slot = Math.min((ow - 2 * gap) / 3f, 92f);
            float fixed = 40 + gap + 36 + gap + slot + gap + 22 + 46 + gap + 30;
            float side = Math.min(ow, 460f);
            float fit = areaH - fixed;
            side = Math.max(Math.min(side, fit), Math.min(side, 230f));
            side = side * m.zoom / 100f;
            board(ui, m, ox + (ow - side) / 2f, ui.y, side);
            ui.y += side + gap + 2;
            modeBar(ui, m);
            deck(ui, m, slot);
            actions(ui, m);
        } else {
            float side = Math.max(160f, Math.min(areaH - 8f, ow * 0.5f)) * m.zoom / 100f;
            board(ui, m, ox, oy, side);
            ui.x = ox + side + 14;
            ui.w = ow - side - 14;
            topBar(ui, m);
            modeBar(ui, m);
            float slot = Math.min((ui.w - 2 * gap) / 3f, 92f);
            deck(ui, m, slot);
            actions(ui, m);
            ui.x = ox;
            ui.w = ow;
            ui.y = Math.max(ui.y, oy + side + gap);
        }
        ui.space(12);
    }

    private void topBar(Ui ui, TetraModel m) {
        float y = ui.y, x = ui.x, w = ui.w, bs = 36f;
        // очки
        String sc = String.valueOf(m.score);
        float bw = 30f + ui.textW(sc, Ui.T_BIG, true);
        ui.fillRRect(x, y + 6, bw, 28, 14, Theme.ST_READY_BG);
        Icons.draw(ui, Icons.STAR, x + 16, y + 20, 13f, Theme.ST_READY_TX);
        ui.textMid(sc, x + 28, y + 20, Ui.T_BIG, true, Theme.ST_READY_TX);
        // масштаб и настройки
        float rx = x + w - bs;
        if (ui.btn(rx, y + 2, bs, bs, null, Icons.GEAR, Ui.SECONDARY, true, false, Ui.T_BODY)) modal = M_SET;
        ui.tagLast("Настройки");
        rx -= bs + 4;
        if (ui.btn(rx, y + 2, bs, bs, null, Icons.PLUS, Ui.SECONDARY, m.zoom < 100, false, Ui.T_BODY)) m.zoom = Math.min(100, m.zoom + 10);
        ui.tagLast("Увеличить");
        rx -= 44f;
        ui.textC(m.zoom + "%", rx + 22, y + 20, Ui.T_SMALL + 1, true, Theme.INK2);
        rx -= bs + 4;
        if (ui.btn(rx, y + 2, bs, bs, null, Icons.MINUS, Ui.SECONDARY, m.zoom > 50, false, Ui.T_BODY)) m.zoom = Math.max(50, m.zoom - 10);
        ui.tagLast("Уменьшить");
        ui.y += 40f + ui.gap;
    }

    // ------------------------------------------------------------------ поле 9×9

    private static int cellAt(float px, float py, float x0, float y0, float size, int n) {
        int c = (int) Math.floor((px - x0) / (size / n)), r = (int) Math.floor((py - y0) / (size / n));
        if (c < 0 || c >= n || r < 0 || r >= n) return -1;
        return r * n + c;
    }

    private void board(Ui ui, TetraModel m, float bx, float by, float side) {
        boardX = bx;
        boardY = by;
        boardSide = side;
        float pad = 5f, inner = side - 2 * pad, p = inner / N, gx = bx + pad, gy = by + pad;
        // рисование пальцем: нажали на пустую — закрашиваем, на заполненную — стираем (пока алгоритм не работает)
        if (!m.running) {
            if (ui.captureDown("tboard", bx, by, side, side)) {
                int i = cellAt(ui.downPointX(), ui.downPointY(), gx, gy, inner, N);
                m.paintValue = i >= 0 && m.board[i] != 0 ? 0 : 1;
            }
            if (ui.isCaptured("tboard")) {
                int i = cellAt(ui.pointerX(), ui.pointerY(), gx, gy, inner, N);
                if (i >= 0) m.paintBoardCell(i, m.paintValue);
            }
        }
        ui.fillRRect(bx, by, side, side, 12f, Theme.PANEL3);
        ui.strokeRRect(bx + 0.5f, by + 0.5f, side - 1f, side - 1f, 12f, 1f, Theme.LINE_STRONG);
        float ins = Math.max(1f, p * 0.045f), rr = Math.max(2f, p * 0.14f);
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                float cx = gx + c * p + ins, cy = gy + r * p + ins, cs = p - 2 * ins;
                if (m.board[r * N + c] != 0) {
                    ui.fillRRectV(cx, cy, cs, cs, rr, Theme.AMBER_HI, Theme.AMBER_LO);
                    ui.strokeRRect(cx + 0.5f, cy + 0.5f, cs - 1f, cs - 1f, rr, 1f, Theme.AMBER_EDGE);
                } else {
                    ui.fillRRect(cx, cy, cs, cs, rr, Theme.PANEL2);
                }
            }
        }
        // границы блоков 3×3
        for (int k = 1; k < N / TetraCore.BOX; k++) {
            float lx = gx + k * TetraCore.BOX * p, ly = gy + k * TetraCore.BOX * p;
            ui.line(lx, gy, lx, gy + inner, 2f, Theme.LINE_STRONG);
            ui.line(gx, ly, gx + inner, ly, 2f, Theme.LINE_STRONG);
        }
        ui.record("tetra-board", bx, by, side, side);
    }

    // ------------------------------------------------------------------ колода

    private void modeBar(Ui ui, TetraModel m) {
        int n = m.drawMode ? 3 : 2;
        float bw = (ui.w - ui.gap * (n - 1)) / n, y = ui.y, x = ui.x;
        if (ui.btn(x, y, bw, 36, "Выбор фигур", 0, Ui.CHIP, true, !m.drawMode, Ui.T_BODY)) m.drawMode = false;
        if (ui.btn(x + bw + ui.gap, y, bw, 36, "Рисование", 0, Ui.CHIP, true, m.drawMode, Ui.T_BODY)) m.drawMode = true;
        if (m.drawMode && ui.btn(x + 2 * (bw + ui.gap), y, bw, 36, "Стереть", 0, Ui.CHIP, true, false, Ui.T_BODY)) {
            m.clearAllDrawn();
        }
        ui.y += 36 + ui.gap;
    }

    private void deck(Ui ui, TetraModel m, float slot) {
        float total = slot * 3 + ui.gap * 2, x0 = ui.x + (ui.w - total) / 2f, y = ui.y;
        float pad = Math.max(5f, slot * 0.08f), inner = slot - 2 * pad, cs = inner / D;
        for (int i = 0; i < 3; i++) {
            float sx = x0 + i * (slot + ui.gap);
            slotRect[i][0] = sx;
            slotRect[i][1] = y;
            slotRect[i][2] = slot;
            slotRect[i][3] = slot;
            String id = "tslot" + i;
            if (m.drawMode) {
                if (ui.captureDown(id, sx, y, slot, slot)) {
                    int c = cellAt(ui.downPointX(), ui.downPointY(), sx + pad, y + pad, inner, D);
                    m.drawSlot = i;
                    m.drawValue = c >= 0 && m.drawn[i][c] ? 0 : 1;
                    if (c >= 0) m.applyDrawCell(i, c, m.drawValue);
                } else if (ui.isCaptured(id) && m.drawSlot == i) {
                    int c = cellAt(ui.pointerX(), ui.pointerY(), sx + pad, y + pad, inner, D);
                    if (c >= 0) m.applyDrawCell(i, c, m.drawValue);
                }
            } else if (ui.enabled && ui.hitTap(sx, y, slot, slot)) {
                ui.consumeTap();
                m.openPick(i);
                modal = M_PICK;
            }
            boolean[] cells = m.slotCells(i);
            ui.fillRRect(sx, y, slot, slot, 12f, Theme.PANEL2);
            ui.strokeRRect(sx + 0.5f, y + 0.5f, slot - 1f, slot - 1f, 12f, m.drawMode ? 2f : 1f, m.drawMode ? Theme.AMBER_EDGE : Theme.LINE_STRONG);
            boolean any = false;
            for (boolean b : cells) any |= b;
            for (int r = 0; r < D; r++) {
                for (int c = 0; c < D; c++) {
                    float cx = sx + pad + c * cs + 1f, cy = y + pad + r * cs + 1f;
                    if (cells[r * D + c]) {
                        ui.fillRRectV(cx, cy, cs - 2f, cs - 2f, 3f, Theme.AMBER_HI, Theme.AMBER_LO);
                    } else if (m.drawMode) {
                        ui.fillRRect(cx, cy, cs - 2f, cs - 2f, 3f, Theme.PANEL3);
                    }
                }
            }
            if (!any && !m.drawMode) {
                Icons.draw(ui, Icons.PLUS, sx + slot / 2f, y + slot / 2f, slot * 0.3f, Theme.MUTED);
            }
            ui.record("tetra-slot" + i, sx, y, slot, slot);
        }
        ui.y += slot + ui.gap + 2;
    }

    private void actions(Ui ui, TetraModel m) {
        String cnt = "Ход: " + m.moves + " / " + m.totalMoves;
        ui.labelA(cnt, Ui.T_BODY, true, Theme.INK, Ui.AL_CENTER);
        ui.row(1.3f, 1f, 1.25f);
        ui.cell(0);
        if (ui.btn(ui.x, ui.y, ui.w, 46, "Новая игра", Icons.NEW, Ui.SECONDARY, true, false, Ui.T_BODY)) m.clearAndNew();
        ui.cell(1);
        if (ui.btn(ui.x, ui.y, ui.w, 46, "Повтор", Icons.REPEAT, Ui.SECONDARY, m.hasUndo(), false, Ui.T_BODY)) m.undo();
        ui.cell(2);
        String pl = !m.running ? "Расставить" : (m.paused ? "Дальше" : "Пауза");
        if (ui.btn(ui.x, ui.y, ui.w, 46, pl, m.playing() ? Icons.PAUSE : Icons.PLAY, Ui.PRIMARY, true, false, Ui.T_BODY)) m.togglePause();
        ui.y += 46;
        ui.rowEnd();
        ui.y += ui.gap;
        ui.hint("Закрашивайте поле пальцем (повторное касание стирает). Фигуры выберите из списка или нарисуйте — до "
            + TetraCore.MAX_DRAW + " клеток. «Расставить» ищет лучшие места.");
    }

    // ------------------------------------------------------------------ окна

    private void pickModal(Ui ui, TetraModel m) {
        ui.modalBegin("Фигуры", 0);
        int n = m.picked.size();
        ui.row(1f, 1.4f);
        ui.cell(0);
        boolean close = ui.button("Закрыть", Ui.SECONDARY);
        ui.cell(1);
        boolean place = ui.buttonOn(n > 0 ? "Разместить " + n + "/3" : "Разместить", Ui.PRIMARY, n > 0);
        ui.rowEnd();
        int cols = m.cols;
        float g = 6f, cw = (ui.w - g * (cols - 1)) / cols;
        int total = TetraCore.SHAPES.length, rows = (total + cols - 1) / cols;
        for (int i = 0; i < total; i++) {
            int r = i / cols, c = i % cols;
            float bx = ui.x + c * (cw + g), by = ui.y + r * (cw + g);
            boolean sel = m.picked.contains(i);
            if (ui.btn(bx, by, cw, cw, null, 0, Ui.CHIP, true, sel, Ui.T_BODY)) m.togglePick(i);
            ui.tagLast("shape" + i);
            miniShape(ui, TetraCore.SHAPES[i], bx, by, cw, sel ? Theme.ON_AMBER : Theme.AMBER_LO);
        }
        ui.y += rows * (cw + g);
        ui.space(6);
        if (ui.modalEnd() || close) closeModal();
        if (place) {
            m.confirmPick();
            modal = M_NONE;
        }
    }

    /** Фигура в сетке 5×5 по центру кнопки. */
    private static void miniShape(Ui ui, int[][] shape, float bx, float by, float size, int color) {
        float pad = Math.max(4f, size * 0.12f), cs = (size - 2 * pad) / D;
        int[][] nn = TetraCore.normalize(shape);
        int offR = (D - TetraCore.height(nn)) / 2, offC = (D - TetraCore.width(nn)) / 2;
        for (int[] p : nn) {
            ui.fillRRect(bx + pad + (p[1] + offC) * cs + 0.8f, by + pad + (p[0] + offR) * cs + 0.8f, cs - 1.6f, cs - 1.6f, 2f, color);
        }
    }

    private void settingsModal(Ui ui, TetraModel m) {
        ui.modalBegin("Настройки", 0);
        m.autoPause = ui.toggle("Автопауза", m.autoPause);
        ui.hint("После каждого хода алгоритм ждёт: нажмите «Дальше», чтобы сделать следующий.");
        ui.space(4);
        ui.label("Скорость: " + m.speed, Ui.T_BODY, false, Theme.INK2);
        m.speed = Math.round(ui.slider("tspeed", m.speed, 1, 10, 1));
        ui.space(4);
        ui.label("Колонок в окне выбора фигур", Ui.T_BODY, false, Theme.INK2);
        int sel = m.cols == 3 ? 0 : m.cols == 4 ? 1 : 2;
        sel = ui.segmented(new String[] {"3 — крупно", "4 — средне", "6 — компактно"}, sel);
        m.cols = sel == 0 ? 3 : sel == 1 ? 4 : 6;
        ui.space(6);
        boolean close = ui.button("Закрыть", Ui.PRIMARY);
        if (ui.modalEnd() || close) closeModal();
    }
}
