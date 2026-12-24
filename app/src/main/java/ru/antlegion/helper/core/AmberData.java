package ru.antlegion.helper.core;

/** Данные симулятора янтаря (как на сайте; ДЕМО — настоящие шансы и список муравьёв вписать сюда или править в окне «Шансы»). */
public final class AmberData {
    private AmberData() {}

    public static final boolean DEMO = true;
    public static final String[] QUALITIES = {"Обычное", "Хорошее", "Редкое", "Эпическое", "Мифическое"};
    public static final String[] TYPE_IDS = {"common", "rare", "epic"};
    public static final String[] TYPE_NAMES = {"Обычный", "Редкий", "Эпический"};
    /** Прибавка к прогрессу мифического за попытку, %. */
    public static final double[] PITY = {1, 4, 10};
    /** Проценты [Обычное, Хорошее, Редкое, Эпическое, Мифическое] для каждого типа янтаря. */
    public static final double[][] RATES = {
        {58, 30, 10, 2, 0},
        {10, 38, 40, 11, 1},
        {0, 8, 42, 44, 6}
    };
    public static final String[] ANTS = {"Муравей 1", "Муравей 2", "Муравей 3", "Муравей 4", "Муравей 5", "Муравей 6", "Муравей 7", "Муравей 8"};
}
