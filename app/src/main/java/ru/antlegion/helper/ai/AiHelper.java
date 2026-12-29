package ru.antlegion.helper.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * ИИ-подсказки: по команде пользователя берёт кадр экрана игры, спрашивает ИИ и показывает поверх игры, что и куда
 * нажать. Приложение само ничего не нажимает — нажимает пользователь. Методы вызываются из основного потока, ответы
 * из других потоков переводятся в основной через Scheduler.
 */
public final class AiHelper {
    public static final int IDLE = 0, BUSY = 1, SHOWING = 2;
    /** Сколько раз подряд подсказки могут обновляться сами, прежде чем остановиться. */
    public static final int AUTO_MAX = 30;

    private final Scheduler sched;
    private final AiAccess access;
    private final ArrayList<Runnable> listeners = new ArrayList<Runnable>();

    private AiBrain brain = new NoBrain();
    private FrameSource frames;

    // выбор пользователя
    public AiTask task = AiTask.TETRA;
    public int goal = AiTask.GOAL_AUTO;
    public boolean rotateAllowed = false;
    /** Обновлять подсказки сами каждые refreshSec секунд (нажимает по-прежнему пользователь). */
    public boolean autoRefresh = true;
    public int refreshSec = 2;

    // состояние
    private int state = IDLE;
    private int runId;
    private int autoCount;
    private int unstable;
    private int idle;
    private int step;
    private long lastFrameFingerprint = Long.MIN_VALUE;
    private long candidateFrameFingerprint = Long.MIN_VALUE;
    /** Сколько раз распознаватель уже попросил подождать на одной и той же позиции. */
    private int waits;
    private long waitFingerprint, decidedFingerprint;
    private String status = "";
    private String message = "";
    private List<AiHint> hints = Collections.emptyList();
    private List<String> lines = Collections.emptyList();
    private Object heldFrame;
    private Runnable timer, timeout;

    public AiHelper(Scheduler sched, AiAccess access) {
        this.sched = sched;
        this.access = access;
    }

    // ------------------------------------------------------------------ подключение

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

    // ------------------------------------------------------------------ что показывать

    public int state() {
        return state;
    }

    public boolean busy() {
        return state == BUSY;
    }

    public boolean showing() {
        return state == SHOWING;
    }

    public int step() {
        return step;
    }

    public String status() {
        return status;
    }

    /** Короткий текст ИИ для плашки («Ходов: 3»). */
    public String message() {
        return message;
    }

    public List<AiHint> hints() {
        return hints;
    }

    /** Строки плашки: «1. фигура 2 на строку 9, столбец 4». */
    public List<String> lines() {
        return lines;
    }

    public boolean captureReady() {
        return frames != null && frames.ready();
    }

    /** Первая причина, мешающая запросу, или null. */
    public String problem() {
        if (!brain.ready()) return brain.notReadyReason();
        if (frames == null || !frames.ready()) return frames == null ? "Захват экрана недоступен" : frames.notReadyReason();
        if (brain.requiresAccess() && !access.allowed()) return "Бесплатный лимит на сегодня исчерпан";
        return null;
    }

    /** Показать результат локального решателя без захвата экрана и сетевого запроса. */
    public void showManualResult(String result) {
        cancelWork();
        runId++;
        state = SHOWING;
        hints = Collections.emptyList();
        message = "Решено локально на устройстве";
        ArrayList<String> out = new ArrayList<String>();
        if (result != null) {
            String[] parts = result.split("\\n");
            for (String part : parts) if (part.length() > 0) out.add(part);
        }
        lines = Collections.unmodifiableList(out);
        status = "Готово: локальный решатель";
        changed();
    }

    /** Муравьи в ловушке: подсказка считается локально по вручную отмеченным клеткам. */
    public void solveTrapManually(boolean[] opened, boolean createMode, int schemeId) {
        ru.antlegion.helper.core.TrapCore core = new ru.antlegion.helper.core.TrapCore(new ru.antlegion.helper.core.TrapCore.Rnd() {
            @Override public double next() { return 0; }
        });
        core.loadState(createMode ? ru.antlegion.helper.core.TrapCore.CREATE : ru.antlegion.helper.core.TrapCore.AVOID, opened, schemeId);
        if (core.gameOver) {
            showManualResult("Партия завершена: новых ходов нет.");
        } else if (core.hint < 0) {
            showManualResult("Подходящих закрытых клеток нет.");
        } else {
            showManualResult("Рекомендуемая клетка: строка " + (core.hint / 5 + 1) + ", столбец " + (core.hint % 5 + 1) + ".\\n" +
                (createMode ? "Режим создания линий, схема " + schemeId + "." : "Режим избегания линий.") + "\\nРешение рассчитано локально.");
        }
    }

