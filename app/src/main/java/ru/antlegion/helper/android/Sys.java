package ru.antlegion.helper.android;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.Toast;

/** Мелкие вызовы системы, общие для окна приложения и службы МОД. */
final class Sys {
    private Sys() {}

    static String version(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return pi.versionName == null ? "1.0" : pi.versionName;
        } catch (Exception e) {
            return "1.0";
        }
    }

    static void copy(Context c, String text) {
        try {
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("Ant Legion Helper", text));
        } catch (RuntimeException ignored) {
        }
    }

    /** Текст из буфера обмена. Из окна МОД (оно без фокуса) Android 10+ может вернуть пустоту — это защита системы. */
    static String paste(Context c) {
        try {
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData d = cm.getPrimaryClip();
            if (d == null || d.getItemCount() == 0) return null;
            CharSequence t = d.getItemAt(0).coerceToText(c);
            return t == null ? null : t.toString();
        } catch (RuntimeException e) {
            return null;
        }
    }

    static void toast(Context c, String text) {
        try {
            Toast.makeText(c, text, text.length() > 60 ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT).show();
        } catch (RuntimeException ignored) {
        }
    }

    static boolean start(Context c, Intent i) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return true;
        } catch (ActivityNotFoundException e) {
            return false;
        } catch (RuntimeException e) {
            return false;
        }
    }

    static void openUrl(Context c, String url) {
        if (url == null || url.length() == 0) return;
        if (!start(c, new Intent(Intent.ACTION_VIEW, Uri.parse(url)))) toast(c, "Не нашлось приложения для открытия ссылки");
    }

    static void overlayPermission(Context c) {
        Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + c.getPackageName()));
        if (!start(c, i)) start(c, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.getPackageName())));
    }

    static void accessibilitySettings(Context c) {
        if (!start(c, new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))) toast(c, "Откройте Настройки → Специальные возможности");
    }

    /** Настройки батареи: сначала запрос «не ограничивать», потом общий список, потом сведения о приложении. */
    static void batterySettings(Context c) {
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isIgnoringBatteryOptimizations(c.getPackageName())) {
                Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + c.getPackageName()));
                if (start(c, i)) return;
            }
        } catch (RuntimeException ignored) {
        }
        if (start(c, new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))) return;
        start(c, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.getPackageName())));
    }
}
