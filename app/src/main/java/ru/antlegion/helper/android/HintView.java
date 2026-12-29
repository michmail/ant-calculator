package ru.antlegion.helper.android;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

import ru.antlegion.helper.ai.AiHelper;
import ru.antlegion.helper.ai.AiHint;
import ru.antlegion.helper.ai.AiTask;

/**
 * Прозрачный слой поверх игры с метками ИИ-подсказок. Касания не перехватывает (окно с FLAG_NOT_TOUCHABLE): нажимать
 * сквозь него нужно самому. Приложение ничего не нажимает.
 */
final class HintView extends View {
    private static final int[] COLORS = {0xFFFFB300, 0xFF43A047, 0xFF29B6F6, 0xFFE040FB, 0xFFFF7043};

    private final AiHelper ai;
    private final float d;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrow = new Path();
    private final int[] loc = new int[2];

    HintView(Context c, AiHelper ai) {
        super(c);
        this.ai = ai;
        d = c.getResources().getDisplayMetrics().density;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        text.setTextAlign(Paint.Align.CENTER);
        text.setFakeBoldText(true);
    }

    @Override
    protected void onDraw(Canvas c) {
        // во время перепроверки экрана прежняя обводка остаётся, чтобы не мигала
        if (!ai.showing() && !(ai.busy() && (!ai.hints().isEmpty() || ai.message().length() > 0))) return;
        getLocationOnScreen(loc);
        c.save();
        c.translate(-loc[0], -loc[1]); // метки заданы в координатах экрана, а окно может начинаться не с (0, 0)
        List<AiHint> hs = ai.hints();
        for (int i = 0; i < hs.size(); i++) draw(c, hs.get(i));
        c.restore();
        banner(c);
    }

    private int color(AiHint h) {
        return COLORS[(h.n - 1 + COLORS.length) % COLORS.length];
    }

