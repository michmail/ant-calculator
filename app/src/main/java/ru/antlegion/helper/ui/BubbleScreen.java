package ru.antlegion.helper.ui;

/** Картинка шарика МОД: янтарный круг с муравьём. */
public final class BubbleScreen implements Ui.Screen {
    public boolean pressed;

    @Override
    public void frame(Ui ui) {
        float s = Math.min(ui.W, ui.H);
        float c = s / 2f, r = s / 2f - 2f - (pressed ? 2f : 0f);
        ui.fillCircle(c, c, r + 1.5f, 0x55000000);
        ui.fillCircle(c, c, r, Theme.AMBER_EDGE);
        ui.fillCircle(c, c, r - 2f, Theme.AMBER_LO);
        ui.fillCircle(c, c - r * 0.10f, r - 4f, Theme.AMBER_HI);
        Icons.ant(ui, c, c + 0.5f, s * 0.62f, Theme.ON_AMBER);
    }
}
