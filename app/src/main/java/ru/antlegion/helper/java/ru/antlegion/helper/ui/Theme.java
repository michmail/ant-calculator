package ru.antlegion.helper.ui;

/** Палитра Ant Legion Helper: угольная основа, янтарь и тёплый светлый режим. */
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
        // Основные цвета взяты из иконки приложения: янтарный фон и тёмный силуэт муравья.
        AMBER = 0xFFFFB21F;
        AMBER_HI = 0xFFFFC64A;
        AMBER_LO = 0xFFE98A08;
        AMBER_EDGE = 0xFF9A4F00;
        ON_AMBER = 0xFF2B1906;
        LEAF = 0xFF438B2A;
        LEAF_HI = 0xFF69B844;
        CLAY = 0xFFC6532A;
        if (isDark) {
            BG = 0xFF14120F;
            PANEL = 0xFF201C17;
            PANEL2 = 0xFF2A251E;
            PANEL3 = 0xFF342D23;
            LINE = 0xFF44392B;
            LINE_STRONG = 0xFF66543B;
            INK = 0xFFFFF3DC;
            INK2 = 0xFFE5D4B5;
            MUTED = 0xFFBBA989;
            LEAF_INK = 0xFFA8D77A;
            ACCENT_TEXT = 0xFFFFC04A;
            WARN_TX = 0xFFFFC04A;
            ST_READY_BG = 0xFF20351B;
            ST_READY_TX = 0xFFB8E58A;
            ST_TEST_BG = 0xFF3B2C12;
            ST_TEST_TX = 0xFFFFD477;
            ST_DEV_BG = 0xFF3C241A;
            ST_DEV_TX = 0xFFFFB08A;
            SCRIM = 0xC4000000;
        } else {
            BG = 0xFFFFF8E9;
            PANEL = 0xFFFFFFFF;
            PANEL2 = 0xFFFFF0D2;
            PANEL3 = 0xFFFFE6B5;
            LINE = 0xFFEAD8B4;
            LINE_STRONG = 0xFFD1B477;
            INK = 0xFF2B2115;
            INK2 = 0xFF57432B;
            MUTED = 0xFF80694B;
            LEAF_INK = 0xFF2F701B;
            ACCENT_TEXT = 0xFF9B5100;
            WARN_TX = 0xFF914B00;
            ST_READY_BG = 0xFFE6F3D9;
            ST_READY_TX = 0xFF2A6418;
            ST_TEST_BG = 0xFFFFEDC1;
            ST_TEST_TX = 0xFF754400;
            ST_DEV_BG = 0xFFFBE0D3;
            ST_DEV_TX = 0xFF873A1A;
            SCRIM = 0x99301A00;
        }
    }

    /** Цвет текста для тона строки результата (CalcCore.TONE_*). */
    public static int tone(int tone) {
        switch (tone) {
            case 1: return LEAF_INK;
            case 2: return WARN_TX;
            case 3: return dark ? 0xFFFF8A5C : CLAY;
            case 4: return ACCENT_TEXT;
            case 5: return MUTED;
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
