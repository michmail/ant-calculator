import ru.antlegion.helper.ai.*;
import ru.antlegion.helper.ui.*;

/** Экран «ИИ-подсказки»: условия, выбор игры, подсказки на экране. */
public class Shots5 {
    static class FakeBrain implements AiBrain {
        boolean ready = true;
        public String name() { return ready ? "тестовый" : "не подключён"; }
        public boolean ready() { return ready; }
        public String notReadyReason() { return "ИИ-сервер ещё не подключён"; }
        public void decide(AiObservation o, Callback cb) {
            cb.done(AiDecision.act("Ходов: 2",
                AiAction.swipe(300, 900, 420, 1700, 450, "фигура 2 на строку 9, столбец 4"),
                AiAction.swipe(600, 900, 300, 1500, 450, "фигура 3 на строку 7, столбец 2")));
        }
        public void cancel() {}
    }

    static void setup(Harness h, boolean frames, FakeBrain b) {
        final boolean fr = frames;
        h.core.ai.setBrain(b);
        h.core.ai.setFrameSource(new FrameSource() {
            public boolean ready() { return fr; }
            public String notReadyReason() { return "Захват экрана выключен"; }
            public void grab(FrameCallback cb) { cb.onFrame(new Object(), 1080, 2400, 1f); }
            public void release(Object f) {}
        });
    }

    public static void main(String[] args) throws Exception {
        FakeBrain brain = new FakeBrain();
        brain.ready = false;
        Harness h = new Harness(360, 720, false, true);
        setup(h, false, brain);
        h.save("s90_home_ai");
        h.tapLabel("Открыть ИИ-подсказки");
        h.frame(true);
        System.out.println("screen=" + h.shell.screen);
        h.save("s91_ai_nothing");

        brain.ready = true;
        h.capRunning = true;
        h.modRunning = true;
        setup(h, true, brain);
        h.core.invalidate();
        h.frame(true);
        h.save("s92_ai_ready");
        h.tapLabel("Калькулятор войск");
        h.frame(true);
        h.save("s93_ai_calc_goal");
        h.tapLabel("Тетрамино");
        h.frame(false);
        h.tapLabel("Подсказать через 5 с");
        h.advance(6000);
        System.out.println("state=" + h.core.ai.state() + " hints=" + h.core.ai.hints().size() + " toasts=" + h.toasts);
        h.frame(true);
        h.save("s94_ai_showing");

        Harness o = new Harness(300, 400, true, true);
        setup(o, true, brain);
        o.shell.open(Shell.AI);
        o.frame(true);
        o.save("s99_ai_overlay");
    }
}
