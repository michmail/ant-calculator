import ru.antlegion.helper.core.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Сверка CalcCore с настоящей страницей: эталон делает calc_gen.js (Playwright). */
public class CalcCoreTest {
    static int ok = 0, bad = 0;
    static List<String> fails = new ArrayList<String>();

    static String[] split(String line) {
        List<String> out = new ArrayList<String>();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\t') { out.add(sb.toString()); sb.setLength(0); }
            else if (c == '\\' && i + 1 < line.length()) {
                char n = line.charAt(++i);
                sb.append(n == 't' ? '\t' : n == 'n' ? '\n' : n);
            } else sb.append(c);
        }
        out.add(sb.toString());
        return out.toArray(new String[0]);
    }
    static String n(String s) { return s == null ? "" : s.replaceAll("\\s+", ""); }
    static void eq(String where, String exp, String got) {
        if (n(exp).equals(n(got))) { ok++; return; }
        bad++;
        if (fails.size() < 40) fails.add(where + "\n   page: [" + exp + "]\n   java: [" + got + "]");
    }

    public static void main(String[] a) throws Exception {
        List<String> lines = Files.readAllLines(Paths.get(a[0]), StandardCharsets.UTF_8);
        int caseNo = 0;
        for (String line : lines) {
            if (line.isEmpty()) continue;
            String[] f = split(line);
            caseNo++;
            String k = f[0];
            int bar = Arrays.asList(f).indexOf("||");
            String[] in = Arrays.copyOfRange(f, 1, bar);
            String[] out = Arrays.copyOfRange(f, bar + 1, f.length);
            String id = k + "#" + caseNo + " in=" + Arrays.toString(in);
            if (k.equals("MAIN")) {
                CalcCore.MainResult r = CalcCore.computeMain(in[0], Integer.parseInt(in[1]), in[2], in[3], in[4], in[5], in[6], in[7], in[8]);
                List<String> got = new ArrayList<String>();
                for (CalcCore.Row x : r.stats) got.add(x.value);
                for (CalcCore.Group g : r.groups) for (CalcCore.Row x : g.rows) got.add(x.value);
                got.add(r.modeTitle);
                if (got.size() != out.length) { bad++; fails.add(id + " size " + got.size() + " vs " + out.length); continue; }
                for (int i = 0; i < out.length; i++) eq(id + " out[" + i + "]", out[i], got.get(i));
            } else if (k.equals("LOSS")) {
                CalcCore.LossResult r = CalcCore.computeLoss(Integer.parseInt(in[0]), in[1]);
                for (int i = 0; i < 5; i++) eq(id + " out[" + i + "]", out[i], r.rows.get(i).value);
            } else if (k.equals("REC")) {
                List<CalcCore.Troop> troops = new ArrayList<CalcCore.Troop>();
                StringBuilder addedFlags = new StringBuilder();
                if (in[2].length() > 0) for (String t : in[2].split(",")) {
                    String[] p = t.split(":", -1);
                    CalcCore.AddTroopResult ar = CalcCore.addTroop(troops, Integer.parseInt(p[0]), p[1]);
                    addedFlags.append(ar.error == null ? "1" : "0");
                    troops = ar.troops;
                }
                eq(id + " added", in[3], addedFlags.toString());
                CalcCore.RecoveryResult r = CalcCore.computeRecovery(troops, in[0], in[1]);
                int ri = Arrays.asList(out).indexOf("RATES"), li = Arrays.asList(out).indexOf("LIST");
                String[] vals = Arrays.copyOfRange(out, 0, ri);
                String[] rates = Arrays.copyOfRange(out, ri + 1, li);
                String[] list = Arrays.copyOfRange(out, li + 1, out.length);
                if (r.state == CalcCore.REC_OK) {
                    for (int i = 0; i < 5; i++) eq(id + " out[" + i + "]", vals[i], r.rows.get(i).value);
                }
                // ставки алмазов
                if (troops.isEmpty()) { /* страница прячет блок, старые строки остаются в DOM */ }
                else if (r.state != CalcCore.REC_KEEP || rates.length > 0) {
                    eq(id + " rates-count", String.valueOf(rates.length), String.valueOf(r.rates.size()));
                    for (int i = 0; i < Math.min(rates.length, r.rates.size()); i++) eq(id + " rate" + i, rates[i], r.rates.get(i).tierLabel + r.rates.get(i).text);
                }
                List<CalcCore.TroopEntry> ents = CalcCore.troopEntries(troops);
                if (troops.isEmpty()) eq(id + " list-empty", list.length > 0 ? list[0] : "", CalcTexts.REC_TROOPS_EMPTY);
                else eq(id + " list-count", String.valueOf(list.length), String.valueOf(ents.size()));
                for (int i = 0; i < Math.min(list.length, ents.size()); i++) eq(id + " list" + i, list[i], ents.get(i).firstLine() + " " + ents.get(i).meta + "\u00D7");
            } else if (k.equals("SC")) {
                int cur = Integer.parseInt(in[0]), tgt = Integer.parseInt(in[1]);
                String inputs = in[2]; // ["1=5","2=","..."]
                CalcCore.ScorpionState s = CalcCore.ScorpionState.initial().reset().withCurrent(cur).withTarget(tgt);
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"(\\d+)=([^\"]*)\"").matcher(inputs);
                // значения полей после операций страницы читаем как они есть, но подаём только те, что были заданы тестом
                // (здесь — все поля, т.к. страница отдаёт value каждого)
                while (m.find()) {
                    int lv = Integer.parseInt(m.group(1));
                    if (lv >= 1 && lv <= 9 && m.group(2).length() > 0) s = s.withComponentInput(lv, m.group(2));
                }
                CalcCore.ScorpionView v = CalcCore.scorpionView(s);
                CalcCore.ScorpionResult res = CalcCore.computeScorpion(s);
                int ri = Arrays.asList(out).indexOf("RES"), ci = Arrays.asList(out).indexOf("CARDS");
                String[] top = Arrays.copyOfRange(out, 0, ri);
                String[] rr = Arrays.copyOfRange(out, ri + 1, ci);
                String[] cards = Arrays.copyOfRange(out, ci + 1, out.length);
                eq(id + " curDisp", top[0], v.currentTitle + " " + v.currentName);
                eq(id + " tgtDisp", top[1], v.targetTitle + " " + v.targetName);
                eq(id + " levelsCount", top[2], v.levelsCount);
                eq(id + " componentsCount", top[3], v.componentsCount);
                eq(id + " maxLevel", top[4], v.maxComponentLevel);
                eq(id + " totalCount", top[5], v.totalCount);
                eq(id + " totalGreen", top[6], v.totalGreen);
                StringBuilder pc = new StringBuilder(), jc = new StringBuilder();
                for (String c : cards) pc.append(c);
                for (CalcCore.ComponentCard c : v.cards) jc.append(c.shortName).append(c.levelLabel).append("\u2212+").append(c.equivalent);
                eq(id + " cards", pc.toString(), jc.toString());
                boolean shown = in[3].equals("block");
                eq(id + " shown", String.valueOf(shown), String.valueOf(!res.hidden));
                if (!res.hidden && shown) {
                    eq(id + " path", rr[0], res.path);
                    eq(id + " totalNeeded", rr[1], res.totalNeeded);
                    StringBuilder nl = new StringBuilder();
                    if (res.noNeedsMessage != null) nl.append(res.noNeedsMessage);
                    for (CalcCore.NeedItem ni : res.used) nl.append(ni.name).append(' ').append(ni.usedText).append(' ').append(ni.greenText).append(' ');
                    eq(id + " needList", rr[2], nl.toString());
                    StringBuilder cl = new StringBuilder();
                    for (CalcCore.Row x : res.calc) cl.append(x.label).append(' ').append(x.value).append(' ');
                    eq(id + " calc", rr[3], cl.toString());
                    eq(id + " final", rr[4], res.finalTitle + " " + res.finalDescription);
                }
            }
        }
        System.out.println("ok=" + ok + " bad=" + bad);
        for (String s : fails) System.out.println(s);
        if (bad > 0) System.exit(1);
    }
}
