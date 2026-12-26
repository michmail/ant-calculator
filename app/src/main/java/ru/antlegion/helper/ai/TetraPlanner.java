package ru.antlegion.helper.ai;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import ru.antlegion.helper.core.TetraCore;

/**
 * Планировщик «Тетрамино»: по полю 9×9 и фигурам выбирает лучший ход среди всех фигур сразу и строит
 * перетаскивание из слота фигуры в нужную клетку поля. Работает без ИИ — ИИ-движку остаётся только «прочитать»
 * поле и фигуры с картинки и передать их сюда.
 */
public final class TetraPlanner {
    /** Где на кадре поле и слоты фигур (пиксели кадра). */
    public static final class Geometry {
        public float boardX, boardY, boardSide;
        public final float[] slotX = new float[3], slotY = new float[3];
        /** Насколько выше пальца игра рисует перетаскиваемую фигуру (в пикселях), 0 — фигура под пальцем. */
        public float liftY;
        /**
         * Можно ли поворачивать фигуры в этой игре (нажатием на фигуру). По умолчанию нет: большинство игр этого
         * типа фигуры не поворачивают, и тогда ИИ ставит их только в показанном положении.
         */
        public boolean rotate = false;

        public float cell() {
            return boardSide / TetraCore.SIZE;
        }
    }

    public static final class Move {
        public final int slot, r, c, total;
        /** Сколько раз нажать на фигуру (поворот на 90° по часовой), прежде чем тащить. */
        public final int rot;
        public final int[][] shape;

        Move(int slot, int r, int c, int total, int[][] shape, int rot) {
            this.slot = slot;
            this.r = r;
            this.c = c;
            this.total = total;
            this.shape = shape;
            this.rot = rot;
        }
    }

    private TetraPlanner() {
    }

    /**
     * Выбирает первый ход по поиску последовательности до трёх фигур.
     * На каждом уровне рассматриваются все легальные размещения, затем сохраняются лучшие 64 состояния.
     * Это существенно сильнее жадного выбора одного хода, но при ограничении ширины не является доказательством глобального оптимума.
     */
    public static Move best(int[] board, int[][][] pieces, boolean rotate) {
        if (board == null || board.length != TetraCore.SIZE*TetraCore.SIZE || pieces == null) return null;
        final int width = 64;
        ArrayList<SearchNode> beam = new ArrayList<SearchNode>();
        beam.add(new SearchNode(board.clone(), new boolean[pieces.length], null, 0, 0));
        SearchNode best = null;
        for (int depth=0; depth<pieces.length; depth++) {
            ArrayList<SearchNode> next = new ArrayList<SearchNode>();
            for (SearchNode node : beam) {
                for (int slot=0; slot<pieces.length; slot++) {
                    if (node.used[slot] || pieces[slot]==null || pieces[slot].length==0) continue;
                    List<int[][]> variants = rotate ? TetraCore.variants(pieces[slot])
                        : java.util.Collections.singletonList(TetraCore.normalize(pieces[slot]));
                    for (int[][] shape : variants) {
                        int h=TetraCore.height(shape), w=TetraCore.width(shape);
                        for (int row=0; row<=TetraCore.SIZE-h; row++) {
                            for (int col=0; col<=TetraCore.SIZE-w; col++) {
                                if (!TetraCore.canPlace(node.board,shape,row,col)) continue;
                                int[] state=node.board.clone();
                                TetraCore.place(state,shape,row,col,1);
                                int cleared=TetraCore.clearCompletedLines(state);
                                boolean[] used=node.used.clone();
                                used[slot]=true;
                                int cumulative=node.cleared+cleared;
                                Move first=node.first;
                                if(first==null) first=new Move(slot,row,col,cleared*1000+TetraCore.heuristic(state),shape,rotationsTo(pieces[slot],shape));
                                int score=cumulative*10+evaluate(state);
                                SearchNode candidate=new SearchNode(state,used,first,cumulative,score);
                                next.add(candidate);
                                if(best==null || usedCount(candidate.used)>usedCount(best.used) || (usedCount(candidate.used)==usedCount(best.used) && candidate.depthScore>best.depthScore)) best=candidate;
                            }
                        }
                    }
                }
            }
            if(next.isEmpty()) break;
            java.util.Collections.sort(next,new java.util.Comparator<SearchNode>() {
                @Override public int compare(SearchNode a, SearchNode b) {
                    return a.depthScore==b.depthScore ? 0 : (a.depthScore>b.depthScore ? -1 : 1);
                }
            });
            beam.clear();
            int keep=Math.min(width,next.size());
            java.util.HashSet<String> seen=new java.util.HashSet<String>();
            for(int i=0;i<next.size() && beam.size()<keep;i++) {
                SearchNode n=next.get(i);
                String key=boardKey(n.board)+usedKey(n.used);
                if(seen.add(key)) beam.add(n);
            }
            if(beam.isEmpty()) break;
        }
        return best==null ? null : best.first;
    }

