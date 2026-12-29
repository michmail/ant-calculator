package ru.antlegion.helper.ai;

import java.util.Map;

/**
 * ИИ-движок через ваш сервер: кадр сжимается, уходит на сервер, сервер спрашивает модель и возвращает чтение экрана
 * или готовые действия. Ключей модели в приложении нет — только адрес сервера и токен доступа пользователя.
 */
public final class RemoteBrain implements AiBrain {
    public interface FrameEncoder {
        /** Кадр → JPEG, длинная сторона не больше maxSide. */
        byte[] jpeg(Object frame, int maxSide) throws Exception;
    }

    public static final class Reply {
        public final int code;
        public final String body;

        public Reply(int code, String body) {
            this.code = code;
            this.body = body;
        }
    }

    public interface Net {
        Reply post(String url, String token, String device, String json) throws Exception;

        void cancel();
    }

    private final String url;
    private final AiAccess access;
    private final FrameEncoder enc;
    private final Net net;
    /** Сколько ходов Тетрамино делать за один запрос (быстрее и дешевле). */
    public int tetraBatch = 3;
    public int maxSide = 960;
    /** false — токен не нужен (режим проверки); true — без токена движок не запускается. */
    public boolean requireToken = false;
    private volatile int gen;

    public RemoteBrain(String url, AiAccess access, FrameEncoder enc, Net net) {
        this.url = url == null ? "" : url.trim();
        this.access = access;
        this.enc = enc;
        this.net = net;
    }

    @Override
    public boolean requiresAccess() { return true; }

    @Override
    public String name() {
        return url.length() == 0 ? "не подключён" : "ИИ-сервер";
    }

    @Override
    public boolean ready() {
        return url.length() > 0 && (!requireToken || access.token().length() > 0);
    }

    @Override
    public String notReadyReason() {
        if (url.length() == 0) return "ИИ-сервер ещё не подключён";
        return "Нужен токен доступа — вставьте его в блоке «Доступ к ИИ»";
    }

    @Override
    public void decide(final AiObservation obs, final Callback cb) {
        final int my = ++gen;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                AiDecision d;
                byte[] jpg = null;
                try {
                    jpg = enc.jpeg(obs.frame, maxSide);
                } catch (Throwable e) {
                    d = AiDecision.error("не удалось подготовить снимок экрана (" + NetCheck.brief(e) + ")");
                    if (my == gen) cb.done(d);
                    return;
                }
                try {
                    d = ask(obs, jpg);
                } catch (Exception e) {
                    d = AiDecision.error(netMessage(e));
                }
                if (my == gen) cb.done(d);
            }
        }, "ant-ai");
        t.setDaemon(true);
        t.start();
    }

    static String netMessage(Exception e) {
        if (e instanceof java.net.SocketTimeoutException) return "сервер не ответил вовремя (нет связи или провайдер режет доступ; в разделе ИИ нажмите «Проверить связь»)";
        if (e instanceof java.net.UnknownHostException) return "адрес ИИ-сервера не найден — проверьте интернет и адрес";
        if (e instanceof java.net.ConnectException || e instanceof java.net.NoRouteToHostException) return "не удалось подключиться к ИИ-серверу";
        if (e instanceof javax.net.ssl.SSLException) return "ошибка защищённого соединения с ИИ-сервером";
        if (e instanceof IllegalArgumentException) return "неверный адрес ИИ-сервера (" + NetCheck.brief(e) + ")";
        return "нет связи с ИИ-сервером (" + NetCheck.brief(e) + ")";
    }

    private AiDecision ask(AiObservation obs, byte[] jpg) throws Exception {
        String body = request(obs, jpg);
        Reply r = net.post(url, access.token(), access.deviceId(), body);
        return answer(r, obs);
    }

    String request(AiObservation obs, byte[] jpg) {
        StringBuilder b = new StringBuilder(jpg.length * 4 / 3 + 512);
        b.append("{\"v\":1,\"task\":").append(Json.quote(obs.task.id));
        b.append(",\"goal\":").append(Json.quote(obs.goal == AiTask.GOAL_POWER ? "power" : obs.goal == AiTask.GOAL_STRENGTH ? "strength" : "auto"));
        b.append(",\"rotate\":").append(obs.rotate);
        b.append(",\"step\":").append(obs.step);
        b.append(",\"recent\":[");
        if (obs.recent != null) {
            for (int i = 0; i < obs.recent.length; i++) {
                if (i > 0) b.append(',');
                b.append(Json.quote(obs.recent[i]));
            }
        }
        b.append("],\"image\":").append(Json.quote(java.util.Base64.getEncoder().encodeToString(jpg))).append('}');
        return b.toString();
    }

    AiDecision answer(Reply r, AiObservation obs) {
        if (r.code == 401 || r.code == 403) return AiDecision.error("токен не принят: проверьте его или продлите подписку");
        if (r.code == 402 || r.code == 429) return AiDecision.error("лимит ИИ исчерпан — попробуйте позже или продлите подписку");
        if (r.code >= 500) return AiDecision.error("ИИ-сервер временно недоступен");
        if (r.code != 200) return AiDecision.error("ИИ-сервер ответил кодом " + r.code);
        Object o;
        try {
            o = Json.parse(r.body);
        } catch (RuntimeException e) {
            return AiDecision.error("сервер прислал неразборчивый ответ");
        }
        Map<String, Object> m = Json.map(o);
        if (m == null) return AiDecision.error("сервер прислал неразборчивый ответ");
        return GamePlans.fromServer(m, obs, tetraBatch);
    }

    @Override
    public void cancel() {
        gen++;
        net.cancel();
    }
}
