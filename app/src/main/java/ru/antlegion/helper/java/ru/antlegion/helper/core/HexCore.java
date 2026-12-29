package ru.antlegion.helper.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Уничтожение блоков — логика (порт hex-core.js с сайта). Поле — шестиугольные клетки, в клетке стопка плиток
 * (цвета снизу вверх). Группу из лотка ставят на пустую открытую клетку; если сверху у соседних стопок одинаковый
 * цвет, плитки этого цвета переходят в стопку, где их больше; когда сверху набирается {@code burn} и более плиток
 * одного цвета — они сгорают и дают очки и открывают соседние клетки в тумане.
 */
public final class HexCore {
    private HexCore() {}

    public static final String[] NAMES = {"Красный", "Синий", "Зелёный", "Жёлтый", "Фиолетовый", "Оранжевый"};
    public static final int[] ARGB = {0xFFE53935, 0xFF2962FF, 0xFF2E9E4F, 0xFFFDD835, 0xFF7E3FF2, 0xFFFB8C00};
    public static final int BURN = 10, GOAL = 80, MAXH = 30, NCOL = 6;
    public static final int OPEN = 0, HIDDEN = 1, LOCKED = 2;
    private static final int[][] DIRS = {{1, 0}, {1, -1}, {0, -1}, {-1, 0}, {-1, 1}, {0, 1}};

    public static final class Cell {
        public final int q, r;
        public int st;
        public final int[] s = new int[MAXH];
        public int n;

        Cell(int q, int r, int st) {
            this.q = q;
            this.r = r;
            this.st = st;
        }

        public int top() {
            return n == 0 ? -1 : s[n - 1];
        }

        public int topRun() {
            if (n == 0) return 0;
            int c = s[n - 1], k = 1;
            while (k < n && s[n - 1 - k] == c) k++;
            return k;
        }
    }

    public static final class Board {
        public final int radius;
        public final Cell[] cells;
        final int[][] nb;

        Board(int radius, Cell[] cells, int[][] nb) {
            this.radius = radius;
            this.cells = cells;
            this.nb = nb;
        }

        public Board copy() {
            Cell[] c = new Cell[cells.length];
            for (int i = 0; i < c.length; i++) {
                Cell o = cells[i];
                Cell x = new Cell(o.q, o.r, o.st);
                System.arraycopy(o.s, 0, x.s, 0, o.n);
                x.n = o.n;
                c[i] = x;
            }
            return new Board(radius, c, nb);
        }

        public int[] neighbours(int i) {
            return nb[i];
        }

        public int totalTiles() {
            int t = 0;
            for (Cell c : cells) t += c.n;
            return t;
        }
    }

    public static Board makeBoard(int radius) {
        int R = radius;
        ArrayList<Cell> cells = new ArrayList<Cell>();
        for (int q = -R; q <= R; q++) {
            for (int r = Math.max(-R, -q - R); r <= Math.min(R, -q + R); r++) {
                int d = Math.max(Math.abs(q), Math.max(Math.abs(r), Math.abs(-q - r)));
                int st = OPEN;
                if (d == R && R >= 2) st = (q == 0 || r == 0 || q + r == 0) ? LOCKED : HIDDEN;
                cells.add(new Cell(q, r, st));
            }
        }
        Cell[] arr = cells.toArray(new Cell[0]);
        int[][] nb = new int[arr.length][];
        for (int i = 0; i < arr.length; i++) {
            ArrayList<Integer> out = new ArrayList<Integer>();
            for (int[] d : DIRS) {
                for (int k = 0; k < arr.length; k++) if (arr[k].q == arr[i].q + d[0] && arr[k].r == arr[i].r + d[1]) out.add(k);
            }
            nb[i] = new int[out.size()];
            for (int k = 0; k < nb[i].length; k++) nb[i][k] = out.get(k);
        }
        return new Board(R, arr, nb);
    }

    // ------------------------------------------------------------------ шаги и результат

    public static final int MOVE = 0, BURN_STEP = 1, REVEAL = 2;

    public static final class Step {
        public final int type, from, to, c, n;

