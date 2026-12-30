package ru.antlegion.helper.ui;

/** Палитра «Муравейник» (цвета взяты из theme.css сайта): тёмная и светлая. */
public final class Theme {
    private Theme() {}

    public static boolean dark = true;

    public static int BG, PANEL, PANEL2, PANEL3, LINE, LINE_STRONG, INK, INK2, MUTED;
    public static int AMBER, AMBER_HI, AMBER_LO, AMBER_EDGE, ON_AMBER;
    public static int LEAF, LEAF_HI, LEAF_INK, CLAY, ACCENT_TEXT, SCRIM;
    public static int ST_READY_BG, ST_READY_TX, ST_TEST_BG, ST_TEST_TX, ST_DEV_BG, ST_DEV_TX;
    public static int WARN_TX;

    static { apply(true); }

    public static void apply(boolean isDark) {
        dark = isDark;
        AMBER = 0xFFFFB21F; AMBER_HI = 0xFFFFC84A; AMBER_LO = 0xFFF28C00; AMBER_EDGE = 0xFFB45F00; ON_AMBER = 0xFF3A1D00;
        LEAF = 0xFF3F8A1C; LEAF_HI = 0xFF62B333; CLAY = 0xFFC4501F;
        if (isDark) {
            BG = 0xFF1A120B; PANEL = 0xFF2A1D12; PANEL2 = 0xFF33241A; PANEL3 = 0xFF3D2C1D;
            LINE = 0xFF4D3823; LINE_STRONG = 0xFF6E5130;
            INK = 0xFFF8ECD2; INK2 = 0xFFE2D1AB; MUTED = 0xFFC4AE84;
            LEAF_INK = 0xFF9BD15B; ACCENT_TEXT = 0xFFFFBF3F; WARN_TX = 0xFFFFBF3F;
            ST_READY_BG = 0xFF223517; ST_READY_TX = 0xFFB6E47E;
            ST_TEST_BG = 0xFF3B2B0B; ST_TEST_TX = 0xFFFFD36B;
            ST_DEV_BG = 0xFF3D1F12; ST_DEV_TX = 0xFFFFAD88;
            SCRIM = 0xB8000000;
        } else {
            BG = 0xFFFBF3DF; PANEL = 0xFFFFFBF0; PANEL2 = 0xFFFFF0CC; PANEL3 = 0xFFF8E5B8;
            LINE = 0xFFE5D09B; LINE_STRONG = 0xFFC9AA5C;
            INK = 0xFF3B2812; INK2 = 0xFF5A4224; MUTED = 0xFF76593A;
            LEAF_INK = 0xFF2C6A0E; ACCENT_TEXT = 0xFFB25800; WARN_TX = 0xFF9A5200;
            ST_READY_BG = 0xFFE3F2D2; ST_READY_TX = 0xFF2A640D;
            ST_TEST_BG = 0xFFFFEEBB; ST_TEST_TX = 0xFF7A4800;
            ST_DEV_BG = 0xFFFDDCCD; ST_DEV_TX = 0xFF8C3210;
            SCRIM = 0x99301A00;
        }
    }

    /** Цвет текста для тона строки результата (CalcCore.TONE_*). */
    public static int tone(int tone) {
        switch (tone) {
            case 1: return LEAF_INK;      // GOOD
            case 2: return WARN_TX;       // WARN
            case 3: return dark ? 0xFFFF8A5C : CLAY; // BAD
            case 4: return ACCENT_TEXT;   // ACCENT
            case 5: return MUTED;         // MUTED
            default: return INK;
        }
    }

    public static int alpha(int argb, int a) {
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    /** Смешать два цвета: t=0 → a, t=1 → b. */
    public static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, aa = (a >>> 24);
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255, ba = (b >>> 24);
        int r = Math.round(ar + (br - ar) * t), g = Math.round(ag + (bg - ag) * t);
        int bl = Math.round(ab + (bb - ab) * t), al = Math.round(aa + (ba - aa) * t);
        return (al << 24) | (r << 16) | (g << 8) | bl;
    }
}
