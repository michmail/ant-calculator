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
     * Старый адрес удалённого ИИ-движка. RemoteBrain не подключён в AiBindings:
     * приложение сейчас использует LocalVisionBrain.
     */
    public static final String AI_SERVER_URL = "";

    /** На текущем режиме локального распознавания токен не требуется. */
    public static final boolean AI_REQUIRE_TOKEN = false;

    /**
     * Серверная проверка срока тестирования.
     * GET https://.../license/status возвращает allowed/status/expires_at.
     */
    public static final String LICENSE_API_URL = "https://bbaea73s4av44delbkro.containers.yandexcloud.net";

    /**
     * Необязательный адрес Cloudflare Worker для счётчика тестовых установок.
     * Оставить пустым, пока Worker не развёрнут.
     */
    public static final String LICENSE_API_URL = "https://bbaea73s4av44delbkro.containers.yandexcloud.net";
    public static final String TEST_API_URL = "";

    public static final String APP_NAME = "Ant Legion Helper";
}
