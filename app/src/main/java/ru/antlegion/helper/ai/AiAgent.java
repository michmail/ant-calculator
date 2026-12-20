package ru.antlegion.helper.ai;

import java.util.ArrayList;
import java.util.List;

/**
 * Цикл автопилота: кадр экрана → ИИ-движок → действия → нажатия в игре → следующий кадр.
 * Всё делается только по команде пользователя; «Стоп» работает всегда. Все методы вызываются из основного потока,
 * ответы из других потоков агент сам переводит в основной через Scheduler.
 */
public final class AiAgent {
    public static final int IDLE = 0, RUNNING = 1, PAUSED = 2, CONFIRM = 3;

    private static final int LOG_MAX = 60;
    private static final int WAIT_GAME_TRIES = 25;

    private final Scheduler sched;
    private final AiAccess access;
    private final ArrayList<Runnable> listeners = new ArrayList<Runnable>();
    private final ArrayList<String> log = new ArrayList<String>();

    private AiBrain brain = new NoBrain();
    private FrameSource frames;
    private ActionExecutor exec;

    // выбор пользователя
    public AiTask task = AiTask.TETRA;
    public int goal = AiTask.GOAL_AUTO;
    /** true — перед каждым действием ждать «Подтвердить». */
    public boolean confirmEach = false;
    public int stepDelayMs = 1200;
    public int maxSteps = 30;
    public boolean rotateAllowed = false;

    // состояние
    private int state = IDLE;
    private int runId;
    private int step;
    private int failures;
    private int waitGameTries;
    private String gamePackage;
    private String status = "";
    private Object heldFrame;
    private List<AiAction> pending;
    private String pendingMessage = "";
    private Runnable timer, timeout;

    public AiAgent(Scheduler sched, AiAccess access) {
        this.sched = sched;
        this.access = access;
    }

    // ------------------------------------------------------------------ подключение частей

    public void setBrain(AiBrain b) {
        brain = b == null ? new NoBrain() : b;
        changed();
    }

    public AiBrain brain() {
        return brain;
    }

    public void setFrameSource(FrameSource f) {
        frames = f;
    }

    public void setExecutor(ActionExecutor e) {
        exec = e;
    }

    public AiAccess access() {
        return access;
    }

    public void addListener(Runnable r) {
        if (!listeners.contains(r)) listeners.add(r);
    }

    public void removeListener(Runnable r) {
        listeners.remove(r);
    }

    private void changed() {
        for (int i = 0; i < listeners.size(); i++) listeners.get(i).run();
    }

    // ------------------------------------------------------------------ состояние для экрана

    public int state() {
        return state;
    }

    public boolean active() {
        return state != IDLE;
    }

    public int step() {
        return step;
    }

    public String status() {
        return status;
    }

    public String gamePackage() {
        return gamePackage;
    }

    /** Действия, которые ждут подтверждения (в человеческом виде). */
    public String[] pendingLines() {
        if (pending == null) return new String[0];
        String[] out = new String[pending.size()];
        for (int i = 0; i < out.length; i++) out[i] = pending.get(i).describe();
        return out;
    }

    public String pendingMessage() {
        return pendingMessage;
    }

    public String[] logLines(int max) {
        int n = Math.min(max, log.size());
        String[] out = new String[n];
        for (int i = 0; i < n; i++) out[i] = log.get(log.size() - n + i);
        return out;
    }

    public void clearLog() {
        log.clear();
        changed();
    }

    // ------------------------------------------------------------------ готовность

    public boolean captureReady() {
        return frames != null && frames.ready();
    }

    public boolean tapsReady() {
        return exec != null && exec.ready();
    }

    /** Первая причина, мешающая запуску, или null. */
    public String problem() {
        if (!brain.ready()) return brain.notReadyReason();
        if (frames == null || !frames.ready()) return frames == null ? "Захват экрана недоступен" : frames.notReadyReason();
        if (exec == null || !exec.ready()) return exec == null ? "Управление нажатиями недоступно" : exec.notReadyReason();
        if (!access.allowed()) return "Бесплатный лимит на сегодня исчерпан";
        return null;
    }

