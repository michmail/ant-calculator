package ru.antlegion.helper.ai;

/** Что ИИ получает на каждом шаге. */
public final class AiObservation {
    public final AiTask task;
    public final int goal;
    /** Кадр экрана (на Android — android.graphics.Bitmap). ИИ-движок сам знает, как его читать. */
    public final Object frame;
    public final int frameW, frameH;
    /** Кадр = экран × scale (кадр уменьшается, если экран очень большой). */
    public final float scale;
    public final int step;
    public final String gamePackage;
    /** Последние строки журнала: что уже делали (помогает ИИ не зацикливаться). */
    public final String[] recent;
    /** Можно ли поворачивать фигуры нажатием (для «Тетрамино»). */
    public final boolean rotate;

    public AiObservation(AiTask task, int goal, Object frame, int frameW, int frameH, float scale, int step, String gamePackage,
                         String[] recent, boolean rotate) {
        this.task = task;
        this.goal = goal;
        this.frame = frame;
        this.frameW = frameW;
        this.frameH = frameH;
        this.scale = scale;
        this.step = step;
        this.gamePackage = gamePackage;
        this.recent = recent;
        this.rotate = rotate;
    }
}
