import java.util.*;

import ru.antlegion.helper.ai.*;

/** ИИ-подсказки: запрос → ответ → метки; отмена, ожидание, ошибки, автообновление, лимиты. */
public class AiHelperTest {
    static int ok, bad;

    static void check(boolean c, String w) {
        if (c) ok++;
        else {
            bad++;
            System.out.println("FAIL: " + w);
        }
    }

    /** Виртуальное время. */
    static final class Sched implements Scheduler {
        long now;
        long seq;
        final PriorityQueue<Object[]> q = new PriorityQueue<Object[]>(16, new Comparator<Object[]>() {
            public int compare(Object[] a, Object[] b) {
                int c = Long.compare((Long) a[0], (Long) b[0]);
                return c != 0 ? c : Long.compare((Long) a[2], (Long) b[2]);
            }
        });

        public void post(Runnable r, long d) {
            q.add(new Object[] {now + d, r, seq++});
        }

        public void cancel(Runnable r) {
            Iterator<Object[]> it = q.iterator();
            while (it.hasNext()) if (it.next()[1] == r) it.remove();
        }

        void run(long ms) {
            long end = now + ms;
            while (!q.isEmpty() && (Long) q.peek()[0] <= end) {
                Object[] e = q.poll();
                now = (Long) e[0];
                ((Runnable) e[1]).run();
            }
            now = end;
        }
    }

    static final class Store implements AiAccess.Store {
        final Map<String, String> m = new HashMap<String, String>();

        public String get(String k, String d) {
            return m.containsKey(k) ? m.get(k) : d;
        }

        public void put(String k, String v) {
            m.put(k, v);
        }
    }

    public static final class FakeFrame {
        public int version;
        FakeFrame(int version) { this.version = version; }
        public int getWidth() { return 540; }
        public int getHeight() { return 1200; }
        public int getPixel(int x, int y) { return version * 1000003 + x * 31 + y; }
    }

    static final class Frames implements FrameSource {
        boolean ready = true, nullFrame;
        float scale = 0.5f;
        int grabs, released, version;

        public boolean ready() { return ready; }
        public String notReadyReason() { return "Захват экрана выключен"; }
        public void grab(FrameCallback cb) {
            grabs++;
            if (nullFrame) cb.onFrame(null, 0, 0, 1f);
            else cb.onFrame(new FakeFrame(version), 540, 1200, scale);
        }
        public void release(Object f) { released++; }
    }

    /** ИИ с готовым ответом; delay — как долго «думает». */
    static final class Brain implements AiBrain {
        AiDecision answer;
        long delay;
        int calls;
        boolean cancelled;
        final Sched s;

        Brain(Sched s, AiDecision a) {
            this.s = s;
            answer = a;
        }

        public String name() { return "тест"; }
        public boolean ready() { return true; }
        public String notReadyReason() { return ""; }
        public void decide(AiObservation o, final Callback cb) {
            calls++;
            final AiDecision d = answer;
            if (delay <= 0) cb.done(d);
            else s.post(new Runnable() { public void run() { if (!cancelled) cb.done(d); } }, delay);
        }
        public void cancel() { cancelled = true; }
    }

    static AiHelper helper(Sched s, Store st, Frames f, AiBrain b) {
        AiHelper h = new AiHelper(s, new AiAccess(st, AiAccess.systemDay()));
        h.setBrain(b);
        h.setFrameSource(f);
        return h;
    }

    static AiDecision three() {
        return AiDecision.act("Ходов: 3",
            AiAction.swipe(100, 800, 200, 300, 450, "фигура 1 на строку 1"),
            AiAction.pause(300),
            AiAction.swipe(250, 800, 300, 400, 450, "фигура 2 на строку 2"),
            AiAction.tap(50, 60, ""),
            AiAction.back());
    }

