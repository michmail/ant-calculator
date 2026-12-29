package ru.antlegion.helper.android;

import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import ru.antlegion.helper.ui.AppCore;
import ru.antlegion.helper.ui.Ui;

/**
 * Вид, который рисует любой экран тулкита (оболочку приложения) на Canvas и передаёт ему касания.
 * Используется и в окне приложения, и в плавающей панели МОД.
 */
public class AntView extends View {
    private final AppCore core;
    private final Ui.Screen screen;
    private final Ui ui = new Ui();
    private final AndroidGfx gfx;
    private final float slop;
    private DragHost dragHost;

    // перетаскивание окна за заголовок панели
    private boolean windowDrag, windowDragMoving;
    private float dragDownRawX, dragDownRawY;

    private final Runnable redraw = new Runnable() {
        @Override
        public void run() {
            invalidate();
        }
    };

    public AntView(Context context, AppCore core, Ui.Screen screen) {
        super(context);
        this.core = core;
        this.screen = screen;
        this.gfx = new AndroidGfx(context);
        this.slop = ViewConfiguration.get(context).getScaledTouchSlop();
        setFocusable(false);
        setFocusableInTouchMode(false);
    }

    public void setDragHost(DragHost host) {
        this.dragHost = host;
    }

    private float density() {
        float d = getResources().getDisplayMetrics().density;
        return d > 0f ? d : 1f;
    }

    // ------------------------------------------------------------------ жизнь вида

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        core.addListener(redraw);
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        core.removeListener(redraw);
        removeCallbacks(redraw);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == View.VISIBLE) {
            core.addListener(redraw);
            invalidate();
        } else {
            core.removeListener(redraw);
        }
    }

    // ------------------------------------------------------------------ рисование

    @Override
    protected void onDraw(Canvas canvas) {
        float d = density();
        float w = getWidth() / d, h = getHeight() / d;
        if (w < 1f || h < 1f) return;
        boolean fling = ui.stepFling(SystemClock.uptimeMillis());
        gfx.begin(canvas, d);
        try {
            ui.runFrame(screen, gfx, w, h, true);
            ui.flushTo(gfx);
        } finally {
            gfx.end();
        }
        core.saveIfChanged();
        boolean again = fling;
        if (ui.needRedraw) {
            ui.needRedraw = false;
            again = true;
        }
        if (again) postInvalidateOnAnimation();
    }

    /** Тихий проход раскладки: обработать нажатие/движение без рисования. */
    private void inputPass() {
        float d = density();
        float w = getWidth() / d, h = getHeight() / d;
        if (w < 1f || h < 1f) return;
        ui.runFrame(screen, gfx, w, h, false);
    }

    // ------------------------------------------------------------------ касания

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float d = density();
        float px = e.getX() / d, py = e.getY() / d;
        long t = e.getEventTime();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                windowDrag = dragHost != null && ui.inDragZone(px, py);
                windowDragMoving = false;
                if (windowDrag) {
                    dragDownRawX = e.getRawX();
                    dragDownRawY = e.getRawY();
                    dragHost.onDragStart();
                } else {
                    ui.pointerDown(px, py, t);
                    inputPass();
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (windowDrag) {
                    float dx = e.getRawX() - dragDownRawX, dy = e.getRawY() - dragDownRawY;
                    if (!windowDragMoving && Math.abs(dx) + Math.abs(dy) > slop * 0.6f) windowDragMoving = true;
                    if (windowDragMoving) dragHost.onDragMove(dx, dy);
                } else {
                    ui.pointerMove(px, py, t);
                    if (ui.capturing()) inputPass();
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (windowDrag) {
                    windowDrag = false;
                    dragHost.onDragEnd();
                } else {
                    ui.pointerUp(px, py, t);
                    inputPass();
                    inputPass();
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (windowDrag) {
                    windowDrag = false;
                    dragHost.onDragEnd();
                } else {
                    ui.pointerCancel();
                    invalidate();
                }
                return true;
            default:
                return true;
        }
    }
}
