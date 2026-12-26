package ru.antlegion.helper.android;

import android.content.Context;
import android.provider.Settings;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Проверка срока доступа к приложению. */
public final class TestMode {
    private TestMode() {}
    // 28.12.2026 13:00 Europe/Moscow = 10:00 UTC.
    private static final long DEADLINE_UTC_MS = 1798452000000L;
    private static volatile boolean statusCheckInFlight;

    public static boolean isExpired() {
        return System.currentTimeMillis() >= DEADLINE_UTC_MS;
    }

    /** Проверяет статус лицензии на сервере; недоступность сервера трактуется как запрет доступа. */
    public static void checkServerStatus(final String endpoint, final Runnable onExpired) {
        if (endpoint == null || endpoint.trim().length() == 0 || statusCheckInFlight) return;
        statusCheckInFlight = true;
        new Thread(new Runnable() {
            @Override public void run() {
                HttpURLConnection connection = null;
                try {
                    URL url = new URL(endpoint.replaceAll("/+$", "") + "/license/status");
                    connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("GET");
                    connection.setConnectTimeout(5000);
                    connection.setReadTimeout(5000);
                    int code = connection.getResponseCode();
                    if (code < 200 || code >= 300) throw new IllegalStateException("HTTP " + code);
                    BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), "UTF-8"));
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) response.append(line);
                    reader.close();
                    JSONObject json = new JSONObject(response.toString());
                    if ((!json.optBoolean("allowed", false)
                        || !"active".equalsIgnoreCase(json.optString("status", ""))) && onExpired != null) {
                        new Handler(Looper.getMainLooper()).post(onExpired);
                    }
                } catch (Exception ignored) {
                    if (onExpired != null) new Handler(Looper.getMainLooper()).post(onExpired);
                } finally {
                    if (connection != null) connection.disconnect();
                    statusCheckInFlight = false;
                }
            }
        }, "ant-license-check").start();
    }
}
