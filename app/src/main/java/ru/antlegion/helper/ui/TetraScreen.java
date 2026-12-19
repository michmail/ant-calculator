package ru.antlegion.helper.ui;

import java.util.ArrayList;
import java.util.List;

import ru.antlegion.helper.core.TetraCore;
import ru.antlegion.helper.core.TetraTexts;

/** Экран «Мудрость муравьёв: тетрамино». */
public final class TetraScreen {
    private static final int M_NONE = 0, M_PIECES = 1, M_SETTINGS = 2, M_HELP = 3, M_CONFIRM = 4;

    private final AppCore core;
    private int modal = M_NONE;
    private final List<String> selection = new ArrayList<String>();
    private boolean selFull;

    /** Для проверок: где нарисовано поле на последнем кадре. */
    public float boardX, boardY, boardSide;

    TetraScreen(AppCore core) {
        this.core = core;
    }

    boolean modalOpen() {
        return modal != M_NONE;
    }

    void closeModal() {
        modal = M_NONE;
    }

    static int slotColor(int slot) {
        return slot == 0 ? Theme.AMBER : slot == 1 ? Theme.LEAF_HI : 0xFF3B9AE0;
    }

    private static int cellColor(int v) {
        switch (v) {
            case 1: return Theme.dark ? 0xFF8C5E2E : 0xFFA8723A;
            case 2: return slotColor(0);
            case 3: return slotColor(1);
            case 4: return slotColor(2);
            default: return 0;
        }
    }

    void frame(Ui ui) {
        TetraModel t = core.tetra;
        float h = ui.availH() - ui.y;
        ui.enabled = modal == M_NONE;
        ui.scrollBegin("tetra", h);
        boolean wide = ui.w > h * 1.15f && ui.w >= 420;
        if (wide) wideLayout(ui, t, h);
        else narrowLayout(ui, t, h);
        ui.scrollEnd();
        ui.enabled = true;
        modals(ui, t);
    }

    // ------------------------------------------------------------------ раскладки

    private void narrowLayout(Ui ui, TetraModel t, float h) {
        scoreRow(ui, t);
        // поле подгоняем под высоту окна, чтобы колода и кнопки помещались без прокрутки (но не мельче 180)
        float fit = Math.max(180f, h - 32f - 300f);
        float side = Math.min(Math.min(ui.w, 440f), fit) * t.zoom / 100f;
        float bx = ui.x + (ui.w - side) / 2f;
        drawBoard(ui, t, bx, ui.y, side);
        ui.y += side + ui.gap + 2;
        controls(ui, t, false);
    }

    private void wideLayout(Ui ui, TetraModel t, float h) {
        float side = Math.min(h - 8f, ui.w * 0.52f) * t.zoom / 100f;
        float ox = ui.x, ow = ui.w, oy = ui.y;
        drawBoard(ui, t, ox, oy, side);
        ui.x = ox + side + 14;
        ui.w = ow - side - 14;
        scoreRow(ui, t);
        controls(ui, t, true);
        float bottom = ui.y;
        ui.x = ox;
        ui.w = ow;
        ui.y = Math.max(bottom, oy + side + 4);
    }

    private void scoreRow(Ui ui, TetraModel t) {
        float y0 = ui.y;
        ui.textMid(TetraTexts.SCORE_LABEL + ": ", ui.x, y0 + 14, Ui.T_BODY, false, Theme.MUTED);
        float lw = ui.textW(TetraTexts.SCORE_LABEL + ": ", Ui.T_BODY, false);
        ui.textMid(String.valueOf(t.score), ui.x + lw, y0 + 14, 20f, true, Theme.ACCENT_TEXT);
        ui.textRight(t.counterText(), ui.x + ui.w, y0 + 14, Ui.T_BODY, true, Theme.INK2);
        ui.y += 32;
    }