    private static final class SearchNode {
        final int[] board; final boolean[] used; final Move first; final int cleared, depthScore;
        SearchNode(int[] b,boolean[] u,Move f,int c,int s){board=b;used=u;first=f;cleared=c;depthScore=s;}
    }

    private static int usedCount(boolean[] used) {
        int n=0;
        for (boolean v : used) if (v) n++;
        return n;
    }

    private static String boardKey(int[] b) {
        StringBuilder s=new StringBuilder(b.length);
        for(int v:b)s.append(v==0?'0':'1');
        return s.toString();
    }

    private static String usedKey(boolean[] used) {
        StringBuilder s=new StringBuilder(used.length);
        for(boolean v:used)s.append(v?'1':'0');
        return s.toString();
    }

    /** Все положения каждой из фигур игры на поле в виде битовых масок (81 клетка = два long). */
    private static final long[][][] PLACES = places();

    private static long[][][] places() {
        long[][][] all = new long[TetraCore.SHAPES.length][][];
        for (int s = 0; s < all.length; s++) {
            int[][] shape = TetraCore.SHAPES[s];
            ArrayList<long[]> list = new ArrayList<long[]>();
            for (int r = 0; r <= TetraCore.SIZE - TetraCore.height(shape); r++) {
                for (int c = 0; c <= TetraCore.SIZE - TetraCore.width(shape); c++) {
                    long[] m = new long[2];
                    for (int[] p : shape) {
                        int i = (r + p[0]) * TetraCore.SIZE + c + p[1];
                        m[i / 64] |= 1L << (i % 64);
                    }
                    list.add(m);
                }
            }
            all[s] = list.toArray(new long[0][]);
        }
        return all;
    }

    /**
     * Насколько удобным осталось поле. Главное — чтобы любая из будущих фигур имела куда встать;
     * затем — побольше свободных клеток и поменьше рваных краёв и дыр.
     */
    private static int evaluate(int[] b) {
        long lo = 0, hi = 0;
        int empty = 0, edges = 0;
        for (int i = 0; i < b.length; i++) {
            if (b[i] != 0) {
                if (i < 64) lo |= 1L << i;
                else hi |= 1L << (i - 64);
                continue;
            }
            empty++;
            int r = i / TetraCore.SIZE, c = i % TetraCore.SIZE;
            if (r == 0 || b[i - TetraCore.SIZE] != 0) edges++;
            if (r == TetraCore.SIZE - 1 || b[i + TetraCore.SIZE] != 0) edges++;
            if (c == 0 || b[i - 1] != 0) edges++;
            if (c == TetraCore.SIZE - 1 || b[i + 1] != 0) edges++;
        }
        int mobility = 0;
        for (long[][] shape : PLACES) {
            int n = 0;
            for (long[] m : shape) {
                if ((m[0] & lo) == 0 && (m[1] & hi) == 0 && ++n == 6) break;
            }
            // фигура, которой некуда встать, — это будущий проигрыш
            mobility += n == 0 ? -60 : n * 4;
        }
        return mobility + empty * 12 - edges * 24;
    }

