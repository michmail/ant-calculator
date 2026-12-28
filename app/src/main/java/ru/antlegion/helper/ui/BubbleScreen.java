package ru.antlegion.helper.ui;

/** Картинка шарика МОД: штатная иконка приложения. */
public final class BubbleScreen implements Ui.Screen {
    public boolean pressed;

    @Override
    public void frame(Ui ui) {
        float s = Math.min(ui.W, ui.H);
        float c = s / 2f, r = s / 2f - 2f - (pressed ? 2f : 0f);
        ui.fillCircle(c, c, r + 1.5f, 0x55000000);
        ui.fillCircle(c, c, r, Theme.AMBER_EDGE);
        ui.appIcon(c - s * 0.39f, c - s * 0.39f, s * 0.78f);
    }
}