    private void controls(Ui ui, TetraModel t, boolean wide) {
        // статус
        float st0 = ui.y;
        ui.label(t.statusMsg, Ui.T_SMALL + 0.5f, false, Theme.INK2);
        float minH = 2 * Ui.lineH(Ui.T_SMALL + 0.5f) + 4;
        if (ui.y - st0 < minH) ui.y = st0 + minH;
        ui.space(2);
        // колода
        deck(ui, t, wide ? 66f : 104f);
        // кнопки
        boolean running = t.status == TetraModel.RUNNING;
        String playLabel = running ? "Пауза" : (t.status == TetraModel.PAUSED ? "Продолжить" : "Старт");
        ui.row(3, 1.1f);
        ui.cell(0);
        if (ui.button(playLabel, running ? Icons.PAUSE : Icons.PLAY, Ui.PRIMARY, 48)) {
            if (t.playPause()) openPieces(t);
        }
        ui.cell(1);
        boolean rep = ui.btn(ui.x, ui.y, ui.w, 48, null, Icons.REPEAT, Ui.SECONDARY, t.canRepeat() && !t.active(), false, 14f);
        ui.y += 48 + ui.gap;
        if (rep) t.repeat();
        ui.rowEnd();
        ui.row(1, 1, 1);
        ui.cell(0);
        if (ui.button(TetraTexts.NEW_GAME, 0, Ui.SECONDARY, 42)) {
            if (t.isDirty()) modal = M_CONFIRM;
            else t.newGame();
        }
        ui.cell(1);
        if (ui.button(TetraTexts.SETTINGS, 0, Ui.SECONDARY, 42)) modal = M_SETTINGS;
        ui.cell(2);
        if (ui.button(TetraTexts.HELP, 0, Ui.SECONDARY, 42)) modal = M_HELP;
        ui.rowEnd();
    }

    private void openPieces(TetraModel t) {
        selection.clear();
        for (String d : t.deck) if (d != null) selection.add(d);
        selFull = false;
        modal = M_PIECES;
    }

    // ------------------------------------------------------------------ поле

    private void drawBoard(Ui ui, TetraModel t, float bx, float by, float side) {
        boardX = bx;
        boardY = by;
        boardSide = side;
        float pad = 4f, cs = (side - pad * 2) / 9f;
        ui.fillRRect(bx, by, side, side, 12f, Theme.PANEL3);
        ui.strokeRRect(bx + 0.5f, by + 0.5f, side - 1, side - 1, 12f, 1.5f, Theme.LINE_STRONG);
        for (int i = 0; i < 81; i++) {
            int r = i / 9, c = i % 9;
            float cx = bx + pad + c * cs, cy = by + pad + r * cs;
            int box = ((r / 3) + (c / 3)) % 2;
            int base = box == 0 ? Theme.PANEL2 : Theme.PANEL;
            ui.fillRRect(cx + 0.75f, cy + 0.75f, cs - 1.5f, cs - 1.5f, 3f, base);
            int v = t.board[i];
            if (v != 0) {
                int col = cellColor(v);
                ui.fillRRect(cx + 1.2f, cy + 1.2f, cs - 2.4f, cs - 2.4f, 3.5f, col);
                ui.fillRRect(cx + 1.2f, cy + 1.2f, cs - 2.4f, (cs - 2.4f) * 0.45f, 3.5f, Theme.alpha(0xFFFFFFFF, 46));
            }
            if (t.hintCell[i]) {
                int col = slotColor(t.hintSlot);
                ui.fillRRect(cx + 0.75f, cy + 0.75f, cs - 1.5f, cs - 1.5f, 3.5f, Theme.alpha(col, 170));
                ui.strokeRRect(cx + 1.2f, cy + 1.2f, cs - 2.4f, cs - 2.4f, 3.5f, 2f, 0xFFFFFFFF);
                if (i == t.hintFirst) ui.textC(String.valueOf(t.hintSlot + 1), cx + cs / 2f, cy + cs / 2f, Math.max(10f, cs * 0.5f), true, Widgets.onColor(col));
            }
            if (t.clearingCell[i]) ui.fillRRect(cx + 0.75f, cy + 0.75f, cs - 1.5f, cs - 1.5f, 3.5f, Theme.alpha(0xFFFFFFFF, 170));
            if (ui.hitTap(cx, cy, cs, cs)) {
                ui.consumeTap();
                t.toggleCell(i);
            }
        }
        // толстые линии между квадратами 3×3
        for (int k = 1; k < 3; k++) {
            float p = pad + k * 3 * cs;
            ui.fillRect(bx + p - 0.75f, by + pad, 1.5f, cs * 9, Theme.alpha(Theme.LINE_STRONG, 200));
            ui.fillRect(bx + pad, by + p - 0.75f, cs * 9, 1.5f, Theme.alpha(Theme.LINE_STRONG, 200));
        }
    }

    // ------------------------------------------------------------------ колода

    static void drawPiece(Ui ui, TetraCore.Piece p, float x, float y, float box, int grid, int color) {
        float cs = box / grid;
        float oy = (grid - p.h) / 2f, ox = (grid - p.w) / 2f;
        for (int[] rc : p.cells) {
            float cx = x + (rc[1] + ox) * cs, cy = y + (rc[0] + oy) * cs;
            ui.fillRRect(cx + 0.8f, cy + 0.8f, cs - 1.6f, cs - 1.6f, Math.max(1.5f, cs * 0.18f), color);
        }
    }

