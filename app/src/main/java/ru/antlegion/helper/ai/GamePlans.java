package ru.antlegion.helper.ai;

import java.util.ArrayList;
import java.util.List;

import ru.antlegion.helper.core.TetraCore;
import ru.antlegion.helper.core.TrapCore;

/**
 * Превращает «прочитанное с экрана» (ответ ИИ-сервера) в решение. ИИ только читает картинку, а ходы считают наши
 * проверенные ядра — так быстрее, дешевле и точнее. Все координаты в чтении — доли кадра от 0 до 1.
 */
public final class GamePlans {
    private GamePlans() {}

    /** Решение по ответу сервера. Неизвестный или битый ответ — понятная ошибка, а не падение. */
    public static AiDecision fromServer(Object resp, AiObservation obs, int tetraBatch) {
        if (!(resp instanceof java.util.Map)) return AiDecision.error("сервер вернул непонятный ответ");
        String kind = Json.str(resp, "kind", "");
        String msg = Json.str(resp, "message", "");
        try {
            if ("wait".equals(kind)) return AiDecision.waitAndLook(msg);
            if ("done".equals(kind)) return AiDecision.done(msg);
            if ("need_user".equals(kind)) return AiDecision.needUser(msg.length() > 0 ? msg : "нужна помощь");
            if ("error".equals(kind)) return AiDecision.error(msg.length() > 0 ? msg : "ошибка сервера");
            if ("actions".equals(kind)) return actions(resp, obs, msg);
            if ("reading".equals(kind)) {
                Object r = Json.get(resp, "reading");
                if (r == null) r = resp;
                if (obs.task == AiTask.TETRA) return tetra(r, obs, tetraBatch);
                if (obs.task == AiTask.TRAP) return trap(r, obs);
                return AiDecision.error("для этой задачи сервер должен вернуть действия, а не чтение");
            }
        } catch (RuntimeException e) {
            return AiDecision.error("не удалось разобрать ответ ИИ: " + e.getMessage());
        }
        return AiDecision.error("неизвестный ответ сервера: " + kind);
    }

    // ------------------------------------------------------------------ свободные действия от ИИ (любая игра)

    static AiDecision actions(Object resp, AiObservation obs, String msg) {
        List<Object> list = Json.list(Json.get(resp, "actions"));
        if (list == null || list.isEmpty()) return AiDecision.waitAndLook(msg.length() > 0 ? msg : "ИИ не предложил действий");
        List<AiAction> out = new ArrayList<AiAction>();
        for (Object a : list) {
            String t = Json.str(a, "type", "");
            String note = Json.str(a, "note", "");
            if ("tap".equals(t)) {
                out.add(AiAction.tap(px(a, "x", obs.frameW), px(a, "y", obs.frameH), note));
            } else if ("swipe".equals(t)) {
                out.add(AiAction.swipe(px(a, "x", obs.frameW), px(a, "y", obs.frameH), px(a, "x2", obs.frameW), px(a, "y2", obs.frameH),
                    (long) Json.num(a, "ms", 450), note));
            } else if ("wait".equals(t)) {
                out.add(AiAction.pause((long) Json.num(a, "ms", 500)));
            } else if ("back".equals(t)) {
                out.add(AiAction.back());
            }
            if (out.size() >= 12) break;
        }
        if (out.isEmpty()) return AiDecision.waitAndLook("ИИ не предложил действий");
        return AiDecision.act(msg, out);
    }

    private static float px(Object a, String key, int size) {
        double v = Json.num(a, key, -1);
        if (v < 0 || v > 1) throw new IllegalArgumentException("координата вне кадра (" + key + ")");
        return (float) (v * size);
    }

    // ------------------------------------------------------------------ Тетрамино

    static int[][] pieceOf(Object rows) {
        List<Object> r = Json.list(rows);
        if (r == null || r.isEmpty()) return null;
        List<int[]> cells = new ArrayList<int[]>();
        for (int y = 0; y < r.size() && y < 6; y++) {
            String line = r.get(y) instanceof String ? (String) r.get(y) : "";
            for (int x = 0; x < line.length() && x < 6; x++) {
                char c = line.charAt(x);
                if (c == '#' || c == '1' || c == 'X' || c == 'x') cells.add(new int[] {y, x});
            }
        }
        if (cells.isEmpty() || cells.size() > 9) return null;
        return TetraCore.normalize(cells.toArray(new int[0][]));
    }