        Step(int type, int from, int to, int c, int n) {
            this.type = type;
            this.from = from;
            this.to = to;
            this.c = c;
            this.n = n;
        }
    }

    public static final class Result {
        public int points, placed;
        public final List<Step> steps = new ArrayList<Step>();

        public int count(int type) {
            int k = 0;
            for (Step s : steps) if (s.type == type) k++;
            return k;
        }
    }

    /** Доводит поле до устойчивого состояния. */
    public static Result resolve(Board b, int burn) {
        if (burn <= 0) burn = BURN;
        Result res = new Result();
        int guard = 0;
        boolean changed = true;
        while (changed && guard++ < 2000) {
            changed = false;
            for (int i = 0; i < b.cells.length && !changed; i++) {
                Cell A = b.cells[i];
                if (A.n == 0) continue;
                int ra = A.topRun();
                for (int k = 0; k < b.nb[i].length; k++) {
                    int j = b.nb[i][k];
                    Cell B = b.cells[j];
                    if (B.n == 0) continue;
                    if (B.top() != A.top()) continue;
                    int rb = B.topRun();
                    // источник — тот, у кого верхний слой короче (при равенстве — стопка ниже, затем меньший индекс)
                    int src = i, dst = j;
                    if (ra > rb || (ra == rb && (A.n > B.n || (A.n == B.n && i > j)))) {
                        src = j;
                        dst = i;
                    }
                    Cell S = b.cells[src], D = b.cells[dst];
                    int run = S.topRun(), color = S.top();
                    if (D.n + run > MAXH) continue;
                    S.n -= run;
                    for (int t = 0; t < run; t++) D.s[D.n++] = color;
                    res.steps.add(new Step(MOVE, src, dst, color, run));
                    int tr = D.topRun();
                    if (tr >= burn) {
                        int tc = D.top();
                        D.n -= tr;
                        res.points += tr;
                        res.steps.add(new Step(BURN_STEP, dst, dst, tc, tr));
                        for (int x : b.nb[dst]) {
                            if (b.cells[x].st == HIDDEN) {
                                b.cells[x].st = OPEN;
                                res.steps.add(new Step(REVEAL, x, x, 0, 0));
                            }
                        }
                    }
                    changed = true;
                    break;
                }
            }
        }
        return res;
    }

    public static boolean canPlace(Board b, int i) {
        if (i < 0 || i >= b.cells.length) return false;
        Cell c = b.cells[i];
        return c.st == OPEN && c.n == 0;
    }

    /** Поставить группу (цвета снизу вверх) в клетку i. null — нельзя. */
    public static Result place(Board b, int i, int[] group, int burn) {
        if (!canPlace(b, i) || group == null) return null;
        Cell c = b.cells[i];
        c.n = 0;
        for (int v : group) if (c.n < MAXH) c.s[c.n++] = v;
        Result r = resolve(b, burn);
        r.placed = i;
        return r;
    }

    public static List<Integer> freeCells(Board b) {
        ArrayList<Integer> o = new ArrayList<Integer>();
        for (int i = 0; i < b.cells.length; i++) if (b.cells[i].st == OPEN && b.cells[i].n == 0) o.add(i);
        return o;
    }

    // ------------------------------------------------------------------ случайные группы

    public static final class Rng {
        long s;

        public Rng(long seed) {
            s = (seed & 0xFFFFFFFFL) == 0 ? 1 : (seed & 0xFFFFFFFFL);
        }

        public double next() {
            s = (s * 1664525L + 1013904223L) & 0xFFFFFFFFL;
            return s / 4294967296.0;
        }
    }

    public static int[] randomGroup(Rng rnd, int ncol) {
        int h = 2 + (int) Math.floor(rnd.next() * 3), c1 = (int) Math.floor(rnd.next() * ncol);
        int split = rnd.next() < 0.45 ? 1 + (int) Math.floor(rnd.next() * (h - 1)) : h;
        int c2 = (c1 + 1 + (int) Math.floor(rnd.next() * (ncol - 1))) % ncol;
        int[] g = new int[h];
        for (int i = 0; i < h; i++) g[i] = i < split ? c1 : c2;
        return g;
    }

