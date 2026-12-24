package ru.antlegion.helper.ui;

/** Мелкие помощники для текстов. */
public final class Txt {
    private Txt() {}

    /** Значки ▶ и ⏸ есть не во всех шрифтах телефона — заменяем словами. */
    public static String clean(String s) {
        if (s == null) return "";
        return s.replace("\u25B6\uFE0F", "Старт").replace("\u25B6", "Старт").replace("\u23F8\uFE0F", "Пауза").replace("\u23F8", "Пауза")
            .replace("**", "").replace("\u2605 \u2713 ! \u00D7", "звезда, галочка, «!», крестик")
            .replace("\u2605", "звезда").replace("\u2713", "галочка").replace(" \u2192 ", "  \u203A  ");
    }
}
