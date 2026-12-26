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
     * Основной backend Ant Legion Helper.
     * Сервер принимает снимки и пока сообщает, если распознавание конкретной игры ещё не откалибровано.
     * В приложении нет ключей платных ИИ-провайдеров.
     */
    public static final String AI_SERVER_URL = "https://server-ant-legion.onrender.com/";

    /** На текущем backend токен необязателен; включать его нужно одновременно с API_TOKEN на сервере. */
    public static final boolean AI_REQUIRE_TOKEN = false;

    /** Серверная проверка срока доступа. */
    public static final String LICENSE_API_URL = "https://bbaea73s4av44delbkro.containers.yandexcloud.net";

    public static final String APP_NAME = "MIVIX";
    public static final String SUPPORT_EMAIL = "valerahello1@gmail.com";
}
