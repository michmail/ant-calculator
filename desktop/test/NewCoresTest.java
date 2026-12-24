import ru.antlegion.helper.core.*;
import java.util.*;

public class NewCoresTest {
    static int ok, bad;
    static void check(boolean c, String w) { if (c) ok++; else { bad++; System.out.println("FAIL: " + w); } }

    public static void main(String[] a) {
        // ---- колбы
        String[] s1 = {"abab", "baba", "", ""};
        SortCore.Solution so = SortCore.solve(s1, 4, false, 100000);
        check(so.ok && SortCore.verify(s1, so.moves, 4, false), "sort simple");
        check(SortCore.isSolved(SortCore.applyAll(s1, so.moves, so.moves.size())), "sort solved after apply");
        String[] bad1 = {"aaab", "bbba"};
        check(!SortCore.solve(bad1, 4, false, 20000).ok, "no free flask unsolvable");
        String[] rev = {"a?", "bb", "ab", ""};
        SortCore.Solution rs = SortCore.solve(new String[] {"ba?", "a", "", "b"}, 3, true, 50000);
        check(rs.status == SortCore.FOUND || rs.status == SortCore.FAIL, "reveal terminates");
        long t0 = System.currentTimeMillis();
        int solved = 0, tot = 0;
        for (int seed = 1; seed <= 12; seed++) {
            String[] p = SortCore.randomPuzzle(9, 2, 4, seed);
            tot++;
            if (p != null) {
                SortCore.Solution r = SortCore.solve(p, 4, false, 200000);
                if (r.ok && SortCore.verify(p, r.moves, 4, false)) solved++;
            }
        }
        check(solved == tot, "random puzzles solved " + solved + "/" + tot);
        System.out.println("sort time ms " + (System.currentTimeMillis() - t0));
        String[] enc = SortCore.decode(SortCore.encode(s1));
        check(Arrays.equals(enc, s1), "encode/decode");
        check(SortCore.decodeMoves(SortCore.encodeMoves(so.moves)).size() == so.moves.size(), "moves enc");
        SortCore.Analysis an = SortCore.analyze(new String[] {"aab?", "?", "", ""}, 4);
        check(an.unknown == 2 && an.empty == 2 && an.predicted.size() == 2, "analyze");
        // ---- блоки
        HexCore.Board b = HexCore.makeBoard(3);
        check(b.cells.length == 37, "hex 37");
        int open = 0, hid = 0, lock = 0;
        for (HexCore.Cell c : b.cells) { if (c.st == 0) open++; else if (c.st == 1) hid++; else lock++; }
        check(open == 19 && hid == 12 && lock == 6, "hex cells states " + open + "/" + hid + "/" + lock);
        int wins = 0;
        for (int sd = 1; sd <= 40; sd++) {
            HexCore.Board bb = HexCore.makeBoard(3);
            HexCore.Rng rn = new HexCore.Rng(sd);
            int[][] tray = HexCore.randomTray(rn, 6);
            HexCore.Sim sm = HexCore.simulate(bb, tray, sd, 0, 80, 80, 10);
            if (sm.won) wins++;
        }
        check(wins >= 30, "hex bot wins " + wins + "/40");
        HexCore.Board b2 = HexCore.makeBoard(3);
        int[] g = {0, 0, 0};
        int ci = HexCore.freeCells(b2).get(0);
        HexCore.Result r = HexCore.place(b2, ci, g, 10);
        check(r != null && b2.cells[ci].n == 3, "hex place");
        check(HexCore.decodeBoard(HexCore.makeBoard(3), HexCore.encodeBoard(b2)), "hex enc/dec");
        check(HexCore.decodeTray(HexCore.encodeTray(new int[][] {{1, 2}, null, {3}})) != null, "tray enc/dec");
        // ---- янтарь
        Random rnd = new Random(5);
        int[] cnt = new int[5];
        for (int i = 0; i < 20000; i++) cnt[AmberCore.roll(AmberData.RATES[1], rnd)]++;
        check(Math.abs(cnt[2] / 20000.0 * 100 - 40) < 2.5, "amber rate rare ~40 got " + cnt[2] / 200.0);
        double[] est = AmberCore.estimate(0, AmberData.PITY[0], AmberData.RATES[0], 3, rnd, 500);
        check(est[0] > 0 && est[1] <= 5000, "amber estimate avg " + est[0]);
        AmberCore.Pull p = AmberCore.pull(99.5, 1, AmberData.RATES[0], rnd);
        check(p.pity && p.q == 4 && p.progress == 0, "amber pity");
        // ---- приключения
        Map<Integer, AdvCore.Own> own = new HashMap<Integer, AdvCore.Own>();
        for (AdvData.Ant an2 : AdvData.ANTS) own.put(an2.id, new AdvCore.Own(3, false));
        AdvCore.Plan pl = AdvCore.plan(own, new int[] {0, 1, 0, 1, 0, 1, 2, 1, 2}, true);
        check(pl.squad.size() == 5 && pl.total > 0, "adv plan 5");
        own.clear();
        own.put(1, new AdvCore.Own(1, false)); own.put(7, new AdvCore.Own(1, false));
        check(AdvCore.plan(own, new int[9], false).squad.size() == 2, "adv few ants");
        check(AdvCore.troopOf("shooter") == 1 && AdvCore.troopOf("Боец") == 0 && AdvCore.troopOf("x") == -1, "troopOf");
        System.out.println("ok=" + ok + " bad=" + bad);
    }
}
