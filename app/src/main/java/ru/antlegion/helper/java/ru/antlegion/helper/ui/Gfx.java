package ru.antlegion.helper.ui;

/**
 * Минимальная «кисть». Все размеры — в dp. Реализации: Canvas (Android) и Java2D (проверка на компьютере).
 * Без android.* — чтобы интерфейс и экраны можно было запускать и проверять вне телефона.
 */
public interface Gfx {
    void save();

    void restore();

    void clipRect(float x, float y, float w, float h);

    /** Нарисовать штатную иконку приложения с квадратным размером size. */
    void appIcon(float x, float y, float size);

    void fillRect(float x, float y, float w, float h, int argb);

    void fillRoundRect(float x, float y, float w, float h, float r, int argb);

    /** Скруглённый прямоугольник с вертикальным градиентом сверху вниз. */
    void fillRoundRectV(float x, float y, float w, float h, float r, int topArgb, int botArgb);

    void strokeRoundRect(float x, float y, float w, float h, float r, float sw, int argb);

    void fillCircle(float cx, float cy, float r, int argb);

    void strokeCircle(float cx, float cy, float r, float sw, int argb);

    void line(float x1, float y1, float x2, float y2, float sw, int argb);

    /** Закрашенный многоугольник: xy = x0,y0,x1,y1,... */
    void polygon(float[] xy, int argb);

    /** Ломаная линия со скруглёнными концами. */
    void polyline(float[] xy, float sw, int argb);

    /** baseline — вертикальная координата базовой линии текста, x — левый край. */
    void text(String s, float x, float baseline, float size, boolean bold, int argb);

    float textWidth(String s, float size, boolean bold);

    /** Расстояние от базовой линии до верха букв (положительное). */
    float ascent(float size);

    /** Расстояние от базовой линии до низа букв (положительное). */
    float descent(float size);
}
