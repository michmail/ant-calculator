package ru.antlegion.helper.ai;

/**
 * Одно действие ИИ в игре. Координаты — в пикселях КАДРА, который видит ИИ (AiObservation.frame);
 * агент сам пересчитывает их в пиксели экрана перед выполнением.
 */
public final class AiAction {
    public static final int TAP = 0, SWIPE = 1, WAIT = 2, BACK = 3;

    public final int type;
    public final float x, y, x2, y2;
    /** Для SWIPE — длительность перетаскивания, для WAIT — пауза. */
    public final long ms;
    /** Пояснение для журнала («Фигура 2 → клетка 4,5»). */
    public final String note;

    /** Что обвести вместо стрелки: клетки на поле {x, y левого верхнего угла, сторона} и рамка фигуры в лотке {x, y, ширина, высота}. */
    public float[][] cells;
    public float[] source;

    private AiAction(int type, float x, float y, float x2, float y2, long ms, String note) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.x2 = x2;
        this.y2 = y2;
        this.ms = ms;
        this.note = note == null ? "" : note;
    }

    public static AiAction tap(float x, float y, String note) {
        return new AiAction(TAP, x, y, x, y, 60, note);
    }

    public static AiAction swipe(float x, float y, float x2, float y2, long ms, String note) {
        return new AiAction(SWIPE, x, y, x2, y2, Math.max(120, ms), note);
    }

    public static AiAction pause(long ms) {
        return new AiAction(WAIT, 0, 0, 0, 0, Math.max(0, Math.min(ms, 10000)), "пауза");
    }

    public static AiAction back() {
        return new AiAction(BACK, 0, 0, 0, 0, 0, "назад");
    }

    /** Копия с координатами, умноженными на k (кадр → экран). */
    public AiAction scaled(float k) {
        return new AiAction(type, x * k, y * k, x2 * k, y2 * k, ms, note);
    }

    public String describe() {
        switch (type) {
            case TAP: return "нажать (" + Math.round(x) + ", " + Math.round(y) + ")" + (note.length() > 0 ? " — " + note : "");
            case SWIPE: return "перетащить (" + Math.round(x) + ", " + Math.round(y) + ") в (" + Math.round(x2) + ", " + Math.round(y2) + ")"
                + (note.length() > 0 ? " — " + note : "");
            case WAIT: return "подождать " + ms + " мс";
            default: return "кнопка «Назад»";
        }
    }
}
