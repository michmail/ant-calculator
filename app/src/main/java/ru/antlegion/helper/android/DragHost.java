package ru.antlegion.helper.android;

/** Кто двигает окно вместе с пальцем (шарик или заголовок панели). Смещения — в пикселях экрана. */
public interface DragHost {
    void onDragStart();

    void onDragMove(float dxPx, float dyPx);

    void onDragEnd();
}
