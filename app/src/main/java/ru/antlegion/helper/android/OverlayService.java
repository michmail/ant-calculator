package ru.antlegion.helper.android;

import android.animation.ValueAnimator;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

import ru.antlegion.helper.R;
import ru.antlegion.helper.ui.AppCore;
import ru.antlegion.helper.ui.Shell;

/**
 * МОД: служба переднего плана, которая держит поверх игры шарик и панель.
 * Пока служба работает (а работает она с постоянным уведомлением), система не выгружает приложение,
 * поэтому шарик не пропадает, когда вы заходите в игру. Сторожевой таймер каждые 2 секунды проверяет окна
 * и возвращает их, если система их убрала.
 */
public class OverlayService extends Service {
    public static final String ACTION_START = "ru.antlegion.helper.action.START";
    public static final String ACTION_STOP = "ru.antlegion.helper.action.STOP";
    public static final String ACTION_SHOW = "ru.antlegion.helper.action.SHOW";
    public static final String ACTION_AI_HINT = "ru.antlegion.helper.action.AI_HINT";
    public static final String ACTION_AI_CLEAR = "ru.antlegion.helper.action.AI_CLEAR";

    private static final String CHANNEL = "mod_service";
    private static final int NOTIF_ID = 1001;
    private static final long WATCHDOG_MS = 2000L;
    private static final float EDGE_DP = 4f;

    private static volatile boolean running;
    private static volatile OverlayService instance;

    /** На время кадра и нажатий ИИ шарик и панель прячутся, чтобы не попасть в кадр и не перехватить нажатие. */
    static void setAutomationHidden(final boolean hidden) {
        final OverlayService s = instance;
        if (s == null) return;
        s.handler.post(new Runnable() {
            @Override
            public void run() {
                s.setOverlayVisible(!hidden);
            }
        });
    }

    public static boolean isRunning() {
        return running;
    }

    private AppCore core;
    private Shell shell;
    private WindowManager wm;
    private Handler handler;

    private AntView panel;
    private BubbleView bubble;
    private HintView hintView;
    private WindowManager.LayoutParams hintLp;
    private WindowManager.LayoutParams panelLp, bubbleLp;
    private boolean panelShown, bubbleShown;
    private boolean started, panelPlaced;
    private int deadlineTicks;
    private int screenW, screenH;
    private float density = 1f;
    private String appliedSig = "";
    private boolean applyPosted;
    private ValueAnimator snapAnim;
    private int dragStartX, dragStartY;

    // ------------------------------------------------------------------ жизненный цикл

