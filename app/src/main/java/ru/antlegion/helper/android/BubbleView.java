package ru.antlegion.helper.android;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;


import ru.antlegion.helper.R;
import ru.antlegion.helper.ui.AppCore;

/** Компактный плавающий индикатор VI-MIX: иконка и отдельная мигающая точка статуса. */
public final class BubbleView extends View {
    private final AppCore core;
    private final float slop;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path clip = new Path();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Bitmap icon;
    private final Runnable aiStateListener = new Runnable() {
        @Override public void run() {
            syncBlink();
        }
    };
    private final Runnable blink = new Runnable() {
        @Override public void run() {
            if (!isAttachedToWindow() || !core.ai.busy()) return;
            // Перерисовываем только область зелёной точки, не всю плавающую панель.
            float d = getResources().getDisplayMetrics().density;
            if (d <= 0f) d = 1f;
            float h = getHeight() / d;
            float iconSize = Math.min(h - 12f, 56f);
            float dotX = 7f + iconSize + 8f + 4f;
            float dotY = h - 10f;
            int r = (int) Math.ceil(6f * d);
            invalidate((int)(dotX * d) - r, (int)(dotY * d) - r,
                    (int)(dotX * d) + r, (int)(dotY * d) + r);
            handler.postDelayed(this, 480L);
        }
    };
    private DragHost host;
    private Runnable onTap;
    private float downRawX, downRawY;
    private boolean dragging, pressed;
    private long blinkStarted;

    public BubbleView(Context context, AppCore core) {
        super(context);
        this.core = core;
        slop = ViewConfiguration.get(context).getScaledTouchSlop() * 1.5f;
        Drawable iconDrawable = context.getDrawable(R.drawable.ic_launcher_winter);
        if (iconDrawable != null) {
            icon = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
            Canvas iconCanvas = new Canvas(icon);
            iconDrawable.setBounds(0, 0, 256, 256);
            iconDrawable.draw(iconCanvas);
        } else {
            icon = null;
        }
        setContentDescription("VI-MIX — статус мода. Нажмите, чтобы открыть меню.");
        setFocusable(false);
        fill.setStyle(Paint.Style.FILL);
        text.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
    }

    public void setHost(DragHost host, Runnable onTap) {
        this.host = host;
        this.onTap = onTap;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        core.ai.addListener(aiStateListener);
        syncBlink();
    }

    @Override protected void onDetachedFromWindow() {
        handler.removeCallbacks(blink);
        core.ai.removeListener(aiStateListener);
        super.onDetachedFromWindow();
    }

    /** Мигает только во время активной подсказки/решателя; после очистки точка горит ровно. */
    private void syncBlink() {
        handler.removeCallbacks(blink);
        if (isAttachedToWindow() && core.ai.busy()) {
            blinkStarted = android.os.SystemClock.uptimeMillis();
            handler.post(blink);
        }
        invalidateDot();
    }

    private void invalidateDot() {
        float d = getResources().getDisplayMetrics().density;
        if (d <= 0f) d = 1f;
        float h = getHeight() / d;
        float iconSize = Math.min(h - 12f, 56f);
        float dotX = 7f + iconSize + 9f + 4f;
        float dotY = h - 10f;
        int r = (int) Math.ceil(6f * d);
        invalidate((int)(dotX * d) - r, (int)(dotY * d) - r,
                (int)(dotX * d) + r, (int)(dotY * d) + r);
    }

    @Override protected void onDraw(Canvas canvas) {
        float d = getResources().getDisplayMetrics().density;
        if (d <= 0f) d = 1f;
        float w = getWidth() / d, h = getHeight() / d;
        if (w < 1f || h < 1f) return;
        canvas.save();
        canvas.scale(d, d);
        float radius = 15f;
        rect.set(0.8f, 0.8f, w - 0.8f, h - 0.8f);
        fill.setColor(pressed ? 0xF51A1010 : 0xE91A1010);
        canvas.drawRoundRect(rect, radius, radius, fill);
        fill.setStyle(Paint.Style.STROKE);
        fill.setStrokeWidth(1.35f);
        fill.setColor(0xD9A9E4FF);
        canvas.drawRoundRect(rect, radius, radius, fill);
        fill.setStyle(Paint.Style.FILL);

        float iconSize = Math.min(h - 12f, 56f);
        float ix = 7f, iy = (h - iconSize) * 0.5f;
        rect.set(ix, iy, ix + iconSize, iy + iconSize);
        if (icon != null && !icon.isRecycled()) {
            clip.reset();
            clip.addRoundRect(rect, 10f, 10f, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clip);
            fill.setColor(0xFFFFFFFF);
            canvas.drawBitmap(icon, null, rect, fill);
            canvas.restore();
        } else {
            fill.setColor(0xFF3A2118);
            canvas.drawRoundRect(rect, 10f, 10f, fill);
            text.setColor(0xFFFFD18A);
            text.setTextSize(20f);
            canvas.drawText("M", ix + iconSize * 0.32f, iy + iconSize * 0.68f, text);
        }

        float tx = ix + iconSize + 8f;
        text.setTextAlign(Paint.Align.LEFT);
        boolean aiActive = core.ai.busy();
        long elapsed = android.os.SystemClock.uptimeMillis() - blinkStarted;
        // Во время распознавания точка плавно меняет именно цвет: серый ↔ зелёный.
        // В покое она остаётся ровно зелёной.
        float phase = aiActive ? 0.5f + 0.5f * (float)Math.sin(elapsed * Math.PI / 480.0) : 1f;
        int gray = 0xFF9E9E9E, green = 0xFF38E66B;
        int red = (int)(((gray >> 16) & 255) * (1f - phase) + ((green >> 16) & 255) * phase);
        int grn = (int)(((gray >> 8) & 255) * (1f - phase) + ((green >> 8) & 255) * phase);
        int blu = (int)((gray & 255) * (1f - phase) + (green & 255) * phase);
        float dotX = tx + 4f, dotY = h - 10f;
        fill.setColor(0xFF000000 | (red << 16) | (grn << 8) | blu);
        canvas.drawCircle(dotX, dotY, 4f, fill);
        fill.setColor(0xFF000000 | (red << 16) | (grn << 8) | blu);
        canvas.drawCircle(dotX, dotY, 2.2f, fill);
                canvas.restore();
    }

    private void press(boolean on) {
        if (pressed != on) {
            pressed = on;
            invalidate();
        }
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    /** Вся площадь платформы — область перетаскивания; точка статуса не является отдельной ручкой. */
    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downRawX = e.getRawX();
                downRawY = e.getRawY();
                dragging = false;
                press(true);
                if (host != null) host.onDragStart();
                return true;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getRawX() - downRawX, dy = e.getRawY() - downRawY;
                if (!dragging && Math.sqrt(dx * dx + dy * dy) > slop) {
                    dragging = true;
                    press(false);
                }
                if (dragging && host != null) host.onDragMove(dx, dy);
                return true;
            }
            case MotionEvent.ACTION_UP:
                press(false);
                if (dragging) {
                    if (host != null) host.onDragEnd();
                } else {
                    performClick();
                    if (onTap != null) onTap.run();
                }
                dragging = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                press(false);
                if (dragging && host != null) host.onDragEnd();
                dragging = false;
                return true;
            default:
                return true;
        }
    }
}
