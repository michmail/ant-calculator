package ru.antlegion.helper.ai;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;

/**
 * Проверка связи с ИИ-сервером: 1) маленький запрос, 2) отправка ~100 КБ (как кадр экрана).
 * Ничего не тратит: сервер на второй запрос отвечает «плохой запрос», это и нужно.
 */
public final class NetCheck {
    private final String url;
    private final Scheduler sched;
    private final Runnable changed;
    private volatile boolean busy;
    private volatile String[] lines = new String[0];

    public NetCheck(String url, Scheduler sched, Runnable changed) {
        this.url = url == null ? "" : url.trim();
        this.sched = sched;
        this.changed = changed;
    }

    public boolean busy() {
        return busy;
    }

    public String[] lines() {
        return lines;
    }

    public boolean start() {
        if (busy) return false;
        if (url.length() == 0) {
            lines = new String[] {"Адрес ИИ-сервера не задан в приложении (Config.AI_SERVER_URL)."};
            fire();
            return false;
        }
        busy = true;
        lines = new String[] {"Проверяю связь…"};
        fire();
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                String[] res;
                try {
                    res = run1();
                } catch (Throwable e) {
                    res = new String[] {"Проверка не удалась: " + e.getClass().getSimpleName()};
                }
                lines = res;
                busy = false;
                fire();
            }
        }, "ant-netcheck");
        t.setDaemon(true);
        t.start();
        return true;
    }

    private void fire() {
        sched.post(changed, 0);
    }

    private String[] run1() {
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        boolean small = false, big = false;
        boolean dns = false, timeoutBig = false;

        long t0 = System.currentTimeMillis();
        try {
            int code = http("GET", null, 15000);
            long ms = System.currentTimeMillis() - t0;
            small = true;
            out.add("1. Сервер отвечает: код " + code + ", " + ms + " мс");
        } catch (Exception e) {
            long ms = System.currentTimeMillis() - t0;
            if (e instanceof UnknownHostException) dns = true;
            out.add("1. Сервер не отвечает (" + brief(e) + ", " + ms / 1000 + " с)");
        }

        if (small) {
            StringBuilder pad = new StringBuilder(110000);
            pad.append("{\"v\":1,\"task\":\"ping\",\"pad\":\"");
            for (int i = 0; i < 100000; i++) pad.append((char) ('a' + (i * 7 + i / 13) % 26));
            pad.append("\"}");
            long t1 = System.currentTimeMillis();
            try {
                int code = http("POST", pad.toString(), 25000);
                long ms = System.currentTimeMillis() - t1;
                big = true;
                out.add("2. Отправка 100 КБ: ответ получен, код " + code + ", " + ms + " мс");
            } catch (Exception e) {
                long ms = System.currentTimeMillis() - t1;
                if (e instanceof SocketTimeoutException) timeoutBig = true;
                out.add("2. Отправка 100 КБ не удалась (" + brief(e) + ", " + ms / 1000 + " с)");
            }
        }

        if (dns) out.add("Итог: адрес сервера не найден. Проверьте интернет и адрес в Config.AI_SERVER_URL.");
        else if (!small) out.add("Итог: до сервера не достучаться. Попробуйте другой интернет (мобильный вместо Wi-Fi или наоборот).");
        else if (big) out.add("Итог: связь в порядке. Если подсказка не приходит, пришлите текст ошибки ИИ.");
        else if (timeoutBig) out.add("Итог: мелкие запросы проходят, а снимок экрана зависает. Похоже, сеть блокирует передачу больших запросов к backend. Проверьте другой интернет; если поможет, нужно проверить сетевую настройку сервера.");
        else out.add("Итог: снимок экрана на сервер не уходит. Пришлите текст этой проверки.");
        return out.toArray(new String[0]);
    }

    private int http(String method, String body, int readTimeout) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setRequestMethod(method);
            c.setConnectTimeout(10000);
            c.setReadTimeout(readTimeout);
            if (body != null) {
                byte[] data = body.getBytes("UTF-8");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                c.setFixedLengthStreamingMode(data.length);
                OutputStream os = c.getOutputStream();
                try {
                    os.write(data);
                } finally {
                    os.close();
                }
            }
            int code = c.getResponseCode();
            InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
            if (is != null) {
                try {
                    byte[] buf = new byte[4096];
                    int total = 0, n;
                    while ((n = is.read(buf)) > 0 && total < 20000) total += n;
                } finally {
                    is.close();
                }
            }
            return code;
        } finally {
            c.disconnect();
        }
    }

    static String brief(Throwable e) {
        if (e instanceof SocketTimeoutException) return "нет ответа вовремя";
        if (e instanceof UnknownHostException) return "адрес не найден";
        String n = e.getClass().getSimpleName();
        String m = e.getMessage();
        if (m != null && m.length() > 60) m = m.substring(0, 60);
        return m == null || m.length() == 0 ? n : n + ": " + m;
    }
}
