package ru.antlegion.helper.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Лёгкий «немедленный» интерфейс: экран на каждом кадре заново описывает себя вызовами label/button/numField...
 * Ui сам раскладывает элементы по вертикали, ловит касания и прокрутку и рисует через Gfx.
 *
 * Каждый кадр выполняется дважды в разных режимах: после касания — «тихий» проход (drawing=false: считаются
 * только раскладка и нажатия), затем обычный проход с рисованием. Оба прохода проходят один и тот же код экрана,
 * поэтому прямоугольники кнопок для нажатия и для рисования всегда совпадают.
 *
 * Без android.* — работает и на компьютере (проверка экранов картинками).
 */
public final class Ui {
    public interface Screen {
        void frame(Ui ui);
    }

    public static final int PRIMARY = 0, SECONDARY = 1, GHOST = 2, DANGER = 3, CHIP = 4;
    public static final float T_SMALL = 12f, T_BODY = 14f, T_BIG = 16f, T_TITLE = 20f;
    public static final int AL_LEFT = 0, AL_CENTER = 1, AL_RIGHT = 2;

    private static final float SLOP = 8f;
    private static final float KEY_H = 40f, KEY_GAP = 6f, KEY_PAD = 8f;

    // ------------------------------------------------------------------ записанные команды рисования

    private static final int OP_CLIP = 1, OP_UNCLIP = 2, OP_RECT = 3, OP_RRECT = 4, OP_RRECTV = 5, OP_SRRECT = 6,
        OP_CIRCLE = 7, OP_SCIRCLE = 8, OP_LINE = 9, OP_POLY = 10, OP_POLYLINE = 11, OP_TEXT = 12, OP_APP_ICON = 13;

    private static final class Op {
        int t;
        float a, b, c, d, e, f;
        int c1, c2;
        String s;
        boolean bold;
        float[] pts;
    }

    private static final class Scroll {
        float off, contentH, vx, vy, vw, vh, vel;
        boolean inModal;
    }

    private static final class CardFrame {
        float x0, y0, w0;
        int slot, slot2, fill, stroke;
    }

    public static final class Hit {
        public final String label;
        public final float x, y, w, h;

        Hit(String label, float x, float y, float w, float h) {
            this.label = label;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }

    // ------------------------------------------------------------------ состояние кадра

    private Gfx g;
    public float W, H;
    private boolean drawing;
    public boolean enabled = true;
    /** Текущая область раскладки и курсор по вертикали. */
    public float x, y, w;
    public float gap = 8f, pad = 12f;

    private final ArrayList<Op> ops = new ArrayList<Op>();
    private final ArrayList<float[]> clipStack = new ArrayList<float[]>();
    private float[] clip = new float[4];
    private final ArrayList<CardFrame> cards = new ArrayList<CardFrame>();
    private final ArrayList<Scroll> scrollStack = new ArrayList<Scroll>();
    private final ArrayList<float[]> scrollSaved = new ArrayList<float[]>();
    private ArrayList<Scroll> frameScrolls = new ArrayList<Scroll>();
    private ArrayList<Scroll> lastScrolls = new ArrayList<Scroll>();
    private final Map<String, Scroll> scrolls = new HashMap<String, Scroll>();
    private int modalDepth;
    private boolean lastHadModal;
    private boolean sawModal;

    // ввод
    private boolean down, moved, tap;
    private float downX, downY, curX, curY, tapX, tapY;
    private long lastMoveT;
    private Scroll scrollTarget;
    private String captured;
    private long flingT;
    private Scroll flingScroll;

    // фокус числового поля и клавиатура
    private String focusId, ensureId;
    private String editBuf = "";
    private boolean fresh, focusSeen, focusDecimal;
    private int focusMax = 12;

    private float dragX, dragY, dragW, dragH;

    /** Нужен ли ещё один кадр (например, после прокрутки к полю). */
    public boolean needRedraw;
    /** Для тестов: записывать список нажимаемых элементов. */
    public boolean recordHits;
    public final ArrayList<Hit> hits = new ArrayList<Hit>();

    private final Map<String, List<String>> wrapCache = new HashMap<String, List<String>>();

    // ------------------------------------------------------------------ кадр

    public void runFrame(Screen s, Gfx gfx, float width, float height, boolean draw) {
        begin(gfx, width, height, draw);
        s.frame(this);
        end();
    }

    public void flushTo(Gfx out) {
        for (int i = 0; i < ops.size(); i++) {
            Op o = ops.get(i);
            if (o == null) continue;
            switch (o.t) {
                case OP_CLIP: out.save(); out.clipRect(o.a, o.b, o.c, o.d); break;
                case OP_UNCLIP: out.restore(); break;
                case OP_RECT: out.fillRect(o.a, o.b, o.c, o.d, o.c1); break;
                case OP_RRECT: out.fillRoundRect(o.a, o.b, o.c, o.d, o.e, o.c1); break;
                case OP_RRECTV: out.fillRoundRectV(o.a, o.b, o.c, o.d, o.e, o.c1, o.c2); break;
                case OP_SRRECT: out.strokeRoundRect(o.a, o.b, o.c, o.d, o.e, o.f, o.c1); break;
                case OP_CIRCLE: out.fillCircle(o.a, o.b, o.c, o.c1); break;
                case OP_SCIRCLE: out.strokeCircle(o.a, o.b, o.c, o.d, o.c1); break;
                case OP_LINE: out.line(o.a, o.b, o.c, o.d, o.e, o.c1); break;
                case OP_POLY: out.polygon(o.pts, o.c1); break;
                case OP_POLYLINE: out.polyline(o.pts, o.a, o.c1); break;
                case OP_TEXT: out.text(o.s, o.a, o.b, o.c, o.bold, o.c1); break;
                case OP_APP_ICON: out.appIcon(o.a, o.b, o.c); break;
                default: break;
            }
        }
    }

