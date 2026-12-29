package ru.antlegion.helper.ai;

/** Распознаватель прямо в телефоне: запрос ничего не стоит, поэтому экран можно проверять часто. */
public interface LocalBrain extends AiBrain {
    /** Показанные метки уже не соответствуют полю (идёт анимация): их лучше убрать до нового ответа. */
    default boolean outdated(Object frame, AiTask task) { return false; }
}
