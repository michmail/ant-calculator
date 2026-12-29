package ru.antlegion.helper.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Логика «Муравьёв в ловушке» — перенос trap.js сайта: поле 5×5, 16 ходов, режимы «Избегать» и «Создать», подсказки. */
public final class TrapCore {
    public interface Rnd {
        double next();
    }

    public static final int SIZE = 5, MAX_MOVES = 16, WIN_LINE_LENGTH = 5, TARGET_LINES = 5;
    public static final int EMPTY = 0, ANT = 1, TRAP = 2;
    public static final int T_H = 0, T_V = 1, T_D = 2;
    public static final String AVOID = "avoid", CREATE = "create";

    public static final class Line {
        public final int type, index;
        public final int[] cells;

        Line(int type, int index, int[] cells) {
            this.type = type;
            this.index = index;
            this.cells = cells;
        }

        boolean same(int t, int i) {
            return type == t && index == i;
        }
    }

    public static final class Scheme {
        public final int id;
        public final String name;
        final int[][] lines;     // {type, index}
        final int[][] keyCells;  // {row, col}

        Scheme(int id, String name, int[][] lines, int[][] keyCells) {
            this.id = id;
            this.name = name;
            this.lines = lines;
            this.keyCells = keyCells;
        }
    }

    private static int[] L(int t, int i) {
        return new int[] {t, i};
    }

    public static final Scheme[] SCHEMES = {
        new Scheme(1, "Крест с диагоналями", new int[][] {L(T_H, 0), L(T_H, 4), L(T_V, 0), L(T_V, 4), L(T_D, 1)},
            new int[][] {{0, 0}, {0, 4}, {4, 0}, {4, 4}, {2, 2}}),
        new Scheme(2, "Угловой крест", new int[][] {L(T_H, 2), L(T_V, 2), L(T_D, 1), L(T_D, 2), L(T_H, 1)},
            new int[][] {{2, 2}, {0, 0}, {4, 4}, {0, 4}, {4, 0}}),
        new Scheme(3, "Буква X с обрамлением", new int[][] {L(T_D, 1), L(T_D, 2), L(T_H, 0), L(T_H, 4), L(T_V, 2)},
            new int[][] {{2, 2}, {0, 0}, {4, 4}, {0, 4}, {4, 0}}),
        new Scheme(4, "Звезда", new int[][] {L(T_H, 2), L(T_V, 2), L(T_D, 1), L(T_D, 2), L(T_H, 1)},
            new int[][] {{2, 2}, {1, 1}, {3, 3}, {1, 3}, {3, 1}}),
        new Scheme(5, "Квадрат с диагоналями", new int[][] {L(T_H, 0), L(T_H, 4), L(T_V, 0), L(T_V, 4), L(T_D, 1)},
            new int[][] {{0, 0}, {0, 4}, {4, 0}, {4, 4}, {2, 2}}),
        new Scheme(6, "Треугольные паттерны", new int[][] {L(T_H, 0), L(T_H, 2), L(T_H, 4), L(T_D, 1), L(T_D, 2)},
            new int[][] {{0, 0}, {0, 4}, {4, 0}, {4, 4}, {2, 2}}),
        new Scheme(7, "Шахматный порядок", new int[][] {L(T_H, 0), L(T_H, 2), L(T_H, 4), L(T_V, 1), L(T_V, 3)},
            new int[][] {{0, 1}, {0, 3}, {4, 1}, {4, 3}, {2, 2}}),
        new Scheme(8, "Симметричный узор", new int[][] {L(T_H, 0), L(T_H, 4), L(T_V, 0), L(T_V, 4), L(T_H, 2)},
            new int[][] {{0, 0}, {0, 4}, {4, 0}, {4, 4}, {2, 2}}),
    };

    /** 12 линий в порядке сайта: 5 горизонтальных, 5 вертикальных, две диагонали (индексы 1 и 2). */
    public static final List<Line> LINES = new ArrayList<Line>();

