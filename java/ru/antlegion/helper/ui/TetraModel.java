package ru.antlegion.helper.ui;

import java.util.ArrayList;
import java.util.Random;

import ru.antlegion.helper.core.TetraCore;

/**
 * Состояние «Тетрамино»: поле 9×9, колода из трёх фигур, ходы алгоритма с паузой и повтором.
 * Повторяет tetramino.js сайта: те же правила расстановки, автопауза, скорость, рисование фигур и поля.
 */
public final class TetraModel {
    static final int D = TetraCore.MAX_DRAW;

    static final class Snap {
        final int[] board;
        final int score, moves;
        final int[][][] deck;
        final boolean[] drawnFlags;

        Snap(int[] board, int score, int moves, int[][][] deck, boolean[] drawnFlags) {
            this.board = board;
            this.score = score;
            this.moves = moves;
            this.deck = deck;
            this.drawnFlags = drawnFlags;
        }
    }

    private final AppCore core;
    private final Random rnd = new Random();

    public int[] board = new int[TetraCore.SIZE * TetraCore.SIZE];
    public int score, moves, totalMoves;
    /** Колода: фигура (клетки {строка, столбец}) или null. */
    public int[][][] deck = new int[3][][];
    /** true — фигура в слоте нарисована пальцем (показывается точно по клеткам сетки 5×5). */
    public boolean[] deckDrawn = new boolean[3];
    /** Нарисованные сетки 5×5 для каждого слота. */
    public final boolean[][] drawn = new boolean[3][D * D];
    public final ArrayList<Snap> history = new ArrayList<Snap>();
    public boolean running, paused;
    /** true — режим «Рисование» фигур, false — «Выбор фигур». */
    public boolean drawMode;

    // настройки (как на сайте: автопауза, скорость 1–10, колонок в окне выбора, масштаб поля)
    public boolean autoPause;
    public int speed = 3, cols = 6, zoom = 100;

    // окно выбора фигур
    public int pickSlot = -1;
    public final ArrayList<Integer> picked = new ArrayList<Integer>();

    // рисование пальцем
    public int paintValue = 1;
    public int drawSlot = -1, drawValue = 1;

