import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

import ru.antlegion.helper.core.TetraCore;

public class TetraCoreTest {
    static int ok, bad;

    static void check(String what, String exp, String got) {
        if (exp.equals(got)) ok++;
        else {
            bad++;
            if (bad <= 10) System.out.println("BAD " + what + "\n  exp " + exp + "\n  got " + got);
        }
    }

    static int[][] parseCells(String s) {
        String[] parts = s.split(";");
        int[][] out = new int[parts.length][];
        for (int i = 0; i < parts.length; i++) {
            String[] rc = parts[i].split(",");
            out[i] = new int[] {Integer.parseInt(rc[0]), Integer.parseInt(rc[1])};
        }
        return out;
    }

    static String str(int[] b) {
        StringBuilder sb = new StringBuilder();
        for (int v : b) sb.append(v != 0 ? '1' : '0');
        return sb.toString();
    }

    public static void main(String[] a) throws Exception {
        List<String> lines = Files.readAllLines(Paths.get(a[0]), StandardCharsets.UTF_8);
        for (String line : lines) {
            String[] f = line.split("\t", -1);
            if (f[0].equals("SHAPES")) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < TetraCore.SHAPES.length; i++) {
                    if (i > 0) sb.append('|');
                    sb.append(TetraCore.keyOf(TetraCore.SHAPES[i]));
                }
                check("shape count", f[1], String.valueOf(TetraCore.SHAPES.length));
                check("shape keys", f[2], sb.toString());
                continue;
            }
            if (f.length < 5) continue;
            int[] board = new int[81];
            for (int i = 0; i < 81; i++) board[i] = f[0].charAt(i) == '1' ? 1 : 0;
            int[][] cells = parseCells(f[1]);
            TetraCore.Placement p = TetraCore.findBestPlacement(board, cells);
            String res = "null";
            int pts = 0;
            if (p != null) {
                res = p.total + "," + p.r + "," + p.c + "," + TetraCore.keyOf(p.v);
                TetraCore.place(board, p.v, p.r, p.c, 1);
                pts = TetraCore.clearCompletedLines(board);
            }
            check("place", f[2], res);
            check("pts", f[3], String.valueOf(pts));
            check("board", f[4], str(board));
        }
        System.out.println("tetra core: ok=" + ok + " bad=" + bad);
    }
}