    // ------------------------------------------------------------------ управление

    private void addLog(String s) {
        log.add(s);
        while (log.size() > LOG_MAX) log.remove(0);
    }

    private void setStatus(String s) {
        status = s;
        addLog(s);
        changed();
    }

    /** Запуск. Возвращает false и пишет причину в статус, если чего-то не хватает. */
    public boolean start() {
        if (state != IDLE) return false;
        String p = problem();
        if (p != null) {
            setStatus("Не запущено: " + p);
            return false;
        }
        runId++;
        step = 0;
        failures = 0;
        waitGameTries = 0;
        gamePackage = null;
        pending = null;
        state = RUNNING;
        setStatus("Запуск: " + task.title + (task.hasGoal ? ", цель — " + AiTask.GOAL_NAMES[goal] : ""));
        schedule(300);
        return true;
    }

    public void pause() {
        if (state == RUNNING) {
            state = PAUSED;
            setStatus("Пауза");
        }
    }

    public void resume() {
        if (state == PAUSED) {
            state = RUNNING;
            setStatus("Продолжаю");
            schedule(100);
        }
    }

    /** Остановить немедленно (кнопка «Стоп», уход игры с экрана, ошибка). */
    public void stop(String why) {
        if (state == IDLE) return;
        shutdown();
        setStatus(why == null || why.length() == 0 ? "Остановлено" : why);
    }

    private void shutdown() {
        runId++;
        state = IDLE;
        pending = null;
        clearTimers();
        brain.cancel();
        if (exec != null) exec.cancel();
        releaseFrame();
    }

    private void clearTimers() {
        if (timer != null) sched.cancel(timer);
        if (timeout != null) sched.cancel(timeout);
        timer = null;
        timeout = null;
    }

    private void releaseFrame() {
        if (heldFrame != null && frames != null) frames.release(heldFrame);
        heldFrame = null;
    }

    /** Подтвердить показанные действия. */
    public void confirm() {
        if (state != CONFIRM || pending == null) return;
        List<AiAction> acts = pending;
        pending = null;
        state = RUNNING;
        changed();
        runActions(acts, runId);
    }

    /** Не выполнять показанное — ИИ посмотрит экран заново. */
    public void skip() {
        if (state != CONFIRM) return;
        pending = null;
        state = RUNNING;
        setStatus("Пропущено");
        schedule(stepDelayMs);
    }

    // ------------------------------------------------------------------ цикл

    private void schedule(long ms) {
        if (timer != null) sched.cancel(timer);
        final int id = runId;
        timer = new Runnable() {
            @Override
            public void run() {
                timer = null;
                if (id == runId) tick(id);
            }
        };
        sched.post(timer, ms);
    }

    private void tick(final int id) {
        if (id != runId || state == IDLE) return;
        if (state == PAUSED || state == CONFIRM) return; // продолжит resume()/confirm()/skip()
        if (step >= Math.max(1, maxSteps)) {
            stop("Готово: достигнут лимит шагов (" + maxSteps + ")");
            return;
        }
        // игра должна быть на экране
        String fg = exec.foregroundPackage();
        if (fg == null) {
            if (gamePackage == null) {
                if (++waitGameTries > WAIT_GAME_TRIES) {
                    stop("Игра не найдена на экране. Откройте игру и запустите снова");
                    return;
                }
                if (waitGameTries == 1) setStatus("Жду, когда откроется игра…");
                schedule(800);
                return;
            }
            stop("Игра ушла с экрана — остановлено");
            return;
        }
        if (gamePackage == null) {
            gamePackage = fg;
            addLog("Игра: " + fg);
        } else if (!gamePackage.equals(fg)) {
            stop("Игра ушла с экрана — остановлено");
            return;
        }
        if (!access.consume()) {
            stop("Бесплатный лимит на сегодня исчерпан");
            return;
        }
        step++;
        status = "Шаг " + step + ": смотрю экран…";
        changed();
        frames.grab(new FrameSource.FrameCallback() {
            @Override
            public void onFrame(final Object frame, final int w, final int h, final float scale) {
                sched.post(new Runnable() {
                    @Override
                    public void run() {
                        if (id != runId) {
                            if (frame != null && frames != null) frames.release(frame);
                            return;
                        }
                        onFrameReady(id, frame, w, h, scale);
                    }
                }, 0);
            }
        });
    }

