package ru.antlegion.helper.android;

import android.content.Context;
import android.provider.Settings;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Учёт уникальных установок и локальный дедлайн тестирования. */
public final class TestMode {
    private TestMode() {}

    // 28.12.2026 13:00 Europe/Moscow = 10:00 UTC.
    private static final long DEADLINE_UTC_MS = 1798452000000L;
    private static volatile int visitorCount = -1;
    private static volatile boolean statusCheckInFlight;

    public static boolean isExpired() {
        return System.currentTimeMillis() >= DEADLINE_UTC_MS;
    }


    /** Серверное время/состояние — дополнительная защита от перевода часов телефона. */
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
                    if (code >= 200 && code < 300) {
                        BufferedReader reader = new BufferedReader(
                            new InputStreamReader(connection.getInputStream(), "UTF-8"));
                        StringBuilder response = new StringBuilder();
                        String line;
                        while ((line = reader.readLine()) != null) response.append(line);
                        reader.close();
                        if (( !new JSONObject(response.toString()).optBoolean("allowed", false) || !"active".equalsIgnoreCase(new JSONObject(response.toString()).optString("status", "")) ) && onExpired != null) {
                            new Handler(Looper.getMainLooper()).post(onExpired);
                        }
                    } else if (onExpired != null) {
                        new Handler(Looper.getMainLooper()).post(onExpired);
                    }
                } catch (Exception ignored) {
                    if (onExpired != null) new Handler(Looper.getMainLooper()).post(onExpired);
                } finally {
                    if (connection != null) connection.disconnect();
                    statusCheckInFlight = false;
                }
            }
        }, "ant-test-deadline").start();
    }

    public static String visitorCountText() {
        return visitorCount < 0 ? "—" : String.valueOf(visitorCount);
    }

    public static void registerVisit(Context context, final Runnable onUpdated) {
        final String endpoint = ru.antlegion.helper.ui.Config.TEST_API_URL;
        if (endpoint == null || endpoint.trim().length() == 0 || isExpired()) return;
        final String deviceId = Settings.Secure.getString(
            context.getContentResolver(), Settings.Secure.ANDROID_ID);
        if (deviceId == null || deviceId.length() == 0) return;

        new Thread(new Runnable() {
            @Override public void run() {
                HttpURLConnection connection = null;
                try {
                    URL url = new URL(endpoint.replaceAll("/+$", "") + "/visit");
                    connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("POST");
                    connection.setConnectTimeout(8000);
                    connection.setReadTimeout(8000);
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                    JSONObject payload = new JSONObject();
                    payload.put("id", deviceId);
                    byte[] bytes = payload.toString().getBytes("UTF-8");
                    connection.setFixedLengthStreamingMode(bytes.length);
                    OutputStream out = connection.getOutputStream();
                    out.write(bytes);
                    out.close();
                    int code = connection.getResponseCode();
                    InputStream stream = code >= 200 && code < 300
                        ? connection.getInputStream() : connection.getErrorStream();
                    if (stream == null) return;
                    BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) response.append(line);
                    reader.close();
                    if (code >= 200 && code < 300) {
                        JSONObject result = new JSONObject(response.toString());
                        visitorCount = result.optInt("count", visitorCount);
                        if (onUpdated != null) new Handler(Looper.getMainLooper()).post(onUpdated);
                    }
                } catch (Exception ignored) {
                } finally {
                    if (connection != null) connection.disconnect();
                }
            }
        }, "ant-test-analytics").start();
    }
}
