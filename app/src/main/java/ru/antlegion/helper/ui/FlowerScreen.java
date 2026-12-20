package ru.antlegion.helper.ui;

import ru.antlegion.helper.core.FlowerCore;

/** Экран «Цветочная доска»: поле 7×5, комбинации, подбор расстановки по числу цветков, пресеты, экспорт/импорт. */
public final class FlowerScreen {
    private static final int M_NONE = 0, M_ALL = 1, M_PRESET = 2, M_INSTR = 3, M_EXPORT = 4;
    private static final int COLS = FlowerCore.COLS, ROWS = FlowerCore.ROWS;
    private static final String[] SOLDIER_IDS = {"scout", "fighter", "shooter"};

    private final AppCore core;
    private final Shell.Platform pf;
    private int modal = M_NONE;
    private boolean importTab;
    private String note = "";

    /** Для проверок на компьютере. */
    public float boardX, boardY, boardW, boardH;

    FlowerScreen(AppCore core, Shell.Platform pf) {
        this.core = core;
        this.pf = pf;
    }

    boolean modalOpen() {
        return modal != M_NONE;
    }

    void closeModal(Ui ui) {
        modal = M_NONE;
        note = "";
        ui.blur();
    }

    private static final String[] INSTRUCTION = {
        "# Как использовать оптимизатор",
        "1. Выберите тип солдата (Разведчик / Боец / Стрелок).",
        "2. Настройте количество цветков каждого цвета.",
        "3. Нажмите «Найти» — алгоритм подберёт лучшую расстановку (без ИИ, перебор).",
        "4. Нажмите «Лучшая» — загрузится пресет для выбранного типа войск.",
        "5. Изучите найденные комбинации и бонусы.",
        "# Правила",
        "Комбинации — это горизонтальные и вертикальные линии из 3 или 4 цветков одинаковых цветов в определённом порядке. За каждую комбинацию даётся бонус (атака/защита/здоровье) и мощность. Комбинации ищутся в поле 7×5.",
        "# Цветы",
        "Белый (Б), Синий (С), Фиолетовый (Ф), Жёлтый (Ж), Красный (К).",
    };

    void frame(Ui ui) {
        FlowerCore f = core.flower.f;
        float areaH = ui.availH() - ui.y;
        ui.enabled = modal == M_NONE;
        ui.scrollBegin("flower", areaH);
        body(ui, f, areaH);
        ui.scrollEnd();
        ui.enabled = true;
        switch (modal) {
            case M_ALL: allModal(ui); break;
            case M_PRESET: presetModal(ui, f); break;
            case M_INSTR: {
                ui.modalBegin("Инструкция и оптимальные комбинации", 0);
                ui.doc(INSTRUCTION);
                ui.space(6);
                boolean ok = ui.button("Закрыть", Ui.PRIMARY);
                if (ui.modalEnd() || ok) closeModal(ui);
                break;
            }
            case M_EXPORT: exportModal(ui, f); break;
            default: break;
        }
    }

    // ------------------------------------------------------------------ страница

    private void body(Ui ui, FlowerCore f, float areaH) {
        float ox = ui.x, ow = ui.w, oy = ui.y;
        boolean wide = ow >= 560f && ow > areaH * 1.5f;
        toolbar(ui);
        if (!wide) {
            boardCard(ui, f, ow);
            combosCard(ui, f);
            settingsCard(ui, f);
            actionsCard(ui, f);
        } else {
            float lw = ow * 0.52f, rw = ow - lw - 14, top = ui.y;
            ui.w = lw;
            boardCard(ui, f, lw);
            combosCard(ui, f);
            float endL = ui.y;
            ui.x = ox + lw + 14;
            ui.w = rw;
            ui.y = top;
            settingsCard(ui, f);
            actionsCard(ui, f);
            ui.x = ox;
            ui.w = ow;
            ui.y = Math.max(endL, ui.y);
        }
        ui.space(12);
    }

