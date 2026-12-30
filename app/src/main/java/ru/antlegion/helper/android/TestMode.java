package ru.antlegion.helper.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

/** Серверная проверка персонального токена VI-MIX. */
public final class TestMode {
    private static final String PREFS = "mivix_license";
    private static final String TOKEN = "token";
    private static final String EXPIRY = "expires_at";
    private static final String ROLE = "role";
    private static final String LAST_CHECK = "last_check";
    private static final long CHECK_INTERVAL = 5 * 60 * 1000L;
    private static volatile boolean expired = true;
    private static volatile Context appContext;

    private TestMode() {}

    public static void initialize(Context context) {
        appContext = context.getApplicationContext();
    }

    public static boolean isExpired() {
        Context c = appContext;
        if (c == null) return true;
        SharedPreferences p = prefs(c);
        String token = p.getString(TOKEN, "");
        String role = p.getString(ROLE, "");
        long expiry = p.getLong(EXPIRY, 0L);
        if (token.trim().isEmpty()) expired = true;
        else if ("admin".equals(role)) expired = false;
        else if (!"user".equals(role) || expiry <= 0L || System.currentTimeMillis() >= expiry) expired = true;
        else expired = false;
        return expired;
    }

    public static void ensureAccess(final Activity activity, final Runnable onGranted) {
        appContext = activity.getApplicationContext();
        final SharedPreferences p = prefs(activity);
        String token = p.getString(TOKEN, "");
        if (token.trim().isEmpty()) {
            askToken(activity, onGranted, "Введите персональный токен доступа VI-MIX.");
            return;
        }
        verify(activity, token, new Result() {
            @Override public void done(boolean valid, boolean networkError, long expiry, String role) {
                if (activity.isFinishing()) return;
                if (valid) {
                    saveAccess(p, expiry, role);
                    expired = false;
                    onGranted.run();
                } else if (networkError && hasCachedAccess(activity)) {
                    expired = false;
                    onGranted.run();
                } else {
                    p.edit().remove(TOKEN).remove(EXPIRY).remove(ROLE).apply();
                    expired = true;
                    askToken(activity, onGranted, networkError
                        ? "Не удалось связаться с сервером. Проверьте интернет и повторите."
                        : "Токен недействителен, отключён или срок подписки закончился. Введите действующий токен.");
                }
            }
        });
    }

    private static void askToken(final Activity activity, final Runnable onGranted, String message) {
        if (activity.isFinishing()) return;
        final EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setHint("VI-MIX-…");
        input.setPadding(36, 24, 36, 24);
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(24, 4, 24, 0);
        TextView description = new TextView(activity);
        description.setText(message);
        layout.addView(description);
        layout.addView(input);
        new AlertDialog.Builder(activity)
            .setTitle("Активация VI-MIX")
            .setView(layout)
            .setCancelable(false)
            .setPositiveButton("Проверить", (dialog, which) -> {
                String value = input.getText().toString().trim();
                if (value.isEmpty()) {
                    askToken(activity, onGranted, "Токен не введён. Введите токен доступа.");
                    return;
                }
                verify(activity, value, new Result() {
                    @Override public void done(boolean valid, boolean networkError, long expiry, String role) {
                        if (activity.isFinishing()) return;
                        if (valid) {
                            SharedPreferences p = prefs(activity);
                            p.edit().putString(TOKEN, value).apply();
                            saveAccess(p, expiry, role);
                            expired = false;
                            onGranted.run();
                        } else {
                            askToken(activity, onGranted, networkError
                                ? "Сервер временно недоступен. Проверьте подключение и повторите."
                                : "Токен не принят: он недействителен, отключён или истёк.");
                        }
                    }
                });
            })
            .setNegativeButton("Закрыть приложение", (dialog, which) -> activity.finish())
            .show();
    }

