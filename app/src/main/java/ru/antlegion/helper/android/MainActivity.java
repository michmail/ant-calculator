package ru.antlegion.helper.android;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.ColorDrawable;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.TextView;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.Window;

import ru.antlegion.helper.ui.AppCore;
import ru.antlegion.helper.ui.Shell;
import ru.antlegion.helper.ui.Theme;

/** Окно приложения: главный экран с кнопкой «МОД», калькулятор, тетрамино и настройки. */
public class MainActivity extends Activity implements Shell.Platform {
    private static final int REQ_NOTIF = 71;
    private static final int REQ_CAPTURE = 72;
    /** Действие: служба МОД просит показать системный запрос на захват экрана. */
    public static final String ACTION_CAPTURE = "ru.antlegion.helper.action.ASK_CAPTURE";
    public static final String ACTION_INSTALL_STATUS = "ru.antlegion.helper.action.INSTALL_STATUS";

    private AppCore core;
    private Shell shell;
    private AntView view;
    private UpdateManager updateManager;
    private boolean pendingStart;
    private boolean pendingCapture, captureFromOverlay;
    private boolean expiredScreen;
    private final Handler deadlineHandler = new Handler(Looper.getMainLooper());
    private int deadlineTicks;
    private final Runnable deadlineWatch = new Runnable() {
        @Override public void run() {
            if (TestMode.isExpired()) showExpired();
            else {
                deadlineTicks++;
                if (deadlineTicks % 5 == 0) TestMode.checkServerStatus(MainActivity.this, ru.antlegion.helper.ui.Config.LICENSE_API_URL, new Runnable() {
                    @Override public void run() { showExpired(); }
                });
                deadlineHandler.postDelayed(this, 1000L);
            }
        }
    };