    public static void main(String[] args) {
        // 1. без ИИ-сервера
        {
            Sched s = new Sched();
            AiHelper h = new AiHelper(s, new AiAccess(new Store(), AiAccess.systemDay()));
            h.setFrameSource(new Frames());
            check(!h.request() && h.status().contains("не подключён") && h.state() == AiHelper.IDLE, "no brain: " + h.status());
        }
        // 2. запрос → метки, масштаб кадра 0.5 → координаты экрана ×2
        {
            Sched s = new Sched();
            Frames f = new Frames();
            Brain b = new Brain(s, three());
            AiHelper h = helper(s, new Store(), f, b);
            check(h.request(), "request ok");
            check(h.busy(), "busy right after request");
            s.run(1000);
            check(h.showing() && h.hints().size() == 3, "3 hints, got " + h.hints().size());
            AiHint a = h.hints().get(0), t = h.hints().get(2);
            check(a.kind == AiHint.MOVE && a.n == 1 && a.x == 200 && a.y == 1600 && a.x2 == 400 && a.y2 == 600, "scaled move hint");
            check(h.hints().get(1).n == 2, "numbering");
            check(t.kind == AiHint.TAP && t.n == 3 && t.x == 100 && t.y == 120, "tap hint scaled");
            check(h.lines().size() == 4 && h.lines().get(0).startsWith("1. фигура 1") && h.lines().get(2).startsWith("3. "), "lines " + h.lines());
            check(h.lines().get(3).contains("Назад"), "back line");
            check(h.message().equals("Ходов: 3") && h.status().contains("3"), "message/status");
            check(f.released >= 1, "frame released");
            // повторный запрос заменяет метки
            b.answer = AiDecision.act("Один ход", AiAction.tap(10, 10, "сюда"));
            check(h.request(), "second request");
            s.run(1000);
            check(h.hints().size() == 1 && h.lines().get(0).equals("1. сюда"), "replaced hints");
            // скрыть
            h.clear();
            check(h.state() == AiHelper.IDLE && h.hints().isEmpty() && h.lines().isEmpty() && h.message().isEmpty(), "cleared");
        }
        // 3. занят: второй запрос не принимается; «Скрыть» во время ожидания отбрасывает поздний ответ
        {
            Sched s = new Sched();
            Frames f = new Frames();
            Brain b = new Brain(s, three());
            b.delay = 3000;
            AiHelper h = helper(s, new Store(), f, b);
            h.request();
            s.run(500);
            check(h.busy() && !h.request(), "busy guard");
            h.clear();
            s.run(10000);
            check(h.state() == AiHelper.IDLE && h.hints().isEmpty() && b.cancelled, "late answer ignored after clear");
        }
        // 4. ИИ не отвечает
        {
            Sched s = new Sched();
            Brain b = new Brain(s, three());
            b.delay = 10 * 60 * 1000;
            AiHelper h = helper(s, new Store(), new Frames(), b);
            h.request();
            s.run(70000);
            check(h.state() == AiHelper.IDLE && h.status().contains("не ответил") && b.cancelled, "timeout: " + h.status());
        }
        // 5. ответы: ошибка / готово / нужна помощь / ждать
        {
            Sched s = new Sched();
            Brain b = new Brain(s, AiDecision.error("нет сети"));
            AiHelper h = helper(s, new Store(), new Frames(), b);
            h.request(); s.run(500);
            check(h.state() == AiHelper.IDLE && h.status().contains("нет сети") && h.hints().isEmpty(), "error: " + h.status());
            b.answer = AiDecision.done("");
            h.request(); s.run(500);
            check(h.showing() && h.message().equals("Готово"), "done shows message");
            b.answer = AiDecision.needUser("откройте игру Тетрамино");
            h.request(); s.run(500);
            check(h.showing() && h.message().contains("откройте"), "need user shows message");
            b.answer = AiDecision.waitAndLook("");
            h.request(); s.run(500);
            check(h.showing() && h.message().contains("Жду") && h.hints().isEmpty(), "wait message");
        }
        // 6. кадр не получен
        {
            Sched s = new Sched();
            Frames f = new Frames();
            f.nullFrame = true;
            AiHelper h = helper(s, new Store(), f, new Brain(s, three()));
            h.request(); s.run(500);
            check(h.state() == AiHelper.IDLE && h.status().contains("кадр"), "null frame: " + h.status());
        }
        // 7. запрос с задержкой (из самого приложения): кадр берётся только через 5 с
        {
            Sched s = new Sched();
            Frames f = new Frames();
            AiHelper h = helper(s, new Store(), f, new Brain(s, three()));
            check(h.requestIn(5000) && h.status().contains("Откройте игру"), "delayed status " + h.status());
            s.run(4900);
            check(f.grabs == 0, "no grab before delay");
            s.run(300);
            check(f.grabs == 1 && h.showing(), "grab after delay");
        }
        // 8. автообновление: каждые refreshSec; «Скрыть» останавливает; дневной лимит запросов
        {
            Sched s = new Sched();
            Brain b = new Brain(s, three());
            AiHelper h = helper(s, new Store(), new Frames(), b);
            Frames f = new Frames();
            h = helper(s, new Store(), f, b);
            h.autoRefresh = true;
            h.refreshSec = 4;
            h.request();
            s.run(1000);
            check(b.calls == 1, "first call");
            s.run(4000);
            check(b.calls == 1, "unchanged screen does not consume another AI request");
            f.version++;
            s.run(9000);
            check(b.calls == 2, "changed screen triggers next call, calls=" + b.calls);
            h.clear();
            s.run(60000);
            check(b.calls == 2 && h.state() == AiHelper.IDLE, "clear stops auto");
            // Неизменный экран проверяется локально и не расходует дневной лимит.
            Sched s2 = new Sched();
            Brain b2 = new Brain(s2, three());
            Frames f2 = new Frames();
            AiHelper h2 = helper(s2, new Store(), f2, b2);
            h2.autoRefresh = true;
            h2.refreshSec = 3;
            h2.request();
            s2.run(10 * 60 * 1000);
            check(b2.calls == 1 && h2.showing(), "unchanged screen keeps one AI call");
            // «готово» останавливает автообновление
            Sched s3 = new Sched();
            Brain b3 = new Brain(s3, AiDecision.done("всё"));
            AiHelper h3 = helper(s3, new Store(), new Frames(), b3);
            h3.autoRefresh = true;
            h3.request();
            s3.run(60000);
            check(b3.calls == 1, "done stops auto");
        }
        // 9. бесплатный лимит
        {
            Sched s = new Sched();
            Brain b = new Brain(s, three());
            Store st = new Store();
            AiHelper h = helper(s, st, new Frames(), b);
            for (int i = 0; i < AiAccess.FREE_STEPS_PER_DAY; i++) {
                check(h.request(), "request " + i);
                s.run(300);
            }
            check(b.calls == AiAccess.FREE_STEPS_PER_DAY, "calls=" + b.calls);
            check(!h.request() && h.status().contains("лимит"), "limit reached: " + h.status());
            h.access().setPaid(true);
            check(h.request(), "paid unlimited");
            s.run(300);
        }
        // 10. захват выключен
        {
            Sched s = new Sched();
            Frames f = new Frames();
            f.ready = false;
            AiHelper h = helper(s, new Store(), f, new Brain(s, three()));
            check(!h.request() && h.status().contains("Захват"), "capture off: " + h.status());
        }
        System.out.println("AiHelperTest ok=" + ok + " bad=" + bad);
        if (bad > 0) System.exit(1);
    }
}
