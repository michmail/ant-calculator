package ru.antlegion.helper.ai;

import java.util.ArrayList;
import java.util.List;

import ru.antlegion.helper.core.AdvCore;
import ru.antlegion.helper.core.HexCore;
import ru.antlegion.helper.core.FlowerCore;
import ru.antlegion.helper.core.SortCore;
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
                if (obs.task == AiTask.FLOWER) return flower(r);
                if (obs.task == AiTask.SORT) return sort(r, obs, tetraBatch);
                if (obs.task == AiTask.ADV) return adv(r);
                if (obs.task == AiTask.HEX) return hex(r, obs, tetraBatch);
                if (obs.task == AiTask.AMBER) return amber(r);
                if (obs.task == AiTask.LEGACY) return legacy(r);
                return AiDecision.error("для этой задачи сервер должен вернуть действия, а не чтение");
            }
        } catch (RuntimeException e) {
            return AiDecision.error("не удалось разобрать ответ ИИ: " + e.getMessage());
        }
        return AiDecision.error("неизвестный ответ сервера: " + kind);
    }

    // ------------------------------------------------------------------ Цветочная доска

    /** Чтение: board — 35 цветов построчно либо counts + unit. Расстановку и комбинации считает FlowerCore. */
    static AiDecision flower(Object r) {
        FlowerCore f = new FlowerCore();
        String unit = Json.str(r, "unit", "scout");
        if (!"scout".equals(unit) && !"fighter".equals(unit) && !"shooter".equals(unit)) {
            return AiDecision.needUser("ИИ не распознал тип войск на цветочной доске");
        }
        f.soldiers.clear();
        f.soldiers.add(unit);

        Object rawBoard = Json.get(r, "board");
        if (rawBoard instanceof String) {
            String s = (String) rawBoard;
            if (s.length() != FlowerCore.TOTAL) return AiDecision.error("ИИ неверно прочитал доску: нужно 35 клеток");
            for (int i = 0; i < s.length(); i++) f.board[i] = flowerColor(String.valueOf(s.charAt(i)));
        } else if (rawBoard instanceof List) {
            List<Object> cells = Json.list(rawBoard);
            if (cells.size() != FlowerCore.TOTAL) return AiDecision.error("ИИ неверно прочитал доску: нужно 35 клеток");
            for (int i = 0; i < cells.size(); i++) f.board[i] = flowerColor(cells.get(i));
        } else {
            java.util.Map<String, Object> counts = Json.map(Json.get(r, "counts"));
            if (counts == null || counts.isEmpty()) return AiDecision.needUser("ИИ не распознал цветы на доске");
            String[] keys = {"white", "blue", "purple", "yellow", "red"};
            for (int i = 0; i < keys.length; i++) {
                Object value = counts.get(keys[i]);
                if (value instanceof Number) f.counts[i] = Math.max(0, Math.min(FlowerCore.TOTAL, ((Number) value).intValue()));
            }
            if (!f.buildFromCounts()) return AiDecision.needUser("Не удалось собрать расстановку: проверьте количество цветков");
        }

        f.recalc();
        StringBuilder out = new StringBuilder();
        if (f.used.isEmpty()) out.append("Подходящих комбинаций не найдено.");
        else {
            out.append("Найденные комбинации:");
            for (Integer id : f.used) {
                FlowerCore.Combo combo = FlowerCore.comboById(id);
                if (combo != null) out.append("\\n• ").append(combo.description);
            }
        }
        out.append("\\nРасстановка 5×7 (сверху вниз):");
        for (int row = 0; row < FlowerCore.ROWS; row++) {
            out.append("\\n");
            for (int col = 0; col < FlowerCore.COLS; col++) {
                if (col > 0) out.append(' ');
                int color = f.board[row * FlowerCore.COLS + col];
                out.append(color < 0 ? "·" : FlowerCore.COLOR_LETTERS[color]);
            }
        }
        return AiDecision.done(out.toString());
    }

    private static int flowerColor(Object value) {
        if (value == null) return -1;
        String s = String.valueOf(value).trim().toLowerCase();
        if (s.length() == 0 || ".".equals(s)) return -1;
        if ("white".equals(s) || "w".equals(s) || "б".equals(s)) return 0;
        if ("blue".equals(s) || "b".equals(s) || "с".equals(s)) return 1;
        if ("purple".equals(s) || "p".equals(s) || "ф".equals(s)) return 2;
        if ("yellow".equals(s) || "y".equals(s) || "ж".equals(s)) return 3;
        if ("red".equals(s) || "r".equals(s) || "к".equals(s)) return 4;
        throw new IllegalArgumentException("неизвестный цветок: " + s);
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

    // ------------------------------------------------------------------ Сортировка колб

    /** Чтение: flasks [{x, y, c}] — центр колбы (доли кадра) и цвета снизу вверх буквами a–n, «?» — скрыто; cap — вместимость. */
    static AiDecision sort(Object r, AiObservation obs, int batch) {
        List<Object> fl = Json.list(Json.get(r, "flasks"));
        if (fl == null || fl.size() < SortCore.MIN_FLASKS) return AiDecision.needUser("ИИ не нашёл колбы на экране — откройте игру «Сортировка»");
        if (fl.size() > SortCore.MAX_FLASKS) return AiDecision.error("ИИ насчитал слишком много колб: " + fl.size());
        int cap = (int) Json.num(r, "cap", 4);
        if (cap < SortCore.MIN_CAP || cap > SortCore.MAX_CAP) return AiDecision.error("ИИ неверно определил вместимость колбы: " + cap);
        String[] st = new String[fl.size()];
        float[] fx = new float[st.length], fy = new float[st.length];
        for (int i = 0; i < st.length; i++) {
            Object f = fl.get(i);
            String c = Json.str(f, "c", "");
            StringBuilder sb = new StringBuilder();
            for (int k = 0; k < c.length(); k++) {
                char ch = Character.toLowerCase(c.charAt(k));
                if (SortCore.index(ch) >= 0 || ch == SortCore.UNKNOWN) sb.append(ch);
            }
            if (sb.length() > cap) return AiDecision.error("ИИ неверно прочитал колбу " + (i + 1) + ": клеток больше вместимости");
            st[i] = sb.toString();
            fx[i] = (float) (num(Json.get(f, "x")) * obs.frameW);
            fy[i] = (float) (num(Json.get(f, "y")) * obs.frameH);
        }
        SortCore.Analysis a = SortCore.analyze(st, cap);
        if (!a.errors.isEmpty()) return AiDecision.needUser("ИИ неточно прочитал колбы: " + a.errors.get(0));
        if (a.total == 0) return AiDecision.needUser("Колбы пустые — откройте уровень");
        if (SortCore.isSolved(st) && a.unknown == 0) return AiDecision.done("Колбы уже отсортированы");
        SortCore.Solution sol = SortCore.solve(st, cap, a.unknown > 0, 120000);
        if (!sol.ok) return AiDecision.needUser("Решения не нашлось — проверьте, правильно ли ИИ прочитал цвета");
        if (sol.moves.isEmpty()) return AiDecision.done(a.unknown > 0 ? "Откройте скрытый цвет и нажмите «Подсказать» ещё раз" : "Ходов не нужно");
        List<AiAction> out = new ArrayList<AiAction>();
        int n = Math.max(1, Math.min(batch, 3));
        String[] cur = st;
        int shown = 0;
        for (int[] m : sol.moves) {
            if (shown >= n) break;
            if (!out.isEmpty()) out.add(AiAction.pause(300));
            out.add(AiAction.swipe(fx[m[0]], fy[m[0]], fx[m[1]], fy[m[1]], 450, "колба " + (m[0] + 1) + " → колба " + (m[1] + 1)));
            cur = SortCore.apply(cur, m);
            shown++;
        }
        return AiDecision.act("Ходов до цели: " + sol.moves.size() + (a.unknown > 0 ? " (до раскрытия цвета)" : ""), out);
    }

    // ------------------------------------------------------------------ Приключения

    /** Чтение: enemies — 9 слов (fighter/shooter/scout или пусто), boss — есть ли босс в центре. Только сообщение. */
    static AiDecision adv(Object r) {
        AdvLink.Source src = AdvLink.source;
        if (src == null) return AiDecision.error("данные «Приключений» не подключены");
        List<Object> en = Json.list(Json.get(r, "enemies"));
        if (en == null || en.isEmpty()) return AiDecision.needUser("ИИ не нашёл строй врагов — откройте экран боя в «Приключениях»");
        int[] form = new int[9];
        int seen = 0;
        for (int i = 0; i < 9; i++) {
            form[i] = i < en.size() && en.get(i) instanceof String ? AdvCore.troopOf((String) en.get(i)) : -1;
            if (form[i] >= 0) seen++;
        }
        if (seen == 0) return AiDecision.needUser("ИИ не различил типы врагов — попробуйте ещё раз");
        Object bo = Json.get(r, "boss");
        boolean boss = !(bo instanceof Boolean) || (Boolean) bo;
        src.apply(form, boss);
        java.util.Map<Integer, AdvCore.Own> owned = src.owned();
        AdvCore.Plan p = AdvCore.plan(owned, form.clone(), boss);
        if (p.squad.isEmpty()) return AiDecision.done("Строй врагов записан. Отметьте своих муравьёв в «Помощнике Приключений», чтобы получить отряд");
        StringBuilder sb = new StringBuilder("Отряд: ");
        for (int i = 0; i < p.squad.size(); i++) {
            AdvCore.Pick c = p.squad.get(i);
            sb.append(i > 0 ? ", " : "").append(c.ant.name).append(' ').append(c.stars).append('★');
        }
        return AiDecision.done(sb.toString());
    }

    // ------------------------------------------------------------------ Уничтожение блоков

    private static final String HEX_KEYS = "abcdef";

    private static int hexCell(HexCore.Board b, int q, int r) {
        for (int i = 0; i < b.cells.length; i++) if (b.cells[i].q == q && b.cells[i].r == r) return i;
        return -1;
    }

    private static int[] hexStack(Object o, String key) {
        String s = Json.str(o, key, "");
        int[] t = new int[s.length()];
        int n = 0;
        for (int k = 0; k < s.length(); k++) {
            int c = HEX_KEYS.indexOf(Character.toLowerCase(s.charAt(k)));
            if (c >= 0) t[n++] = c;
        }
        return java.util.Arrays.copyOf(t, n);
    }

    /** Чтение: rows — 7 рядов поля сверху вниз (4,5,6,7,6,5,4 клеток слева направо) [{x,y,t:o|h|l,s}], tray — 3 группы [{x,y,g}]. */
    static AiDecision hex(Object r, AiObservation obs, int batch) {
        List<Object> rows = Json.list(Json.get(r, "rows"));
        if (rows == null || rows.size() != 7) return AiDecision.needUser("ИИ не нашёл поле — откройте игру «Уничтожение блоков»");
        HexCore.Board b = HexCore.makeBoard(3);
        float[] cx = new float[b.cells.length], cy = new float[b.cells.length];
        for (int ri = 0; ri < 7; ri++) {
            int rr = ri - 3;
            List<Object> row = Json.list(rows.get(ri));
            int len = 7 - Math.abs(rr);
            if (row == null || row.size() != len) return AiDecision.error("ИИ неверно прочитал ряд " + (ri + 1) + " поля");
            for (int k = 0; k < len; k++) {
                int q = Math.max(-3, -3 - rr) + k;
                int idx = hexCell(b, q, rr);
                if (idx < 0) return AiDecision.error("ИИ неверно прочитал поле");
                Object c = row.get(k);
                HexCore.Cell cell = b.cells[idx];
                String t = Json.str(c, "t", "o").toLowerCase();
                cell.st = t.startsWith("h") ? HexCore.HIDDEN : t.startsWith("l") ? HexCore.LOCKED : HexCore.OPEN;
                int[] st = cell.st == HexCore.OPEN ? hexStack(c, "s") : new int[0];
                cell.n = Math.min(st.length, HexCore.MAXH);
                for (int j = 0; j < cell.n; j++) cell.s[j] = st[j];
                cx[idx] = (float) (num(Json.get(c, "x")) * obs.frameW);
                cy[idx] = (float) (num(Json.get(c, "y")) * obs.frameH);
            }
        }
        List<Object> tr = Json.list(Json.get(r, "tray"));
        if (tr == null || tr.isEmpty()) return AiDecision.needUser("ИИ не увидел группы плиток внизу экрана");
        int[][] tray = new int[3][];
        float[] tx = new float[3], ty = new float[3];
        for (int i = 0; i < 3 && i < tr.size(); i++) {
            Object g = tr.get(i);
            int[] st = hexStack(g, "g");
            tray[i] = st.length == 0 ? null : (st.length > 8 ? java.util.Arrays.copyOf(st, 8) : st);
            tx[i] = (float) (num(Json.get(g, "x")) * obs.frameW);
            ty[i] = (float) (num(Json.get(g, "y")) * obs.frameH);
        }
        if (tray[0] == null && tray[1] == null && tray[2] == null) return AiDecision.needUser("Группы плиток пустые — дождитесь новых");
        if (HexCore.freeCells(b).isEmpty()) return AiDecision.done("Свободных клеток не осталось");
        List<AiAction> out = new ArrayList<AiAction>();
        int n = Math.max(1, Math.min(batch, 3)), pts = 0;
        HexCore.Board cb = b;
        for (int step = 0; step < n; step++) {
            HexCore.Best m = HexCore.bestMove(cb, tray, HexCore.BURN);
            if (m == null) break;
            if (!out.isEmpty()) out.add(AiAction.pause(300));
            HexCore.Cell c = cb.cells[m.cell];
            out.add(AiAction.swipe(tx[m.g], ty[m.g], cx[m.cell], cy[m.cell], 450, "группа " + (m.g + 1) + " → клетка"));
            pts += m.points;
            cb = cb.copy();
            HexCore.place(cb, m.cell, tray[m.g], HexCore.BURN);
            tray = new int[][] {tray[0], tray[1], tray[2]};
            tray[m.g] = null;
        }
        if (out.isEmpty()) return AiDecision.done("Ходов нет");
        return AiDecision.act("Ставьте группы по стрелкам" + (pts > 0 ? " (ожидаемо +" + pts + " очков)" : ""), out);
    }

    // ------------------------------------------------------------------ Симулятор наследий и каталог наследий

    /** Чтение: type — 0 обычный, 1 редкий, 2 эпический янтарь; progress — процент полосы мифического (0–100). Только сообщение. */
    static AiDecision amber(Object r) {
        AppLink.Amber src = AppLink.amber;
        if (src == null) return AiDecision.error("симулятор наследий не подключён");
        double p = Json.num(r, "progress", -1);
        int type = (int) Json.num(r, "type", -1);
        if (type < 0 || type > 2) return AiDecision.needUser("ИИ не понял тип янтаря — откройте экран получения наследий");
        if (p < 0 || p > 100) p = 0;
        return AiDecision.done(src.apply(type, (int) Math.round(p)));
    }

    /** Чтение: names — названия наследий игрока, видимые на экране. Только сообщение. */
    static AiDecision legacy(Object r) {
        AppLink.Legacy src = AppLink.legacy;
        if (src == null) return AiDecision.error("каталог наследий не подключён");
        List<Object> ns = Json.list(Json.get(r, "names"));
        if (ns == null || ns.isEmpty()) return AiDecision.needUser("ИИ не нашёл наследий на экране — откройте список ваших наследий");
        List<String> names = new ArrayList<String>();
        for (Object o : ns) if (o instanceof String && ((String) o).trim().length() > 0) names.add(((String) o).trim());
        if (names.isEmpty()) return AiDecision.needUser("ИИ не прочитал названия наследий");
        return AiDecision.done(src.apply(names));
    }
}