    private void onFrameReady(final int id, Object frame, int w, int h, final float scale) {
        if (frame == null) {
            if (++failures >= 3) {
                stop("Не удалось получить кадр экрана — остановлено");
            } else {
                addLog("Кадр не получен, пробую ещё раз");
                schedule(stepDelayMs);
            }
            return;
        }
        releaseFrame();
        if (state != RUNNING) {
            frames.release(frame);
            return;
        }
        heldFrame = frame;
        status = "Шаг " + step + ": ИИ думает…";
        changed();
        AiObservation obs = new AiObservation(task, goal, frame, w, h, scale, step, gamePackage, logLines(6), rotateAllowed);
        timeout = new Runnable() {
            @Override
            public void run() {
                timeout = null;
                if (id != runId) return;
                brain.cancel();
                stop("ИИ не ответил вовремя — остановлено");
            }
        };
        sched.post(timeout, 60000);
        brain.decide(obs, new AiBrain.Callback() {
            @Override
            public void done(final AiDecision d) {
                sched.post(new Runnable() {
                    @Override
                    public void run() {
                        if (id != runId) return;
                        if (timeout != null) sched.cancel(timeout);
                        timeout = null;
                        onDecision(id, d, scale);
                    }
                }, 0);
            }
        });
    }

    private void onDecision(int id, AiDecision d, float scale) {
        releaseFrame();
        if (state != RUNNING) return; // пока ждали ответ, нажали «Пауза» — ответ отбрасываем
        switch (d.status) {
            case AiDecision.ERROR:
                stop("Ошибка ИИ: " + d.message);
                return;
            case AiDecision.DONE:
                stop("Готово: " + (d.message.length() > 0 ? d.message : "задача выполнена"));
                return;
            case AiDecision.NEED_USER:
                state = PAUSED;
                setStatus("Нужна ваша помощь: " + d.message);
                return;
            case AiDecision.WAIT:
                setStatus(d.message.length() > 0 ? d.message : "Жду…");
                schedule(stepDelayMs);
                return;
            default:
                break;
        }
        if (d.actions.isEmpty()) {
            setStatus(d.message.length() > 0 ? d.message : "ИИ не предложил действий");
            schedule(stepDelayMs);
            return;
        }
        // координаты ИИ — в пикселях кадра; кадр = экран × scale
        float k = scale > 0 ? 1f / scale : 1f;
        ArrayList<AiAction> screen = new ArrayList<AiAction>();
        for (AiAction a : d.actions) screen.add(a.scaled(k));
        pendingMessage = d.message;
        if (d.message.length() > 0) addLog("ИИ: " + d.message);
        if (confirmEach) {
            pending = screen;
            state = CONFIRM;
            status = "Подтвердите действие";
            changed();
            return;
        }
        runActions(screen, id);
    }

    private void runActions(List<AiAction> acts, final int id) {
        status = "Шаг " + step + ": выполняю…";
        for (AiAction a : acts) addLog("Делаю: " + a.describe());
        changed();
        exec.run(acts, new ActionExecutor.Done() {
            @Override
            public void done(final boolean ok, final String error) {
                sched.post(new Runnable() {
                    @Override
                    public void run() {
                        if (id != runId || state == IDLE) return;
                        if (!ok) {
                            if (++failures >= 3) {
                                stop("Нажатия не проходят: " + (error == null ? "ошибка" : error));
                                return;
                            }
                            addLog("Нажатие не прошло: " + (error == null ? "ошибка" : error));
                        } else {
                            failures = 0;
                        }
                        status = "Шаг " + step + ": готово";
                        changed();
                        if (state == RUNNING) schedule(stepDelayMs);
                    }
                }, 0);
            }
        });
    }
}
