package ru.antlegion.helper.ui;

import java.util.ArrayList;
import java.util.List;

import ru.antlegion.helper.core.TetraCore;
import ru.antlegion.helper.core.TetraTexts;

/**
 * Игра «Тетрамино»: поле, колода, ход расстановки по таймеру. Порт tetramino.js (без DOM).
 * Таймеры идут через AppCore.clock, поэтому расстановка продолжается, даже если панель свёрнута в шарик.
 */
public final class TetraModel {
    public static final int IDLE = 0, RUNNING = 1, PAUSED = 2;
    private static final int PH_READY = 0, PH_HINTED = 1, PH_CLEARING = 2;

    private static final class Snap {
        final int[] board;
        final String[] deck;
        final int score;
        final String sig;
        final int variant;

        Snap(int[] board, String[] deck, int score, String sig, int variant) {
            this.board = board;
            this.deck = deck;
            this.score = score;
            this.sig = sig;
            this.variant = variant;
        }
    }

    private final AppCore core;

    /** 0 — пусто, 1 — отметка игрока, 2..4 — поставлено AI из слота 0..2. */
    public int[] board = TetraCore.emptyBoard();
    public String[] deck = new String[3];
    public int score;
    public int status = IDLE;
    private int phase = PH_READY;
    private List<TetraCore.Move> plan;
    private int step;
    private int moveShown;
    private int finishedTotal;
    private int gained;

    /** Подсветка текущего хода: слот (−1 — нет) и клетки. */
    public int hintSlot = -1;
    public final boolean[] hintCell = new boolean[81];
    public int hintFirst = -1;
    public final boolean[] clearingCell = new boolean[81];
    private int[] clearingList;

    private final ArrayList<Snap> stack = new ArrayList<Snap>();
    private String lastUndoneSig;
    private int lastUndoneVariant;
    private Runnable timer;

    public String statusMsg = Txt.clean(TetraTexts.STATUS_INITIAL);

    // настройки
    public boolean autoPause;
    public int speed = 3;
    public int columns = 6;
    public int zoom = 100;

    public TetraModel(AppCore core) {
        this.core = core;
    }

    // ------------------------------------------------------------------ сохранение

    void load(AppCore.Store st) {
        String g = st.get("tetra.game", "");
        String[] p = g.split("\\|", -1);
        if (p.length == 3 && p[0].length() == 81) {
            int[] b = new int[81];
            boolean ok = true;
            for (int i = 0; i < 81; i++) {
                int v = p[0].charAt(i) - '0';
                if (v < 0 || v > 4) { ok = false; break; }
                b[i] = v;
            }
            if (ok) {
                board = b;
                String[] ids = p[1].split(",", -1);
                for (int k = 0; k < 3; k++) {
                    String id = k < ids.length ? ids[k] : "";
                    deck[k] = id.length() > 0 && TetraCore.pieceById(id) != null ? id : null;
                }
                score = Math.max(0, AppCore.parse(p[2], 0));
                if (deckCount() > 0 || score > 0 || anyMark()) statusMsg = Txt.clean(TetraTexts.STATUS_RESTORED);
            }
        }
        String s = st.get("tetra.settings", "");
        String[] q = s.split(",", -1);
        if (q.length == 4) {
            autoPause = "1".equals(q[0]);
            speed = AppCore.clamp(AppCore.parse(q[1], 3), 1, 10);
            int c = AppCore.parse(q[2], 6);
            columns = (c == 3 || c == 4 || c == 6) ? c : 6;
            zoom = AppCore.clamp(AppCore.parse(q[3], 100), TetraTexts.ZOOM_MIN, 100);
        }
    }

