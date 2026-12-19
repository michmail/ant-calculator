package ru.antlegion.helper.android;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import ru.antlegion.helper.ui.AppCore;

/** Таймеры тетрамино на главном потоке. */
public final class HandlerClock implements AppCore.Clock {
    private final Handler h = new Handler(Looper.getMainLooper());

    @Override
    public void post(Runnable r, long delayMs) {
        h.postDelayed(r, Math.max(0L, delayMs));
    }

    @Override
    public void cancel(Runnable r) {
        h.removeCallbacks(r);
    }

    @Override
    public long now() {
        return SystemClock.uptimeMillis();
    }
}