    private void begin(Gfx gfx, float width, float height, boolean draw) {
        g = gfx;
        W = width;
        H = height;
        drawing = draw;
        enabled = true;
        x = 0;
        y = 0;
        w = width;
        ops.clear();
        clipStack.clear();
        cards.clear();
        scrollStack.clear();
        scrollSaved.clear();
        frameScrolls = new ArrayList<Scroll>();
        clip = new float[] {0, 0, width, height};
        modalDepth = 0;
        sawModal = false;
        focusSeen = false;
        dragW = 0;
        dragH = 0;
        hits.clear();
    }

    private void end() {
        if (focusId != null && !focusSeen) focusId = null;
        if (focusId != null) keypad();
        lastScrolls = frameScrolls;
        lastHadModal = sawModal;
        if (!drawing) tap = false;
    }

    // ------------------------------------------------------------------ примитивы рисования

    private Op op(int t) {
        Op o = new Op();
        o.t = t;
        return o;
    }

    private void emit(Op o) {
        if (drawing) ops.add(o);
    }

    private int reserve() {
        if (!drawing) return -1;
        ops.add(null);
        return ops.size() - 1;
    }

    private void put(int slot, Op o) {
        if (slot >= 0) ops.set(slot, o);
    }

    private Op rectOp(float rx, float ry, float rw, float rh, int c) {
        Op o = op(OP_RECT);
        o.a = rx; o.b = ry; o.c = rw; o.d = rh; o.c1 = c;
        return o;
    }

    private Op rrectOp(float rx, float ry, float rw, float rh, float r, int c) {
        Op o = op(OP_RRECT);
        o.a = rx; o.b = ry; o.c = rw; o.d = rh; o.e = r; o.c1 = c;
        return o;
    }

    private Op srrectOp(float rx, float ry, float rw, float rh, float r, float sw, int c) {
        Op o = op(OP_SRRECT);
        o.a = rx; o.b = ry; o.c = rw; o.d = rh; o.e = r; o.f = sw; o.c1 = c;
        return o;
    }

    public void appIcon(float rx, float ry, float size) {
        Op o = op(OP_APP_ICON);
        o.a = rx; o.b = ry; o.c = size;
        emit(o);
    }

    public void fillRect(float rx, float ry, float rw, float rh, int c) {
        emit(rectOp(rx, ry, rw, rh, c));
    }

    public void fillRRect(float rx, float ry, float rw, float rh, float r, int c) {
        emit(rrectOp(rx, ry, rw, rh, r, c));
    }

    public void fillRRectV(float rx, float ry, float rw, float rh, float r, int top, int bot) {
        Op o = op(OP_RRECTV);
        o.a = rx; o.b = ry; o.c = rw; o.d = rh; o.e = r; o.c1 = top; o.c2 = bot;
        emit(o);
    }

    public void strokeRRect(float rx, float ry, float rw, float rh, float r, float sw, int c) {
        emit(srrectOp(rx, ry, rw, rh, r, sw, c));
    }

    public void fillCircle(float cx, float cy, float r, int c) {
        Op o = op(OP_CIRCLE);
        o.a = cx; o.b = cy; o.c = r; o.c1 = c;
        emit(o);
    }

    public void strokeCircle(float cx, float cy, float r, float sw, int c) {
        Op o = op(OP_SCIRCLE);
        o.a = cx; o.b = cy; o.c = r; o.d = sw; o.c1 = c;
        emit(o);
    }

    public void line(float x1, float y1, float x2, float y2, float sw, int c) {
        Op o = op(OP_LINE);
        o.a = x1; o.b = y1; o.c = x2; o.d = y2; o.e = sw; o.c1 = c;
        emit(o);
    }

    public void polygon(float[] xy, int c) {
        Op o = op(OP_POLY);
        o.pts = xy; o.c1 = c;
        emit(o);
    }

    public void polyline(float[] xy, float sw, int c) {
        Op o = op(OP_POLYLINE);
        o.pts = xy; o.a = sw; o.c1 = c;
        emit(o);
    }

    /** Текст: left — левый край, top — верх строки (строка высотой lineH(size)). */
    public void text(String s, float left, float top, float size, boolean bold, int c) {
        if (s == null || s.length() == 0) return;
        Op o = op(OP_TEXT);
        o.s = s; o.a = left; o.b = top + (lineH(size) - (g.ascent(size) + g.descent(size))) / 2f + g.ascent(size);
        o.c = size; o.bold = bold; o.c1 = c;
        emit(o);
    }

    /** Текст по центру точки (cx, cy). */
    public void textC(String s, float cx, float cy, float size, boolean bold, int c) {
        if (s == null || s.length() == 0) return;
        float tw = g.textWidth(s, size, bold);
        textMid(s, cx - tw / 2f, cy, size, bold, c);
    }