    private final Runnable barsListener = new Runnable() {
        @Override
        public void run() {
            applyBars();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TestMode.ensureAccess(this, new Runnable() {
            @Override public void run() { startApplication(savedInstanceState); }
        });
    }

    private void startApplication(Bundle savedInstanceState) {
        if (isFinishing() || view != null) return;
        core = App.core(this);
        shell = new Shell(core, this);
        view = new AntView(this, core, shell);
        updateManager = new UpdateManager(this);
        setContentView(view);
        updateManager.checkOnLaunch();
        applyBars();
        handleIntent(getIntent());
        deadlineHandler.removeCallbacks(deadlineWatch);
        deadlineHandler.post(deadlineWatch);
        TestMode.checkServerStatus(this, ru.antlegion.helper.ui.Config.LICENSE_API_URL, new Runnable() {
            @Override public void run() { showExpired(); }
        });
    }

    private void showExpired() {
        if (expiredScreen) return;
        expiredScreen = true;
        deadlineHandler.removeCallbacks(deadlineWatch);
        stopService(new Intent(this, OverlayService.class));
        stopService(new Intent(this, CaptureService.class).setAction(CaptureService.ACTION_STOP));
        TextView message = new TextView(this);
        message.setText("СРОК ДОСТУПА ЗАКОНЧИЛСЯ\n\nПодписка истекла или токен был отозван. Откройте приложение заново и введите действующий токен.");
        message.setTextColor(Color.WHITE);
        message.setTextSize(22f);
        message.setGravity(Gravity.CENTER);
        message.setPadding(32, 32, 32, 32);
        message.setBackgroundColor(Color.rgb(28, 19, 12));
        setContentView(message);
    }

    private void handleIntent(Intent i) {
        if (i != null && ACTION_CAPTURE.equals(i.getAction())) {
            pendingCapture = true;
            captureFromOverlay = true;
            i.setAction(null);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (core != null) core.addListener(barsListener);
        deadlineHandler.removeCallbacks(deadlineWatch);
        if (view != null) deadlineHandler.post(deadlineWatch);
        if (core != null) applyBars();
    }

    @Override
    protected void onStop() {
        deadlineHandler.removeCallbacks(deadlineWatch);
        if (core != null) core.removeListener(barsListener);
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (view != null && TestMode.isExpired()) { showExpired(); return; }
        if (view == null || shell == null) return;
        if (updateManager != null) updateManager.resumePendingInstall();
        if (pendingCapture) {
            pendingCapture = false;
            captureStart();
        } else if (pendingStart && Settings.canDrawOverlays(this)) {
            pendingStart = false;
            modStart();
        } else {
            view.invalidate();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) reportCrash();
    }

    /** Если прошлый запуск закончился ошибкой — копируем отчёт в буфер обмена, чтобы его можно было прислать. */
    private void reportCrash() {
        if (core == null) return;
        String s = core.store.get("crash.last", "");
        if (s == null || s.length() == 0) return;
        core.store.put("crash.last", "");
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("VI-MIX: отчёт об ошибке", s));
            Sys.toast(this, "Прошлый запуск завершился ошибкой. Отчёт скопирован — вставьте его в чат с Claude");
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
        if (ACTION_INSTALL_STATUS.equals(intent.getAction())) {
            int status = intent.getIntExtra(android.content.pm.PackageInstaller.EXTRA_STATUS,
                android.content.pm.PackageInstaller.STATUS_FAILURE);
            if (status == android.content.pm.PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirmation;
                if (Build.VERSION.SDK_INT >= 33) {
                    confirmation = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
                } else {
                    confirmation = intent.getParcelableExtra(Intent.EXTRA_INTENT);
                }
                if (confirmation != null) startActivity(confirmation);
            } else if (status == android.content.pm.PackageInstaller.STATUS_SUCCESS) {
                Sys.toast(this, "VI-MIX успешно обновлён");
            } else if (status != android.content.pm.PackageInstaller.STATUS_FAILURE_ABORTED) {
                Sys.toast(this, "Системный установщик не смог обновить VI-MIX");
            }
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_CAPTURE) return;
        if (TestMode.isExpired() || expiredScreen) { showExpired(); return; }
        if (resultCode == RESULT_OK && data != null) {
            try {
                Intent i = new Intent(this, CaptureService.class).setAction(CaptureService.ACTION_START)
                    .putExtra(CaptureService.EXTRA_CODE, resultCode)
                    .putExtra(CaptureService.EXTRA_DATA, data);
                startForegroundService(i);
            } catch (RuntimeException e) {
                Sys.toast(this, "Не удалось включить захват экрана");
            }
        } else {
            Sys.toast(this, "Захват экрана не разрешён");
        }
        view.invalidate();
        if (captureFromOverlay) {
            captureFromOverlay = false;
            moveTaskToBack(true);
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (shell.canGoBack()) {
            shell.requestBack();
        } else if (OverlayService.isRunning()) {
            moveTaskToBack(true);
        } else {
            super.onBackPressed();
        }
    }

    /** Цвет строки состояния и панели навигации — как у приложения; значки светлые или тёмные по теме. */
    @SuppressWarnings("deprecation")
    private void applyBars() {
        Window w = getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Theme.BG));
        w.setStatusBarColor(Theme.BG);
        w.setNavigationBarColor(Theme.BG);
        View d = w.getDecorView();
        int flags = d.getSystemUiVisibility();
        if (core.settings.dark) {
            flags &= ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        } else {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        d.setSystemUiVisibility(flags);
    }

    // ------------------------------------------------------------------ запуск МОД

    private boolean needNotifPermission() {
        return Build.VERSION.SDK_INT >= 33
            && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void modStart() {
        if (TestMode.isExpired() || expiredScreen) { showExpired(); return; }
        if (TestMode.isExpired() || expiredScreen) { showExpired(); return; }
        if (!Settings.canDrawOverlays(this)) {
            pendingStart = true;
            Sys.toast(this, "Включите «Поверх других приложений» для VI-MIX и вернитесь назад");
            Sys.overlayPermission(this);
            return;
        }
        if (needNotifPermission() && !"1".equals(core.store.get("asked.notif", "0"))) {
            // без уведомлений служба тоже работает, но с ними МОД проще вернуть; спрашиваем один раз
            core.store.put("asked.notif", "1");
            pendingStart = false;
            requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
            return;
        }
        launchService();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIF) launchService();
    }

    private void launchService() {
        if (TestMode.isExpired() || expiredScreen) { showExpired(); return; }
        if (TestMode.isExpired() || expiredScreen) { showExpired(); return; }
        try {
            Intent i = new Intent(this, OverlayService.class).setAction(OverlayService.ACTION_START);
            startForegroundService(i);
        } catch (RuntimeException e) {
            Sys.toast(this, "Не удалось запустить МОД. Проверьте разрешения приложения в настройках телефона.");
            return;
        }
        Sys.toast(this, "МОД включён. Нажмите на шарик, чтобы открыть панель");
        view.invalidate();
        moveTaskToBack(true);
    }

    @Override
    public void modStop() {
        try {
            startService(new Intent(this, OverlayService.class).setAction(OverlayService.ACTION_STOP));
        } catch (RuntimeException ignored) {
        }
        // служба закрывается чуть позже — обновим экран после этого
        view.postDelayed(new Runnable() {
            @Override
            public void run() {
                view.invalidate();
            }
        }, 400L);
    }

    // ------------------------------------------------------------------ Shell.Platform

    @Override
    public boolean isOverlay() {
        return false;
    }

    @Override
    public void openUrl(String url) {
        Sys.openUrl(this, url);
    }

    @Override
    public void toast(String text) {
        Sys.toast(this, text);
    }

    @Override
    public boolean modRunning() {
        return OverlayService.isRunning();
    }

    @Override
    public boolean overlayAllowed() {
        return Settings.canDrawOverlays(this);
    }

    @Override
    public void collapse() {
    }

    @Override
    public void requestOverlayPermission() {
        Sys.overlayPermission(this);
    }

    @Override
    public void requestBatterySettings() {
        Sys.batterySettings(this);
    }

    public void checkUpdates() {
        if (updateManager != null) updateManager.check();
    }

    @Override
    public String version() {
        return Sys.version(this);
    }

    @Override
    public void copyText(String text) {
        Sys.copy(this, text);
    }

    @Override
    public String pasteText() {
        return Sys.paste(this);
    }

    @Override
    public boolean captureRunning() {
        return ScreenCapture.get().isActive();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void captureStart() {
        if (TestMode.isExpired() || expiredScreen) { showExpired(); return; }
        if (TestMode.isExpired() || expiredScreen) { showExpired(); return; }
        try {
            MediaProjectionManager m = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            startActivityForResult(m.createScreenCaptureIntent(), REQ_CAPTURE);
        } catch (RuntimeException e) {
            Sys.toast(this, "На этом телефоне запрос на захват экрана недоступен");
        }
    }

    @Override
    public void captureStop() {
        ScreenCapture.get().stop(this);
        try {
            startService(new Intent(this, CaptureService.class).setAction(CaptureService.ACTION_STOP));
        } catch (RuntimeException ignored) {
        }
        view.invalidate();
    }

    @Override
    public void captureSnapshot() {
        ScreenCapture.snapshot(this, null, null, 250L);
    }

    @Override
    public void captureDeleteSnapshots() {
        ScreenCapture.cleanSnapshotsAsync(this);
    }

    @Override
    public String captureStatus() {
        return ScreenCapture.get().status();
    }

}
