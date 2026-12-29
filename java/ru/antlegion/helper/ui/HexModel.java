package ru.antlegion.helper.ui;

import java.util.ArrayList;
import java.util.List;

import ru.antlegion.helper.core.HexCore;

/** «Уничтожение блоков»: партия на поле из шестиугольников, лоток, отмена ходов, журнал и автосохранение. */
public final class HexModel {
    public static final int TOOL_CELL = 0, TOOL_ADD = 1, TOOL_DEL = 2;

    private final AppCore core;
    public HexCore.Board board = HexCore.makeBoard(3);
    public int[][] tray = new int[3][];
    public int points, turns, sel = -1, hintG = -1, hintCell = -1;
    public int goal = HexCore.GOAL, burn = HexCore.BURN;
    public boolean edit, chest, chestPending;
    public int tool = TOOL_CELL, color;
    public String status = "Выберите группу в лотке и поставьте её на пустую клетку.";
    public final ArrayList<String> hist = new ArrayList<String>();
    public final ArrayList<String> log = new ArrayList<String>();
    public int simTurns = 80;
    public HexCore.Sim lastSim;
    private String saved = "";

    HexModel(AppCore core) {
        this.core = core;
    }

    // ------------------------------------------------------------------ сохранение

    private String snap() {
        return HexCore.encodeBoard(board) + "#" + HexCore.encodeTray(tray) + "#" + points + "#" + turns + "#" + log.size() + "#" + (chest ? 1 : 0);
    }

    private boolean restore(String s) {
        String[] p = s.split("#", -1);
        if (p.length < 6) return false;
        HexCore.Board b = HexCore.makeBoard(3);
        if (!HexCore.decodeBoard(b, p[0])) return false;
        int[][] t = HexCore.decodeTray(p[1]);
        if (t == null) return false;
        board = b;
        tray = t;
        points = AppCore.parse(p[2], 0);
        turns = AppCore.parse(p[3], 0);
        int l = AppCore.parse(p[4], log.size());
        while (log.size() > l && log.size() > 0) log.remove(log.size() - 1);
        chest = "1".equals(p[5]);
        sel = -1;
        hintG = hintCell = -1;
        return true;
    }

    void load() {
        AppCore.Store s = core.store;
        String[] set = s.get("hex.set", "").split("\\|");
        if (set.length >= 2) {
            goal = AppCore.clamp(AppCore.parse(set[0], HexCore.GOAL), 10, 500);
            burn = AppCore.clamp(AppCore.parse(set[1], HexCore.BURN), 4, 20);
        }
        String lg = s.get("hex.log", "");
        if (lg.length() > 0) for (String ln : lg.split("\n")) log.add(ln);
        if (!restore(s.get("hex.game", ""))) newGame();
        saved = snap();
    }

    void saveIfChanged(AppCore.Store s) {
        String sig = snap() + "#" + log.size() + "#" + goal + "#" + burn;
        if (sig.equals(saved)) return;
        saved = sig;
        s.put("hex.game", snap());
        s.put("hex.set", goal + "|" + burn);
        StringBuilder sb = new StringBuilder();
        int from = Math.max(0, log.size() - 400);
        for (int i = from; i < log.size(); i++) sb.append(i > from ? "\n" : "").append(log.get(i));
        s.put("hex.log", sb.toString());
    }

    // ------------------------------------------------------------------ партия

    private int[][] newTray() {
        return HexCore.randomTray(new HexCore.Rng((core.clock.now() ^ (turns * 7919L)) & 0xffffff), HexCore.NCOL);
    }

    public void newGame() {
        board = HexCore.makeBoard(3);
        tray = newTray();
        points = 0;
        turns = 0;
        sel = -1;
        hintG = hintCell = -1;
        hist.clear();
        log.clear();
        chest = false;
        lastSim = null;
        log.add("=== Новая игра · цель " + goal + " · сгорание от " + burn + " ===");
        status = "Новая игра. Выберите группу в лотке.";
    }