    /** Текст, выровненный по левому краю, по вертикали — вокруг cy. */
    public void textMid(String s, float left, float cy, float size, boolean bold, int c) {
        if (s == null || s.length() == 0) return;
        Op o = op(OP_TEXT);
        o.s = s; o.a = left; o.b = cy + (g.ascent(size) - g.descent(size)) / 2f;
        o.c = size; o.bold = bold; o.c1 = c;
        emit(o);
    }

    public void textRight(String s, float right, float cy, float size, boolean bold, int c) {
        if (s == null || s.length() == 0) return;
        textMid(s, right - g.textWidth(s, size, bold), cy, size, bold, c);
    }

    public float textW(String s, float size, boolean bold) {
        return g.textWidth(s, size, bold);
    }

    public static float lineH(float size) {
        return size * 1.32f;
    }

    // ------------------------------------------------------------------ области отсечения и касания

    public void pushClip(float cx, float cy, float cw, float ch) {
        clipStack.add(clip);
        float x1 = Math.max(clip[0], cx), y1 = Math.max(clip[1], cy);
        float x2 = Math.min(clip[0] + clip[2], cx + cw), y2 = Math.min(clip[1] + clip[3], cy + ch);
        clip = new float[] {x1, y1, Math.max(0, x2 - x1), Math.max(0, y2 - y1)};
        Op o = op(OP_CLIP);
        o.a = cx; o.b = cy; o.c = cw; o.d = ch;
        emit(o);
    }

    public void popClip() {
        clip = clipStack.remove(clipStack.size() - 1);
        emit(op(OP_UNCLIP));
    }

    private static boolean inside(float px, float py, float rx, float ry, float rw, float rh) {
        return px >= rx && px < rx + rw && py >= ry && py < ry + rh;
    }

    private boolean inClip(float px, float py) {
        return inside(px, py, clip[0], clip[1], clip[2], clip[3]);
    }

    public boolean hitTap(float rx, float ry, float rw, float rh) {
        return enabled && tap && inside(tapX, tapY, rx, ry, rw, rh) && inClip(tapX, tapY);
    }

    public boolean hitDown(float rx, float ry, float rw, float rh) {
        return enabled && down && !moved && inside(downX, downY, rx, ry, rw, rh) && inClip(downX, downY)
            && inside(curX, curY, rx, ry, rw, rh);
    }

    /** Касание обработано — другие элементы его уже не получат. */
    public void consumeTap() {
        tap = false;
    }

    /** Для проверок: переименовать последний записанный элемент (у кнопок-карточек нет собственной подписи). */
    public void tagLast(String label) {
        if (recordHits && !hits.isEmpty()) {
            Hit h = hits.get(hits.size() - 1);
            hits.set(hits.size() - 1, new Hit(label, h.x, h.y, h.w, h.h));
        }
    }

    void record(String label, float rx, float ry, float rw, float rh) {
        if (recordHits && enabled && inClip(rx + rw / 2, ry + rh / 2)) hits.add(new Hit(label, rx, ry, rw, rh));
    }

    // ------------------------------------------------------------------ ввод (вызывает вид)

    public void pointerDown(float px, float py, long t) {
        down = true;
        moved = false;
        tap = false;
        downX = curX = px;
        downY = curY = py;
        lastMoveT = t;
        captured = null;
        flingScroll = null;
        scrollTarget = findScroll(px, py);
        if (scrollTarget != null) scrollTarget.vel = 0;
    }

    public void pointerMove(float px, float py, long t) {
        if (!down) return;
        float dy = py - curY;
        curX = px;
        curY = py;
        if (!moved && (Math.abs(px - downX) > SLOP || Math.abs(py - downY) > SLOP)) moved = true;
        if (moved && captured == null && scrollTarget != null) {
            scrollTarget.off -= dy;
            clampScroll(scrollTarget);
            long dt = Math.max(1, t - lastMoveT);
            scrollTarget.vel = 0.7f * scrollTarget.vel + 0.3f * (-dy / dt);
        }
        lastMoveT = t;
    }

    public void pointerUp(float px, float py, long t) {
        if (!down) return;
        curX = px;
        curY = py;
        if (!moved && captured == null) {
            tap = true;
            tapX = px;
            tapY = py;
        }
        down = false;
        if (moved && captured == null && scrollTarget != null && Math.abs(scrollTarget.vel) > 0.25f
            && t - lastMoveT < 80) {
            flingScroll = scrollTarget;
            flingT = t;
        } else if (scrollTarget != null) {
            scrollTarget.vel = 0;
        }
        captured = null;
    }

    /** Касание прервано системой: ничего не нажимать. */
    public void pointerCancel() {
        down = false;
        tap = false;
        captured = null;
        flingScroll = null;
    }

    /** Нужен ли проход раскладки на каждое движение пальца (только если что-то захвачено, например ползунок). */
    public boolean capturing() {
        return captured != null;
    }

    /** Продолжить инерционную прокрутку; true — нужен ещё кадр. */
    public boolean stepFling(long now) {
        Scroll s = flingScroll;
        if (s == null) return false;
        long dt = Math.min(48, Math.max(1, now - flingT));
        flingT = now;
        s.off += s.vel * dt;
        s.vel *= (float) Math.exp(-dt / 320f);
        float before = s.off;
        clampScroll(s);
        if (before != s.off) s.vel = 0;
        if (Math.abs(s.vel) < 0.02f) {
            flingScroll = null;
            s.vel = 0;
            return false;
        }
        return true;
    }