    public static int[][] randomTray(Rng rnd, int ncol) {
        return new int[][] {randomGroup(rnd, ncol), randomGroup(rnd, ncol), randomGroup(rnd, ncol)};
    }

    // ------------------------------------------------------------------ оценка и подсказка

    static double evaluate(Board b, int points) {
        int hsum = 0, hmax = 0, free = 0;
        double adj = 0;
        for (Cell c : b.cells) {
            if (c.st != OPEN) continue;
            if (c.n > 0) {
                hsum += c.n;
                if (c.n > hmax) hmax = c.n;
                int tr = c.topRun();
                adj += tr * tr * 0.15;
            } else {
                free++;
            }
        }
        return points * 100 + free * 12 - hsum * 0.8 - hmax * 1.5 + adj;
    }

    public static final class Best {
        public int g, cell, points, moves, burned;
        public double score;
    }

    /**
     * Лучший первый ход по поиску последовательности для всех групп текущего лотка.
     * Рассматривает все размещения на каждом уровне и использует beam search шириной 48.
     */
    public static Best bestMove(Board b, int[][] tray, int burn) {
        if (b == null || tray == null) return null;
        final int beamWidth=48;
        ArrayList<HexSearchNode> beam=new ArrayList<HexSearchNode>();
        beam.add(new HexSearchNode(b.copy(),new boolean[tray.length],null,0,0));
        HexSearchNode best=null;
        for(int depth=0;depth<tray.length;depth++) {
            ArrayList<HexSearchNode> next=new ArrayList<HexSearchNode>();
            for(HexSearchNode node:beam) {
                List<Integer> free=freeCells(node.board);
                for(int gi=0;gi<tray.length;gi++) {
                    if(node.used[gi]||tray[gi]==null||tray[gi].length==0) continue;
                    for(int ci:free) {
                        Board nb=node.board.copy();
                        Result result=place(nb,ci,tray[gi],burn);
                        if(result==null) continue;
                        boolean[] used=node.used.clone();
                        used[gi]=true;
                        int totalPoints=node.points+result.points;
                        double score=totalPoints*1000.0+evaluate(nb,0)+result.count(MOVE)*2;
                        if(freeCells(nb).isEmpty()) score-=500;
                        Best first=node.first;
                        if(first==null) {
                            first=new Best();
                            first.g=gi; first.cell=ci; first.points=result.points;
                            first.moves=result.count(MOVE); first.burned=result.count(BURN_STEP);
                        }
                        Best firstCopy=new Best();
                        firstCopy.g=first.g; firstCopy.cell=first.cell; firstCopy.points=first.points;
                        firstCopy.moves=first.moves; firstCopy.burned=first.burned; firstCopy.score=score;
                        HexSearchNode candidate=new HexSearchNode(nb,used,firstCopy,totalPoints,score);
                        next.add(candidate);
                        int usedCount=hexUsedCount(used);
                        if(best==null||usedCount>hexUsedCount(best.used)||
                            (usedCount==hexUsedCount(best.used)&&score>best.depthScore)) best=candidate;
                    }
                }
            }
            if(next.isEmpty()) break;
            Collections.sort(next,new Comparator<HexSearchNode>() {
                @Override public int compare(HexSearchNode a,HexSearchNode c) {
                    if(a.depthScore==c.depthScore)return 0;
                    return a.depthScore>c.depthScore?-1:1;
                }
            });
            beam.clear();
            java.util.HashSet<String> seen=new java.util.HashSet<String>();
            for(HexSearchNode n:next) {
                StringBuilder key=new StringBuilder(encodeBoard(n.board)).append('|');
                for(boolean v:n.used)key.append(v?'1':'0');
                if(seen.add(key.toString()))beam.add(n);
                if(beam.size()>=beamWidth)break;
            }
        }
        return best==null?null:best.first;
    }

    private static final class HexSearchNode {
        final Board board; final boolean[] used; final Best first; final int points; final double depthScore;
        HexSearchNode(Board b,boolean[] u,Best f,int p,double s){board=b;used=u;first=f;points=p;depthScore=s;}
    }

    private static int hexUsedCount(boolean[] used) {
        int n=0; for(boolean v:used)if(v)n++; return n;
    }