    private void deck(Ui ui, TetraModel t, float maxSlot) {
        float g = 8f;
        float sw = Math.min(maxSlot, (ui.w - 2 * g) / 3f);
        float total = sw * 3 + 2 * g;
        float x0 = ui.x + (ui.w - total) / 2f;
        for (int k = 0; k < 3; k++) {
            float sx = x0 + k * (sw + g), sy = ui.y;
            boolean active = t.hintSlot == k;
            boolean locked = t.active();
            boolean clicked = ui.btn(sx, sy, sw, sw, null, 0, Ui.SECONDARY, !locked || active, false, 14f);
            ui.tagLast("slot" + (k + 1));
            if (active) ui.strokeRRect(sx + 1, sy + 1, sw - 2, sw - 2, 12f, 3f, slotColor(k));
            TetraCore.Piece p = t.deck[k] == null ? null : TetraCore.pieceById(t.deck[k]);
            if (p != null) drawPiece(ui, p, sx + 12, sy + 12, sw - 24, 5, slotColor(k));
            else ui.textC("+", sx + sw / 2f, sy + sw / 2f, 26f, false, Theme.MUTED);
            ui.fillCircle(sx + 11, sy + 11, 8f, Theme.alpha(slotColor(k), 230));
            ui.textC(String.valueOf(k + 1), sx + 11, sy + 11, 10.5f, true, Widgets.onColor(slotColor(k)));
            if (clicked && !locked) openPieces(t);
        }
        ui.y += sw + ui.gap;
    }

    // ------------------------------------------------------------------ окна

    private void modals(Ui ui, TetraModel t) {
        switch (modal) {
            case M_PIECES: pieces(ui, t); break;
            case M_SETTINGS: settings(ui, t); break;
            case M_HELP: {
                ui.modalBegin(TetraTexts.INSTRUCTION_TITLE, 0);
                String[] d = TetraTexts.INSTRUCTION.clone();
                for (int i = 0; i < d.length; i++) d[i] = Txt.clean(d[i]);
                ui.doc(d);
                ui.space(6);
                boolean ok = ui.button(TetraTexts.INSTRUCTION_OK, Ui.PRIMARY);
                if (ui.modalEnd() || ok) modal = M_NONE;
                break;
            }
            case M_CONFIRM: {
                int r = Widgets.confirm(ui, TetraTexts.NEW_GAME, TetraTexts.CONFIRM_NEW_GAME, TetraTexts.CONFIRM_YES, TetraTexts.CONFIRM_NO);
                if (r == 1) {
                    t.newGame();
                    modal = M_NONE;
                } else if (r == -1) modal = M_NONE;
                break;
            }
            default: break;
        }
    }