    public boolean isDown() {
        return down;
    }

    /**
     * Захватить касание для рисования пальцем (поле игры): true только в первом проходе после нажатия, если палец
     * опустился внутри прямоугольника. Дальше элемент опрашивает isCaptured/pointerX/pointerY на каждом проходе.
     */
    public boolean captureDown(String id, float rx, float ry, float rw, float rh) {
        if (enabled && down && !moved && captured == null && inside(downX, downY, rx, ry, rw, rh) && inClip(downX, downY)) {
            captured = id;
            return true;
        }
        return false;
    }

    public boolean isCaptured(String id) {
        return enabled && down && id.equals(captured);
    }

    public float pointerX() {
        return curX;
    }

    public float pointerY() {
        return curY;
    }

    public float downPointX() {
        return downX;
    }

    public float downPointY() {
        return downY;
    }

    private Scroll findScroll(float px, float py) {
        for (int i = lastScrolls.size() - 1; i >= 0; i--) {
            Scroll s = lastScrolls.get(i);
            if (lastHadModal && !s.inModal) continue;
            if (inside(px, py, s.vx, s.vy, s.vw, s.vh)) return s;
        }
        return null;
    }

    private void clampScroll(Scroll s) {
        float max = Math.max(0, s.contentH - s.vh);
        if (s.off > max) s.off = max;
        if (s.off < 0) s.off = 0;
    }

    public void setDragZone(float zx, float zy, float zw, float zh) {
        dragX = zx;
        dragY = zy;
        dragW = zw;
        dragH = zh;
    }

    public boolean inDragZone(float px, float py) {
        return dragW > 0 && inside(px, py, dragX, dragY, dragW, dragH);
    }

    // ------------------------------------------------------------------ раскладка

    public void space(float h) {
        y += h;
    }

    public void hr() {
        fillRect(x, y, w, 1f, Theme.LINE);
        y += 1f + gap;
    }

    /** Разбить строку на ячейки с весами. Возвращает {x0,w0,x1,w1,...}; дальше cell(i) и rowEnd(). */
    private final ArrayList<float[]> rowStack = new ArrayList<float[]>();

    public void row(float... weights) {
        float sum = 0;
        for (float k : weights) sum += k;
        float avail = w - gap * (weights.length - 1);
        float[] st = new float[3 + weights.length * 2];
        st[0] = x;
        st[1] = w;
        st[2] = y; // верх ряда
        float cx = x;
        for (int i = 0; i < weights.length; i++) {
            float cw = avail * weights[i] / sum;
            st[3 + i * 2] = cx;
            st[4 + i * 2] = cw;
            cx += cw + gap;
        }
        rowStack.add(st);
        rowMax.add(y);
    }

    private final ArrayList<Float> rowMax = new ArrayList<Float>();

    public void cell(int i) {
        float[] st = rowStack.get(rowStack.size() - 1);
        int k = rowMax.size() - 1;
        if (y > rowMax.get(k)) rowMax.set(k, y);
        x = st[3 + i * 2];
        w = st[4 + i * 2];
        y = st[2];
    }

    public void rowEnd() {
        float[] st = rowStack.remove(rowStack.size() - 1);
        int k = rowMax.size() - 1;
        float m = Math.max(rowMax.remove(k), y);
        x = st[0];
        w = st[1];
        y = m;
    }

    // ------------------------------------------------------------------ текст

    public List<String> wrap(String s, float width, float size, boolean bold) {
        String key = size + (bold ? "b" : "n") + "|" + (int) width + "|" + s;
        List<String> c = wrapCache.get(key);
        if (c != null) return c;
        if (wrapCache.size() > 600) wrapCache.clear();
        List<String> out = new ArrayList<String>();
        String[] paras = s.split("\n", -1);
        for (String para : paras) {
            String[] words = para.split(" ", -1);
            String cur = "";
            for (int i = 0; i < words.length; i++) {
                String word = words[i];
                String test = cur.length() == 0 ? word : cur + " " + word;
                if (g.textWidth(test, size, bold) <= width || cur.length() == 0 && word.length() == 0) {
                    cur = test;
                    continue;
                }
                if (cur.length() > 0) out.add(cur);
                cur = word;
                while (g.textWidth(cur, size, bold) > width && cur.length() > 1) {
                    int n = cur.length() - 1;
                    while (n > 1 && g.textWidth(cur.substring(0, n), size, bold) > width) n--;
                    out.add(cur.substring(0, n));
                    cur = cur.substring(n);
                }
            }
            out.add(cur);
        }
        wrapCache.put(key, out);
        return out;
    }

    public float textHeight(String s, float width, float size, boolean bold) {
        return wrap(s, width, size, bold).size() * lineH(size);
    }

    /** Абзац с переносом по ширине текущей области. Возвращает высоту. */
    public float label(String s, float size, boolean bold, int color) {
        return labelA(s, size, bold, color, AL_LEFT);
    }

    public float labelA(String s, float size, boolean bold, int color, int align) {
        if (s == null) return 0;
        List<String> lines = wrap(s, w, size, bold);
        float lh = lineH(size);
        for (int i = 0; i < lines.size(); i++) {
            String ln = lines.get(i);
            float lx = x;
            if (align != AL_LEFT) {
                float tw = g.textWidth(ln, size, bold);
                lx = align == AL_CENTER ? x + (w - tw) / 2f : x + w - tw;
            }
            if (y + lh >= clip[1] && y <= clip[1] + clip[3]) text(ln, lx, y, size, bold, color);
            y += lh;
        }
        y += 4f;
        return lines.size() * lh;
    }

