package ru.antlegion.helper.android;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.ColorDrawable;\nimport android.graphics.Color;\nimport android.os.Handler;\nimport android.os.Looper;\nimport android.view.Gravity;\nimport android.widget.TextView;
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

    private AppCore core;
    private Shell shell;
    private AntView view;
    private boolean pendingStart;
    private boolean pendingCapture, captureFromOverlay;\n    private boolean expiredScreen;\n    private final Handler deadlineHandler = new Handler(Looper.getMainLooper());\n    private int deadlineTicks;\n    private final Runnable deadlineWatch = new Runnable() {\n        @Override public void run() {\n            if (TestMode.isExpired()) showExpired();\n            else {\n                deadlineTicks++;\n                if (deadlineTicks % 5 == 0) TestMode.checkServerStatus(ru.antlegion.helper.ui.Config.LICENSE_API_URL, new Runnable() {\n                    @Override public void run() { showExpired(); }\n                });\n                deadlineHandler.postDelayed(this, 1000L);\n            }\n        }\n    };

    private final Runnable barsListener = new Runnable() {
        @Override
        public void run() {
            applyBars();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        core = App.core(this);
        shell = new Shell(core, this);
        view = new AntView(this, core, shell);
        setContentView(view);
        applyBars();
        handleIntent(getIntent());
    }

    private void showExpired() {\n        if (expiredScreen) return;\n        expiredScreen = true;\n        deadlineHandler.removeCallbacks(deadlineWatch);\n        stopService(new Intent(this, OverlayService.class));\n        stopService(new Intent(this, CaptureService.class).setAction(CaptureService.ACTION_STOP));\n        TextView message = new TextView(this);\n        message.setText("ТЕСТИРОВАНИЕ ЗАВЕРШЕНО\\n\\nДоступ к приложению закрыт.");\n        message.setTextColor(Color.WHITE);\n        message.setTextSize(22f);\n        message.setGravity(Gravity.CENTER);\n        message.setPadding(32, 32, 32, 32);\n        message.setBackgroundColor(Color.rgb(28, 19, 12));\n        setContentView(message);\n    }\n\n    private void handleIntent(Intent i) {
        if (i != null && ACTION_CAPTURE.equals(i.getAction())) {
            pendingCapture = true;
            captureFromOverlay = true;
            i.setAction(null);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        core.addListener(barsListener);
        applyBars();
    }

    @Override
    protected void onStop() {
        core.removeListener(barsListener);
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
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
        String s = core.store.get("crash.last", "");
        if (s == null || s.length() == 0) return;
        core.store.put("crash.last", "");
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("Ant Helper: отчёт об ошибке", s));
            Sys.toast(this, "Прошлый запуск завершился ошибкой. Отчёт скопирован — вставьте его в чат с Claude");
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    @SuppressWarnings("deprecation")
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_CAPTURE) return;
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
    public void modStart() {\n        if (TestMode.isExpired() || expiredScreen) { showExpired(); return; }
        if (!Settings.canDrawOverlays(this)) {
            pendingStart = true;
            Sys.toast(this, "Включите «Поверх других приложений» для Ant Legion Helper и вернитесь назад");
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

    private void launchService() {\n        if (TestMode.isExpired() || expiredScreen) { showExpired(); return; }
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
    public void captureStart() {\n        if (TestMode.isExpired() || expiredScreen) { showExpired(); return; }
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
        ScreenCapture.snapshot(this, null, null, 600L);
    }

    @Override
    public String captureStatus() {
        return ScreenCapture.get().status();
    }

    @Override
    public void captureDeleteSnapshots() {
        ScreenCapture.cleanSnapshotsAsync(this);
    }
}
