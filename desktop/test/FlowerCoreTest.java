import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

import ru.antlegion.helper.core.FlowerCore;

public class FlowerCoreTest {
    static int ok, bad;

    static String snap(FlowerCore g) {
        String ex = g.exportJson();
        StringBuilder names = new StringBuilder();
        for (int i = 0; i < g.used.size(); i++) {
            FlowerCore.Combo c = FlowerCore.comboById(g.used.get(i));
            if (i > 0) names.append('|');
            names.append(c.name).append(' ').append(c.description).append(" +").append(c.power);
        }
        return ex + "\t" + g.placed() + "/35\t" + g.used.size() + "\t+" + FlowerCore.fmt(g.totalPower()) + "\t" + names;
    }

    static String norm(String s) {
        return s.replaceAll("\\s+", " ").trim();
    }

    public static void main(String[] a) throws Exception {
        List<String> lines = Files.readAllLines(Paths.get(a[0]), StandardCharsets.UTF_8);
        FlowerCore g = null;
        String op = null;
        int sc = -1;
        for (String line : lines) {
            if (line.isEmpty()) continue;
            String[] p = line.split("\t", -1);
            if (p[0].equals("SC")) {
                g = new FlowerCore();
                sc++;
                continue;
            }
            if (p[0].equals("O")) {
                op = line.substring(2);
                String[] t = op.split(" ", 3);
                switch (t[0]) {
                    case "C": g.tapCell(Integer.parseInt(t[1])); break;
                    case "N": g.counts[Integer.parseInt(t[1])] = Math.max(0, Integer.parseInt(t[2])); break;
                    case "D": {
                        int i = Integer.parseInt(t[1]);
                        g.counts[i] = Math.max(0, g.counts[i] + Integer.parseInt(t[2]));
                        break;
                    }
                    case "S": g.soldiers = new ArrayList<String>(Arrays.asList(t[1])); break;
                    case "F": g.buildFromCounts(); break;
                    case "P": g.loadPreset(g.soldier() == null ? "scout" : g.soldier()); break;
                    case "X": g.reset(); break;
                    case "I": g.importJson(op.substring(2)); break;
                    default: throw new RuntimeException("op " + op);
                }
                continue;
            }
            String got = snap(g);
            String exp = line.substring(2);
            if (norm(got).equals(norm(exp))) ok++;
            else {
                bad++;
                if (bad <= 5) System.out.println("DIFF sc=" + sc + " op=" + op + "\n exp=" + exp + "\n got=" + got);
            }
        }
        System.out.println("ok=" + ok + " bad=" + bad);
    }
}