    public static String groupName(int[] g) {
        if (g == null) return "пусто";
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < g.length) {
            int j = i;
            while (j < g.length && g[j] == g[i]) j++;
            if (sb.length() > 0) sb.append(", ");
            sb.append(HexCore.NAMES[g[i]]).append('×').append(j - i);
            i = j;
        }
        return sb.toString();
    }

    String cellName(int i) {
        HexCore.Cell c = board.cells[i];
        return "(" + c.q + ", " + c.r + ")";
    }

    public boolean doPlace(int ci, int gi) {
        int[] g = tray[gi];
        if (g == null || !HexCore.canPlace(board, ci)) return false;
        hist.add(snap());
        if (hist.size() > 60) hist.remove(0);
        HexCore.Result r = HexCore.place(board, ci, g, burn);
        int mv = r.count(HexCore.MOVE), bn = r.count(HexCore.BURN_STEP);
        tray[gi] = null;
        points += r.points;
        turns++;
        sel = -1;
        hintG = hintCell = -1;
        log.add("Ход " + turns + ": группа " + (gi + 1) + " [" + groupName(g) + "] → клетка " + cellName(ci) + "; слияний " + mv
            + (bn > 0 ? "; сгорело слоёв " + bn : "") + "; " + (r.points > 0 ? "+" + r.points + " очков" : "без очков") + "; всего " + points);
        boolean empty = true;
        for (int[] x : tray) if (x != null) empty = false;
        if (empty) {
            tray = newTray();
            log.add("— новый лоток —");
        }
        int free = HexCore.freeCells(board).size();
        if (points >= goal && !chest) {
            chest = true;
            chestPending = true;
            status = "Набрано " + points + " очков за " + turns + " ходов. Сундук открыт!";
        } else if (free == 0) {
            status = "Свободных клеток не осталось — партия окончена. Можно отменить ход.";
        } else {
            status = r.points > 0 ? "Сгорело! +" + r.points + " очков." : (mv > 0 ? "Слияний: " + mv + "." : "Группа поставлена.");
        }
        return true;
    }

    public void hint(boolean apply) {
        HexCore.Best m = HexCore.bestMove(board, tray, burn);
        if (m == null) {
            status = "Ходов нет: свободных клеток не осталось.";
            return;
        }
        if (apply) {
            sel = m.g;
            doPlace(m.cell, m.g);
            return;
        }
        hintG = m.g;
        hintCell = m.cell;
        sel = m.g;
        status = "Лучший ход: группа " + (m.g + 1) + " → клетка " + cellName(m.cell)
            + (m.points > 0 ? ", сгорит слой: +" + m.points : (m.moves > 0 ? ", слияний: " + m.moves : "")) + ".";
    }

    public void undo() {
        if (hist.isEmpty()) return;
        restore(hist.remove(hist.size() - 1));
        status = "Ход отменён.";
    }

    public void tapGroup(int i) {
        if (edit) {
            if (tool == TOOL_ADD) {
                if (tray[i] == null) tray[i] = new int[0];
                if (tray[i].length < 8) {
                    int[] n = new int[tray[i].length + 1];
                    System.arraycopy(tray[i], 0, n, 0, tray[i].length);
                    n[n.length - 1] = color;
                    tray[i] = n;
                }
            } else if (tool == TOOL_DEL) {
                if (tray[i] != null) {
                    int[] n = new int[tray[i].length - 1];
                    System.arraycopy(tray[i], 0, n, 0, n.length);
                    tray[i] = n.length == 0 ? null : n;
                }
            } else {
                status = "Для лотка выберите «+ Плитка» или «− Плитка».";
            }
            hintG = hintCell = -1;
            return;
        }
        if (tray[i] == null) return;
        sel = sel == i ? -1 : i;
        hintG = hintCell = -1;
        status = sel < 0 ? "Выбор снят." : "Группа " + (i + 1) + " выбрана — нажмите на пустую клетку.";
    }

    public void tapCell(int i) {
        HexCore.Cell c = board.cells[i];
        if (edit) {
            if (tool == TOOL_CELL) {
                c.st = (c.st + 1) % 3;
                if (c.st != HexCore.OPEN) c.n = 0;
            } else if (tool == TOOL_ADD) {
                c.st = HexCore.OPEN;
                if (c.n < HexCore.MAXH) c.s[c.n++] = color;
            } else if (c.n > 0) {
                c.n--;
            }
            hintG = hintCell = -1;
            return;
        }
        if (sel < 0) {
            status = "Сначала выберите группу в лотке.";
            return;
        }
        if (c.st != HexCore.OPEN) {
            status = c.st == HexCore.HIDDEN ? "Клетка скрыта туманом — пока недоступна." : "Клетка закрыта.";
            return;
        }
        if (c.n > 0) {
            status = "Клетка занята — выберите пустую.";
            return;
        }
        doPlace(i, sel);
    }

    public void wipe() {
        for (HexCore.Cell c : board.cells) c.n = 0;
        points = 0;
        turns = 0;
        hintG = hintCell = -1;
        status = "Плитки с поля убраны.";
    }

    public void newTrayNow() {
        tray = newTray();
        hintG = hintCell = -1;
    }

    public void simulate() {
        int[][] t = new int[3][];
        for (int i = 0; i < 3; i++) t[i] = tray[i] == null ? null : tray[i].clone();
        HexCore.Sim res = HexCore.simulate(board, t, core.clock.now() & 0xffffff, points, goal, simTurns, burn);
        lastSim = res;
        log.add("=== Симуляция из текущей позиции (до " + simTurns + " ходов) ===");
        for (HexCore.LogLine l : res.log) {
            log.add("  " + l.turn + ". группа " + (l.g + 1) + " [" + groupName(l.group) + "] → (" + l.q + ", " + l.r + "); слияний " + l.moves
                + (l.burned > 0 ? "; сгорело " + l.burned : "") + "; всего " + l.total);
        }
        log.add("=== Итог: " + res.points + " очков за " + res.turns + " ходов — "
            + (res.won ? "цель достигнута" : (res.stuck ? "нет ходов" : "лимит ходов")) + " ===");
    }

    public String logText() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < log.size(); i++) sb.append(i > 0 ? "\n" : "").append(log.get(i));
        return sb.toString();
    }

    public List<String> logTail(int n) {
        return log.subList(Math.max(0, log.size() - n), log.size());
    }
}