    public static final class LogLine {
        public int turn, g, cell, q, r, points, total, moves, burned;
        public int[] group;
    }

    public static final class Sim {
        public int points, turns;
        public boolean won, stuck;
        public final List<LogLine> log = new ArrayList<LogLine>();
        public Board board;
    }

    /** Симуляция партии лучшими ходами из текущей позиции. */
    public static Sim simulate(Board b0, int[][] tray0, long seed, int startPoints, int goal, int maxTurns, int burn) {
        Board b = b0.copy();
        int[][] tray = new int[tray0.length][];
        for (int i = 0; i < tray.length; i++) tray[i] = tray0[i] == null ? null : tray0[i].clone();
        Rng rnd = new Rng(seed);
        Sim s = new Sim();
        int points = startPoints, turn = 0;
        while (points < goal && turn < maxTurns) {
            boolean empty = true;
            for (int[] g : tray) if (g != null) empty = false;
            if (empty) tray = randomTray(rnd, NCOL);
            Best m = bestMove(b, tray, burn);
            if (m == null) {
                s.stuck = true;
                break;
            }
            int[] g = tray[m.g];
            Result r = place(b, m.cell, g, burn);
            tray[m.g] = null;
            points += r.points;
            turn++;
            LogLine l = new LogLine();
            l.turn = turn;
            l.g = m.g;
            l.group = g;
            l.cell = m.cell;
            l.q = b.cells[m.cell].q;
            l.r = b.cells[m.cell].r;
            l.points = r.points;
            l.total = points;
            l.moves = m.moves;
            l.burned = m.burned;
            s.log.add(l);
        }
        s.points = points;
        s.turns = turn;
        s.won = points >= goal;
        s.board = b;
        return s;
    }

    // ------------------------------------------------------------------ запись/чтение

    /** Поле: по клетке "состояние:цвета" через пробел, например "0:0112 1: 2:". */
    public static String encodeBoard(Board b) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < b.cells.length; i++) {
            if (i > 0) sb.append(' ');
            Cell c = b.cells[i];
            sb.append(c.st).append(':');
            for (int k = 0; k < c.n; k++) sb.append((char) ('0' + c.s[k]));
        }
        return sb.toString();
    }

    public static boolean decodeBoard(Board b, String s) {
        if (s == null) return false;
        String[] parts = s.split(" ", -1);
        if (parts.length != b.cells.length) return false;
        for (int i = 0; i < parts.length; i++) {
            int c = parts[i].indexOf(':');
            if (c != 1) return false;
            int st = parts[i].charAt(0) - '0';
            if (st < 0 || st > 2) return false;
            String stack = parts[i].substring(2);
            if (stack.length() > MAXH) return false;
            for (int k = 0; k < stack.length(); k++) {
                int v = stack.charAt(k) - '0';
                if (v < 0 || v >= NCOL) return false;
            }
        }
        for (int i = 0; i < parts.length; i++) {
            Cell cell = b.cells[i];
            cell.st = parts[i].charAt(0) - '0';
            cell.n = 0;
            String stack = parts[i].substring(2);
            for (int k = 0; k < stack.length(); k++) cell.s[cell.n++] = stack.charAt(k) - '0';
        }
        return true;
    }

    /** Лоток: группы через запятую, пустая — точка. */
    public static String encodeTray(int[][] t) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < t.length; i++) {
            if (i > 0) sb.append(',');
            if (t[i] == null || t[i].length == 0) sb.append('.');
            else for (int v : t[i]) sb.append((char) ('0' + v));
        }
        return sb.toString();
    }

    public static int[][] decodeTray(String s) {
        if (s == null) return null;
        String[] p = s.split(",", -1);
        if (p.length != 3) return null;
        int[][] out = new int[3][];
        for (int i = 0; i < 3; i++) {
            if (p[i].equals(".") || p[i].length() == 0) continue;
            if (p[i].length() > 8) return null;
            out[i] = new int[p[i].length()];
            for (int k = 0; k < out[i].length; k++) {
                int v = p[i].charAt(k) - '0';
                if (v < 0 || v >= NCOL) return null;
                out[i][k] = v;
            }
        }
        return out;
    }
}