    /** Цветочная доска: расчёт выполняется локально, без OCR и интернета. */
    public void solveFlowerManually(String unit, List<Object> board) {
        java.util.Map<String, Object> reading = new java.util.HashMap<String, Object>();
        reading.put("unit", unit);
        reading.put("board", board);
        AiDecision decision = GamePlans.flower(reading);
        if (decision.status == AiDecision.ERROR || decision.status == AiDecision.NEED_USER) {
            showManualResult(decision.message);
        } else {
            showManualResult(decision.message);
        }
    }

    /** Сортировка колб: локально строит и проверяет план переливаний. */
    public void solveSortManually(String[] flasks, int capacity) {
        ru.antlegion.helper.core.SortCore.Analysis analysis = ru.antlegion.helper.core.SortCore.analyze(flasks, capacity);
        if (!analysis.errors.isEmpty()) { showManualResult("Проверьте поле: " + analysis.errors.get(0)); return; }
        if (analysis.total == 0) { showManualResult("Заполните колбы перед расчётом."); return; }
        if (analysis.unknown > 0) { showManualResult("Есть скрытые цвета (?): откройте их вручную и повторите расчёт."); return; }
        ru.antlegion.helper.core.SortCore.Solution solution =
            ru.antlegion.helper.core.SortCore.solve(flasks, capacity, false, 120000);
        if (!solution.ok) { showManualResult("Решение не найдено. Проверьте цвета и вместимость колб."); return; }
        if (solution.moves.isEmpty()) { showManualResult("Колбы уже отсортированы."); return; }
        StringBuilder out = new StringBuilder("План переливаний (" + solution.moves.size() + " ходов):");
        String[] state = flasks.clone();
        int shown = Math.min(solution.moves.size(), 30);
        for (int i = 0; i < shown; i++) {
            int[] move = solution.moves.get(i);
            out.append("\\n").append(i + 1).append(". Колба ").append(move[0] + 1)
                .append(" → колба ").append(move[1] + 1);
            state = ru.antlegion.helper.core.SortCore.apply(state, move);
        }
        if (shown < solution.moves.size()) out.append("\\n…ещё ").append(solution.moves.size() - shown).append(" ходов.");
        out.append("\\nПлан рассчитан локально; перед каждым переливанием сверяйте поле.");
        showManualResult(out.toString());
    }

    /** Тетрамино: ручное поле 9×9 и до трёх выбранных фигур, решение локально. */
    public void solveTetraManually(boolean[] occupied, int[][][] pieces, boolean rotate) {
        int[] board = new int[81];
        for (int i = 0; i < 81; i++) board[i] = occupied[i] ? 1 : 0;
        TetraPlanner.Move move = TetraPlanner.best(board, pieces, rotate);
        if (move == null) { showManualResult("Ни одна из выбранных фигур сейчас не помещается."); return; }
        StringBuilder out = new StringBuilder("Лучший ход: фигура ").append(move.slot + 1)
            .append(" — строка ").append(move.r + 1).append(", столбец ").append(move.c + 1).append(".");
        if (move.rot > 0) out.append("\\nПонадобится поворот: ").append(move.rot).append(" раз(а).");
        out.append("\\nХод рассчитан локально. Проверьте положение фигур перед переносом.");
        showManualResult(out.toString());
    }

    // ------------------------------------------------------------------ управление

    private void setStatus(String s) {
        status = s;
        changed();
    }

    /** Подсказать сейчас. false — нельзя (причина в статусе) или уже идёт запрос. */
    public boolean request() {
        return requestIn(0);
    }

    /** Подсказать через delayMs (чтобы успеть открыть игру, если запрос сделан из самого приложения). */
    public boolean requestIn(long delayMs) {
        if (state == BUSY) return false;
        String p = problem();
        if (p != null) {
            setStatus("Не получилось: " + p);
            return false;
        }
        autoCount = 0;
        step = 0;
        idle = 0;
        unstable = 0;
        waits = 0;
        lastFrameFingerprint = Long.MIN_VALUE;
        candidateFrameFingerprint = Long.MIN_VALUE;
        begin(delayMs);
        return true;
    }

    /**
     * Следующий шаг пошагового сопровождения: игрок сам выполняет показанное действие,
     * затем просит повторно проверить экран. Никаких касаний игра не получает от приложения.
     */
    public boolean requestNextStep() {
        if (state != SHOWING) return false;
        String p = problem();
        if (p != null) {
            setStatus("Следующий шаг недоступен: " + p);
            return false;
        }
        begin(0);
        return true;
    }

