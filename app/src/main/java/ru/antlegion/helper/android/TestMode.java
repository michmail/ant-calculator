package ru.antlegion.helper.android;

/** Проверка срока доступа отключена: приложение работает без серверной блокировки. */
public final class TestMode {
    private TestMode() {}

    /** Ограничение по сроку отключено. */
    public static boolean isExpired() {
        return false;
    }

    /** Серверная проверка лицензии отключена. */
    public static void checkServerStatus(final String endpoint, final Runnable onExpired) {
        // Никаких запросов к серверу и блокировки приложения.
    }
}