    static {
        for (int r = 0; r < SIZE; r++) {
            int[] c = new int[SIZE];
            for (int k = 0; k < SIZE; k++) c[k] = r * SIZE + k;
            LINES.add(new Line(T_H, r, c));
        }
        for (int col = 0; col < SIZE; col++) {
            int[] c = new int[SIZE];
            for (int k = 0; k < SIZE; k++) c[k] = k * SIZE + col;
            LINES.add(new Line(T_V, col, c));
        }
        int[] d1 = new int[SIZE], d2 = new int[SIZE];
        for (int k = 0; k < SIZE; k++) {
            d1[k] = k * SIZE + k;
            d2[k] = k * SIZE + (SIZE - 1 - k);
        }
        LINES.add(new Line(T_D, 1, d1));
        LINES.add(new Line(T_D, 2, d2));
    }

    // ------------------------------------------------------------------ состояние

    public final int[] type = new int[SIZE * SIZE];
    public final boolean[] opened = new boolean[SIZE * SIZE];
    public int openedCells, moves;
    public boolean gameOver, gameWon;
    /** Клетка-подсказка (индекс) или -1. */
    public int hint = -1;
    public String mode = AVOID;
    public final List<Line> completed = new ArrayList<Line>();
    public int completedCount;
    public Scheme scheme;
    public double schemeProgress;

    private final Rnd rnd;

    public TrapCore(Rnd rnd) {
        this.rnd = rnd;
    }

    // ------------------------------------------------------------------ жизненный цикл

    public static Scheme randomScheme(Rnd rnd) {
        return SCHEMES[(int) Math.floor(rnd.next() * SCHEMES.length)];
    }