    public void body(String s) {
        label(s, T_BODY, false, Theme.INK2);
    }

    public void hint(String s) {
        label(s, T_SMALL, false, Theme.MUTED);
    }

    public void heading(String s) {
        label(s, T_BIG, true, Theme.INK);
    }

    /**
     * Текстовый документ: "# " — заголовок, "- " — пункт списка, остальное — абзац.
     */
    public void doc(String[] paras) {
        for (String p0 : paras) {
            String p = p0.replace("**", "");
            if (p.startsWith("# ")) {
                space(6);
                label(p.substring(2), T_BIG, true, Theme.ACCENT_TEXT);
            } else if (p.startsWith("\u2605 ") || p.startsWith("\u2713 ") || p.startsWith("! ") || p.startsWith("\u00D7 ")) {
                float ox = x, ow = w;
                char c0 = p.charAt(0);
                int col = c0 == '\u2605' ? Theme.AMBER_LO : c0 == '\u2713' ? Theme.LEAF_INK : c0 == '!' ? Theme.WARN_TX : (Theme.dark ? 0xFFFF8A5C : Theme.CLAY);
                float cy0 = y + lineH(T_BODY) / 2f;
                if (c0 == '\u2605') Icons.draw(this, Icons.STAR, x + 8, cy0, 14f, col);
                else if (c0 == '\u2713') Icons.draw(this, Icons.CHECK, x + 8, cy0, 14f, col);
                else if (c0 == '!') textC("!", x + 8, cy0, 15f, true, col);
                else Icons.draw(this, Icons.CLOSE, x + 8, cy0, 12f, col);
                x += 22;
                w -= 22;
                label(p.substring(2), T_BODY, false, Theme.INK2);
                x = ox;
                w = ow;
            } else if (p.startsWith("- ") || p.startsWith("\u2022 ")) {
                float ox = x, ow = w;
                text("\u2022", x, y, T_BODY, false, Theme.ACCENT_TEXT);
                x += 14;
                w -= 14;
                label(p.substring(2), T_BODY, false, Theme.INK2);
                x = ox;
                w = ow;
            } else {
                label(p, T_BODY, false, Theme.INK2);
            }
            y += 2;
        }
    }

    // ------------------------------------------------------------------ карточки

    public void cardBegin() {
        cardBegin(Theme.PANEL, Theme.LINE);
    }

    public void cardBegin(int fill, int stroke) {
        CardFrame c = new CardFrame();
        c.x0 = x;
        c.y0 = y;
        c.w0 = w;
        c.fill = fill;
        c.stroke = stroke;
        c.slot = reserve();
        c.slot2 = reserve();
        cards.add(c);
        x += pad;
        w -= 2 * pad;
        y += pad;
    }

    public void cardEnd() {
        CardFrame c = cards.remove(cards.size() - 1);
        y = y - gap + pad;
        if (drawing && c.slot >= 0) {
            float h = y - c.y0;
            put(c.slot, rrectOp(c.x0, c.y0, c.w0, h, 14f, c.fill));
            put(c.slot2, srrectOp(c.x0 + 0.5f, c.y0 + 0.5f, c.w0 - 1f, h - 1f, 14f, 1f, c.stroke));
        }
        x = c.x0;
        w = c.w0;
        y += gap;
    }

    // ------------------------------------------------------------------ кнопки

    public boolean btn(float bx, float by, float bw, float bh, String label, int icon, int style, boolean on,
                       boolean selected, float size) {
        boolean live = enabled && on;
        boolean pressed = live && hitDown(bx, by, bw, bh);
        boolean clicked = live && hitTap(bx, by, bw, bh);
        if (drawing) {
            if (by + bh >= clip[1] && by <= clip[1] + clip[3]) drawBtn(bx, by, bw, bh, label, icon, style, on, selected, pressed, size);
        }
        if (clicked) tap = false;
        record(label == null ? "icon" + icon : label, bx, by, bw, bh);
        return clicked;
    }