    static AiDecision tetra(Object r, AiObservation obs, int batch) {
        String b = Json.str(r, "board", "");
        if (b.length() != TetraCore.SIZE * TetraCore.SIZE) return AiDecision.error("ИИ неверно прочитал поле (нужно 81 клетка)");
        int[] board = new int[81];
        for (int k = 0; k < 81; k++) {
            char c = b.charAt(k);
            board[k] = (c == '1' || c == '#' || c == 'X' || c == 'x') ? 1 : 0;
        }
        List<Object> rect = Json.list(Json.get(r, "boardRect"));
        List<Object> slots = Json.list(Json.get(r, "slots"));
        List<Object> pcs = Json.list(Json.get(r, "pieces"));
        if (rect == null || rect.size() < 4 || slots == null || slots.size() < 3 || pcs == null) {
            return AiDecision.needUser("ИИ не нашёл поле или фигуры на экране — откройте игру Тетрамино");
        }
        TetraPlanner.Geometry g = new TetraPlanner.Geometry();
        g.boardX = (float) (num(rect.get(0)) * obs.frameW);
        g.boardY = (float) (num(rect.get(1)) * obs.frameH);
        g.boardSide = (float) ((num(rect.get(2)) * obs.frameW + num(rect.get(3)) * obs.frameH) / 2.0);
        g.rotate = obs.rotate;
        for (int k = 0; k < 3; k++) {
            List<Object> s = Json.list(slots.get(k));
            if (s == null || s.size() < 2) return AiDecision.needUser("ИИ не нашёл место фигуры " + (k + 1));
            g.slotX[k] = (float) (num(s.get(0)) * obs.frameW);
            g.slotY[k] = (float) (num(s.get(1)) * obs.frameH);
        }
        if (g.boardSide < 50) return AiDecision.needUser("ИИ не нашёл поле на экране");
        int[][][] pieces = new int[3][][];
        int present = 0;
        for (int k = 0; k < 3 && k < pcs.size(); k++) {
            pieces[k] = pieceOf(pcs.get(k));
            if (pieces[k] != null) present++;
        }
        if (present == 0) return AiDecision.waitAndLook("Жду новые фигуры");
        List<AiAction> out = new ArrayList<AiAction>();
        int moves = 0;
        for (int n = 0; n < Math.max(1, batch); n++) {
            TetraPlanner.Move m = TetraPlanner.best(board, pieces, obs.rotate);
            if (m == null) break;
            if (!out.isEmpty()) out.add(AiAction.pause(300));
            out.addAll(TetraPlanner.toActions(m, g));
            TetraCore.place(board, m.shape, m.r, m.c, 1);
            TetraCore.clearCompletedLines(board);
            pieces[m.slot] = null;
            moves++;
        }
        if (out.isEmpty()) return AiDecision.done("Фигуры больше некуда поставить");
        return AiDecision.act("Ходов: " + moves, out);
    }

    private static double num(Object o) {
        if (!(o instanceof Number)) throw new IllegalArgumentException("ожидалось число");
        return ((Number) o).doubleValue();
    }

    // ------------------------------------------------------------------ Муравьи в ловушке

    static AiDecision trap(Object r, AiObservation obs) {
        String op = Json.str(r, "opened", "");
        if (op.length() != TrapCore.SIZE * TrapCore.SIZE) return AiDecision.error("ИИ неверно прочитал поле (нужно 25 клеток)");
        boolean[] opened = new boolean[25];
        for (int k = 0; k < 25; k++) opened[k] = op.charAt(k) == '1' || op.charAt(k) == '#';
        String mode = "create".equals(Json.str(r, "mode", "avoid")) ? TrapCore.CREATE : TrapCore.AVOID;
        int scheme = (int) Json.num(r, "scheme", 0);
        if (TrapCore.CREATE.equals(mode) && (scheme < 1 || scheme > TrapCore.SCHEMES.length)) {
            return AiDecision.needUser("В режиме «Создать» ИИ не увидел схему — выберите её вручную");
        }
        List<Object> rect = Json.list(Json.get(r, "boardRect"));
        if (rect == null || rect.size() < 4) return AiDecision.needUser("ИИ не нашёл поле на экране — откройте игру «Муравьи в ловушке»");
        TrapCore t = new TrapCore(new TrapCore.Rnd() {
            @Override
            public double next() {
                return 0;
            }
        });
        t.loadState(mode, opened, scheme);
        if (t.gameOver) return AiDecision.done("Партия закончена");
        if (t.hint < 0) return AiDecision.done("Подходящих клеток нет");
        int row = t.hint / TrapCore.SIZE, col = t.hint % TrapCore.SIZE;
        float x = (float) ((num(rect.get(0)) + (col + 0.5) / TrapCore.SIZE * num(rect.get(2))) * obs.frameW);
        float y = (float) ((num(rect.get(1)) + (row + 0.5) / TrapCore.SIZE * num(rect.get(3))) * obs.frameH);
        return AiDecision.act("Клетка " + (row + 1) + "," + (col + 1), AiAction.tap(x, y, "клетка " + (row + 1) + "," + (col + 1)));
    }
}