    private void saveGame() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 81; i++) b.append((char) ('0' + board[i]));
        StringBuilder d = new StringBuilder();
        for (int k = 0; k < 3; k++) {
            if (k > 0) d.append(',');
            if (deck[k] != null) d.append(deck[k]);
        }
        core.store.put("tetra.game", b + "|" + d + "|" + score);
    }

    public void saveSettings() {
        core.store.put("tetra.settings", (autoPause ? "1" : "0") + "," + speed + "," + columns + "," + zoom);
    }

    // ------------------------------------------------------------------ состояние

    public int deckCount() {
        int n = 0;
        for (String d : deck) if (d != null) n++;
        return n;
    }

    private boolean anyMark() {
        for (int v : board) if (v != 0) return true;
        return false;
    }

    public boolean canRepeat() {
        return !stack.isEmpty();
    }

    public int planTotal() {
        return plan == null ? 0 : plan.size();
    }

    public String counterText() {
        if (plan != null) return TetraTexts.moveCounter(moveShown, plan.size());
        if (finishedTotal > 0) return TetraTexts.moveCounter(finishedTotal, finishedTotal);
        return TetraTexts.moveCounter(0, 0);
    }

    public boolean active() {
        return status != IDLE;
    }

    private void setStatus(String m) {
        statusMsg = Txt.clean(m);
    }

    private void changed() {
        core.invalidate();
    }

    private String signature() {
        StringBuilder b = new StringBuilder();
        for (int v : board) b.append(v != 0 ? '1' : '0');
        b.append('|');
        for (int k = 0; k < 3; k++) {
            if (k > 0) b.append(',');
            if (deck[k] != null) b.append(deck[k]);
        }
        return b.toString();
    }

    // ------------------------------------------------------------------ правка поля и колоды

    public void toggleCell(int i) {
        if (status != IDLE) {
            setStatus(TetraTexts.STATUS_BUSY);
            changed();
            return;
        }
        board[i] = board[i] != 0 ? 0 : 1;
        finishedTotal = 0;
        saveGame();
        changed();
    }

    /** Применить выбор фигур из окна выбора. Возвращает true, если колода изменилась. */
    public boolean applyDeck(List<String> selection) {
        String[] next = new String[3];
        for (int k = 0; k < selection.size() && k < 3; k++) next[k] = selection.get(k);
        boolean differ = false;
        for (int k = 0; k < 3; k++) {
            String a = next[k], b = deck[k];
            if (a == null ? b != null : !a.equals(b)) differ = true;
        }
        if (differ) {
            deck = next;
            finishedTotal = 0;
            saveGame();
        }
        return differ;
    }

    public void deckSetMessage() {
        setStatus(deckCount() > 0 ? TetraTexts.STATUS_DECK_SET : TetraTexts.STATUS_DECK_EMPTY);
        changed();
    }

    // ------------------------------------------------------------------ расстановка

    private int delayMs() {
        return TetraTexts.delayMs(speed);
    }

    private void clearTimer() {
        if (timer != null) {
            core.clock.cancel(timer);
            timer = null;
        }
    }

    private void schedule(final Runnable fn, long ms) {
        clearTimer();
        timer = new Runnable() {
            @Override
            public void run() {
                if (timer == this) timer = null;
                fn.run();
            }
        };
        core.clock.post(timer, ms);
    }

    private final Runnable advanceRun = new Runnable() {
        @Override
        public void run() {
            advance();
        }
    };

    /** true — нужно открыть выбор фигур (колода пуста). */
    public boolean start() {
        if (status != IDLE) return false;
        List<TetraCore.DeckItem> items = new ArrayList<TetraCore.DeckItem>();
        for (int slot = 0; slot < 3; slot++) {
            if (deck[slot] != null) items.add(new TetraCore.DeckItem(slot, TetraCore.pieceById(deck[slot])));
        }
        if (items.isEmpty()) return true;
        String sig = signature();
        int variant = lastUndoneSig != null && lastUndoneSig.equals(sig) ? lastUndoneVariant + 1 : 0;
        TetraCore.Result res = TetraCore.solve(board, items, variant);
        finishedTotal = 0;
        if (res.moves.isEmpty()) {
            setStatus(TetraTexts.STATUS_NO_ROOM);
            plan = null;
            moveShown = 0;
            changed();
            return false;
        }
        stack.add(new Snap(board.clone(), deck.clone(), score, sig, variant));
        if (stack.size() > 30) stack.remove(0);
        lastUndoneSig = null;
        plan = res.moves;
        step = 0;
        phase = PH_READY;
        moveShown = 0;
        status = RUNNING;
        if (res.unplaced > 0) setStatus(TetraTexts.statusPartial(res.moves.size(), items.size()));
        advance();
        return false;
    }

    private void advance() {
        clearTimer();
        if (plan == null) return;
        final TetraCore.Move move = step < plan.size() ? plan.get(step) : null;
        if (phase == PH_READY) {
            if (move == null) {
                finish();
                return;
            }
            showHint(move);
            phase = PH_HINTED;
            moveShown = step + 1;
            setStatus(TetraTexts.statusHint(step + 1, plan.size(), move.slot, autoPause));
            if (autoPause) {
                status = PAUSED;
                changed();
                return;
            }
            schedule(advanceRun, delayMs());
        } else if (phase == PH_HINTED) {
            commit(move);
            phase = PH_CLEARING;
            schedule(new Runnable() {
                @Override
                public void run() {
                    endClearing();
                    step++;
                    phase = PH_READY;
                    if (step >= plan.size()) {
                        finish();
                        return;
                    }
                    if (status == RUNNING) schedule(advanceRun, TetraTexts.AFTER_CLEAR_MS);
                    changed();
                }
            }, move.units > 0 ? TetraTexts.CLEAR_MS : TetraTexts.NO_CLEAR_MS);
        }
        changed();
    }

    public void pause() {
        if (status != RUNNING) return;
        status = PAUSED;
        if (phase != PH_CLEARING) clearTimer();
        setStatus(TetraTexts.STATUS_PAUSED);
        changed();
    }

    public void resume() {
        if (status != PAUSED) return;
        status = RUNNING;
        changed();
        if (phase == PH_CLEARING) return;
        advance();
    }

    /** Кнопка «играть/пауза». true — нужно открыть выбор фигур. */
    public boolean playPause() {
        if (status == RUNNING) {
            pause();
            return false;
        }
        if (status == PAUSED) {
            resume();
            return false;
        }
        return start();
    }

    private void showHint(TetraCore.Move move) {
        removeHint();
        TetraCore.Piece p = TetraCore.pieceById(move.pieceId);
        boolean first = true;
        for (int[] rc : p.cells) {
            int i = (move.r + rc[0]) * 9 + move.c + rc[1];
            hintCell[i] = true;
            if (first) {
                hintFirst = i;
                first = false;
            }
        }
        hintSlot = move.slot;
    }

    private void removeHint() {
        for (int i = 0; i < 81; i++) hintCell[i] = false;
        hintSlot = -1;
        hintFirst = -1;
    }

    private void commit(TetraCore.Move move) {
        removeHint();
        TetraCore.Piece p = TetraCore.pieceById(move.pieceId);
        for (int[] rc : p.cells) board[(move.r + rc[0]) * 9 + move.c + rc[1]] = move.slot + 2;
        deck[move.slot] = null;
        int[] gone = move.units > 0 ? TetraCore.clearedCells(move.fr, move.fc, move.fb) : new int[0];
        clearingList = gone;
        for (int i : gone) clearingCell[i] = true;
        if (move.units > 0) {
            score += move.points;
            gained += move.points;
        }
        saveGame();
    }

    private void endClearing() {
        if (clearingList == null) return;
        for (int i : clearingList) {
            board[i] = 0;
            clearingCell[i] = false;
        }
        clearingList = null;
        saveGame();
    }

    private void finish() {
        clearTimer();
        removeHint();
        endClearing();
        int total = plan == null ? 0 : plan.size();
        plan = null;
        status = IDLE;
        phase = PH_READY;
        moveShown = total;
        finishedTotal = total;
        int g = gained;
        gained = 0;
        setStatus(TetraTexts.statusFinish(total, g, deckCount()));
        changed();
    }

    /** Аварийная остановка. */
    public boolean abort(String message) {
        if (status == IDLE) return false;
        clearTimer();
        removeHint();
        endClearing();
        plan = null;
        status = IDLE;
        phase = PH_READY;
        moveShown = 0;
        gained = 0;
        setStatus(message != null ? message : TetraTexts.STATUS_ABORTED);
        changed();
        return true;
    }

    /** Кнопка «Повтор»: вернуть состояние до последней расстановки. */
    public void repeat() {
        if (stack.isEmpty()) return;
        clearTimer();
        removeHint();
        endClearing();
        plan = null;
        status = IDLE;
        phase = PH_READY;
        moveShown = 0;
        gained = 0;
        finishedTotal = 0;
        Snap snap = stack.remove(stack.size() - 1);
        board = snap.board.clone();
        deck = snap.deck.clone();
        score = snap.score;
        lastUndoneSig = snap.sig;
        lastUndoneVariant = snap.variant;
        saveGame();
        setStatus(TetraTexts.STATUS_REPEAT_RESTORED);
        changed();
    }

    public boolean isDirty() {
        return score > 0 || anyMark() || deckCount() > 0;
    }

    public void newGame() {
        clearTimer();
        removeHint();
        endClearing();
        plan = null;
        status = IDLE;
        phase = PH_READY;
        moveShown = 0;
        gained = 0;
        finishedTotal = 0;
        board = TetraCore.emptyBoard();
        deck = new String[3];
        score = 0;
        stack.clear();
        lastUndoneSig = null;
        saveGame();
        setStatus(TetraTexts.STATUS_NEW_GAME);
        changed();
    }
}