    private void drawBtn(float bx, float by, float bw, float bh, String label, int icon, int style, boolean on,
                         boolean selected, boolean pressed, float size) {
        int fill1, fill2 = 0, stroke = 0, tcol;
        float r = Math.min(12f, bh / 2f);
        boolean sel = selected && style != PRIMARY;
        if (sel || style == CHIP && selected) {
            fill1 = Theme.AMBER_HI;
            fill2 = Theme.AMBER_LO;
            stroke = Theme.AMBER_EDGE;
            tcol = Theme.ON_AMBER;
        } else if (style == PRIMARY) {
            fill1 = Theme.AMBER_HI;
            fill2 = Theme.AMBER_LO;
            stroke = Theme.AMBER_EDGE;
            tcol = Theme.ON_AMBER;
        } else if (style == DANGER) {
            fill1 = Theme.CLAY;
            stroke = Theme.mix(Theme.CLAY, 0xFF000000, 0.3f);
            tcol = 0xFFFFFFFF;
        } else if (style == GHOST) {
            fill1 = 0;
            tcol = Theme.ACCENT_TEXT;
        } else if (style == CHIP) {
            fill1 = Theme.PANEL2;
            stroke = Theme.LINE;
            tcol = Theme.INK;
        } else {
            fill1 = Theme.PANEL2;
            stroke = Theme.LINE_STRONG;
            tcol = Theme.INK;
        }
        if (pressed) {
            if (fill1 != 0) {
                fill1 = Theme.mix(fill1, 0xFF000000, 0.16f);
                if (fill2 != 0) fill2 = Theme.mix(fill2, 0xFF000000, 0.16f);
            } else {
                fill1 = Theme.PANEL2;
            }
        }
        if (!on) {
            tcol = Theme.alpha(tcol, 110);
            if (fill1 != 0) fill1 = Theme.alpha(fill1, 120);
            if (fill2 != 0) fill2 = Theme.alpha(fill2, 120);
            if (stroke != 0) stroke = Theme.alpha(stroke, 100);
        }
        if (fill1 != 0) {
            if (fill2 != 0) fillRRectV(bx, by, bw, bh, r, fill1, fill2);
            else fillRRect(bx, by, bw, bh, r, fill1);
        }
        if (stroke != 0) strokeRRect(bx + 0.5f, by + 0.5f, bw - 1f, bh - 1f, r, 1f, stroke);
        boolean bold = style == PRIMARY || sel || style == DANGER;
        float cx = bx + bw / 2f, cy = by + bh / 2f;
        if (icon != 0 && label != null) {
            float tw = g.textWidth(label, size, bold), is = size + (bh >= 60 ? 12 : 4);
            float total = is + 6 + tw;
            if (total > bw - 8) {
                // не помещается — только текст
                textC(label, cx, cy, size, bold, tcol);
            } else {
                Icons.draw(this, icon, cx - total / 2f + is / 2f, cy, is, tcol);
                textMid(label, cx - total / 2f + is + 6, cy, size, bold, tcol);
            }
        } else if (icon != 0) {
            Icons.draw(this, icon, cx, cy, Math.min(bh * 0.5f, 26f), tcol);
        } else if (label != null) {
            float sz = size;
            while (sz > size - 3f && g.textWidth(label, sz, bold) > bw - 10) sz -= 0.5f;
            List<String> lines = null;
            if (g.textWidth(label, sz, bold) > bw - 10) lines = wrap(label, bw - 12, sz, bold);
            if (lines == null || lines.size() <= 1) {
                textC(label, cx, cy, sz, bold, tcol);
            } else {
                float lh = lineH(sz), top = cy - lines.size() * lh / 2f;
                for (int i = 0; i < lines.size(); i++) textC(lines.get(i), cx, top + lh * (i + 0.5f), sz, bold, tcol);
            }
        }
    }

    /** Кнопка на всю ширину области. */
    public boolean button(String label, int style) {
        return button(label, 0, style, 44f);
    }

    public boolean button(String label, int icon, int style, float h) {
        boolean c = btn(x, y, w, h, label, icon, style, true, false, h >= 60 ? 18f : T_BODY);
        y += h + gap;
        return c;
    }

    public boolean buttonOn(String label, int style, boolean on) {
        boolean c = btn(x, y, w, 44f, label, 0, style, on, false, T_BODY);
        y += 44f + gap;
        return c;
    }

    /** Ряд кнопок-вариантов (переносится на несколько рядов, если не помещается). Возвращает выбранный индекс. */
    public int segmented(String[] labels, int sel) {
        int n = labels.length;
        float need = 0;
        for (String l : labels) need = Math.max(need, g.textWidth(l, T_BODY, true) + 18f);
        int cols = n;
        while (cols > 1 && need * cols + gap * (cols - 1) > w) cols--;
        int rows = (n + cols - 1) / cols;
        cols = (n + rows - 1) / rows;
        float bw = (w - gap * (cols - 1)) / cols;
        int res = sel;
        for (int i = 0; i < n; i++) {
            int r = i / cols, c = i % cols;
            if (btn(x + c * (bw + gap), y + r * (40f + gap), bw, 40f, labels[i], 0, CHIP, true, i == sel, T_BODY)) res = i;
        }
        y += rows * (40f + gap);
        return res;
    }

    public boolean toggle(String label, boolean value) {
        float h = 44f;
        boolean clicked = enabled && hitTap(x, y, w, h);
        if (clicked) {
            value = !value;
            tap = false;
        }
        if (drawing) {
            float tw = 46f, th = 26f, tx = x + w - tw, ty = y + (h - th) / 2f;
            List<String> lines = wrap(label, w - tw - 12, T_BODY, false);
            float lh = lineH(T_BODY), top = y + h / 2f - lines.size() * lh / 2f;
            for (int i = 0; i < lines.size(); i++) text(lines.get(i), x, top + i * lh, T_BODY, false, Theme.INK);
            fillRRect(tx, ty, tw, th, th / 2f, value ? Theme.LEAF : Theme.PANEL3);
            strokeRRect(tx + 0.5f, ty + 0.5f, tw - 1f, th - 1f, th / 2f, 1f, value ? Theme.LEAF : Theme.LINE_STRONG);
            fillCircle(value ? tx + tw - th / 2f : tx + th / 2f, ty + th / 2f, th / 2f - 3f, 0xFFFFFFFF);
        }
        record(label, x, y, w, h);
        y += h + 2f;
        return value;
    }

