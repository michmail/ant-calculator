package ru.antlegion.helper.android;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import ru.antlegion.helper.ui.BubbleScreen;
import ru.antlegion.helper.ui.Ui;

/** Круглый полупрозрачный шарик МОД: нажатие открывает панель, перетаскивание двигает шарик. */
public final class BubbleView extends View {
    private final Ui ui = new Ui();
    private final BubbleScreen screen = new BubbleScreen();
    private final AndroidGfx gfx = new AndroidGfx();
    private final float slop;
    private DragHost host;
    private Runnable onTap;
    private float downRawX, downRawY;
    private boolean dragging;

    public BubbleView(Context context) {
        super(context);
        slop = ViewConfiguration.get(context).getScaledTouchSlop() * 1.5f;
        setContentDescription("МОД Ant Legion Helper");
        setFocusable(false);
    }

    public void setHost(DragHost host, Runnable onTap) {
        this.host = host;
        this.onTap = onTap;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float d = getResources().getDisplayMetrics().density;
        if (d <= 0f) d = 1f;
        float w = getWidth() / d, h = getHeight() / d;
        if (w < 1f || h < 1f) return;
        gfx.begin(canvas, d);
        try {
            ui.runFrame(screen, gfx, w, h, true);
            ui.flushTo(gfx);
        } finally {
            gfx.end();
        }
    }

    private void press(boolean on) {
        if (screen.pressed != on) {
            screen.pressed = on;
            invalidate();
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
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
