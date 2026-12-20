package ru.antlegion.helper.android;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.accessibility.AccessibilityEvent;

import java.util.ArrayList;
import java.util.List;

import ru.antlegion.helper.ai.ActionExecutor;
import ru.antlegion.helper.ai.AiAction;

/**
 * Служба «нажатия»: по команде ИИ-помощника нажимает и перетаскивает пальцем в игре. Пользователь включает её сам
 * в «Специальных возможностях». Содержимое экранов не читает; из событий берёт только название приложения на экране,
 * чтобы остановиться, если игру закрыли.
 */
public class AutoTapService extends AccessibilityService {
    private static volatile AutoTapService instance;
    private static volatile String lastPackage;

    private final Handler h = new Handler(Looper.getMainLooper());
    private int token;

    public static boolean ready() {
        return instance != null;
    }

    /** Приложение, которое сейчас на экране; null — неизвестно или открыто само приложение-помощник. */
    public static String foregroundPackage() {
        if (MainActivity.isForeground()) return null;
        return lastPackage;
    }

    /** Выполнить действия по очереди; координаты — пиксели экрана. */
    public static void runActions(List<AiAction> acts, ActionExecutor.Done done) {
        AutoTapService s = instance;
        if (s == null) {
            done.done(false, "служба нажатий выключена");
            return;
        }
        s.start(new ArrayList<AiAction>(acts), done);
    }

    public static void cancelActions() {
        AutoTapService s = instance;
        if (s != null) s.cancelRun();
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        notifyUi();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence p = e.getPackageName();
        if (p == null) return;
        String s = p.toString();
        if (s.equals(getPackageName()) || s.equals("com.android.systemui")) return;
        lastPackage = s;
    }

    @Override
    public void onInterrupt() {
        cancelRun();
    }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        cancelRun();
        if (instance == this) instance = null;
        notifyUi();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        cancelRun();
        if (instance == this) instance = null;
        super.onDestroy();
    }

    private void notifyUi() {
        try {
            App.core(this).invalidate();
        } catch (RuntimeException ignored) {
        }
    }

    // ------------------------------------------------------------------ выполнение

    private List<AiAction> queue;
    private int index;
    private ActionExecutor.Done done;

    private void cancelRun() {
        token++;
        h.removeCallbacksAndMessages(null);
        queue = null;
        done = null;
        OverlayService.setAutomationHidden(false);
    }

    private void start(List<AiAction> acts, ActionExecutor.Done d) {
        cancelRun();
        queue = acts;
        index = 0;
        done = d;
        final int my = token;
        // нажатия не должны попасть на шарик и панель: прячем их, дав системе время перерисовать экран
        OverlayService.setAutomationHidden(true);
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (my == token) next(my);
            }
        }, 150L);
    }

    private void finish(int my, boolean ok, String error) {
        if (my != token) return;
        ActionExecutor.Done d = done;
        queue = null;
        done = null;
        OverlayService.setAutomationHidden(false);
        if (d != null) d.done(ok, error);
    }

    private void next(final int my) {
        if (my != token || queue == null) return;
        if (index >= queue.size()) {
            finish(my, true, null);
            return;
        }
        AiAction a = queue.get(index++);
        final Runnable again = new Runnable() {
            @Override
            public void run() {
                next(my);
            }
        };
        switch (a.type) {
            case AiAction.WAIT:
                h.postDelayed(again, a.ms);
                return;
            case AiAction.BACK:
                performGlobalAction(GLOBAL_ACTION_BACK);
                h.postDelayed(again, 350L);
                return;
            default:
                break;
        }
        DisplayMetrics dm = getResources().getDisplayMetrics();
        if (!inside(a.x, a.y, dm) || (a.type == AiAction.SWIPE && !inside(a.x2, a.y2, dm))) {
            finish(my, false, "точка вне экрана");
            return;
        }
        try {
            Path p = new Path();
            p.moveTo(a.x, a.y);
            if (a.type == AiAction.SWIPE) p.lineTo(a.x2, a.y2);
            GestureDescription g = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0L, Math.max(1L, a.ms)))
                .build();
            boolean sent = dispatchGesture(g, new GestureResultCallback() {
                @Override
                public void onCompleted(GestureDescription gd) {
                    h.postDelayed(again, 180L);
                }

                @Override
                public void onCancelled(GestureDescription gd) {
                    finish(my, false, "система отменила жест");
                }
            }, h);
            if (!sent) finish(my, false, "жест не принят системой");
        } catch (RuntimeException e) {
            finish(my, false, "жест не выполнен: " + e.getClass().getSimpleName());
        }
    }

    private static boolean inside(float x, float y, DisplayMetrics dm) {
        return x >= 0 && y >= 0 && x < dm.widthPixels && y < dm.heightPixels;
    }
}
