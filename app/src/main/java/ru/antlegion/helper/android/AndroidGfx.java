package ru.antlegion.helper.android;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import ru.antlegion.helper.R;
import ru.antlegion.helper.ui.Gfx;

/**
 * Кисть на настоящем Canvas. Все размеры в dp: холст один раз масштабируется на плотность экрана.
 * Без холста (canvas == null) годится только для измерения текста — так работает «тихий» проход раскладки.
 */
public final class AndroidGfx implements Gfx {
    private Canvas canvas;
    private final Context context;
    private Bitmap appIcon;
    private float density = 1f;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private int saves;

    public AndroidGfx(Context context) {
        this.context = context.getApplicationContext();
        fill.setStyle(Paint.Style.FILL);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        text.setStyle(Paint.Style.FILL);
    }

    /** Начать рисование: холст масштабируется так, чтобы 1 единица = 1 dp. */
    public void begin(Canvas c, float density) {
        this.canvas = c;
        this.density = density;
        saves = 0;
        c.save();
        c.scale(density, density);
    }

    public void end() {
        if (canvas != null) {
            while (saves > 0) {
                canvas.restore();
                saves--;
            }
            canvas.restore();
        }
        canvas = null;
    }

    @Override
    public void save() {
        if (canvas == null) return;
        canvas.save();
        saves++;
    }

    @Override
    public void restore() {
        if (canvas == null || saves <= 0) return;
        canvas.restore();
        saves--;
    }

    @Override
    public void clipRect(float x, float y, float w, float h) {
        if (canvas != null) canvas.clipRect(x, y, x + w, y + h);
    }

    @Override
    public void appIcon(float x, float y, float size) {
        if (canvas == null || size <= 0f) return;
        if (appIcon == null) {
            Drawable iconDrawable = context.getDrawable(R.drawable.ic_launcher_winter);
            if (iconDrawable != null) {
                appIcon = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
                Canvas iconCanvas = new Canvas(appIcon);
                iconDrawable.setBounds(0, 0, 256, 256);
                iconDrawable.draw(iconCanvas);
            }
        }
        rect.set(x, y, x + size, y + size);
        if (appIcon != null && !appIcon.isRecycled()) {
            path.reset();
            path.addRoundRect(rect, size * 0.22f, size * 0.22f, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(path);
            fill.setShader(null);
            fill.setColor(0xFFFFFFFF);
            canvas.drawBitmap(appIcon, null, rect, fill);
            canvas.restore();
        } else {
            fill.setColor(0xFFFFB21F);
            canvas.drawRoundRect(rect, size * 0.22f, size * 0.22f, fill);
        }
    }

    @Override
    public void fillRect(float x, float y, float w, float h, int argb) {
        if (canvas == null) return;
        fill.setShader(null);
        fill.setColor(argb);
        canvas.drawRect(x, y, x + w, y + h, fill);
    }

    @Override
    public void fillRoundRect(float x, float y, float w, float h, float r, int argb) {
        if (canvas == null) return;
        fill.setShader(null);
        fill.setColor(argb);
        rect.set(x, y, x + w, y + h);
        canvas.drawRoundRect(rect, r, r, fill);
    }

    @Override
    public void fillRoundRectV(float x, float y, float w, float h, float r, int topArgb, int botArgb) {
        if (canvas == null) return;
        fill.setColor(0xFFFFFFFF);
        fill.setShader(new LinearGradient(x, y, x, y + h, topArgb, botArgb, Shader.TileMode.CLAMP));
        rect.set(x, y, x + w, y + h);
        canvas.drawRoundRect(rect, r, r, fill);
        fill.setShader(null);
    }

    @Override
    public void strokeRoundRect(float x, float y, float w, float h, float r, float sw, int argb) {
        if (canvas == null) return;
        stroke.setColor(argb);
        stroke.setStrokeWidth(sw);
        rect.set(x, y, x + w, y + h);
        canvas.drawRoundRect(rect, r, r, stroke);
    }

    @Override
    public void fillCircle(float cx, float cy, float r, int argb) {
        if (canvas == null) return;
        fill.setShader(null);
        fill.setColor(argb);
        canvas.drawCircle(cx, cy, r, fill);
    }

    @Override
    public void strokeCircle(float cx, float cy, float r, float sw, int argb) {
        if (canvas == null) return;
        stroke.setColor(argb);
        stroke.setStrokeWidth(sw);
        canvas.drawCircle(cx, cy, r, stroke);
    }

    @Override
    public void line(float x1, float y1, float x2, float y2, float sw, int argb) {
        if (canvas == null) return;
        stroke.setColor(argb);
        stroke.setStrokeWidth(sw);
        canvas.drawLine(x1, y1, x2, y2, stroke);
    }

    @Override
    public void polygon(float[] xy, int argb) {
        if (canvas == null || xy.length < 6) return;
        path.reset();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i + 1 < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        path.close();
        fill.setShader(null);
        fill.setColor(argb);
        canvas.drawPath(path, fill);
    }

    @Override
    public void polyline(float[] xy, float sw, int argb) {
        if (canvas == null || xy.length < 4) return;
        path.reset();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i + 1 < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        stroke.setColor(argb);
        stroke.setStrokeWidth(sw);
        canvas.drawPath(path, stroke);
    }

    private void prepText(float size, boolean bold) {
        text.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        text.setTextSize(size);
    }

    @Override
    public void text(String s, float x, float baseline, float size, boolean bold, int argb) {
        if (canvas == null || s == null || s.length() == 0) return;
        prepText(size, bold);
        text.setColor(argb);
        canvas.drawText(s, x, baseline, text);
    }

    @Override
    public float textWidth(String s, float size, boolean bold) {
        if (s == null || s.length() == 0) return 0f;
        prepText(size, bold);
        return text.measureText(s);
    }

    @Override
    public float ascent(float size) {
        prepText(size, false);
        return -text.ascent();
    }

    @Override
    public float descent(float size) {
        prepText(size, false);
        return text.descent();
    }
}
