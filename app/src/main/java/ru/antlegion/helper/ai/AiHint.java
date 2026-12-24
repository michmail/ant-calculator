package ru.antlegion.helper.ai;

/** Метка подсказки поверх игры (координаты — пиксели экрана). Приложение только рисует её, нажимает пользователь. */
public final class AiHint {
    public static final int TAP = 0, MOVE = 1;

    public final int kind, n;
    public final float x, y, x2, y2;
    public final String label;

    private AiHint(int kind, int n, float x, float y, float x2, float y2, String label) {
        this.kind = kind;
        this.n = n;
        this.x = x;
        this.y = y;
        this.x2 = x2;
        this.y2 = y2;
        this.label = label == null ? "" : label;
    }

    public static AiHint tap(int n, float x, float y, String label) {
        return new AiHint(TAP, n, x, y, x, y, label);
    }

    public static AiHint move(int n, float x, float y, float x2, float y2, String label) {
        return new AiHint(MOVE, n, x, y, x2, y2, label);
    }
}
