package ru.antlegion.helper.ui;

/** Настройки сборки, которые удобно поменять в одном месте. */
public final class Config {
    private Config() {}

    /**
     * Адрес страницы, где оплачивается подписка (откроется во внешнем браузере телефона).
     * Пока пусто — кнопка покажет «Скоро». Впишите ссылку вида "https://ваш-сайт/podpiska/".
     */
    public static final String SUBSCRIBE_URL = "";

    /**
     * Адрес вашего ИИ-сервера (Cloudflare Worker), например "https://ant-ai.ваш-аккаунт.workers.dev/".
     * Пока пусто — ИИ-режим сообщает «ИИ-сервер ещё не подключён». Ключи моделей в приложение не вписываются никогда.
     */
    public static final String AI_SERVER_URL = "";

    public static final String APP_NAME = "Ant Legion Helper";
}