    private void toolbar(Ui ui) {
        float bw = (ui.w - 2 * ui.gap) / 3f;
        if (ui.btn(ui.x, ui.y, bw, 38, "Экспорт / Импорт", 0, Ui.SECONDARY, true, false, Ui.T_SMALL + 1)) {
            modal = M_EXPORT;
            importTab = false;
            note = "";
        }
        if (ui.btn(ui.x + bw + ui.gap, ui.y, bw, 38, "Оптимальные", 0, Ui.SECONDARY, true, false, Ui.T_SMALL + 1)) modal = M_PRESET;
        if (ui.btn(ui.x + 2 * (bw + ui.gap), ui.y, bw, 38, "Инструкция", 0, Ui.SECONDARY, true, false, Ui.T_SMALL + 1)) modal = M_INSTR;
        ui.y += 38 + ui.gap;
    }

    // ------------------------------------------------------------------ цветок

    /** Шестиугольный цветок с буквой, как flowerSvg на сайте. */
    static void flower(Ui ui, int color, float x, float y, float s) {
        float u = s / 100f;
        float[] pts = {50, 4, 92, 27, 92, 73, 50, 96, 8, 73, 8, 27};
        float[] poly = new float[12];
        for (int i = 0; i < 6; i++) {
            poly[i * 2] = x + pts[i * 2] * u;
            poly[i * 2 + 1] = y + pts[i * 2 + 1] * u;
        }
        boolean white = color == 0;
        ui.polygon(poly, FlowerCore.COLOR_RGB[color]);
        float[] line = new float[14];
        System.arraycopy(poly, 0, line, 0, 12);
        line[12] = poly[0];
        line[13] = poly[1];
        ui.polyline(line, Math.max(1f, 4f * u), white ? 0xFF999999 : 0xFF000000);
        ui.fillCircle(x + 50 * u, y + 50 * u, 20 * u, 0x40000000);
        ui.textC(FlowerCore.COLOR_LETTERS[color], x + 50 * u, y + 51 * u, Math.max(8f, 26f * u), true, white ? 0xFF333333 : 0xFFFFFFFF);
    }

    // ------------------------------------------------------------------ поле

