package ru.antlegion.helper.ai;

/** Отложенный запуск в основном потоке. */
public interface Scheduler {
    void post(Runnable r, long delayMs);

    void cancel(Runnable r);
}
