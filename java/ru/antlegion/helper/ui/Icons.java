package ru.antlegion.helper.ui;

/** Значки, нарисованные линиями и многоугольниками (не зависят от шрифтов устройства). */
public final class Icons {
    private Icons() {}

    public static final int PLAY = 1, PAUSE = 2, REPEAT = 3, PLUS = 4, MINUS = 5, CLOSE = 6, BACK = 7, GEAR = 8,
        HELP = 9, CHECK = 10, STAR = 11, BACKSPACE = 12, POWER = 13, EXPAND = 14, COLLAPSE = 15, HOME = 16,
        ANT = 17, SHRINK = 18, NEW = 19, APP = 20;

    /** s — размер значка (сторона квадрата), (cx, cy) — центр. */
    public static void draw(Ui ui, int icon, float cx, float cy, float s, int c) {
        float k = s / 2f;
        float lw = Math.max(1.6f, s * 0.11f);
        switch (icon) {
            case PLAY:
                ui.polygon(new float[] {cx - k * 0.55f, cy - k * 0.8f, cx - k * 0.55f, cy + k * 0.8f, cx + k * 0.85f, cy}, c);
                break;
            case PAUSE:
                ui.fillRRect(cx - k * 0.62f, cy - k * 0.75f, k * 0.46f, k * 1.5f, 1.5f, c);
                ui.fillRRect(cx + k * 0.16f, cy - k * 0.75f, k * 0.46f, k * 1.5f, 1.5f, c);
                break;
            case REPEAT: {
                // дуга почти в полный круг + стрелка
                int n = 14;
                float[] pts = new float[(n + 1) * 2];
                float r = k * 0.72f;
                for (int i = 0; i <= n; i++) {
                    double a = Math.toRadians(-60 + 290.0 * i / n);
                    pts[i * 2] = cx + (float) Math.cos(a) * r;
                    pts[i * 2 + 1] = cy + (float) Math.sin(a) * r;
                }
                ui.polyline(pts, lw, c);
                float ex = cx + (float) Math.cos(Math.toRadians(-60)) * r, ey = cy + (float) Math.sin(Math.toRadians(-60)) * r;
                ui.polygon(new float[] {ex - k * 0.05f, ey - k * 0.55f, ex + k * 0.62f, ey + k * 0.05f, ex - k * 0.5f, ey + k * 0.25f}, c);
                break;
            }
            case PLUS:
                ui.line(cx - k * 0.7f, cy, cx + k * 0.7f, cy, lw * 1.2f, c);
                ui.line(cx, cy - k * 0.7f, cx, cy + k * 0.7f, lw * 1.2f, c);
                break;
            case MINUS:
                ui.line(cx - k * 0.7f, cy, cx + k * 0.7f, cy, lw * 1.2f, c);
                break;
            case CLOSE:
                ui.line(cx - k * 0.6f, cy - k * 0.6f, cx + k * 0.6f, cy + k * 0.6f, lw * 1.2f, c);
                ui.line(cx + k * 0.6f, cy - k * 0.6f, cx - k * 0.6f, cy + k * 0.6f, lw * 1.2f, c);
                break;
            case BACK:
                ui.polyline(new float[] {cx + k * 0.35f, cy - k * 0.75f, cx - k * 0.4f, cy, cx + k * 0.35f, cy + k * 0.75f}, lw * 1.3f, c);
                break;
            case GEAR: {
                ui.strokeCircle(cx, cy, k * 0.45f, lw * 1.1f, c);
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(i * 45);
                    float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
                    ui.line(cx + ca * k * 0.62f, cy + sa * k * 0.62f, cx + ca * k * 0.92f, cy + sa * k * 0.92f, lw * 1.5f, c);
                }
                break;
            }
            case HELP:
                ui.strokeCircle(cx, cy, k * 0.9f, lw, c);
                ui.textC("?", cx, cy + 0.5f, s * 0.7f, true, c);
                break;
            case CHECK:
                ui.polyline(new float[] {cx - k * 0.7f, cy + k * 0.05f, cx - k * 0.2f, cy + k * 0.55f, cx + k * 0.75f, cy - k * 0.55f}, lw * 1.4f, c);
                break;
            case STAR: {
                float[] p = new float[20];
                for (int i = 0; i < 10; i++) {
                    double a = Math.toRadians(-90 + i * 36);
                    float r = (i % 2 == 0) ? k * 0.95f : k * 0.4f;
                    p[i * 2] = cx + (float) Math.cos(a) * r;
                    p[i * 2 + 1] = cy + (float) Math.sin(a) * r;
                }
                ui.polygon(p, c);
                break;
            }
            case BACKSPACE:
                ui.polyline(new float[] {cx - k * 0.9f, cy, cx - k * 0.4f, cy - k * 0.6f, cx + k * 0.8f, cy - k * 0.6f,
                    cx + k * 0.8f, cy + k * 0.6f, cx - k * 0.4f, cy + k * 0.6f, cx - k * 0.9f, cy}, lw, c);
                ui.line(cx - k * 0.1f, cy - k * 0.28f, cx + k * 0.42f, cy + k * 0.28f, lw, c);
                ui.line(cx + k * 0.42f, cy - k * 0.28f, cx - k * 0.1f, cy + k * 0.28f, lw, c);
                break;
            case POWER: {
                int n = 12;
                float[] pts = new float[(n + 1) * 2];
                float r = k * 0.7f;
                for (int i = 0; i <= n; i++) {
                    double a = Math.toRadians(-60 + 300.0 * i / n);
                    pts[i * 2] = cx + (float) Math.cos(a) * r;
                    pts[i * 2 + 1] = cy + (float) Math.sin(a) * r + k * 0.05f;
                }
                ui.polyline(pts, lw * 1.2f, c);
                ui.line(cx, cy - k * 0.9f, cx, cy - k * 0.15f, lw * 1.3f, c);
                break;
            }
            case EXPAND:
                ui.polyline(new float[] {cx - k * 0.2f, cy - k * 0.8f, cx - k * 0.8f, cy - k * 0.8f, cx - k * 0.8f, cy - k * 0.2f}, lw, c);
                ui.polyline(new float[] {cx + k * 0.2f, cy + k * 0.8f, cx + k * 0.8f, cy + k * 0.8f, cx + k * 0.8f, cy + k * 0.2f}, lw, c);
                break;
            case SHRINK:
                ui.polyline(new float[] {cx - k * 0.8f, cy - k * 0.2f, cx - k * 0.2f, cy - k * 0.2f, cx - k * 0.2f, cy - k * 0.8f}, lw, c);
                ui.polyline(new float[] {cx + k * 0.8f, cy + k * 0.2f, cx + k * 0.2f, cy + k * 0.2f, cx + k * 0.2f, cy + k * 0.8f}, lw, c);
                break;
            case COLLAPSE:
                ui.line(cx - k * 0.7f, cy + k * 0.5f, cx + k * 0.7f, cy + k * 0.5f, lw * 1.5f, c);
                break;
            case HOME:
                ui.polyline(new float[] {cx - k * 0.85f, cy, cx, cy - k * 0.8f, cx + k * 0.85f, cy}, lw * 1.2f, c);
                ui.polyline(new float[] {cx - k * 0.6f, cy - k * 0.1f, cx - k * 0.6f, cy + k * 0.8f, cx + k * 0.6f, cy + k * 0.8f, cx + k * 0.6f, cy - k * 0.1f}, lw * 1.2f, c);
                break;
            case NEW:
                ui.polyline(new float[] {cx - k * 0.65f, cy - k * 0.9f, cx + k * 0.25f, cy - k * 0.9f, cx + k * 0.65f, cy - k * 0.5f, cx + k * 0.65f, cy + k * 0.9f, cx - k * 0.65f, cy + k * 0.9f, cx - k * 0.65f, cy - k * 0.9f}, lw, c);
                break;
            case ANT:
                ant(ui, cx, cy, s, c);
                break;
            case APP:
                ui.appIcon(cx - s / 2f, cy - s / 2f, s);
                break;
            default:
                break;
        }
    }

    /** Силуэт муравья (3 части тела, ножки, усики) для шарика МОД. */
    public static void ant(Ui ui, float cx, float cy, float s, int c) {
        float u = s / 100f;
        float lw = Math.max(1.4f, 4.5f * u);
        // ножки: по три с каждой стороны от груди
        float tx = cx - 2 * u, ty = cy;
        for (int side = -1; side <= 1; side += 2) {
            ui.polyline(new float[] {tx - 2 * u, ty - 2 * u * side, tx - 16 * u, ty - 20 * u * side, tx - 30 * u, ty - 22 * u * side}, lw, c);
            ui.polyline(new float[] {tx + 2 * u, ty - 1 * u * side, tx + 4 * u, ty - 24 * u * side, tx - 2 * u, ty - 36 * u * side}, lw, c);
            ui.polyline(new float[] {tx + 5 * u, ty - 2 * u * side, tx + 22 * u, ty - 18 * u * side, tx + 34 * u, ty - 28 * u * side}, lw, c);
        }
        // усики
        ui.polyline(new float[] {cx + 22 * u, cy - 4 * u, cx + 34 * u, cy - 20 * u, cx + 44 * u, cy - 22 * u}, lw * 0.8f, c);
        ui.polyline(new float[] {cx + 22 * u, cy + 4 * u, cx + 34 * u, cy + 20 * u, cx + 44 * u, cy + 22 * u}, lw * 0.8f, c);
        // тело: брюшко, грудь, голова
        ui.fillCircle(cx - 24 * u, cy, 17 * u, c);
        ui.fillCircle(cx - 2 * u, cy, 10 * u, c);
        ui.fillCircle(cx + 18 * u, cy, 11 * u, c);
    }
}