    private void begin(long delayMs) {
        cancelWork();
        runId++;
        state = BUSY;
        setStatus(delayMs > 500 ? "Откройте игру — подсказка появится через " + (delayMs / 1000) + " с" : "Смотрю экран…");
        schedule(delayMs);
    }

    /** Убрать подсказки и отменить запрос. */
    public void clear() {
        cancelWork();
        runId++;
        state = IDLE;
        hints = Collections.emptyList();
        lines = Collections.emptyList();
        message = "";
        setStatus("Подсказки скрыты");
    }

    private void cancelWork() {
        if (timer != null) sched.cancel(timer);
        if (timeout != null) sched.cancel(timeout);
        timer = null;
        timeout = null;
        if (state == BUSY) brain.cancel();
        releaseFrame();
    }

    private void releaseFrame() {
        if (heldFrame != null && frames != null) frames.release(heldFrame);
        heldFrame = null;
    }

    private void schedule(long ms) {
        if (timer != null) sched.cancel(timer);
        final int id = runId;
        timer = new Runnable() {
            @Override
            public void run() {
                timer = null;
                if (id == runId) grab(id);
            }
        };
        sched.post(timer, ms);
    }

    private void fail(String text) {
        cancelWork();
        runId++;
        state = IDLE;
        hints = Collections.emptyList();
        lines = Collections.emptyList();
        message = "";
        setStatus(text);
    }

    // ------------------------------------------------------------------ запрос

