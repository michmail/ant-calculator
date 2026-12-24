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

    /** Лучший ход среди фигур (null — ни одна не помещается). pieces[i] == null — слот пуст. */
    public static Move best(int[] board, int[][][] pieces, boolean rotate) {
        Move best = null;
        for (int i = 0; i < pieces.length; i++) {
            if (pieces[i] == null || pieces[i].length == 0) continue;
            TetraCore.Placement p = TetraCore.findBestPlacement(board, pieces[i], rotate);
            if (p == null) continue;
            // при равных очках берём фигуру покрупнее: её труднее поставить потом
            int total = p.total * 10 + Math.min(9, pieces[i].length);
            if (best == null || total > best.total) best = new Move(i, p.r, p.c, total, p.v, rotationsTo(pieces[i], p.v));
        }
        return best;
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
        return AiAction.swipe(g.slotX[slot], g.slotY[slot], tx, ty, 450,
            "фигура " + (m.slot + 1) + " на строку " + (m.r + 1) + ", столбец " + (m.c + 1));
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
