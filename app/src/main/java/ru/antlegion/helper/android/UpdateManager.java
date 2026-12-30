package ru.antlegion.helper.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.net.ssl.HttpsURLConnection;

/** Безопасная проверка и установка обновлений VI-MIX с собственного HTTPS-сервера. */
final class UpdateManager {
    private static final String HOST = "vi-mix.ru";
    private static final String BASE = "https://" + HOST + "/updates/mivix/";
    private static final String PENDING_APK = "mivix-update.apk";
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();

    private final MainActivity activity;

    UpdateManager(MainActivity activity) {
        this.activity = activity;
    }

    private static final String LAST_AUTO_CHECK = "mivix_last_auto_update_check";
    private static final long AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L;

    void check() {
        check(false);
    }

    /** Тихая автоматическая проверка не чаще одного раза в 6 часов. */
    void checkOnLaunch() {
        long last = activity.getSharedPreferences("mivix_updates", Context.MODE_PRIVATE)
            .getLong(LAST_AUTO_CHECK, 0L);
        if (System.currentTimeMillis() - last < AUTO_CHECK_INTERVAL_MS) return;
        check(true);
    }

    private void check(final boolean automatic) {
        if (!automatic) Sys.toast(activity, "Проверяем обновления…");
        WORKER.execute(new Runnable() {
            @Override public void run() {
                try {
                    HttpsURLConnection c = open(BASE + "latest.json?check=" + System.currentTimeMillis());
                    JSONObject json;
                    try {
                        byte[] bytes = readLimited(c.getInputStream(), 65536);
                        json = new JSONObject(new String(bytes, "UTF-8"));
                    } finally {
                        c.disconnect();
                    }
                    final long remote = json.getLong("versionCode");
                    final String description = json.optString("description", "Доступно новое обновление.");
                    final String apkName = json.getString("apk");
                    final String expectedSha = json.optString("sha256", "");
                    if (remote < 1) throw new IllegalStateException("Некорректный номер версии");
                    if (apkName.length() == 0 || !apkName.matches("[A-Za-z0-9._-]+")) {
                        throw new IllegalStateException("Некорректное имя APK");
                    }
                    if (!expectedSha.matches("(?i)[a-f0-9]{64}")) {
                        throw new IllegalStateException("Некорректная SHA-256 APK");
                    }
                    activity.getSharedPreferences("mivix_updates", Context.MODE_PRIVATE)
                        .edit().putLong(LAST_AUTO_CHECK, System.currentTimeMillis()).apply();

                    if (remote <= installedVersion()) {
                        if (!automatic) {
                            activity.runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    Sys.toast(activity, "У вас установлена последняя версия");
                                }
                            });
                        }
                        return;
                    }
                    activity.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (activity.isFinishing() || activity.isDestroyed()) return;
                            new AlertDialog.Builder(activity)
                                .setTitle("Доступно обновление")
                                .setMessage(description)
                                .setNegativeButton("Позже", null)
                                .setPositiveButton("Установить", (dialog, which) -> download(apkName, expectedSha))
                                .show();
                        }
                    });
                } catch (final Exception e) {
                    if (!automatic) {
                        activity.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                Sys.toast(activity, "Не удалось проверить обновления: " + safeMessage(e));
                            }
                        });
                    }
                }
            }
        });
    }

    void resumePendingInstall() {
        File apk = new File(activity.getCacheDir(), PENDING_APK);
        if (!apk.isFile() || apk.length() == 0) return;
        if (Build.VERSION.SDK_INT >= 26 && !activity.getPackageManager().canRequestPackageInstalls()) return;
        install(apk);
    }

    private long installedVersion() throws Exception {
        PackageInfo info = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
        return Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
    }

    private void download(final String apkName, final String expectedSha) {
        Sys.toast(activity, "Загружаем обновление…");
        WORKER.execute(new Runnable() {
            @Override public void run() {
                File target = new File(activity.getCacheDir(), PENDING_APK);
                try {
                    HttpsURLConnection c = open(BASE + apkName);
                    try (InputStream in = new BufferedInputStream(c.getInputStream());
                         OutputStream out = new FileOutputStream(target)) {
                        byte[] buffer = new byte[16384];
                        int n;
                        long total = 0;
                        while ((n = in.read(buffer)) != -1) {
                            total += n;
                            if (total > 100L * 1024L * 1024L) throw new IllegalStateException("APK слишком большой");
                            out.write(buffer, 0, n);
                        }
                        out.flush();
                    } finally {
                        c.disconnect();
                    }
                    if (target.length() < 1024) throw new IllegalStateException("Загруженный APK повреждён");
                    String actualSha = sha256(target);
                    if (!actualSha.equalsIgnoreCase(expectedSha)) {
                        throw new SecurityException("SHA-256 APK не совпадает с сервером");
                    }
                    activity.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            install(target);
                        }
                    });
                } catch (final Exception e) {
                    target.delete();
                    activity.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            Sys.toast(activity, "Не удалось загрузить обновление: " + safeMessage(e));
                        }
                    });
                }
            }
        });
    }

    private void install(File apk) {
        if (Build.VERSION.SDK_INT >= 26 && !activity.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(activity)
                .setTitle("Разрешение на установку")
                .setMessage("Разрешите VI-MIX устанавливать обновления. После возврата приложение продолжит установку.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Открыть настройки", (dialog, which) -> {
                    Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + activity.getPackageName()));
                    activity.startActivity(i);
                }).show();
            return;
        }
        try {
            PackageInstaller installer = activity.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(activity.getPackageName());
            int id = installer.createSession(params);
            PackageInstaller.Session session = installer.openSession(id);
            try (InputStream in = new FileInputStream(apk);
                 OutputStream out = session.openWrite("mivix.apk", 0, apk.length())) {
                byte[] buffer = new byte[16384];
                int n;
                while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                session.fsync(out);
            }
            Intent status = new Intent(activity, MainActivity.class)
                .setAction(MainActivity.ACTION_INSTALL_STATUS)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            int flags = PendingFlags.mutableUpdateCurrent();
            android.app.PendingIntent pending = android.app.PendingIntent.getActivity(activity, 6403, status, flags);
            session.commit(pending.getIntentSender());
            session.close();
            apk.delete();
            Sys.toast(activity, "Передали APK системному установщику");
        } catch (Exception e) {
            Sys.toast(activity, "Не удалось запустить установку: " + safeMessage(e));
        }
    }

    private static String sha256(File file) throws Exception {
        java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[16384];
            int n;
            while ((n = in.read(buffer)) != -1) digest.update(buffer, 0, n);
        }
        StringBuilder result = new StringBuilder(64);
        for (byte b : digest.digest()) result.append(String.format(java.util.Locale.US, "%02x", b & 0xff));
        return result.toString();
    }

    private static HttpsURLConnection open(String address) throws Exception {
        URL url = new URL(address);
        if (!"https".equals(url.getProtocol()) || !HOST.equals(url.getHost())) {
            throw new SecurityException("Недопустимый адрес сервера обновлений");
        }
        HttpsURLConnection c = (HttpsURLConnection) url.openConnection();
        c.setConnectTimeout(12000);
        c.setReadTimeout(20000);
        c.setInstanceFollowRedirects(false);
        c.setRequestProperty("User-Agent", "VI-MIX-Updater");
        c.setRequestProperty("Cache-Control", "no-cache, no-store, max-age=0");
        c.setRequestProperty("Pragma", "no-cache");
        int code = c.getResponseCode();
        if (code != HttpURLConnection.HTTP_OK) {
            c.disconnect();
            throw new IllegalStateException("Сервер ответил кодом " + code);
        }
        return c;
    }

    private static byte[] readLimited(InputStream in, int max) throws Exception {
        try (InputStream input = in; java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            byte[] b = new byte[4096];
            int n;
            while ((n = input.read(b)) != -1) {
                if (out.size() + n > max) throw new IllegalStateException("Ответ сервера слишком большой");
                out.write(b, 0, n);
            }
            return out.toByteArray();
        }
    }

    private static String safeMessage(Exception e) {
        String m = e.getMessage();
        return m == null || m.length() == 0 ? "ошибка соединения" : m;
    }

    private static final class PendingFlags {
        static int mutableUpdateCurrent() {
            return android.app.PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= 31 ? android.app.PendingIntent.FLAG_MUTABLE : 0);
        }
    }
}
