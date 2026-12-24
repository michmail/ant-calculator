import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

import ru.antlegion.helper.core.TrapCore;

public class TrapCoreTest {
    static int ok, bad;

    /** Тот же mulberry32, что в проверочной странице. */
    static final class Mul implements TrapCore.Rnd {
        int a;

        Mul(int seed) {
            a = seed;
        }

        public double next() {
            a = a + 0x6D2B79F5;
            int t = (a ^ (a >>> 15)) * (1 | a);
            t = (t + ((t ^ (t >>> 7)) * (61 | t))) ^ t;
            return ((long) (t ^ (t >>> 14)) & 0xFFFFFFFFL) / 4294967296.0;
        }
    }

    static String snap(TrapCore g) {
        StringBuilder lines = new StringBuilder();
        for (int i = 0; i < g.completed.size(); i++) {
            TrapCore.Line l = g.completed.get(i);
            if (i > 0) lines.append(',');
            lines.append(l.type == 0 ? 'h' : l.type == 1 ? 'v' : 'd').append(l.index);
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 25; i++) b.append(g.type[i] + (g.opened[i] ? 3 : 0));
        return g.mode + "\t" + g.moves + "\t" + g.openedCells + "\t" + (g.gameOver ? 1 : 0) + "\t" + (g.gameWon ? 1 : 0) + "\t" + lines
            + "\t" + g.completedCount + "\t" + (g.scheme == null ? 0 : g.scheme.id) + "\t" + String.format(Locale.ROOT, "%.6f", g.schemeProgress)
            + "\t" + g.hint + "\t" + g.statusText() + "\t" + g.movesText() + "\t" + g.linesText() + "\t" + b;
    }

    static void check(String ctx, String exp, String got) {
        if (exp.equals(got)) ok++;
        else {
            bad++;
            if (bad <= 8) System.out.println("BAD " + ctx + "\n  exp " + exp + "\n  got " + got);
        }
    }

    public static void main(String[] a) throws Exception {
        List<String> lines = Files.readAllLines(Paths.get(a[0]), StandardCharsets.UTF_8);
        TrapCore g = null;
        String ctx = "";
        int n = 0;
        for (String line : lines) {
            String[] f = line.split("\t", 2);
            switch (f[0]) {
                case "SC": {
                    String[] p = line.split("\t");
                    g = new TrapCore(new Mul(Integer.parseInt(p[1])));
                    g.start(p[2]);
                    ctx = "scenario " + p[1];
                    n = 0;
                    break;
                }
                case "O": {
                    n++;
                    String op = f[1];
                    if (op.startsWith("C ")) {
                        int i = Integer.parseInt(op.substring(2));
                        g.click(i / 5, i % 5);
                    } else if (op.equals("R")) g.reset();
                    else if (op.startsWith("M ")) g.switchMode(op.substring(2));
                    else if (op.equals("H")) g.provideHint();
                    break;
                }
                case "S":
                    check(ctx + " step " + n, f[1], snap(g));
                    break;
                default:
                    break;
            }
        }
        System.out.println("trap core: ok=" + ok + " bad=" + bad);
    }
}
