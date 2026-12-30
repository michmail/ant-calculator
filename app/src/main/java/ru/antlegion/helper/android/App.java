package ru.antlegion.helper.android;

import android.app.Application;
import android.content.Context;
import android.os.Build;

import java.io.PrintWriter;
import java.io.StringWriter;

import ru.antlegion.helper.ui.AppCore;

/** Одно общее состояние на процесс: окно приложения и панель МОД всегда показывают одни и те же данные. */
public class App extends Application {
    private static AppCore core;

    public static synchronized AppCore core(Context c) {
        if (core == null) core = new AppCore(new PrefsStore(c.getApplicationContext()), new HandlerClock());
        return core;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        TestMode.initialize(this);
        // Если приложение упадёт, причина сохранится, а при следующем запуске скопируется в буфер обмена
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    StringWriter sw = new StringWriter();
                    e.printStackTrace(new PrintWriter(sw));
                    String s = "VI-MIX " + Sys.version(App.this) + " / Android " + Build.VERSION.RELEASE
                        + " (API " + Build.VERSION.SDK_INT + ") / " + Build.MANUFACTURER + " " + Build.MODEL + "\n" + sw;
                    if (s.length() > 6000) s = s.substring(0, 6000);
                    getSharedPreferences("ant_helper", MODE_PRIVATE).edit().putString("crash.last", s).commit();
                } catch (Throwable ignored) {
                }
                if (prev != null) prev.uncaughtException(t, e);
            }
        });
        AiBindings.install(this, core(this));
        // снимки старше суток стираются сами
        new Thread(new Runnable() {
            @Override
            public void run() {
                ScreenCapture.cleanSnapshots(App.this, false);
            }
        }, "ant-clean-old").start();
    }
}