    /** Ползунок со значением из [min..max] с шагом step. */
    public float slider(String id, float value, float min, float max, float step) {
        float h = 40f, tx = x + 12f, tw = w - 24f, ty = y + h / 2f;
        if (enabled && down && !moved && captured == null && inside(downX, downY, x, y, w, h) && inClip(downX, downY)) captured = id;
        if (enabled && down && id.equals(captured)) {
            float t = Math.max(0f, Math.min(1f, (curX - tx) / tw));
            float v = min + t * (max - min);
            if (step > 0) v = Math.round(v / step) * step;
            value = Math.max(min, Math.min(max, v));
        }
        if (drawing) {
            float t = (value - min) / (max - min);
            fillRRect(tx, ty - 3f, tw, 6f, 3f, Theme.PANEL3);
            fillRRect(tx, ty - 3f, tw * t, 6f, 3f, Theme.AMBER);
            fillCircle(tx + tw * t, ty, 11f, Theme.AMBER_HI);
            strokeCircle(tx + tw * t, ty, 11f, 1.5f, Theme.AMBER_EDGE);
        }
        record("slider:" + id, x, y, w, h);
        y += h + 2f;
        return value;
    }

    // ------------------------------------------------------------------ числовое поле + клавиатура

    public String numField(String id, String value, String suffix, boolean decimal, int maxLen) {
        float h = 42f;
        boolean focused = id.equals(focusId);
        if (enabled && hitTap(x, y, w, h)) {
            focusId = id;
            editBuf = value == null ? "" : value;
            fresh = true;
            focusMax = maxLen;
            focusDecimal = decimal;
            ensureId = id;
            focused = true;
            tap = false;
        }
        if (focused) focusSeen = true;
        String shown = focused ? editBuf : (value == null ? "" : value);
        if (drawing) {
            fillRRect(x, y, w, h, 10f, Theme.PANEL2);
            strokeRRect(x + 0.5f, y + 0.5f, w - 1f, h - 1f, 10f, focused ? 2f : 1f, focused ? Theme.AMBER : Theme.LINE_STRONG);
            float sw = suffix == null ? 0 : g.textWidth(suffix, T_SMALL, false) + 10;
            String disp = shown;
            float maxw = w - 24 - sw;
            while (disp.length() > 1 && g.textWidth(disp, 15f, false) > maxw) disp = disp.substring(1);
            if (disp.length() == 0 && !focused) textMid("0", x + 12, y + h / 2f, 15f, false, Theme.MUTED);
            else textMid(disp, x + 12, y + h / 2f, 15f, false, Theme.INK);
            if (focused) {
                float cx = x + 12 + g.textWidth(disp, 15f, false) + 1.5f;
                fillRect(cx, y + 9f, 2f, h - 18f, Theme.AMBER);
            }
            if (suffix != null) textRight(suffix, x + w - 10, y + h / 2f, T_SMALL, false, Theme.MUTED);
        }
        if (drawing && focused && id.equals(ensureId)) {
            ensureVisible(y, h);
            ensureId = null;
        }
        record("field:" + id, x, y, w, h);
        y += h + gap;
        return focused ? editBuf : value;
    }

    /** Прокрутить ближайшую область так, чтобы элемент [top, top+h] был виден. */
    private void ensureVisible(float top, float h) {
        if (scrollStack.isEmpty()) return;
        Scroll s = scrollStack.get(scrollStack.size() - 1);
        float vb = s.vy + s.vh - 6f, vt = s.vy + 6f;
        float kb = Math.max(0, (H - keypadH()) - (s.vy + s.vh));
        if (kb < 0) kb = 0;
        if (top + h > vb) {
            s.off += top + h - vb;
            needRedraw = true;
        } else if (top < vt) {
            s.off -= vt - top;
            needRedraw = true;
        }
    }

    public boolean isFocused(String id) {
        return id.equals(focusId);
    }

    public void blur() {
        focusId = null;
    }

    public float keypadH() {
        return focusId != null ? KEY_PAD * 2 + KEY_H * 2 + KEY_GAP : 0f;
    }

    /** Высота, доступная содержимому (без клавиатуры). */
    public float availH() {
        return H - keypadH() - bottomReserve;
    }

    /** Высота нижней полосы, зарезервированной оболочкой (кнопка «ИИ-подсказка»); вычитается из availH(). */
    public float bottomReserve;

    private void keypad() {
        float kh = keypadH(), top = H - kh;
        if (drawing) {
            fillRect(0, top, W, kh, Theme.PANEL3);
            fillRect(0, top, W, 1f, Theme.LINE_STRONG);
        }
        String[][] keys = {
            {"1", "2", "3", "4", "5", "6", "7"},
            {"8", "9", "0", ".", "<", "C", "ok"}
        };
        float kw = (W - KEY_PAD * 2 - KEY_GAP * 6) / 7f;
        boolean saveEnabled = enabled;
        enabled = true;
        for (int r = 0; r < 2; r++) {
            for (int c = 0; c < 7; c++) {
                String k = keys[r][c];
                float kx = KEY_PAD + c * (kw + KEY_GAP), ky = top + KEY_PAD + r * (KEY_H + KEY_GAP);
                boolean on = !(k.equals(".") && !focusDecimal);
                boolean clicked;
                if (k.equals("<")) clicked = btn(kx, ky, kw, KEY_H, null, Icons.BACKSPACE, SECONDARY, on, false, 16f);
                else if (k.equals("ok")) clicked = btn(kx, ky, kw, KEY_H, null, Icons.CHECK, PRIMARY, on, false, 16f);
                else clicked = btn(kx, ky, kw, KEY_H, k, 0, SECONDARY, on, false, 18f);
                if (clicked) press(k);
            }
        }
        // касание на самой панели не должно «просачиваться» вниз
        if (tap && inside(tapX, tapY, 0, top, W, kh)) tap = false;
        enabled = saveEnabled;
    }