    private void grab(final int id) {
        if (state != BUSY) return;
        step++;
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
            fail("Не удалось получить кадр экрана");
            return;
        }
        Long state_ = brain.fingerprint(frame, task);
        long fingerprint = state_ != null ? state_.longValue() : frameFingerprint(frame);
        boolean local = brain instanceof LocalBrain;
        if (lastFrameFingerprint != Long.MIN_VALUE && fingerprint == lastFrameFingerprint) {
            unstable = 0;
            candidateFrameFingerprint = Long.MIN_VALUE;
            frames.release(frame);
            state = SHOWING;
            status = "Жду изменения экрана…";
            changed();
            if (local) scheduleAutoPoll(id, Math.min(500L, 250L + 50L * idle++));
            else scheduleAutoPoll(id);
            return;
        }
        idle = 0;
        // Пока идёт анимация, позиция меняется от кадра к кадру: подсказка считается, когда два кадра подряд
        // совпали. На телефоне проверка дешёвая, поэтому ждать можно долго; удалённому ИИ — не больше двух раз.
        if (lastFrameFingerprint != Long.MIN_VALUE && fingerprint != candidateFrameFingerprint && unstable < (local ? 14 : 2)) {
            unstable++;
            if (state_ != null && !hints.isEmpty()) {
                // Сохраняем последние метки во время перепроверки, чтобы контуры не мигали.
                // Новые координаты заменят их после завершения распознавания.
                lastFrameFingerprint = Long.MIN_VALUE + 1;
            }
            // метки от прежней позиции посреди анимации только сбивают — убираем до нового ответа
            if (local && !hints.isEmpty() && ((LocalBrain) brain).outdated(frame, task)) {
                hints = Collections.emptyList();
                lines = Collections.emptyList();
                message = "Жду, пока поле успокоится…";
                lastFrameFingerprint = Long.MIN_VALUE + 1;
            }
            candidateFrameFingerprint = fingerprint;
            frames.release(frame);
            state = SHOWING;
            status = "Проверяю изменение экрана…";
            changed();
            scheduleAutoPoll(id, local ? 150L : 400L); // перепроверяем быстро, а не через полный интервал
            return;
        }
        lastFrameFingerprint = fingerprint;
        decidedFingerprint = fingerprint;
        unstable = 0;
        candidateFrameFingerprint = Long.MIN_VALUE;
        if (brain.requiresAccess() && !access.consume()) {
            frames.release(frame);
            fail("Бесплатный лимит на сегодня исчерпан");
            return;
        }
        releaseFrame();
        heldFrame = frame;
        status = brain.requiresAccess() ? "Сервер анализирует новый экран…" : "Локально распознаю экран…";
        changed();
        String[] recent = lines.toArray(new String[0]);
        AiObservation obs = new AiObservation(task, goal, frame, w, h, scale, step, "", recent, rotateAllowed);
        timeout = new Runnable() {
            @Override
            public void run() {
                timeout = null;
                if (id != runId) return;
                brain.cancel();
                fail("ИИ не ответил вовремя");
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

    /** Отпечаток экрана по сетке пикселей Android Bitmap; не отправляет кадры в сеть. */
    private long frameFingerprint(Object frame) {
        try {
            java.lang.reflect.Method wm = frame.getClass().getMethod("getWidth");
            java.lang.reflect.Method hm = frame.getClass().getMethod("getHeight");
            java.lang.reflect.Method pm = frame.getClass().getMethod("getPixel", int.class, int.class);
            int w = ((Number) wm.invoke(frame)).intValue();
            int h = ((Number) hm.invoke(frame)).intValue();
            if (w < 1 || h < 1) return Long.MIN_VALUE;
            long hash = 0xcbf29ce484222325L;
            for (int gy = 0; gy < 64; gy++) {
                for (int gx = 0; gx < 36; gx++) {
                    int x = Math.min(w - 1, (gx * 2 + 1) * w / 72);
                    int y = Math.min(h - 1, (gy * 2 + 1) * h / 128);
                    int pixel = ((Number) pm.invoke(frame, x, y)).intValue();
                    hash ^= (pixel >>> 3) & 0x1f1f1f1f;
                    hash *= 0x100000001b3L;
                }
            }
            return hash;
        } catch (Exception ignored) {
            return System.identityHashCode(frame);
        }
    }

    private void scheduleAutoPoll(final int id) {
        // Маджонг и тетрамино распознаются на телефоне — короткий цикл, чтобы подсказка не запаздывала.
        boolean local = brain instanceof LocalBrain && (task == AiTask.MAHJONG || task == AiTask.TETRA || task == AiTask.BLOCKS);
        scheduleAutoPoll(id, local ? 300L : task == AiTask.MAHJONG ? 500L : Math.max(2, refreshSec) * 1000L);
    }

    private void scheduleAutoPoll(final int id, long delayMs) {
        if (!autoRefresh) return;
        if (timer != null) sched.cancel(timer);
        timer = new Runnable() {
            @Override public void run() {
                timer = null;
                if (id == runId && state == SHOWING && autoRefresh) begin(0);
            }
        };
        sched.post(timer, delayMs);
    }

    private void onDecision(int id, AiDecision d, float scale) {
        releaseFrame();
        if (d.status == AiDecision.ERROR) {
            fail("Ошибка распознавания: " + d.message);
            return;
        }
        // координаты ИИ — в пикселях кадра; кадр = экран × scale
        float k = scale > 0 ? 1f / scale : 1f;
        ArrayList<AiHint> hs = new ArrayList<AiHint>();
        ArrayList<String> ls = new ArrayList<String>();
        int n = 0;
        boolean back = false;
        for (AiAction a : d.actions) {
            if (a.type == AiAction.BACK) {
                back = true;
                continue;
            }
            if (a.type != AiAction.TAP && a.type != AiAction.SWIPE) continue;
            n++;
            String text = a.note.length() > 0 ? a.note : (a.type == AiAction.TAP ? "нажать здесь" : "перетащить сюда");
            ls.add(n + ". " + text);
            AiHint hint = a.type == AiAction.TAP ? AiHint.tap(n, a.x * k, a.y * k, a.note) : AiHint.move(n, a.x * k, a.y * k, a.x2 * k, a.y2 * k, a.note);
            hs.add(hint.outline(a.cells, a.source, k));
        }
        if (back) ls.add("Нажмите «Назад»");
        hints = Collections.unmodifiableList(hs);
        lines = Collections.unmodifiableList(ls);
        String msg = d.message;
        if (d.status == AiDecision.DONE && msg.length() == 0) msg = "Готово";
        if (d.status == AiDecision.WAIT && msg.length() == 0) msg = "Жду, когда экран изменится";
        message = msg;
        state = SHOWING;
        status = hs.isEmpty() ? (msg.length() > 0 ? msg : "Подсказок нет") : "Подсказки на экране: " + hs.size();
        changed();
        // «Подождите» от телефона: перечитать ещё несколько раз, даже если картинка больше не меняется
        if (brain instanceof LocalBrain && d.status == AiDecision.WAIT) {
            if (waitFingerprint != decidedFingerprint) {
                waitFingerprint = decidedFingerprint;
                waits = 0;
            }
            if (waits++ < 4) lastFrameFingerprint = Long.MIN_VALUE + 1;
        } else {
            waits = 0;
        }
        boolean again = autoRefresh && (d.status == AiDecision.ACT || d.status == AiDecision.WAIT);
        if (again) {
            autoCount++;
            scheduleAutoPoll(runId);
        }
    }
}
