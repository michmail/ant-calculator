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
    public static final String AI_SERVER_URL = "https://functions.yandexcloud.net/d4evrrrdca2ieh648r9a";

    /**
     * true — для ИИ нужен токен подписки (блок «Доступ к ИИ»). Пока идёт проверка — false: токен не нужен.
     * При включении поставьте REQUIRE_TOKEN = "1" и в server/wrangler.toml.
     */
    public static final boolean AI_REQUIRE_TOKEN = false;

    public static final String APP_NAME = "Ant Legion Helper";
}
