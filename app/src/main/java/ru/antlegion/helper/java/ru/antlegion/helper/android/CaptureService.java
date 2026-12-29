package ru.antlegion.helper.android;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.IBinder;
import android.os.Handler;
import android.os.Looper;

import ru.antlegion.helper.R;

/**
 * Служба переднего плана для захвата экрана. Android требует, чтобы MediaProjection жил в службе
 * с типом mediaProjection и видимым уведомлением.
 */
public class CaptureService extends Service {
    public static final String ACTION_START = "ru.antlegion.helper.action.CAPTURE_START";
    public static final String ACTION_STOP = "ru.antlegion.helper.action.CAPTURE_STOP";
    public static final String EXTRA_CODE = "code";
    public static final String EXTRA_DATA = "data";

    private static final String CHANNEL = "capture_service";
    private static final int NOTIF_ID = 1002;
    private final Handler deadlineHandler = new Handler(Looper.getMainLooper());
    private int deadlineTicks;
    private final Runnable deadlineWatch = new Runnable() {
        @Override public void run() {
            if (TestMode.isExpired()) { ScreenCapture.get().stop(CaptureService.this); leave(); return; }
            deadlineTicks++;
            if (deadlineTicks % 5 == 0) TestMode.checkServerStatus(CaptureService.this, ru.antlegion.helper.ui.Config.LICENSE_API_URL, new Runnable() {
                @Override public void run() { ScreenCapture.get().stop(CaptureService.this); leave(); }
            });
            deadlineHandler.postDelayed(this, 1000L);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        deadlineHandler.post(deadlineWatch);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (TestMode.isExpired()) { ScreenCapture.get().stop(this); leave(); return START_NOT_STICKY; }
        if (action == null || ACTION_STOP.equals(action)) {
            ScreenCapture.get().stop(this);
            leave();
            return START_NOT_STICKY;
        }
        if (!goForeground()) {
            ScreenCapture.get().stop(this);
            leave();
            return START_NOT_STICKY;
        }
        int code = intent.getIntExtra(EXTRA_CODE, 0);
        Intent data = intent.getParcelableExtra(EXTRA_DATA);
        if (data == null || !ScreenCapture.get().start(this, code, data)) {
            Sys.toast(this, "Не удалось включить захват экрана");
            leave();
            return START_NOT_STICKY;
        }
        Sys.toast(this, "Захват экрана включён");
        return START_NOT_STICKY;
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        ScreenCapture.get().onScreenChanged(this);
    }

    @Override
    public void onDestroy() {
        deadlineHandler.removeCallbacks(deadlineWatch);
        ScreenCapture.get().stop(this);
        super.onDestroy();
    }

    private void leave() {
        try {
            if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
            else stopForeground(true);
        } catch (RuntimeException ignored) {
        }
        stopSelf();
    }

    private boolean goForeground() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Захват экрана", NotificationManager.IMPORTANCE_LOW));
            }
            int imm = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
            PendingIntent stop = PendingIntent.getService(this, 4, new Intent(this, CaptureService.class).setAction(ACTION_STOP), imm);
            Icon icon = Icon.createWithResource(this, R.drawable.ic_stat_ant);
            Notification n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_ant)
                .setContentTitle("Захват экрана включён")
                .setContentText("Кадры остаются на телефоне")
                .setOngoing(true)
                .setShowWhen(false)
                .addAction(new Notification.Action.Builder(icon, "Выключить", stop).build())
                .build();
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            else startForeground(NOTIF_ID, n);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
