package ru.antlegion.helper.ai;

/** Откуда агент берёт кадры экрана (на Android — захват экрана). */
public interface FrameSource {
    interface FrameCallback {
        /** frame == null — кадр получить не удалось. */
        void onFrame(Object frame, int w, int h, float scale);
    }

    boolean ready();

    String notReadyReason();

    void grab(FrameCallback cb);

    /** Освободить кадр после использования. */
    void release(Object frame);
}
