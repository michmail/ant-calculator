package ru.antlegion.helper.ai;

import java.util.Map;

import ru.antlegion.helper.core.AdvCore;

/** Связь ИИ-подсказок с данными «Приключений» (кто у игрока есть, строй врагов). Ставится приложением при запуске. */
public final class AdvLink {
    private AdvLink() {}

    public interface Source {
        /** Муравьи игрока: id → звёзды и «не использовать». */
        Map<Integer, AdvCore.Own> owned();

        /** Записать прочитанный с экрана строй врагов (9 клеток: 0 Боец, 1 Стрелок, 2 Разведчик, −1 пусто). */
        void apply(int[] formation, boolean boss);
    }

    public static volatile Source source;
}
