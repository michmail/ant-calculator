package ru.antlegion.helper.ai;

import java.util.List;

/** Связь ИИ-подсказок с экранами «Симулятор наследий» и «Наследия»: ИИ читает экран игры, приложение записывает и отвечает. */
public final class AppLink {
    private AppLink() {}

    public interface Amber {
        /** type: 0 обычный, 1 редкий, 2 эпический; progress: 0..100. Возвращает текст совета для сообщения поверх игры. */
        String apply(int type, int progress);
    }

    public interface Legacy {
        /** Названия наследий, которые игрок видит у себя в коллекции. Отмечает их полученными, возвращает текст совета. */
        String apply(List<String> names);
    }

    public static volatile Amber amber;
    public static volatile Legacy legacy;
}