    private void boardCard(Ui ui, FlowerCore f, float colW) {
        ui.cardBegin();
        // заголовок и счётчики
        float hy = ui.y;
        ui.textMid("Игровое поле", ui.x, hy + 14, Ui.T_BIG, true, Theme.INK);
        String cnt = f.placed() + "/35";
        float cw = ui.textW(cnt, Ui.T_SMALL + 1, true) + 18;
        ui.fillRRect(ui.x + ui.w - cw, hy + 2, cw, 24, 12, Theme.ST_TEST_BG);
        ui.textC(cnt, ui.x + ui.w - cw / 2f, hy + 14, Ui.T_SMALL + 1, true, Theme.ST_TEST_TX);
        ui.y += 30;
        String pw = "+" + FlowerCore.fmt(f.totalPower());
        ui.text("Мощь:", ui.x, ui.y, Ui.T_BODY, false, Theme.MUTED);
        ui.text(pw, ui.x + ui.textW("Мощь:", Ui.T_BODY, false) + 6, ui.y, Ui.T_BODY, true, Theme.ACCENT_TEXT);
        ui.y += 24;
        // сетка 7×5
        float g = 5f, cs = Math.min((ui.w - g * (COLS - 1)) / COLS, 56f);
        float gw = cs * COLS + g * (COLS - 1), gx = ui.x + (ui.w - gw) / 2f, gy = ui.y;
        boardX = gx;
        boardY = gy;
        boardW = gw;
        boardH = cs * ROWS + g * (ROWS - 1);
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                int i = r * COLS + c;
                float cx = gx + c * (cs + g), cy = gy + r * (cs + g);
                if (ui.enabled && ui.hitTap(cx, cy, cs, cs)) {
                    ui.consumeTap();
                    f.tapCell(i);
                    core.invalidate();
                }
                if (f.board[i] >= 0) {
                    flower(ui, f.board[i], cx, cy, cs);
                } else {
                    ui.fillRRect(cx, cy, cs, cs, 8f, Theme.PANEL2);
                    ui.strokeRRect(cx + 0.5f, cy + 0.5f, cs - 1f, cs - 1f, 8f, 1f, Theme.LINE);
                    ui.textC("+", cx + cs / 2f, cy + cs / 2f, 14f, false, Theme.MUTED);
                }
                ui.record("flower" + i, cx, cy, cs, cs);
            }
        }
        ui.y += boardH + ui.gap;
        ui.cardEnd();
    }

    private void combosCard(Ui ui, FlowerCore f) {
        ui.cardBegin();
        float hy = ui.y;
        ui.textMid("Найденные комбинации", ui.x, hy + 13, Ui.T_BIG, true, Theme.INK);
        String cnt = String.valueOf(f.used.size());
        float cw = Math.max(24f, ui.textW(cnt, Ui.T_SMALL + 1, true) + 18);
        ui.fillRRect(ui.x + ui.w - cw, hy + 2, cw, 24, 12, Theme.ST_READY_BG);
        ui.textC(cnt, ui.x + ui.w - cw / 2f, hy + 14, Ui.T_SMALL + 1, true, Theme.ST_READY_TX);
        ui.y += 32;
        if (f.used.isEmpty()) {
            ui.labelA("Комбинации не найдены", Ui.T_BODY, true, Theme.INK2, Ui.AL_CENTER);
            ui.labelA("Разместите цветки на доске или нажмите «Найти»", Ui.T_SMALL, false, Theme.MUTED, Ui.AL_CENTER);
        } else {
            for (int id : f.used) comboRow(ui, FlowerCore.comboById(id), false);
        }
        ui.cardEnd();
    }

    private void comboRow(Ui ui, FlowerCore.Combo c, boolean withFlowers) {
        String badge = "+" + c.power;
        float bw = ui.textW(badge, Ui.T_SMALL + 1, true) + 16;
        float fl = withFlowers ? c.colors.length * 22f + 6 : 0f;
        float tw = ui.w - 20 - bw - fl;
        float h1 = withFlowers ? 0 : ui.textHeight(c.name, tw, Ui.T_BODY - 1, true);
        float h2 = ui.textHeight(c.description, tw, Ui.T_SMALL, false);
        float h = Math.max(40f, 16 + h1 + h2);
        ui.fillRRect(ui.x, ui.y, ui.w, h, 10f, Theme.PANEL3);
        ui.strokeRRect(ui.x + 0.5f, ui.y + 0.5f, ui.w - 1f, h - 1f, 10f, 1f, Theme.LINE);
        float tx = ui.x + 10, ty = ui.y + 8;
        if (withFlowers) {
            for (int i = 0; i < c.colors.length; i++) flower(ui, c.colors[i], tx + i * 22f, ui.y + (h - 20) / 2f, 20f);
            tx += fl;
            ty = ui.y + (h - h2) / 2f;
        } else {
            for (String ln : ui.wrap(c.name, tw, Ui.T_BODY - 1, true)) {
                ui.text(ln, tx, ty, Ui.T_BODY - 1, true, Theme.INK);
                ty += Ui.lineH(Ui.T_BODY - 1);
            }
        }
        for (String ln : ui.wrap(c.description, tw, Ui.T_SMALL, false)) {
            ui.text(ln, tx, ty, Ui.T_SMALL, false, Theme.INK2);
            ty += Ui.lineH(Ui.T_SMALL);
        }
        float by = ui.y + h / 2f - 11;
        ui.fillRRect(ui.x + ui.w - bw - 8, by, bw, 22, 11, Theme.ST_READY_BG);
        ui.textC(badge, ui.x + ui.w - bw / 2f - 8, by + 11, Ui.T_SMALL + 1, true, Theme.ST_READY_TX);
        ui.y += h + 6;
    }

    // ------------------------------------------------------------------ настройки

    private void settingsCard(Ui ui, FlowerCore f) {
        ui.cardBegin();
        ui.heading("Настройки");
        int sel = Math.max(0, java.util.Arrays.asList(SOLDIER_IDS).indexOf(f.soldier()));
        int ns = ui.segmented(FlowerCore.SOLDIER_NAMES, sel);
        if (ns != sel) f.soldiers = new java.util.ArrayList<String>(java.util.Arrays.asList(SOLDIER_IDS[ns]));
        ui.space(4);
        for (int i = 0; i < 5; i++) colorRow(ui, f, i);
        ui.space(2);
        int ms = ui.segmented(new String[] {"Макс. бонусы", "Макс. мощь"}, "power".equals(f.mode) ? 1 : 0);
        f.mode = ms == 1 ? "power" : "combos";
        ui.cardEnd();
    }

    private void colorRow(Ui ui, FlowerCore f, int i) {
        float y = ui.y, h = 42f, x = ui.x, w = ui.w;
        flower(ui, i, x, y + (h - 26) / 2f, 26f);
        float nameW = Math.min(110f, w * 0.34f);
        ui.textMid(FlowerCore.COLOR_NAMES[i], x + 34, y + h / 2f, Ui.T_BODY, false, Theme.INK);
        float bs = 38f, fw = 54f;
        float rx = x + w - bs;
        if (ui.btn(rx, y + 2, bs, 38, null, Icons.PLUS, Ui.SECONDARY, true, false, Ui.T_BODY)) f.counts[i]++;
        ui.tagLast("plus" + i);
        rx -= fw + 4;
        float ox = ui.x, ow = ui.w;
        ui.x = rx;
        ui.w = fw;
        float y0 = ui.y;
        String v = ui.numField("fc" + i, String.valueOf(f.counts[i]), null, false, 2);
        ui.y = y0;
        ui.x = ox;
        ui.w = ow;
        f.counts[i] = AppCore.clamp(AppCore.parse(v.length() == 0 ? "0" : v, 0), 0, 99);
        rx -= bs + 4;
        if (ui.btn(rx, y + 2, bs, 38, null, Icons.MINUS, Ui.SECONDARY, f.counts[i] > 0, false, Ui.T_BODY)) f.counts[i] = Math.max(0, f.counts[i] - 1);
        ui.tagLast("minus" + i);
        ui.y = y + h + 4;
    }

    private void actionsCard(Ui ui, FlowerCore f) {
        ui.cardBegin();
        float bw = (ui.w - ui.gap) / 2f;
        float y = ui.y;
        if (ui.btn(ui.x, y, bw, 46, "Найти", 0, Ui.PRIMARY, true, false, Ui.T_BODY)) {
            f.buildFromCounts();
            core.invalidate();
        }
        if (ui.btn(ui.x + bw + ui.gap, y, bw, 46, "Лучшая", 0, Ui.SECONDARY, true, false, Ui.T_BODY)) {
            f.loadPreset(f.soldier() == null ? "scout" : f.soldier());
            core.invalidate();
        }
        y += 46 + ui.gap;
        if (ui.btn(ui.x, y, bw, 46, "Сбросить", 0, Ui.SECONDARY, true, false, Ui.T_BODY)) {
            f.reset();
            core.invalidate();
        }
        if (ui.btn(ui.x + bw + ui.gap, y, bw, 46, "Все комб.", 0, Ui.SECONDARY, true, false, Ui.T_BODY)) modal = M_ALL;
        ui.y = y + 46 + ui.gap;
        ui.cardEnd();
    }

    // ------------------------------------------------------------------ окна

    private void allModal(Ui ui) {
        ui.modalBegin("Все комбинации цветков", 0);
        for (FlowerCore.Combo c : FlowerCore.COMBOS) comboRow(ui, c, true);
        ui.space(4);
        boolean ok = ui.button("Закрыть", Ui.PRIMARY);
        if (ui.modalEnd() || ok) closeModal(ui);
    }

    private void presetModal(Ui ui, FlowerCore f) {
        ui.modalBegin("Оптимальные комбинации", 0);
        ui.hint("Эти комбинации гарантируют максимальное количество бонусов для каждого типа войск. Нажмите «Загрузить», чтобы применить к доске.");
        String[] ids = {"shooter", "scout", "fighter"};
        String[] names = {"Для стрелка (максимальная атака)", "Для разведчика (максимальная атака)", "Для бойца (максимальная атака)"};
        for (int k = 0; k < 3; k++) {
            ui.cardBegin();
            ui.label(names[k], Ui.T_BODY, true, Theme.INK);
            int[] p = FlowerCore.preset(ids[k]);
            float g = 3f, cs = Math.min((ui.w - g * (COLS - 1)) / COLS, 36f);
            float gw = cs * COLS + g * (COLS - 1), gx = ui.x + (ui.w - gw) / 2f;
            for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) flower(ui, p[r * COLS + c], gx + c * (cs + g), ui.y + r * (cs + g), cs);
            ui.y += ROWS * (cs + g) + 4;
            if (ui.button("Загрузить", Ui.PRIMARY)) {
                f.loadPreset(ids[k]);
                closeModal(ui);
            }
            ui.cardEnd();
        }
        boolean ok = ui.button("Закрыть", Ui.SECONDARY);
        if (ui.modalEnd() || ok) closeModal(ui);
    }

    private void exportModal(Ui ui, FlowerCore f) {
        ui.modalBegin("Экспорт / Импорт данных", 0);
        ui.row(1, 1);
        ui.cell(0);
        if (ui.btn(ui.x, ui.y, ui.w, 42, "Экспорт", 0, Ui.CHIP, true, !importTab, Ui.T_BODY)) importTab = false;
        ui.cell(1);
        if (ui.btn(ui.x, ui.y, ui.w, 42, "Импорт", 0, Ui.CHIP, true, importTab, Ui.T_BODY)) importTab = true;
        ui.y += 42;
        ui.rowEnd();
        ui.y += ui.gap;
        if (!importTab) {
            String json = f.exportJson();
            float th = ui.textHeight(json, ui.w - 20, Ui.T_SMALL + 1, false) + 20;
            ui.fillRRect(ui.x, ui.y, ui.w, th, 10f, Theme.PANEL3);
            ui.strokeRRect(ui.x + 0.5f, ui.y + 0.5f, ui.w - 1f, th - 1f, 10f, 1f, Theme.LINE);
            float ox = ui.x, ow = ui.w, oy = ui.y;
            ui.x += 10;
            ui.w -= 20;
            ui.y += 10;
            ui.label(json, Ui.T_SMALL + 1, false, Theme.INK);
            ui.x = ox;
            ui.w = ow;
            ui.y = oy + th + ui.gap;
            if (ui.button("Копировать", Ui.PRIMARY)) {
                pf.copyText(json);
                pf.toast("Скопировано");
            }
        } else {
            ui.body("Скопируйте экспортированную строку (например, из сайта или другого устройства) и нажмите «Вставить из буфера».");
            if (ui.button("Вставить из буфера и импортировать", Ui.PRIMARY)) {
                String t = pf.pasteText();
                if (t == null || t.trim().length() == 0) note = "Буфер обмена пуст или недоступен";
                else if (f.importJson(t.trim())) {
                    note = "Импорт выполнен";
                    pf.toast("Импорт выполнен");
                } else {
                    note = "Ошибка импорта";
                    pf.toast("Ошибка импорта");
                }
                core.invalidate();
            }
            if (note.length() > 0) ui.label(note, Ui.T_BODY, true, note.startsWith("Импорт") ? Theme.LEAF_INK : Theme.WARN_TX);
        }
        ui.space(4);
        boolean ok = ui.button("Закрыть", Ui.SECONDARY);
        if (ui.modalEnd() || ok) closeModal(ui);
    }
}
