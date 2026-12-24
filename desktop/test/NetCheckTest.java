import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import ru.antlegion.helper.ai.*;

public class NetCheckTest {
    static int ok = 0, bad = 0;
    static void check(boolean c, String m) { if (c) ok++; else { bad++; System.out.println("FAIL " + m); } }

    static String run(String url) throws Exception {
        final NetCheck n = new NetCheck(url, new Scheduler() {
            public void post(Runnable r, long d) { r.run(); }
            public void cancel(Runnable r) {}
        }, new Runnable() { public void run() {} });
        n.start();
        for (int i = 0; i < 400 && n.busy(); i++) Thread.sleep(50);
        return String.join("\n", n.lines());
    }

    public static void main(String[] a) throws Exception {
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.createContext("/", ex -> {
            byte[] in = ex.getRequestBody().readAllBytes();
            int code = ex.getRequestMethod().equals("GET") ? 200 : (in.length > 90000 ? 400 : 500);
            byte[] out = "{\"kind\":\"error\"}".getBytes();
            ex.sendResponseHeaders(code, out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        s.start();
        String good = run("http://127.0.0.1:" + s.getAddress().getPort() + "/");
        check(good.contains("1. Сервер отвечает: код 200") && good.contains("2. Отправка 100 КБ: ответ получен, код 400") && good.contains("связь в порядке"), "good: " + good);
        s.stop(0);
        String dead = run("http://127.0.0.1:" + s.getAddress().getPort() + "/");
        check(dead.contains("1. Сервер не отвечает") && dead.contains("до сервера не достучаться"), "dead: " + dead);
        check(run("").contains("не задан"), "empty url");
        String bad2 = run("http://no-such-host.invalid/");
        check(bad2.contains("адрес не найден") || bad2.contains("не отвечает"), "dns: " + bad2);
        System.out.println("NetCheckTest ok=" + ok + " bad=" + bad);
    }
}