    private void pieces(Ui ui, TetraModel t) {
        ui.modalBegin(TetraPiecesTitle(), 0);
        ui.label(TetraTexts.PIECES_TRAY_LABEL + "  " + TetraTexts.piecesCounter(selection.size()), Ui.T_BODY, true,
            selFull ? Theme.tone(3) : Theme.INK2);
        // лоток
        float g = 8f, cw = Math.min(84f, (ui.w - 2 * g) / 3f);
        int remove = -1;
        for (int k = 0; k < 3; k++) {
            float sx = ui.x + k * (cw + g), sy = ui.y;
            if (k < selection.size()) {
                TetraCore.Piece p = TetraCore.pieceById(selection.get(k));
                boolean rm = ui.btn(sx, sy, cw, cw * 0.8f, null, 0, Ui.SECONDARY, true, false, 14f);
                ui.tagLast("tray" + k);
                if (rm) remove = k;
                drawPiece(ui, p, sx + 10, sy + 6, cw * 0.8f - 12, 4, slotColor(k));
                ui.textC("\u00D7", sx + cw - 11, sy + 11, 15f, true, Theme.MUTED);
            } else {
                ui.strokeRRect(sx + 0.5f, sy + 0.5f, cw - 1, cw * 0.8f - 1, 12f, 1.5f, Theme.LINE);
                ui.textC(String.valueOf(k + 1), sx + cw / 2f, sy + cw * 0.4f, 16f, false, Theme.MUTED);
            }
        }
        if (remove >= 0 && remove < selection.size()) {
            selection.remove(remove);
            selFull = false;
        }
        ui.y += cw * 0.8f + ui.gap + 4;
        // сетка фигур
        int cols = t.columns;
        float gg = 6f, pw = (ui.w - gg * (cols - 1)) / cols;
        float ph = pw;
        int idx = 0;
        for (TetraCore.Piece p : TetraCore.PIECES) {
            int r = idx / cols, c = idx % cols;
            float px = ui.x + c * (pw + gg), py = ui.y + r * (ph + gg);
            int n = 0;
            for (String s : selection) if (s.equals(p.id)) n++;
            boolean pick = ui.btn(px, py, pw, ph, null, 0, Ui.CHIP, true, n > 0, 13f);
            ui.tagLast("piece:" + p.id);
            if (pick) {
                if (selection.size() >= 3) selFull = true;
                else {
                    selection.add(p.id);
                    selFull = false;
                }
            }
            drawPiece(ui, p, px + pw * 0.15f, py + ph * 0.15f, pw * 0.7f, 4, n > 0 ? Theme.ON_AMBER : Theme.INK2);
            if (n > 0) ui.textC(n > 1 ? "\u00D7" + n : "\u2022", px + pw - 10, py + 10, 11f, true, Theme.ON_AMBER);
            idx++;
        }
        int rows = (TetraCore.PIECES.length + cols - 1) / cols;
        ui.y += rows * (ph + gg) + 4;
        boolean place = ui.buttonOn(TetraTexts.PIECES_PLACE, Ui.PRIMARY, !selection.isEmpty());
        boolean done = ui.button(TetraTexts.CLOSE, Ui.SECONDARY);
        boolean closeReq = ui.modalEnd();
        if (place || done || closeReq) {
            boolean changed = t.applyDeck(selection);
            modal = M_NONE;
            if (place) t.start();
            else if (changed) t.deckSetMessage();
            else core.invalidate();
        }
    }

    private static String TetraPiecesTitle() {
        return TetraTexts.PIECES_TITLE;
    }

    private void settings(Ui ui, TetraModel t) {
        ui.modalBegin(TetraTexts.SETTINGS_TITLE, 0);
        ui.label(TetraTexts.SET_SECTION_GAME, Ui.T_BODY, true, Theme.ACCENT_TEXT);
        boolean ap = ui.toggle(TetraTexts.SET_AUTOPAUSE, t.autoPause);
        ui.hint(TetraTexts.SET_AUTOPAUSE_HINT);
        ui.space(6);
        ui.label(TetraTexts.SET_SECTION_SPEED + ": " + TetraTexts.speedLabel(t.speed), Ui.T_BODY, true, Theme.INK);
        int sp = Math.round(ui.slider("tspeed", t.speed, 1, 10, 1));
        ui.row(1, 1);
        ui.cell(0);
        ui.hint(TetraTexts.SET_SPEED_SLOW);
        ui.cell(1);
        ui.labelA(TetraTexts.SET_SPEED_FAST, Ui.T_SMALL, false, Theme.MUTED, Ui.AL_RIGHT);
        ui.rowEnd();
        ui.space(6);
        ui.label(TetraTexts.SET_SECTION_VIEW, Ui.T_BODY, true, Theme.ACCENT_TEXT);
        ui.hint(TetraTexts.SET_COLUMNS);
        int ci = 2;
        for (int i = 0; i < TetraTexts.COLUMN_VALUES.length; i++) if (TetraTexts.COLUMN_VALUES[i] == t.columns) ci = i;
        ci = ui.segmented(TetraTexts.COLUMN_LABELS, ci);
        ui.label("Размер поля: " + TetraTexts.zoomLabel(t.zoom), Ui.T_BODY, true, Theme.INK);
        int zm = Math.round(ui.slider("tzoom", t.zoom, TetraTexts.ZOOM_MIN, 100, TetraTexts.ZOOM_STEP));
        ui.space(6);
        boolean help = ui.button(TetraTexts.SET_HELP_BTN, Icons.HELP, Ui.SECONDARY, 44);
        boolean close = ui.button(TetraTexts.CLOSE, Ui.PRIMARY);
        boolean closeReq = ui.modalEnd();
        boolean ch = ap != t.autoPause || sp != t.speed || TetraTexts.COLUMN_VALUES[ci] != t.columns || zm != t.zoom;
        t.autoPause = ap;
        t.speed = sp;
        t.columns = TetraTexts.COLUMN_VALUES[ci];
        t.zoom = zm;
        if (ch) t.saveSettings();
        if (help) modal = M_HELP;
        else if (close || closeReq) modal = M_NONE;
    }
}
