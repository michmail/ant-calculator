package ru.antlegion.helper.ui;

import ru.antlegion.helper.core.CalcCore;

/** Составные элементы, которые нужны нескольким экранам. */
final class Widgets {
    private Widgets() {}

    /** Подобрать размер шрифта так, чтобы строка влезла в maxW. */
    static float fit(Ui ui, String s, float maxW, float size, boolean bold) {
        float sz = size;
        while (sz > 9f && ui.textW(s, sz, bold) > maxW) sz -= 0.5f;
        return sz;
    }

    /** Строка «подпись — значение»: подпись слева (с переносом), значение справа. */
    static void kv(Ui ui, String label, String value, int valueColor) {
        float vw = Math.min(ui.w * 0.55f, ui.textW(value, 15f, true) + 4);
        float lw = ui.w - vw - 10;
        java.util.List<String> lines = ui.wrap(label, lw, Ui.T_BODY, false);
        float lh = Ui.lineH(Ui.T_BODY);
        float h = Math.max(30f, lines.size() * lh + 8f);
        for (int i = 0; i < lines.size(); i++) ui.text(lines.get(i), ui.x, ui.y + (h - lines.size() * lh) / 2f + i * lh, Ui.T_BODY, false, Theme.INK2);
        float sz = fit(ui, value, ui.w * 0.6f, 15f, true);
        ui.textRight(value, ui.x + ui.w, ui.y + h / 2f, sz, true, valueColor);
        ui.fillRect(ui.x, ui.y + h - 0.5f, ui.w, 1f, Theme.alpha(Theme.LINE, 150));
        ui.y += h;
    }

    static void kvRows(Ui ui, java.util.List<CalcCore.Row> rows) {
        for (int i = 0; i < rows.size(); i++) {
            CalcCore.Row r = rows.get(i);
            kv(ui, r.label, r.value, Theme.tone(r.tone));
        }
        ui.y += ui.gap;
    }

    /** Плитка с крупным числом. */
    static void tile(Ui ui, String label, String value, int accent) {
        float h = 62f;
        ui.fillRRect(ui.x, ui.y, ui.w, h, 12f, Theme.PANEL2);
        ui.fillRRect(ui.x, ui.y + 10, 3f, h - 20, 1.5f, accent);
        ui.text(label, ui.x + 12, ui.y + 7, Ui.T_SMALL, false, Theme.MUTED);
        float sz = fit(ui, value, ui.w - 22, 20f, true);
        ui.textMid(value, ui.x + 12, ui.y + 42, sz, true, Theme.INK);
        ui.y += h + ui.gap;
    }

    /** Небольшой значок эффективности тира: ★ ✓ ! ×. */
    static void effSymbol(Ui ui, String sym, float cx, float cy, float size, int color) {
        if ("\u2605".equals(sym)) Icons.draw(ui, Icons.STAR, cx, cy, size, color);
        else if ("\u2713".equals(sym)) Icons.draw(ui, Icons.CHECK, cx, cy, size, color);
        else if ("!".equals(sym)) ui.textC("!", cx, cy, size + 2, true, color);
        else Icons.draw(ui, Icons.CLOSE, cx, cy, size * 0.8f, color);
    }

    static int effColor(int tier) {
        switch (CalcCore.effBadgeTone(tier)) {
            case CalcCore.TONE_ACCENT: return Theme.AMBER_LO;
            case CalcCore.TONE_GOOD: return Theme.LEAF_INK;
            case CalcCore.TONE_WARN: return Theme.WARN_TX;
            default: return Theme.dark ? 0xFFFF8A5C : Theme.CLAY;
        }
    }

    /** Сетка из 13 тиров со значками эффективности. Возвращает выбранный тир. */
    static int tierGrid(Ui ui, int sel) {
        float g = 6f;
        int cols = (int) Math.max(4, Math.min(7, Math.floor((ui.w + g) / (54f + g))));
        float cw = (ui.w - g * (cols - 1)) / cols, ch = 40f;
        int res = sel;
        for (int t = CalcCore.TIER_MIN; t <= CalcCore.TIER_MAX; t++) {
            int i = t - 1, r = i / cols, c = i % cols;
            float bx = ui.x + c * (cw + g), by = ui.y + r * (ch + g);
            boolean selected = t == sel;
            if (ui.btn(bx, by, cw, ch, CalcCore.tierLabel(t), 0, Ui.CHIP, true, selected, 14f)) res = t;
            effSymbol(ui, CalcCore.effSymbol(t), bx + cw - 9, by + 9, 9f, selected ? Theme.ON_AMBER : effColor(t));
        }
        int rows = (13 + cols - 1) / cols;
        ui.y += rows * (ch + g) - g + ui.gap;
        return res;
    }

    static int onColor(int bg) {
        int r = (bg >> 16) & 255, g = (bg >> 8) & 255, b = bg & 255;
        return (r * 299 + g * 587 + b * 114) / 1000 > 150 ? 0xFF1B1206 : 0xFFFFFFFF;
    }

    /** Подтверждение: окно с вопросом и двумя кнопками. Возвращает 1 — да, -1 — нет/закрыть, 0 — пока открыто. */
    static int confirm(Ui ui, String title, String message, String yes, String no) {
        int res = 0;
        ui.modalBegin(title, 230f);
        ui.body(message);
        ui.space(8);
        ui.row(1, 1);
        ui.cell(0);
        if (ui.button(no, Ui.SECONDARY)) res = -1;
        ui.cell(1);
        if (ui.button(yes, Ui.DANGER)) res = 1;
        ui.rowEnd();
        if (ui.modalEnd() && res == 0) res = -1;
        return res;
    }
}
