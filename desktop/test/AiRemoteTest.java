import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.*;

import ru.antlegion.helper.ai.*;
import ru.antlegion.helper.core.TetraCore;
import ru.antlegion.helper.core.TrapCore;

/** Клиент ИИ-сервера: разбор ответов, планировщики, связь по HTTP и работа агента целиком. */
public class AiRemoteTest {
    static int ok, bad;

    static void check(boolean c, String w) {
        if (c) ok++;
        else {
            bad++;
            System.out.println("FAIL: " + w);
        }
    }

    static AiObservation obs(AiTask t, int w, int h, boolean rotate) {
        return new AiObservation(t, 0, new Object(), w, h, 1f, 1, "ru.game", new String[0], rotate);
    }

    static final String BOARD_EMPTY = "000000000".repeat(9);

    public static void main(String[] args) throws Exception {
        // ---- Json
        Object o = Json.parse("{\"a\":[1,2.5,\"x\\n\\u0041\"],\"b\":{\"c\":true,\"d\":null},\"e\":-3e1}");
        check(Json.list(Json.get(o, "a")).size() == 3, "json list");
        check("x\nA".equals(Json.list(Json.get(o, "a")).get(2)), "json string escapes");
        check(Json.bool(Json.get(o, "b"), "c", false), "json bool");
        check(Json.num(o, "e", 0) == -30.0, "json number");
        check("\"a\\\"b\\n\"".equals(Json.quote("a\"b\n")), "json quote");
        boolean threw = false;
        try { Json.parse("{\"a\":"); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "json broken throws");
        threw = false;
        try { Json.parse("[1,2] x"); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "json trailing throws");

        // ---- Тетрамино: чтение → три хода
        String reading = "{\"kind\":\"reading\",\"board\":\"" + BOARD_EMPTY + "\",\"pieces\":[[\"##\",\"##\"],[\"###\"],[\"#\",\"#\"]],"
            + "\"boardRect\":[0.05,0.2,0.9,0.4],\"slots\":[[0.2,0.8],[0.5,0.8],[0.8,0.8]],\"message\":\"\"}";
        AiObservation ob = obs(AiTask.TETRA, 1000, 2000, false);
        AiDecision d = GamePlans.fromServer(Json.parse(reading), ob, 3);
        check(d.status == AiDecision.ACT, "tetra act " + d.message);
        int swipes = 0;
        for (AiAction a : d.actions) if (a.type == AiAction.SWIPE) swipes++;
        check(swipes == 3, "3 swipes, got " + swipes);
        AiAction first = d.actions.get(0);
        check((Math.abs(first.x - 200) < 0.01 || Math.abs(first.x - 500) < 0.01 || Math.abs(first.x - 800) < 0.01) && Math.abs(first.y - 1600) < 0.01, "first swipe starts at one of the three legal slots: " + first.x + "," + first.y);
        // ожидаемая точка: сторона поля = (0.9*1000 + 0.4*2000)/2 = 850
        int[] bd = new int[81];
        int[][][] pcs = {{{0, 0}, {0, 1}, {1, 0}, {1, 1}}, {{0, 0}, {0, 1}, {0, 2}}, {{0, 0}, {1, 0}}};
        TetraPlanner.Move m = TetraPlanner.best(bd, pcs, false);
        float cell = 850f / 9;
        float exx = 50 + (m.c + TetraCore.width(m.shape) / 2f) * cell;
        float eyy = 400 + (m.r + TetraCore.height(m.shape) / 2f) * cell;
        AiAction sw = d.actions.get(0);
        check(sw.type == AiAction.SWIPE && Math.abs(sw.x2 - exx) < 0.5 && Math.abs(sw.y2 - eyy) < 0.5, "swipe target " + sw.x2 + "," + sw.y2 + " vs " + exx + "," + eyy);
        // batch=1 → один ход
        d = GamePlans.fromServer(Json.parse(reading), ob, 1);
        swipes = 0;
        for (AiAction a : d.actions) if (a.type == AiAction.SWIPE) swipes++;
        check(swipes == 1, "batch 1");
        // пустые слоты → ждать; полное поле → готово; кривое поле → ошибка; нет рамки → нужна помощь
        String none = reading.replace("[[\"##\",\"##\"],[\"###\"],[\"#\",\"#\"]]", "[null,null,null]");
        check(GamePlans.fromServer(Json.parse(none), ob, 3).status == AiDecision.WAIT, "empty slots wait");
        String full = reading.replace(BOARD_EMPTY, "1".repeat(81));
        check(GamePlans.fromServer(Json.parse(full), ob, 3).status == AiDecision.DONE, "full board done");
        check(GamePlans.fromServer(Json.parse(reading.replace(BOARD_EMPTY, "0101")), ob, 3).status == AiDecision.ERROR, "bad board error");
        check(GamePlans.fromServer(Json.parse(reading.replace("\"boardRect\":[0.05,0.2,0.9,0.4],", "")), ob, 3).status == AiDecision.NEED_USER, "no rect need user");

        // ---- Ловушка
        String trap = "{\"kind\":\"reading\",\"mode\":\"avoid\",\"opened\":\"1100000000001000000000000\",\"scheme\":0,\"boardRect\":[0.1,0.3,0.5,0.5]}";
        AiObservation tob = obs(AiTask.TRAP, 1000, 2000, false);
        d = GamePlans.fromServer(Json.parse(trap), tob, 3);
        check(d.status == AiDecision.ACT && d.actions.size() == 1, "trap act");
        TrapCore tc = new TrapCore(() -> 0.0);
        boolean[] op = new boolean[25];
        String ops = "1100000000001000000000000";
        for (int i = 0; i < 25; i++) op[i] = ops.charAt(i) == '1';
        tc.loadState(TrapCore.AVOID, op, 0);
        int row = tc.hint / 5, col = tc.hint % 5;
        AiAction ta = d.actions.get(0);
        float tx = (0.1f + (col + 0.5f) / 5f * 0.5f) * 1000, ty = (0.3f + (row + 0.5f) / 5f * 0.5f) * 2000;
        check(tc.hint >= 0 && ta.type == AiAction.TAP && Math.abs(ta.x - tx) < 0.5 && Math.abs(ta.y - ty) < 0.5, "trap tap at hint cell");
        check(GamePlans.fromServer(Json.parse(trap.replace("avoid", "create")), tob, 3).status == AiDecision.NEED_USER, "create without scheme → need user");
        d = GamePlans.fromServer(Json.parse(trap.replace("avoid", "create").replace("\"scheme\":0", "\"scheme\":2")), tob, 3);
        check(d.status == AiDecision.ACT, "create with scheme");
        check(GamePlans.fromServer(Json.parse(trap.replace("1100000000001000000000000", "11")), tob, 3).status == AiDecision.ERROR, "trap bad length");
        // 16 ходов уже сделано → партия закончена
        check(GamePlans.fromServer(Json.parse(trap.replace("1100000000001000000000000", "1010101010101010100000000")), tob, 3).status != AiDecision.ERROR, "trap many opened ok");

        // ---- Свободные действия (калькулятор, цветочная доска)
        String acts = "{\"kind\":\"actions\",\"message\":\"выбираю мощь\",\"actions\":[{\"type\":\"tap\",\"x\":0.5,\"y\":0.25,\"note\":\"кнопка\"},{\"type\":\"wait\",\"ms\":300},{\"type\":\"swipe\",\"x\":0.1,\"y\":0.1,\"x2\":0.9,\"y2\":0.9,\"ms\":500},{\"type\":\"back\"}]}";
        d = GamePlans.fromServer(Json.parse(acts), obs(AiTask.CALC, 1000, 2000, false), 3);
        check(d.status == AiDecision.ACT && d.actions.size() == 4, "generic actions");
        check(Math.abs(d.actions.get(0).x - 500) < 0.01 && Math.abs(d.actions.get(0).y - 500) < 0.01, "generic tap scaled");
        check(GamePlans.fromServer(Json.parse(acts.replace("0.5,\"y\":0.25", "5,\"y\":0.25")), obs(AiTask.CALC, 1000, 2000, false), 3).status == AiDecision.ERROR, "coordinate outside frame → error");
        check(GamePlans.fromServer(Json.parse("{\"kind\":\"reading\"}"), obs(AiTask.CALC, 1000, 2000, false), 3).status == AiDecision.ERROR, "calc reading is error");
        check(GamePlans.fromServer(Json.parse("{\"kind\":\"wat\"}"), ob, 3).status == AiDecision.ERROR, "unknown kind");
        check(GamePlans.fromServer(Json.parse("[1]"), ob, 3).status == AiDecision.ERROR, "not object");

        // ---- Токен и номер устройства
        final Map<String, String> st = new HashMap<String, String>();
        AiAccess acc = new AiAccess(new AiAccess.Store() {
            public String get(String k, String d2) { return st.containsKey(k) ? st.get(k) : d2; }
            public void put(String k, String v) { st.put(k, v); }
        }, AiAccess.systemDay());
        check(acc.token().isEmpty() && acc.tokenMasked().equals("не введён"), "no token");
        acc.setToken("  ANT1.F.1800000000.abcdef0123456789  ");
        check(acc.token().startsWith("ANT1.F.") && acc.tokenMasked().contains("…") && !acc.tokenMasked().contains("0123456789"), "token masked");
        String dev = acc.deviceId();
        check(dev.length() >= 16 && dev.equals(acc.deviceId()), "device id stable");

        // ---- HTTP: сервер-заглушка, RemoteBrain, агент целиком
        final List<String> bodies = Collections.synchronizedList(new ArrayList<String>());
        final List<String> auths = Collections.synchronizedList(new ArrayList<String>());
        final List<String> devices = Collections.synchronizedList(new ArrayList<String>());
        final String[] mode = {"reading"};
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        final String finalReading = reading;
        srv.createContext("/", ex -> {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = ex.getRequestBody().read(buf)) > 0) bo.write(buf, 0, n);
            bodies.add(bo.toString("UTF-8"));
            auths.add(ex.getRequestHeaders().getFirst("Authorization"));
            devices.add(ex.getRequestHeaders().getFirst("X-Device"));
            int code = 200;
            String resp = finalReading;
            if (mode[0].equals("401")) { code = 401; resp = "{\"kind\":\"error\",\"message\":\"токен не принят\"}"; }
            if (mode[0].equals("429")) { code = 429; resp = "{}"; }
            if (mode[0].equals("500")) { code = 500; resp = "oops"; }
            if (mode[0].equals("junk")) resp = "<html>";
            byte[] rb = resp.getBytes("UTF-8");
            ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            ex.sendResponseHeaders(code, rb.length);
            ex.getResponseBody().write(rb);
            ex.close();
        });
        srv.start();
        String url = "http://127.0.0.1:" + srv.getAddress().getPort() + "/";
        final byte[] jpeg = new byte[300];
        for (int i = 0; i < jpeg.length; i++) jpeg[i] = (byte) i;
        RemoteBrain.FrameEncoder enc = (frame, maxSide) -> jpeg;

        // без токена и без адреса — не готов, причина понятная
        RemoteBrain noUrl = new RemoteBrain("", acc, enc, new HttpNet());
        check(!noUrl.ready() && noUrl.notReadyReason().contains("не подключён"), "no url");
        AiAccess accNoTok = new AiAccess(new AiAccess.Store() {
            public String get(String k, String d2) { return d2; }
            public void put(String k, String v) { }
        }, AiAccess.systemDay());
        RemoteBrain noTok = new RemoteBrain(url, accNoTok, enc, new HttpNet());
        check(noTok.ready(), "token not required by default");
        noTok.requireToken = true;
        check(!noTok.ready() && noTok.notReadyReason().contains("токен"), "no token reason when required");

        for (String[] c : new String[][] {{"401", "токен не принят"}, {"429", "лимит"}, {"500", "недоступен"}, {"junk", "неразборчив"}}) {
            mode[0] = c[0];
            RemoteBrain rb = new RemoteBrain(url, acc, enc, new HttpNet());
            final CountDownLatch l = new CountDownLatch(1);
            final AiDecision[] out = new AiDecision[1];
            rb.decide(ob, x -> { out[0] = x; l.countDown(); });
            check(l.await(10, TimeUnit.SECONDS) && out[0].status == AiDecision.ERROR && out[0].message.contains(c[1]), "http " + c[0] + ": " + (out[0] == null ? null : out[0].message));
        }

        // подсказки целиком на настоящем времени
        mode[0] = "reading";
        bodies.clear(); auths.clear(); devices.clear();
        final ScheduledExecutorService ses = Executors.newSingleThreadScheduledExecutor();
        final Map<Runnable, ScheduledFuture<?>> futs = new ConcurrentHashMap<Runnable, ScheduledFuture<?>>();
        Scheduler rs = new Scheduler() {
            public void post(Runnable r, long ms) { futs.put(r, ses.schedule(r, ms, TimeUnit.MILLISECONDS)); }
            public void cancel(Runnable r) { ScheduledFuture<?> f = futs.remove(r); if (f != null) f.cancel(false); }
        };
        final AiHelper ag = new AiHelper(rs, new AiAccess(new AiAccess.Store() {
            public String get(String k, String d2) { return st.containsKey(k) ? st.get(k) : d2; }
            public void put(String k, String v) { st.put(k, v); }
        }, AiAccess.systemDay()));
        ag.setBrain(new RemoteBrain(url, ag.access(), enc, new HttpNet()));
        ag.setFrameSource(new FrameSource() {
            public boolean ready() { return true; }
            public String notReadyReason() { return ""; }
            public void grab(FrameCallback cb) { cb.onFrame(new Object(), 1000, 2000, 1f); }
            public void release(Object f) { }
        });
        ag.task = AiTask.TETRA;
        ag.goal = AiTask.GOAL_POWER;
        ses.submit(() -> ag.request()).get();
        Thread.sleep(1500);
        final Object[] fin = new Object[3];
        ses.submit(() -> { fin[0] = ag.hints().size(); fin[1] = ag.showing(); fin[2] = ag.status(); }).get();
        check(Boolean.TRUE.equals(fin[1]) && (Integer) fin[0] == 3, "hints from server reading: " + fin[0] + " " + fin[2]);
        check(bodies.size() == 1 && auths.get(0).startsWith("Bearer ANT1.F.") && devices.get(0).equals(dev), "token header sent when token present: " + auths + devices);
        Object req = Json.parse(bodies.get(0));
        check("tetra".equals(Json.str(req, "task", "")) && "power".equals(Json.str(req, "goal", "")), "request task/goal");
        check(Arrays.equals(Base64.getDecoder().decode(Json.str(req, "image", "")), jpeg), "image arrives intact");
        check(Json.list(Json.get(req, "recent")) != null && !Json.bool(req, "rotate", true), "request recent/rotate");
        ses.shutdownNow();
        srv.stop(0);
        System.out.println("AiRemoteTest ok=" + ok + " bad=" + bad);
        if (bad > 0) System.exit(1);
    }
}