    /** Поворот фигуры на 90° по часовой (клетки {строка, столбец}), результат нормализован. */
    public static int[][] rotateCw(int[][] shape) {
        int[][] n = TetraCore.normalize(shape);
        int h = TetraCore.height(n);
        int[][] o = new int[n.length][2];
        for (int i = 0; i < n.length; i++) {
            o[i][0] = n[i][1];
            o[i][1] = h - 1 - n[i][0];
        }
        return TetraCore.normalize(o);
    }

    public static boolean sameShape(int[][] a, int[][] b) {
        if (a.length != b.length) return false;
        int[][] x = TetraCore.normalize(a), y = TetraCore.normalize(b);
        return keys(x).equals(keys(y));
    }

    private static List<String> keys(int[][] s) {
        ArrayList<String> k = new ArrayList<String>();
        for (int[] p : s) k.add(String.format("%02d,%02d", p[0], p[1]));
        String[] arr = k.toArray(new String[0]);
        Arrays.sort(arr);
        return Arrays.asList(arr);
    }

    /** Сколько поворотов по часовой нужно, чтобы показанная фигура стала целевой (0..3). */
    static int rotationsTo(int[][] shown, int[][] target) {
        int[][] cur = TetraCore.normalize(shown);
        for (int k = 0; k < 4; k++) {
            if (sameShape(cur, target)) return k;
            cur = rotateCw(cur);
        }
        return 0;
    }

    /** Центр клетки поля (кадр). */
    public static float cellCx(Geometry g, int c) {
        return g.boardX + (c + 0.5f) * g.cell();
    }

    public static float cellCy(Geometry g, int r) {
        return g.boardY + (r + 0.5f) * g.cell();
    }

    /**
     * Перетаскивание: палец берёт фигуру за центр её рамки и несёт в центр рамки на выбранном месте.
     * Если игра поднимает фигуру над пальцем (liftY), палец ставим ниже на эту величину.
     */
    public static AiAction toAction(Move m, Geometry g) {
        int h = TetraCore.height(m.shape), w = TetraCore.width(m.shape);
        float tx = g.boardX + (m.c + w / 2f) * g.cell();
        float ty = g.boardY + (m.r + h / 2f) * g.cell() + g.liftY;
        int slot = Math.max(0, Math.min(2, m.slot));
        AiAction a = AiAction.swipe(g.slotX[slot], g.slotY[slot], tx, ty, 450,
            "фигура " + (m.slot + 1) + " на строку " + (m.r + 1) + ", столбец " + (m.c + 1));
        a.cells = new float[m.shape.length][];
        for (int i = 0; i < m.shape.length; i++) {
            a.cells[i] = new float[] {g.boardX + (m.c + m.shape[i][1]) * g.cell(), g.boardY + (m.r + m.shape[i][0]) * g.cell(), g.cell()};
        }
        // блоки в лотке идут с шагом ~0.555 клетки поля
        float sw = (w * .555f + .15f) * g.cell(), sh = (h * .555f + .15f) * g.cell();
        a.source = new float[] {g.slotX[slot] - sw / 2, g.slotY[slot] - sh / 2, sw, sh};
        return a;
    }

    /** Действия на ход: нажатия-повороты (если нужны) и перетаскивание. Пустой список — хода нет. */
    public static List<AiAction> toActions(Move m, Geometry g) {
        ArrayList<AiAction> out = new ArrayList<AiAction>();
        int slot = Math.max(0, Math.min(2, m.slot));
        for (int i = 0; i < m.rot; i++) {
            out.add(AiAction.tap(g.slotX[slot], g.slotY[slot], "повернуть фигуру " + (m.slot + 1)));
            out.add(AiAction.pause(250));
        }
        out.add(toAction(m, g));
        return out;
    }

    /** Поле целиком в одном проходе: лучший ход и его действия (пустой список — хода нет). */
    public static List<AiAction> plan(int[] board, int[][][] pieces, Geometry g) {
        Move m = best(board, pieces, g.rotate);
        return m == null ? new ArrayList<AiAction>() : toActions(m, g);
    }
}