    @Override
    public void onCreate() {
        super.onCreate();
        handler = new Handler(Looper.getMainLooper());
        core = App.core(this);
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        shell = new Shell(core, new OverlayPlatform());
        instance = this;
        createChannel();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (TestMode.isExpired()) { shutdown(); return START_NOT_STICKY; }
        if (ACTION_STOP.equals(action)) {
            shutdown();
            return START_NOT_STICKY;
        }
        if (ACTION_AI_CLEAR.equals(action)) {
            core.ai.clear();
            if (started) refreshNotification();
            return START_STICKY;
        }
        if (ACTION_AI_HINT.equals(action)) {
            if (started) {
                collapsePanel();
                core.ai.request();
                refreshNotification();
            }
            return START_STICKY;
        }
        if (!goForeground()) {
            // система не разрешила службу переднего плана (например, перезапуск из фона): лучше остановиться чисто
            shutdown();
            return START_NOT_STICKY;
        }
        if (!Settings.canDrawOverlays(this)) {
            Sys.toast(this, "МОД: нет разрешения «Поверх других приложений»");
            shutdown();
            return START_NOT_STICKY;
        }
        if (!started) {
            started = true;
            running = true;
            readScreen();
            appliedSig = settingsSig();
            core.addListener(settingsListener);
            core.ai.addListener(aiListener);
            showBubble();
            handler.removeCallbacks(watchdog);
            handler.postDelayed(watchdog, WATCHDOG_MS);
        }
        if (ACTION_SHOW.equals(action)) expandPanel();
        return START_STICKY;
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // поворот экрана в игре: подправить размеры и положение, сразу и ещё раз чуть позже (система обновляет метрики с задержкой)
        relayoutAfterScreenChange();
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                relayoutAfterScreenChange();
            }
        }, 400L);
    }

    @Override
    public void onDestroy() {
        running = false;
        started = false;
        if (instance == this) instance = null;
        core.ai.removeListener(aiListener);
        core.ai.clear();
        removeSafely(hintView);
        handler.removeCallbacksAndMessages(null);
        if (snapAnim != null) snapAnim.cancel();
        core.removeListener(settingsListener);
        removeBubble();
        removePanel();
        super.onDestroy();
    }

    private void shutdown() {
        running = false;
        handler.removeCallbacks(watchdog);
        try {
            if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
            else stopForeground(true);
        } catch (RuntimeException ignored) {
        }
        stopSelf();
    }

    // ------------------------------------------------------------------ уведомление

    private void createChannel() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel ch = new NotificationChannel(CHANNEL, "МОД работает", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Постоянное уведомление, пока включён плавающий МОД");
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        } catch (RuntimeException ignored) {
        }
    }

    private Notification buildNotification() {
        int imm = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent show = PendingIntent.getService(this, 1, new Intent(this, OverlayService.class).setAction(ACTION_SHOW), imm);
        PendingIntent stop = PendingIntent.getService(this, 2, new Intent(this, OverlayService.class).setAction(ACTION_STOP), imm);
        Intent openIntent = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent open = PendingIntent.getActivity(this, 3, openIntent, imm);
        Icon icon = Icon.createWithResource(this, R.drawable.ic_stat_ant);
        Notification.Builder b = new Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_ant)
            .setContentTitle("МОД работает")
            .setContentText("Нажмите, чтобы открыть панель поверх игры")
            .setContentIntent(show)
            .setOngoing(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_SERVICE);
        if (core.ai.showing()) {
            PendingIntent hide = PendingIntent.getService(this, 4, new Intent(this, OverlayService.class).setAction(ACTION_AI_CLEAR), imm);
            b.setContentTitle("ИИ-подсказки на экране").setContentText(core.ai.status());
            b.addAction(new Notification.Action.Builder(icon, "Скрыть подсказки", hide).build());
        } else {
            PendingIntent hint = PendingIntent.getService(this, 5, new Intent(this, OverlayService.class).setAction(ACTION_AI_HINT), imm);
            b.addAction(new Notification.Action.Builder(icon, "Подсказать", hint).build());
        }
        b.addAction(new Notification.Action.Builder(icon, "Приложение", open).build())
            .addAction(new Notification.Action.Builder(icon, "Выключить МОД", stop).build());
        return b.build();
    }

    private boolean aiNotified;

    /** Метки перерисовываются при каждом ответе ИИ; в уведомлении кнопка меняется («Подсказать» ↔ «Скрыть подсказки»). */
    private final Runnable aiListener = new Runnable() {
        @Override
        public void run() {
            if (hintView != null) hintView.invalidate();
            boolean a = core.ai.showing() || core.ai.busy();
            if (a != aiNotified) {
                aiNotified = a;
                refreshNotification();
            }
        }
    };

    private void refreshNotification() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            nm.notify(NOTIF_ID, buildNotification());
        } catch (RuntimeException ignored) {
        }
    }

    private boolean goForeground() {
        try {
            Notification n = buildNotification();
            if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(NOTIF_ID, n);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    // ------------------------------------------------------------------ экран и параметры окон

    @SuppressWarnings("deprecation")
    private void readScreen() {
        DisplayMetrics dm = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        screenW = dm.widthPixels;
        screenH = dm.heightPixels;
        density = dm.density > 0f ? dm.density : 1f;
    }

    private WindowManager.LayoutParams newParams(int w, int h) {
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(w, h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return lp;
    }

    private static int clampInt(int v, int lo, int hi) {
        if (hi < lo) return lo;
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private String settingsSig() {
        AppCore.Settings s = core.settings;
        return s.panelSize + "," + s.panelAlpha + "," + s.bubbleAlpha + "," + s.bubbleSize;
    }

    private final Runnable settingsListener = new Runnable() {
        @Override
        public void run() {
            // вызывается прямо из кадра рисования — применяем чуть позже, не внутри кадра
            if (applyPosted) return;
            applyPosted = true;
            handler.post(new Runnable() {
                @Override
                public void run() {
                    applyPosted = false;
                    applySettings();
                }
            });
        }
    };

    private void applySettings() {
        if (!started) return;
        String sig = settingsSig();
        if (sig.equals(appliedSig)) return;
        appliedSig = sig;
        if (panelShown) layoutPanel(true);
        if (bubbleShown) layoutBubble(true);
    }

    // ------------------------------------------------------------------ шарик

    private int bubbleHeightPx() {
        return Math.round((core.settings.bubbleSize + 8f) * density);
    }

    /** Ширина только под иконку и индикатор, без пустого места под текст. */
    private int bubbleWidthPx() {
        float hDp = bubbleHeightPx() / density;
        float iconDp = Math.min(hDp - 12f, 56f);
        return Math.round((iconDp + 30f) * density);
    }

    private void layoutBubble(boolean update) {
        if (bubbleLp == null) return;
        bubbleLp.width = bubbleWidthPx();
        bubbleLp.height = bubbleHeightPx();
        bubbleLp.alpha = core.settings.bubbleAlpha / 100f;
        clampBubble();
        if (update && bubble != null && bubble.isAttachedToWindow()) {
            try {
                wm.updateViewLayout(bubble, bubbleLp);
            } catch (RuntimeException ignored) {
            }
        }
    }

    private void clampBubble() {
        bubbleLp.x = clampInt(bubbleLp.x, 0, screenW - bubbleLp.width);
        bubbleLp.y = clampInt(bubbleLp.y, 0, screenH - bubbleLp.height);
    }

    private void showHints() {
        if (hintView == null) {
            hintView = new HintView(this, core.ai);
            hintLp = newParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
            hintLp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE; // касания идут в игру
            hintLp.x = 0;
            hintLp.y = 0;
        }
        if (!hintView.isAttachedToWindow()) addSafely(hintView, hintLp);
    }

    private void showBubble() {
        showHints(); // слой подсказок добавляется первым, чтобы шарик и панель были выше него
        if (bubble == null) {
            bubble = new BubbleView(this, core);
            bubble.setHost(new DragHost() {
                @Override
                public void onDragStart() {
                    if (snapAnim != null) snapAnim.cancel();
                    dragStartX = bubbleLp.x;
                    dragStartY = bubbleLp.y;
                }

                @Override
                public void onDragMove(float dx, float dy) {
                    bubbleLp.x = dragStartX + Math.round(dx);
                    bubbleLp.y = dragStartY + Math.round(dy);
                    clampBubble();
                    updateBubble();
                }

                @Override
                public void onDragEnd() {
                    snapBubble();
                }
            }, new Runnable() {
                @Override
                public void run() {
                    expandPanel();
                }
            });
        }
        int bw = bubbleWidthPx(), bh = bubbleHeightPx();
        if (bubbleLp == null) {
            bubbleLp = newParams(bw, bh);
            AppCore.Settings s = core.settings;
            if (s.bubbleX >= 0 && s.bubbleY >= 0) {
                bubbleLp.x = Math.round(s.bubbleX * density);
                bubbleLp.y = Math.round(s.bubbleY * density);
            } else {
                bubbleLp.x = screenW - bw - Math.round(EDGE_DP * density);
                bubbleLp.y = Math.round(screenH * 0.30f);
            }
        }
        layoutBubble(false);
        bubbleShown = true;
        addSafely(bubble, bubbleLp);
    }

    private void updateBubble() {
        if (bubble != null && bubble.isAttachedToWindow()) {
            try {
                wm.updateViewLayout(bubble, bubbleLp);
            } catch (RuntimeException ignored) {
            }
        }
    }

    /** После отпускания шарик прилипает к ближайшему краю экрана, положение запоминается. */
    private void snapBubble() {
        final int sz = bubbleLp.width;
        final int margin = Math.round(EDGE_DP * density);
        final int from = bubbleLp.x;
        final int to = (bubbleLp.x + bubbleLp.width / 2 < screenW / 2) ? margin : screenW - bubbleLp.width - margin;
        if (snapAnim != null) snapAnim.cancel();
        if (from == to) {
            rememberBubble();
            return;
        }
        snapAnim = ValueAnimator.ofInt(from, to);
        snapAnim.setDuration(180L);
        snapAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                if (bubbleLp == null) return;
                bubbleLp.x = (Integer) a.getAnimatedValue();
                clampBubble();
                updateBubble();
            }
        });
        snapAnim.start();
        // положение запоминаем сразу в конечной точке
        core.settings.bubbleX = Math.round(to / density);
        core.settings.bubbleY = Math.round(bubbleLp.y / density);
        core.saveIfChanged();
    }

    private void rememberBubble() {
        core.settings.bubbleX = Math.round(bubbleLp.x / density);
        core.settings.bubbleY = Math.round(bubbleLp.y / density);
        core.saveIfChanged();
    }

    private void removeBubble() {
        bubbleShown = false;
        removeSafely(bubble);
    }

    // ------------------------------------------------------------------ панель

    private float screenDpW() {
        return screenW / density;
    }

    private float screenDpH() {
        return screenH / density;
    }

    /** Размер панели в пикселях по выбранному размеру (малая, средняя, большая) и ориентации экрана. */
    private int[] panelSizePx() {
        float wDp = screenDpW(), hDp = screenDpH();
        int s = core.settings.panelSize;
        if (s < 0) s = 0;
        if (s > 2) s = 2;
        boolean land = wDp > hDp;
        float w, h;
        if (!land) {
            w = Math.min(new float[] {320f, 380f, 460f}[s], wDp * new float[] {0.82f, 0.92f, 0.98f}[s]);
            h = Math.min(new float[] {430f, 580f, 760f}[s], hDp * new float[] {0.50f, 0.68f, 0.88f}[s]);
        } else {
            w = Math.min(new float[] {330f, 440f, 600f}[s], wDp * new float[] {0.42f, 0.54f, 0.72f}[s]);
            h = Math.min(new float[] {260f, 320f, 400f}[s], hDp * new float[] {0.70f, 0.86f, 0.96f}[s]);
        }
        w = Math.max(Math.min(260f, wDp), Math.min(w, wDp));
        h = Math.max(Math.min(260f, hDp), Math.min(h, hDp));
        return new int[] {Math.round(w * density), Math.round(h * density)};
    }

    private void layoutPanel(boolean update) {
        if (panelLp == null) return;
        int[] sz = panelSizePx();
        panelLp.width = sz[0];
        panelLp.height = sz[1];
        panelLp.alpha = core.settings.panelAlpha / 100f;
        clampPanel();
        if (update && panel != null && panel.isAttachedToWindow()) {
            try {
                wm.updateViewLayout(panel, panelLp);
            } catch (RuntimeException ignored) {
            }
        }
    }

    private void clampPanel() {
        panelLp.x = clampInt(panelLp.x, 0, screenW - panelLp.width);
        panelLp.y = clampInt(panelLp.y, 0, screenH - panelLp.height);
    }

    private void expandPanel() {
        if (!started) return;
        if (snapAnim != null) snapAnim.cancel();
        if (panel == null) {
            panel = new AntView(this, core, shell);
            panel.setDragHost(new DragHost() {
                @Override
                public void onDragStart() {
                    dragStartX = panelLp.x;
                    dragStartY = panelLp.y;
                }

                @Override
                public void onDragMove(float dx, float dy) {
                    panelLp.x = dragStartX + Math.round(dx);
                    panelLp.y = dragStartY + Math.round(dy);
                    clampPanel();
                    if (panel.isAttachedToWindow()) {
                        try {
                            wm.updateViewLayout(panel, panelLp);
                        } catch (RuntimeException ignored) {
                        }
                    }
                }

                @Override
                public void onDragEnd() {
                    panelPlaced = true;
                }
            });
        }
        if (panelLp == null) panelLp = newParams(10, 10);
        removeBubble();
        // если панель уже была на экране — пересоздать окно, чтобы она оказалась выше остальных
        removeSafely(panel);
        layoutPanel(false);
        if (!panelPlaced && bubbleLp != null) {
            // первый раз открываем панель рядом с шариком
            int cx = bubbleLp.x + bubbleLp.width / 2;
            panelLp.x = cx < screenW / 2 ? bubbleLp.x : bubbleLp.x + bubbleLp.width - panelLp.width;
            panelLp.y = bubbleLp.y;
            clampPanel();
        } else {
            clampPanel();
        }
        panelShown = true;
        addSafely(panel, panelLp);
    }

    private void collapsePanel() {
        panelShown = false;
        removeSafely(panel);
        showBubble();
    }

    private void removePanel() {
        panelShown = false;
        removeSafely(panel);
    }

    // ------------------------------------------------------------------ окна

    private void addSafely(View v, WindowManager.LayoutParams lp) {
        if (v == null || lp == null) return;
        try {
            if (v.isAttachedToWindow()) wm.updateViewLayout(v, lp);
            else wm.addView(v, lp);
        } catch (RuntimeException e) {
            // окно уже добавлено или система отказала — сторожевой таймер попробует снова
        }
    }

    private void removeSafely(View v) {
        if (v == null) return;
        try {
            if (v.isAttachedToWindow()) wm.removeViewImmediate(v);
        } catch (RuntimeException ignored) {
        }
    }

    private void relayoutAfterScreenChange() {
        if (!started) return;
        int ow = screenW, oh = screenH;
        readScreen();
        if (ow == screenW && oh == screenH) return;
        if (bubbleLp != null) {
            // положение шарика переносим пропорционально
            if (ow > 0 && oh > 0) {
                bubbleLp.x = Math.round(bubbleLp.x * (screenW / (float) ow));
                bubbleLp.y = Math.round(bubbleLp.y * (screenH / (float) oh));
            }
            layoutBubble(true);
        }
        if (panelLp != null) {
            if (ow > 0 && oh > 0) {
                panelLp.x = Math.round(panelLp.x * (screenW / (float) ow));
                panelLp.y = Math.round(panelLp.y * (screenH / (float) oh));
            }
            layoutPanel(true);
        }
    }

    // ------------------------------------------------------------------ сторож

    private final Runnable watchdog = new Runnable() {
        @Override
        public void run() {
            if (!started) return;
            try {
                if (TestMode.isExpired()) { shutdown(); return; }
                deadlineTicks++;
                if (deadlineTicks % 3 == 0) TestMode.checkServerStatus(OverlayService.this, ru.antlegion.helper.ui.Config.LICENSE_API_URL, new Runnable() {
                    @Override public void run() { shutdown(); stopService(new Intent(OverlayService.this, CaptureService.class).setAction(CaptureService.ACTION_STOP)); }
                });
                check();
            } catch (RuntimeException ignored) {
            }
            handler.postDelayed(this, WATCHDOG_MS);
        }
    };

    private void check() {
        if (!Settings.canDrawOverlays(this)) {
            Sys.toast(this, "МОД выключен: отозвано разрешение «Поверх других приложений»");
            shutdown();
            return;
        }
        relayoutAfterScreenChange();
        if (hintView != null && !hintView.isAttachedToWindow()) addSafely(hintView, hintLp);
        if (panelShown) {
            if (panel != null && !panel.isAttachedToWindow()) addSafely(panel, panelLp);
        } else if (bubbleShown) {
            if (bubble != null && !bubble.isAttachedToWindow()) addSafely(bubble, bubbleLp);
        } else {
            showBubble();
        }
    }

    // ------------------------------------------------------------------ Platform для панели

    private final class OverlayPlatform implements Shell.Platform {
        @Override
        public boolean isOverlay() {
            return true;
        }

        @Override
        public void openUrl(String url) {
            Sys.openUrl(OverlayService.this, url);
        }

        @Override
        public void toast(String text) {
            Sys.toast(OverlayService.this, text);
        }

        @Override
        public boolean modRunning() {
            return true;
        }

        @Override
        public boolean overlayAllowed() {
            return true;
        }

        @Override
        public void modStart() {
        }

        @Override
        public void modStop() {
            handler.post(new Runnable() {
                @Override
                public void run() {
                    shutdown();
                }
            });
        }

        @Override
        public void collapse() {
            handler.post(new Runnable() {
                @Override
                public void run() {
                    collapsePanel();
                }
            });
        }

        @Override
        public void requestOverlayPermission() {
            Sys.overlayPermission(OverlayService.this);
        }

        @Override
        public void requestBatterySettings() {
            Sys.batterySettings(OverlayService.this);
        }

        @Override
        public void checkUpdates() {
            Sys.toast(OverlayService.this, "Проверка обновлений доступна в настройках приложения");
        }

        @Override
        public String version() {
            return Sys.version(OverlayService.this);
        }

        @Override
        public void copyText(String text) {
            Sys.copy(OverlayService.this, text);
        }

        @Override
        public String pasteText() {
            String t = Sys.paste(OverlayService.this);
            if (t == null) Sys.toast(OverlayService.this, "Из окна МОД буфер обмена недоступен — откройте импорт в самом приложении");
            return t;
        }

        @Override
        public boolean captureRunning() {
            return ScreenCapture.get().isActive();
        }

        @Override
        public void captureStart() {
            // системный запрос показывает только окно приложения: открываем его и сразу возвращаемся в игру
            Sys.start(OverlayService.this, new Intent(OverlayService.this, MainActivity.class)
                .setAction(MainActivity.ACTION_CAPTURE).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP));
        }

        @Override
        public void captureStop() {
            ScreenCapture.get().stop(OverlayService.this);
            try {
                startService(new Intent(OverlayService.this, CaptureService.class).setAction(CaptureService.ACTION_STOP));
            } catch (RuntimeException ignored) {
            }
        }

        @Override
        public void captureSnapshot() {
            // на время снимка прячем шарик и панель, чтобы они не попали в кадр
            ScreenCapture.snapshot(OverlayService.this, new Runnable() {
                @Override
                public void run() {
                    setOverlayVisible(false);
                }
            }, new Runnable() {
                @Override
                public void run() {
                    setOverlayVisible(true);
                }
            }, 700L);
        }

        @Override
        public String captureStatus() {
            return ScreenCapture.get().status();
        }

        @Override
        public void captureDeleteSnapshots() {
            ScreenCapture.cleanSnapshotsAsync(OverlayService.this);
        }
    }

    private void setOverlayVisible(boolean visible) {
        int v = visible ? View.VISIBLE : View.INVISIBLE;
        if (panel != null) panel.setVisibility(v);
        if (bubble != null) bubble.setVisibility(v);
        if (hintView != null) hintView.setVisibility(v);
    }
}