    private void newBoard() {
        boolean create = CREATE.equals(mode);
        int[][] strategic = {{2, 2}, {1, 2}, {2, 1}, {2, 3}, {3, 2}, {0, 0}, {0, 4}, {4, 0}, {4, 4}, {0, 2}, {2, 0}, {2, 4}, {4, 2}};
        boolean[] pri = new boolean[SIZE * SIZE];
        for (int[] p : strategic) pri[p[0] * SIZE + p[1]] = true;
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                int t = EMPTY;
                double random = rnd.next();
                boolean strat = pri[r * SIZE + c];
                if (create) {
                    if (strat) {
                        if (random < 0.8) t = ANT;
                        else if (random < 0.95) t = TRAP;
                    } else {
                        if (random < 0.5) t = ANT;
                        else if (random < 0.8) t = TRAP;
                    }
                } else {
                    if (random < 0.3) t = ANT;
                    else if (random < 0.5) t = TRAP;
                }
                type[r * SIZE + c] = t;
                opened[r * SIZE + c] = false;
            }
        }
    }

    /** Запуск: новая партия в сохранённом режиме (как initGame без восстановления). */
    public void start(String savedMode) {
        mode = CREATE.equals(savedMode) ? CREATE : AVOID;
        newBoard();
        openedCells = 0;
        moves = 0;
        gameOver = false;
        gameWon = false;
        hint = -1;
        completed.clear();
        completedCount = 0;
        scheme = CREATE.equals(mode) ? randomScheme(rnd) : null;
        schemeProgress = 0;
        provideHint();
    }

    /** Новая партия в текущем режиме (resetGame). */
    public void reset() {
        newBoard();
        openedCells = 0;
        moves = 0;
        gameOver = false;
        gameWon = false;
        hint = -1;
        completed.clear();
        completedCount = 0;
        scheme = CREATE.equals(mode) ? randomScheme(rnd) : null;
        schemeProgress = 0;
        provideHint();
    }

    /** Восстановить партию по тому, что видно на экране игры (для ИИ-автопилота): режим, открытые клетки, номер схемы. */
    public void loadState(String m, boolean[] op, int schemeId) {
        mode = CREATE.equals(m) ? CREATE : AVOID;
        openedCells = 0;
        for (int i = 0; i < SIZE * SIZE; i++) {
            opened[i] = i < op.length && op[i];
            if (opened[i]) openedCells++;
        }
        moves = openedCells;
        gameOver = false;
        gameWon = false;
        hint = -1;
        completed.clear();
        completedCount = 0;
        scheme = null;
        schemeProgress = 0;
        if (CREATE.equals(mode)) {
            for (Scheme sc : SCHEMES) if (sc.id == schemeId) scheme = sc;
        }
        checkLines();
        if (CREATE.equals(mode) && scheme != null) evaluateSchemeProgress();
        if (moves >= MAX_MOVES) gameOver = true;
        provideHint();
    }

    /** Сменить режим (switchGameMode без вопроса — вопрос «Прогресс будет потерян» задаёт интерфейс, если moves > 0). */
    public void switchMode(String newMode) {
        mode = newMode;
        if (CREATE.equals(newMode)) scheme = randomScheme(rnd);
        else scheme = null;
        reset();
    }

    // ------------------------------------------------------------------ ход

    public void click(int row, int col) {
        if (gameOver || moves >= MAX_MOVES) return;
        hint = -1;
        int idx = row * SIZE + col;
        if (opened[idx]) {
            opened[idx] = false;
            openedCells--;
            moves--;
            completed.clear();
            completedCount = 0;
            if (!gameOver) provideHint();
            return;
        }
        opened[idx] = true;
        openedCells++;
        moves++;
        checkLines();
        if (CREATE.equals(mode) && scheme != null) evaluateSchemeProgress();
        if (moves >= MAX_MOVES) {
            gameOver = true;
            if (CREATE.equals(mode) && completedCount >= TARGET_LINES) gameWon = true;
            return;
        }
        if (!gameOver) provideHint();
    }

    private boolean isCompleted(Line l) {
        for (Line c : completed) if (c.same(l.type, l.index)) return true;
        return false;
    }

    private int openedIn(Line l) {
        int n = 0;
        for (int c : l.cells) if (opened[c]) n++;
        return n;
    }

    private void checkLines() {
        List<Line> fresh = new ArrayList<Line>();
        for (Line l : LINES) {
            if (isCompleted(l)) continue;
            if (openedIn(l) >= WIN_LINE_LENGTH) fresh.add(l);
        }
        if (!fresh.isEmpty()) {
            for (Line l : fresh) {
                if (!isCompleted(l)) {
                    completed.add(l);
                    completedCount++;
                }
            }
            if (AVOID.equals(mode)) gameOver = true;
        }
    }

    private void evaluateSchemeProgress() {
        int done = 0;
        for (int[] sl : scheme.lines) {
            for (Line c : completed) {
                if (c.same(sl[0], sl[1])) {
                    done++;
                    break;
                }
            }
        }
        schemeProgress = ((double) done / scheme.lines.length) * 100;
    }

    // ------------------------------------------------------------------ подсказки

    public void provideHint() {
        hint = -1;
        if (gameOver || moves >= MAX_MOVES) return;
        int best = AVOID.equals(mode) ? bestForAvoid() : bestForCreate();
        if (best >= 0 && !opened[best]) hint = best;
    }

    private List<Integer> unopened() {
        List<Integer> u = new ArrayList<Integer>();
        for (int i = 0; i < SIZE * SIZE; i++) if (!opened[i]) u.add(i);
        return u;
    }

    private static final class Sc {
        final int cell;
        final double score;

        Sc(int cell, double score) {
            this.cell = cell;
            this.score = score;
        }
    }

    private int bestForAvoid() {
        List<Integer> un = unopened();
        if (un.isEmpty()) return -1;
        List<Sc> list = new ArrayList<Sc>();
        for (int cell : un) {
            int row = cell / SIZE, col = cell % SIZE;
            double score = 0;
            for (Line l : LINES) {
                boolean in = false;
                for (int c : l.cells) if (c == cell) {
                    in = true;
                    break;
                }
                if (!in) continue;
                int o = openedIn(l);
                if (o >= 2) score += o * 10;
                if (o >= 4) score += 100;
                for (Line cl : completed) {
                    if (cl.same(l.type, l.index)) {
                        score += 1000;
                        break;
                    }
                }
            }
            int dist = Math.abs(row - 2) + Math.abs(col - 2);
            score -= dist * 2;
            boolean corner = (row == 0 || row == 4) && (col == 0 || col == 4);
            if (corner) score -= 15;
            boolean edge = (row == 0 || row == 4 || col == 0 || col == 4) && !corner;
            if (edge) score -= 5;
            list.add(new Sc(cell, score));
        }
        Collections.sort(list, new Comparator<Sc>() {
            @Override
            public int compare(Sc a, Sc b) {
                return Double.compare(a.score, b.score);
            }
        });
        return list.get(0).cell;
    }

    private boolean wouldComplete(int cell) {
        for (Line l : LINES) {
            if (isCompleted(l)) continue;
            boolean in = false;
            for (int c : l.cells) if (c == cell) {
                in = true;
                break;
            }
            if (!in) continue;
            if (openedIn(l) == WIN_LINE_LENGTH - 1) return true;
        }
        return false;
    }

    private int bestForCreate() {
        List<Integer> un = unopened();
        if (un.isEmpty()) return -1;
        List<Integer> immediate = new ArrayList<Integer>();
        for (int c : un) if (wouldComplete(c)) immediate.add(c);
        if (!immediate.isEmpty()) return immediate.get((int) Math.floor(rnd.next() * immediate.size()));
        List<Sc> list = evaluateForScheme(un);
        Collections.sort(list, new Comparator<Sc>() {
            @Override
            public int compare(Sc a, Sc b) {
                return Double.compare(b.score, a.score);
            }
        });
        double max = list.get(0).score;
        List<Sc> bests = new ArrayList<Sc>();
        for (Sc s : list) if (s.score == max) bests.add(s);
        return bests.get((int) Math.floor(rnd.next() * bests.size())).cell;
    }

    private List<Sc> evaluateForScheme(List<Integer> cells) {
        List<Sc> out = new ArrayList<Sc>();
        int movesLeft = MAX_MOVES - moves;
        int linesNeeded = TARGET_LINES - completedCount;
        double urgency = Math.max(1, (double) linesNeeded / Math.max(movesLeft, 1)) * 10;
        for (int cell : cells) {
            int row = cell / SIZE, col = cell % SIZE;
            double score = 0;
            if (wouldComplete(cell)) score += 10000000;
            if (scheme != null) {
                boolean key = false;
                for (int[] kc : scheme.keyCells) if (kc[0] == row && kc[1] == col) {
                    key = true;
                    break;
                }
                if (key) score += 5000 * urgency;
                for (int[] sl : scheme.lines) {
                    Line field = null;
                    for (Line l : LINES) if (l.same(sl[0], sl[1])) {
                        field = l;
                        break;
                    }
                    if (field == null) continue;
                    boolean in = false;
                    for (int c : field.cells) if (c == cell) {
                        in = true;
                        break;
                    }
                    if (!in) continue;
                    boolean done = false;
                    for (Line cl : completed) if (cl.same(sl[0], sl[1])) {
                        done = true;
                        break;
                    }
                    if (done) continue;
                    int o = openedIn(field);
                    if (o == 4) score += 100000 * urgency;
                    else if (o == 3) score += 10000 * urgency;
                    else if (o == 2) score += 1000 * urgency;
                    else if (o == 1) score += 100 * urgency;
                    else score += 10;
                }
            }
            for (Line line : LINES) {
                boolean in = false;
                for (int c : line.cells) if (c == cell) {
                    in = true;
                    break;
                }
                if (!in) continue;
                if (isCompleted(line)) continue;
                int o = openedIn(line);
                if (o == 4) score += 500000 * urgency;
                else if (o == 3) score += 50000 * urgency;
                else if (o == 2) score += 5000 * urgency;
                else if (o == 1) score += 500;
            }
            boolean early = moves < 5;
            if (row == 2 && col == 2) score += early ? 50000 : 1000;
            else if ((row == 2 && (col == 1 || col == 3)) || (col == 2 && (row == 1 || row == 3))) score += early ? 20000 : 500;
            else if ((row == 0 || row == 4) && (col == 0 || col == 4)) score += early ? 15000 : 400;
            else if (row == 0 || row == 4 || col == 0 || col == 4) score += early ? 10000 : 300;
            else score += early ? 5000 : 100;
            if (type[cell] == ANT) score += early ? 10000 : 200;
            else if (type[cell] == TRAP) score += early ? 5000 : 50;
            score += rnd.next() * 100;
            out.add(new Sc(cell, score));
        }
        return out;
    }

    // ------------------------------------------------------------------ тексты

    public String movesText() {
        return "Ходы: " + moves + "/" + MAX_MOVES;
    }

    public String linesText() {
        return "Линии: " + completedCount + "/5";
    }

    public String statusText() {
        String s = "Играем";
        if (gameOver) {
            if (AVOID.equals(mode)) {
                s = completedCount > 0 ? "Проигрыш! Создана линия" : "Победа! Ни одной линии";
            } else {
                s = completedCount >= TARGET_LINES ? "Победа! " + completedCount + " линий" : "Окончено. " + completedCount + "/5 линий";
            }
        }
        return s;
    }

    // ------------------------------------------------------------------ сохранение

    public String encode() {
        StringBuilder sb = new StringBuilder();
        sb.append(mode).append('|').append(moves).append('|').append(gameOver ? 1 : 0).append('|').append(gameWon ? 1 : 0).append('|');
        sb.append(scheme == null ? 0 : scheme.id).append('|').append(schemeProgress).append('|');
        for (int i = 0; i < SIZE * SIZE; i++) sb.append((char) ('0' + type[i] + (opened[i] ? 3 : 0)));
        return sb.toString();
    }

    /** Восстановить партию; false — запись не годится (тогда начинается новая). */
    public boolean decode(String s) {
        try {
            String[] f = s.split("\\|", -1);
            if (f.length < 7 || f[6].length() != SIZE * SIZE) return false;
            String m = CREATE.equals(f[0]) ? CREATE : AVOID;
            int mv = Integer.parseInt(f[1]);
            boolean over = "1".equals(f[2]);
            if (!(mv > 0 && mv < MAX_MOVES && !over)) return false;
            mode = m;
            moves = mv;
            gameOver = false;
            gameWon = "1".equals(f[3]);
            int sid = Integer.parseInt(f[4]);
            scheme = null;
            if (CREATE.equals(m)) {
                for (Scheme sc : SCHEMES) if (sc.id == sid) scheme = sc;
                if (scheme == null) scheme = randomScheme(rnd);
            }
            schemeProgress = Double.parseDouble(f[5]);
            openedCells = 0;
            for (int i = 0; i < SIZE * SIZE; i++) {
                int v = f[6].charAt(i) - '0';
                opened[i] = v >= 3;
                type[i] = v % 3;
                if (opened[i]) openedCells++;
            }
            completed.clear();
            completedCount = 0;
            checkLinesSilently();
            hint = -1;
            provideHint();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** После восстановления линии пересчитываются по открытым клеткам. */
    private void checkLinesSilently() {
        for (Line l : LINES) {
            if (openedIn(l) >= WIN_LINE_LENGTH) {
                completed.add(l);
                completedCount++;
            }
        }
    }
}