    private static final int LOOP = 0, WAIT = 1;
    private int phase = LOOP;
    private String savedSettings = "";

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            step();
        }
    };

    public TetraModel(AppCore core) {
        this.core = core;
    }

    // ------------------------------------------------------------------ настройки

    void load(AppCore.Store s) {
        String[] f = s.get("tetra.settings", "").split(",");
        if (f.length >= 4) {
            autoPause = "1".equals(f[0]);
            speed = AppCore.clamp(AppCore.parse(f[1], 3), 1, 10);
            int c = AppCore.parse(f[2], 6);
            cols = c == 3 || c == 4 ? c : 6;
            zoom = AppCore.clamp(AppCore.parse(f[3], 100), 50, 100);
        }
        savedSettings = encodeSettings();
    }

    String encodeSettings() {
        return (autoPause ? 1 : 0) + "," + speed + "," + cols + "," + zoom;
    }

    void saveIfChanged(AppCore.Store s) {
        String e = encodeSettings();
        if (!e.equals(savedSettings)) {
            savedSettings = e;
            s.put("tetra.settings", e);
        }
    }

    // ------------------------------------------------------------------ поле и колода

    public boolean hasUndo() {
        return !history.isEmpty();
    }

    public boolean anyDeck() {
        for (int[][] d : deck) if (d != null) return true;
        return false;
    }

    /** Закрасить/стереть клетку поля (только пока алгоритм не работает). */
    public void paintBoardCell(int idx, int val) {
        if (running || idx < 0 || idx >= board.length) return;
        if (board[idx] == val) return;
        board[idx] = val;
        core.invalidate();
    }

    /** Клетки слота в сетке 5×5: нарисованные — как есть, выбранные из списка — по центру. */
    public boolean[] slotCells(int slot) {
        boolean[] out = new boolean[D * D];
        int[][] sh = deck[slot];
        if (sh == null) return out;
        if (deckDrawn[slot]) {
            for (int[] p : sh) out[p[0] * D + p[1]] = true;
        } else {
            int[][] n = TetraCore.normalize(sh);
            int offR = (D - TetraCore.height(n)) / 2, offC = (D - TetraCore.width(n)) / 2;
            for (int[] p : n) out[(p[0] + offR) * D + p[1] + offC] = true;
        }
        return out;
    }

    private void syncDrawnSlot(int slot) {
        ArrayList<int[]> cells = new ArrayList<int[]>();
        for (int r = 0; r < D; r++) for (int c = 0; c < D; c++) if (drawn[slot][r * D + c]) cells.add(new int[] {r, c});
        if (cells.isEmpty()) {
            deck[slot] = null;
            deckDrawn[slot] = false;
        } else {
            deck[slot] = cells.toArray(new int[cells.size()][]);
            deckDrawn[slot] = true;
        }
    }

    private int drawnCount(int slot) {
        int n = 0;
        for (boolean b : drawn[slot]) if (b) n++;
        return n;
    }

    /** Один шаг рисования фигуры: value 1 — закрасить, 0 — стереть. */
    public void applyDrawCell(int slot, int cell, int value) {
        boolean[] g = drawn[slot];
        if (value == 1) {
            if (g[cell] || drawnCount(slot) >= TetraCore.MAX_DRAW) return;
            g[cell] = true;
        } else {
            if (!g[cell]) return;
            g[cell] = false;
        }
        syncDrawnSlot(slot);
        core.invalidate();
    }

    public void clearAllDrawn() {
        for (int i = 0; i < 3; i++) {
            java.util.Arrays.fill(drawn[i], false);
            if (deckDrawn[i]) {
                deck[i] = null;
                deckDrawn[i] = false;
            }
        }
    }

    // ------------------------------------------------------------------ окно выбора фигур

    public void openPick(int slot) {
        pickSlot = slot;
        picked.clear();
    }

    public void togglePick(int shapeIdx) {
        int k = picked.indexOf(shapeIdx);
        if (k >= 0) picked.remove(k);
        else if (picked.size() < 3) picked.add(shapeIdx);
    }

    /** «Разместить»: выбранные фигуры идут в пустые слоты, начиная с нажатого, по кругу. */
    public void confirmPick() {
        if (pickSlot < 0 || picked.isEmpty()) return;
        int k = 0;
        for (int i = 0; i < 3 && k < picked.size(); i++) {
            int slot = (pickSlot + i) % 3;
            if (deck[slot] == null) {
                deck[slot] = TetraCore.SHAPES[picked.get(k++)];
                deckDrawn[slot] = false;
            }
        }
        pickSlot = -1;
        picked.clear();
    }

    public void closePick() {
        pickSlot = -1;
        picked.clear();
    }

    // ------------------------------------------------------------------ игра

    public void newGame() {
        cancelTick();
        java.util.Arrays.fill(board, 0);
        score = 0;
        moves = 0;
        totalMoves = 0;
        deck = new int[3][][];
        deckDrawn = new boolean[3];
        history.clear();
        running = false;
        paused = false;
        phase = LOOP;
        core.invalidate();
    }

    /** Кнопка «Новая игра»: сначала стирает нарисованные фигуры, затем начинает заново. */
    public void clearAndNew() {
        clearAllDrawn();
        newGame();
    }

    public void undo() {
        if (history.isEmpty()) return;
        Snap s = history.remove(history.size() - 1);
        board = s.board;
        score = s.score;
        moves = s.moves;
        deck = s.deck;
        deckDrawn = s.drawnFlags;
        core.invalidate();
    }

    /** Кнопка «Старт/Пауза»: если алгоритм идёт — пауза/продолжить, иначе запустить. */
    public void togglePause() {
        if (running) {
            paused = !paused;
            core.invalidate();
        } else {
            runAutoPlace();
        }
    }

    private void runAutoPlace() {
        if (running) return;
        running = true;
        paused = false;
        phase = LOOP;
        for (int i = 0; i < 3; i++) {
            if (deck[i] == null) {
                deck[i] = TetraCore.SHAPES[rnd.nextInt(TetraCore.SHAPES.length)];
                deckDrawn[i] = false;
            }
        }
        totalMoves = moves + 3;
        core.invalidate();
        schedule(0);
    }

    private long delay() {
        return Math.max(60, 700 - speed * 60);
    }

    private void cancelTick() {
        core.clock.cancel(tick);
    }

    private void schedule(long ms) {
        core.clock.cancel(tick);
        core.clock.post(tick, ms);
    }

    private void finish() {
        running = false;
        paused = false;
        phase = LOOP;
        core.invalidate();
    }

    /** Один шаг цикла runAutoPlace из сайта. */
    private void step() {
        if (!running) return;
        if (phase == WAIT) {
            if (paused) {
                schedule(100);
                return;
            }
            phase = LOOP;
            schedule(delay());
            return;
        }
        if (!anyDeck()) {
            finish();
            return;
        }
        if (paused) {
            schedule(100);
            return;
        }
        int idx = 0;
        while (deck[idx] == null) idx++;
        TetraCore.Placement mv = TetraCore.findBestPlacement(board, deck[idx]);
        if (mv == null) {
            deck[idx] = null;
            deckDrawn[idx] = false;
            core.invalidate();
            schedule(0);
            return;
        }
        history.add(new Snap(board.clone(), score, moves, deck.clone(), deckDrawn.clone()));
        TetraCore.place(board, mv.v, mv.r, mv.c, 1);
        score += TetraCore.clearCompletedLines(board);
        deck[idx] = null;
        deckDrawn[idx] = false;
        moves++;
        core.invalidate();
        if (autoPause) {
            paused = true;
            phase = WAIT;
            schedule(100);
        } else {
            schedule(delay());
        }
    }

    public boolean playing() {
        return running && !paused;
    }
}
