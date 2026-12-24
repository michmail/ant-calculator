package ru.antlegion.helper.ai;

/**
 * Тариф ИИ: сначала бесплатный (лимит шагов в сутки), потом платный. Платёж и выдача доступа подключатся позже:
 * достаточно вызвать setPaid(true).
 */
public final class AiAccess {
    public interface Store {
        String get(String key, String def);

        void put(String key, String value);
    }

    public interface Day {
        long today();
    }

    /** Бесплатных шагов ИИ в сутки (шаг = один просмотр кадра и решение). */
    public static final int FREE_STEPS_PER_DAY = 40;

    private final Store store;
    private final Day day;

    public AiAccess(Store store, Day day) {
        this.store = store;
        this.day = day;
    }

    public static Day systemDay() {
        return new Day() {
            @Override
            public long today() {
                return System.currentTimeMillis() / 86400000L;
            }
        };
    }

    public boolean paid() {
        return "1".equals(store.get("ai.paid", "0"));
    }

    public void setPaid(boolean v) {
        store.put("ai.paid", v ? "1" : "0");
    }

    // ------------------------------------------------------------------ токен доступа к ИИ-серверу

    public String token() {
        return store.get("ai.token", "").trim();
    }

    public void setToken(String t) {
        store.put("ai.token", t == null ? "" : t.trim());
    }

    /** «ANT1.F.…abcd» → «ANT1.F.…abcd» без середины, чтобы токен не светился на экране. */
    public String tokenMasked() {
        String t = token();
        if (t.length() == 0) return "не введён";
        return t.length() <= 10 ? "введён" : t.substring(0, 5) + "…" + t.substring(t.length() - 4);
    }

    /** Случайный номер установки (не личные данные): сервер привязывает к нему токен. */
    public String deviceId() {
        String d = store.get("ai.device", "");
        if (d.length() < 16) {
            d = java.util.UUID.randomUUID().toString().replace("-", "");
            store.put("ai.device", d);
        }
        return d;
    }

    public String planName() {
        return paid() ? "Платный" : "Бесплатный";
    }

    private int used() {
        String[] f = store.get("ai.used", "").split(":");
        if (f.length == 2 && String.valueOf(day.today()).equals(f[0])) {
            try {
                return Integer.parseInt(f[1]);
            } catch (NumberFormatException ignored) {
            }
        }
        return 0;
    }

    /** Сколько шагов осталось сегодня; -1 — без ограничений. */
    public int left() {
        return paid() ? -1 : Math.max(0, FREE_STEPS_PER_DAY - used());
    }

    public boolean allowed() {
        return left() != 0;
    }

    /** Списать шаг. false — лимит исчерпан. */
    public boolean consume() {
        if (paid()) return true;
        int u = used();
        if (u >= FREE_STEPS_PER_DAY) return false;
        store.put("ai.used", day.today() + ":" + (u + 1));
        return true;
    }

    public String describe() {
        int l = left();
        return l < 0 ? "Платный: без ограничений" : "Бесплатный: сегодня осталось " + l + " из " + FREE_STEPS_PER_DAY + " шагов";
    }
}