    private void press(String k) {
        if (k.equals("ok")) {
            focusId = null;
        } else if (k.equals("<")) {
            if (fresh) {
                editBuf = "";
                fresh = false;
            } else if (editBuf.length() > 0) {
                editBuf = editBuf.substring(0, editBuf.length() - 1);
            }
        } else if (k.equals("C")) {
            editBuf = "";
            fresh = false;
        } else if (k.equals(".")) {
            if (fresh) {
                editBuf = "";
                fresh = false;
            }
            if (focusDecimal && editBuf.indexOf('.') < 0 && editBuf.length() < focusMax) {
                editBuf = editBuf.length() == 0 ? "0." : editBuf + ".";
            }
        } else {
            if (fresh) {
                editBuf = "";
                fresh = false;
            }
            if (editBuf.equals("0")) {
                if (k.equals("0")) return;
                editBuf = "";
            }
            if (editBuf.length() < focusMax) editBuf += k;
        }
    }

    // ------------------------------------------------------------------ прокрутка

    public void scrollBegin(String id, float h) {
        Scroll s = scrolls.get(id);
        if (s == null) {
            s = new Scroll();
            scrolls.put(id, s);
        }
        s.vx = x;
        s.vy = y;
        s.vw = w;
        s.vh = h;
        s.inModal = modalDepth > 0;
        clampScroll(s);
        frameScrolls.add(s);
        scrollStack.add(s);
        scrollSaved.add(new float[] {x, y, w});
        pushClip(x, y, w, h);
        y = y - s.off;
    }

    public void scrollEnd() {
        Scroll s = scrollStack.remove(scrollStack.size() - 1);
        float[] sv = scrollSaved.remove(scrollSaved.size() - 1);
        s.contentH = Math.max(0, y - (s.vy - s.off)) - gap;
        popClip();
        if (s.contentH > s.vh + 1) {
            float th = Math.max(24f, s.vh * s.vh / s.contentH);
            float max = s.contentH - s.vh;
            float ty = s.vy + (max <= 0 ? 0 : s.off / max) * (s.vh - th);
            fillRRect(s.vx + s.vw - 4f, ty, 3f, th, 1.5f, Theme.alpha(Theme.MUTED, 150));
        }
        x = sv[0];
        w = sv[2];
        y = sv[1] + s.vh;
    }

    public float scrollOffset(String id) {
        Scroll s = scrolls.get(id);
        return s == null ? 0 : s.off;
    }

    public void scrollTo(String id, float off) {
        Scroll s = scrolls.get(id);
        if (s == null) {
            s = new Scroll();
            scrolls.put(id, s);
        }
        s.off = off;
    }

    // ------------------------------------------------------------------ окно поверх экрана (модальное)

    private final ArrayList<float[]> modalSaved = new ArrayList<float[]>();
    private final ArrayList<Boolean> modalClose = new ArrayList<Boolean>();

    /** Открыть модальное окно. prefH = 0 — на всю доступную высоту, иначе фиксированная высота по центру. */
    public void modalBegin(String title, float prefH) {
        sawModal = true;
        float margin = 8f, avail = availH();
        float cw = Math.min(W - 2 * margin, 560f);
        float ch = prefH > 0 ? Math.min(prefH, avail - 2 * margin) : avail - 2 * margin;
        float cx = (W - cw) / 2f;
        float cy = margin + (prefH > 0 ? Math.max(0, (avail - 2 * margin - ch) / 2f) : 0f);
        fillRect(0, 0, W, avail, Theme.SCRIM);
        boolean outside = hitTap(0, 0, W, avail) && !inside(tapX, tapY, cx, cy, cw, ch);
        if (outside) tap = false;
        fillRRect(cx, cy, cw, ch, 16f, Theme.PANEL);
        strokeRRect(cx + 0.5f, cy + 0.5f, cw - 1f, ch - 1f, 16f, 1f, Theme.LINE_STRONG);
        float hh = 48f;
        List<String> tl = wrap(title, cw - 70, T_BIG, true);
        textMid(tl.get(0), cx + 14, cy + hh / 2f, T_BIG, true, Theme.INK);
        boolean closeBtn = btn(cx + cw - 42, cy + 7, 34, 34, null, Icons.CLOSE, GHOST, true, false, T_BODY);
        fillRect(cx, cy + hh, cw, 1f, Theme.LINE);
        modalSaved.add(new float[] {x, y, w});
        modalClose.add(outside || closeBtn);
        modalDepth++;
        x = cx;
        y = cy + hh + 1f;
        w = cw;
        scrollBegin("modal:" + title, ch - hh - 1f);
        x += 14;
        w -= 28;
        y += 10;
    }

    /** Закрыть описание окна. true — пользователь просит закрыть (крестик или касание вне окна). */
    public boolean modalEnd() {
        scrollEnd();
        modalDepth--;
        float[] sv = modalSaved.remove(modalSaved.size() - 1);
        boolean close = modalClose.remove(modalClose.size() - 1);
        x = sv[0];
        y = sv[1];
        w = sv[2];
        return close;
    }
}