    private void marker(Canvas c, float x, float y, float r, int color, int n) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0x55000000 | (color & 0xFFFFFF));
        c.drawCircle(x, y, r, fill);
        stroke.setStrokeWidth(5f * d);
        stroke.setColor(0xCC000000);
        c.drawCircle(x, y, r, stroke);
        stroke.setStrokeWidth(3f * d);
        stroke.setColor(color);
        c.drawCircle(x, y, r, stroke);
        fill.setColor(color);
        c.drawCircle(x, y, r * 0.55f, fill);
        text.setColor(0xFF111111);
        text.setTextSize(r * 0.8f);
        c.drawText(String.valueOf(n), x, y + r * 0.28f, text);
    }

    private void draw(Canvas c, AiHint h) {
        int col = color(h);
        if (h.cells != null && h.cells.length == 0 && h.source != null) {
            tileFrame(c, h);
        } else if (h.cells != null) {
            outline(c, h, col);
        } else if (h.kind == AiHint.MOVE) {
            float dx = h.x2 - h.x, dy = h.y2 - h.y;
            float len = (float) Math.sqrt(dx * dx + dy * dy);
            if (len > 1f) {
                float ux = dx / len, uy = dy / len, head = 14f * d;
                float ex = h.x2 - ux * 26f * d, ey = h.y2 - uy * 26f * d;
                for (int pass = 0; pass < 2; pass++) {
                    stroke.setStrokeWidth((pass == 0 ? 8f : 4f) * d);
                    stroke.setColor(pass == 0 ? 0xCC000000 : col);
                    c.drawLine(h.x + ux * 22f * d, h.y + uy * 22f * d, ex, ey, stroke);
                }
                arrow.reset();
                arrow.moveTo(ex + ux * head * 0.2f, ey + uy * head * 0.2f);
                arrow.lineTo(ex - uy * head * 0.7f - ux * head, ey + ux * head * 0.7f - uy * head);
                arrow.lineTo(ex + uy * head * 0.7f - ux * head, ey - ux * head * 0.7f - uy * head);
                arrow.close();
                fill.setStyle(Paint.Style.FILL);
                fill.setColor(col);
                c.drawPath(arrow, fill);
            }
            marker(c, h.x, h.y, 20f * d, col, h.n);
            marker(c, h.x2, h.y2, 26f * d, col, h.n);
        } else {
            marker(c, h.x, h.y, 28f * d, col, h.n);
        }
    }

    /**
     * Маджонг: только рамка и номер, без заливки. Всё рисуется внутри плитки цветом 0xE040FB:
     * экран захватывается вместе с метками, и распознаватель считает этот цвет частью плитки.
     */
    private void tileFrame(Canvas c, AiHint h) {
        float[] r = h.source;
        float line = Math.min(4f * d, r[2] * 0.07f);
        RectF box = new RectF(r[0] + line / 2, r[1] + line / 2, r[0] + r[2] - line / 2, r[1] + r[3] - line / 2);
        stroke.setStrokeWidth(line);
        stroke.setColor(0xFFE040FB);
        c.drawRoundRect(box, line, line, stroke);
        float rad = r[2] * 0.11f;
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xFFE040FB);
        c.drawCircle(r[0] + rad, r[1] + rad, rad, fill);
        text.setColor(0xFFFFFFFF);
        text.setTextSize(rad * 1.5f);
        c.drawText(String.valueOf(h.n), r[0] + rad, r[1] + rad * 1.5f, text);
    }

    /**
     * Обводит клетки, куда поставить фигуру, и саму фигуру в лотке. Без заливки: экран захватывается вместе с метками,
     * поэтому середина клетки и щели сетки должны оставаться чистыми, иначе распознаватель видит «занятые» клетки.
     * Рамка клетки занимает полосу 15–21% от края.
     */
    private void outline(Canvas c, AiHint h, int color) {
        stroke.setColor(color);
        for (float[] q : h.cells) {
            float x = q[0], y = q[1], s = q[2], in = s * .18f;
            stroke.setStrokeWidth(s * .06f);
            c.drawRect(x + in, y + in, x + s - in, y + s - in, stroke);
        }
        if (h.source != null) {
            float[] r = h.source;
            stroke.setStrokeWidth(3f * d);
            // в «Блокбасте» блок сам бывает жёлтым — его обводим белым
            if (ai.task == AiTask.BLOCKS) stroke.setColor(0xFFFFFFFF);
            c.drawRoundRect(new RectF(r[0], r[1], r[0] + r[2], r[1] + r[3]), 8f * d, 8f * d, stroke);
        }
    }

    /** Плашка с пояснением сверху экрана. */
    private void banner(Canvas c) {
        List<String> rows = new ArrayList<String>();
        float w = getWidth() * 0.92f, pad = 10f * d;
        text.setTextAlign(Paint.Align.LEFT);
        text.setFakeBoldText(false);
        text.setTextSize(14f * d);
        if (ai.message().length() > 0) wrap(ai.message(), w - 2 * pad, rows);
        boolean outlined = !ai.hints().isEmpty() && ai.hints().get(0).cells != null;
        if (!outlined) for (String s : ai.lines()) wrap(s, w - 2 * pad, rows);
        if (rows.isEmpty()) {
            text.setTextAlign(Paint.Align.CENTER);
            text.setFakeBoldText(true);
            return;
        }
        if (rows.size() > 7) rows = new ArrayList<String>(rows.subList(0, 7));
        float lh = 18f * d, top = 36f * d, left = (getWidth() - w) / 2f;
        RectF r = new RectF(left, top, left + w, top + rows.size() * lh + 2 * pad);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xCC1B1209);
        c.drawRoundRect(r, 12f * d, 12f * d, fill);
        text.setColor(0xFFFFF3D6);
        for (int i = 0; i < rows.size(); i++) c.drawText(rows.get(i), left + pad, top + pad + (i + 1) * lh - 4f * d, text);
        text.setTextAlign(Paint.Align.CENTER);
        text.setFakeBoldText(true);
    }

    private void wrap(String s, float maxW, List<String> out) {
        String rest = s;
        while (rest.length() > 0) {
            int n = text.breakText(rest, true, maxW, null);
            if (n <= 0) n = 1;
            if (n < rest.length()) {
                int sp = rest.lastIndexOf(' ', n);
                if (sp > n / 2) n = sp;
            }
            out.add(rest.substring(0, n).trim());
            rest = rest.substring(n).trim();
            if (out.size() > 12) break;
        }
    }
}