    public static void checkServerStatus(final Context context, final String endpoint, final Runnable onExpired) {
        appContext = context.getApplicationContext();
        if (endpoint == null || endpoint.trim().isEmpty()) return;
        final SharedPreferences p = prefs(context);
        final String token = p.getString(TOKEN, "");
        if (token.isEmpty()) { expired = true; if (onExpired != null) onExpired.run(); return; }
        if (System.currentTimeMillis() - p.getLong(LAST_CHECK, 0L) < CHECK_INTERVAL) return;
        verify(context, token, new Result() {
            @Override public void done(boolean valid, boolean networkError, long expiry, String role) {
                if (valid) {
                    saveAccess(p, expiry, role);
                    expired = false;
                } else if (!networkError) {
                    expired = true;
                    p.edit().remove(TOKEN).remove(EXPIRY).remove(ROLE)
                        .putLong(LAST_CHECK, System.currentTimeMillis()).apply();
                    if (onExpired != null) onExpired.run();
                } else if (!hasCachedAccess(context)) {
                    expired = true;
                    if (onExpired != null) onExpired.run();
                }
            }
        });
    }

    private static void saveAccess(SharedPreferences p, long expiry, String role) {
        p.edit().putLong(EXPIRY, expiry).putString(ROLE, role)
            .putLong(LAST_CHECK, System.currentTimeMillis()).apply();
    }

    private interface Result {
        void done(boolean valid, boolean networkError, long expiry, String role);
    }

    private static void verify(final Context context, final String token, final Result callback) {
        new Thread(new Runnable() {
            @Override public void run() {
                boolean valid = false;
                boolean networkError = false;
                long expiry = 0L;
                String role = "";
                HttpURLConnection connection = null;
                InputStream stream = null;
                try {
                    connection = (HttpURLConnection) new URL(ru.antlegion.helper.ui.Config.LICENSE_API_URL).openConnection();
                    connection.setRequestMethod("POST");
                    connection.setConnectTimeout(10000);
                    connection.setReadTimeout(10000);
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                    connection.setRequestProperty("Accept", "application/json");
                    byte[] body = new JSONObject().put("token", token).toString().getBytes(StandardCharsets.UTF_8);
                    try (OutputStream out = connection.getOutputStream()) { out.write(body); }
                    int status = connection.getResponseCode();
                    stream = status >= 200 && status < 300
                        ? connection.getInputStream() : connection.getErrorStream();
                    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                    byte[] buffer = new byte[1024];
                    int count;
                    while (stream != null && (count = stream.read(buffer)) != -1) bytes.write(buffer, 0, count);
                    JSONObject response = new JSONObject(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
                    boolean serverValid = status >= 200 && status < 300 && response.optBoolean("valid", false);
                    role = response.optString("role", "").trim().toLowerCase(java.util.Locale.ROOT);
                    String expiryValue = response.optString("expiresAt", "");
                    if (expiryValue.isEmpty() || "null".equalsIgnoreCase(expiryValue)) {
                        expiryValue = response.optString("expires_at", "");
                    }
                    if (!expiryValue.isEmpty() && !"null".equalsIgnoreCase(expiryValue)) {
                        expiry = Instant.parse(expiryValue).toEpochMilli();
                    }
                    // Админ имеет бессрочный доступ; пользователь обязан иметь дату окончания.
                    valid = serverValid && (
                        ("admin".equals(role) && expiry == 0L) ||
                        ("user".equals(role) && expiry > System.currentTimeMillis())
                    );
                } catch (Exception e) {
                    networkError = true;
                } finally {
                    if (stream != null) try { stream.close(); } catch (Exception ignored) {}
                    if (connection != null) connection.disconnect();
                }
                final boolean resultValid = valid;
                final boolean resultNetworkError = networkError;
                final long resultExpiry = expiry;
                final String resultRole = role;
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    @Override public void run() {
                        callback.done(resultValid, resultNetworkError, resultExpiry, resultRole);
                    }
                });
            }
        }, "mivix-license-check").start();
    }

    private static boolean hasCachedAccess(Context context) {
        SharedPreferences p = prefs(context);
        if (p.getString(TOKEN, "").isEmpty()) return false;
        if ("admin".equals(p.getString(ROLE, ""))) return true;
        long expiry = p.getLong(EXPIRY, 0L);
        return "user".equals(p.getString(ROLE, "")) && expiry > 0L
            && System.currentTimeMillis() < expiry;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}