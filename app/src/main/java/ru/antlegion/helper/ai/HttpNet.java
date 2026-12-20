package ru.antlegion.helper.ai;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Отправка запроса на сервер обычным HTTPS (без сторонних библиотек). */
public final class HttpNet implements RemoteBrain.Net {
    private volatile HttpURLConnection cur;

    @Override
    public RemoteBrain.Reply post(String url, String token, String device, String json) throws Exception {
        if (!(url.startsWith("https://") || url.startsWith("http://127.0.0.1") || url.startsWith("http://localhost"))) {
            throw new IllegalArgumentException("адрес сервера должен быть https");
        }
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        cur = c;
        try {
            c.setRequestMethod("POST");
            c.setConnectTimeout(10000);
            c.setReadTimeout(50000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            if (token != null && token.length() > 0) c.setRequestProperty("Authorization", "Bearer " + token);
            c.setRequestProperty("X-Device", device);
            byte[] data = json.getBytes("UTF-8");
            c.setFixedLengthStreamingMode(data.length);
            OutputStream os = c.getOutputStream();
            try {
                os.write(data);
            } finally {
                os.close();
            }
            int code = c.getResponseCode();
            InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String body = "";
            if (is != null) {
                try {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n, total = 0;
                    while ((n = is.read(buf)) > 0 && total < 2000000) {
                        bo.write(buf, 0, n);
                        total += n;
                    }
                    body = bo.toString("UTF-8");
                } finally {
                    is.close();
                }
            }
            return new RemoteBrain.Reply(code, body);
        } finally {
            c.disconnect();
            cur = null;
        }
    }

    @Override
    public void cancel() {
        HttpURLConnection c = cur;
        if (c != null) c.disconnect();
    }
}
