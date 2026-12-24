import java.util.*;

import ru.antlegion.helper.ai.*;
import ru.antlegion.helper.core.*;

/** ИИ-задачи «Сортировка колб» и «Приключения»: чтение с экрана → решение. */
public class AiNewTasksTest {
    static int ok, bad;

    static void check(boolean c, String w) {
        if (c) ok++;
        else {
            bad++;
            System.out.println("FAIL: " + w);
        }
    }

    static AiObservation obs(AiTask t) {
        return new AiObservation(t, 0, new Object(), 1000, 2000, 1f, 1, "ru.game", new String[0], false);
    }

    static String flasksJson(String[] st, int cap) {
        StringBuilder sb = new StringBuilder("{\"kind\":\"reading\",\"reading\":{\"cap\":" + cap + ",\"flasks\":[");
        for (int i = 0; i < st.length; i++) {
            sb.append(i > 0 ? "," : "").append("{\"x\":").append(0.1 + 0.1 * i).append(",\"y\":0.5,\"c\":\"").append(st[i]).append("\"}");
        }
        return sb.append("]}}").toString();
    }

    public static void main(String[] a) {
        check(AiTask.byId("sort") == AiTask.SORT && AiTask.byId("adv") == AiTask.ADV, "task ids");
        // колбы: известное поле
        String[] st = SortCore.randomPuzzle(5, 2, 4, 7);
        AiDecision d = GamePlans.fromServer(Json.parse(flasksJson(st, 4)), obs(AiTask.SORT), 3);
        check(d.status == AiDecision.ACT, "sort ACT " + d.status + " " + d.message);
        int swipes = 0;
        for (AiAction x : d.actions) if (x.type == AiAction.SWIPE) swipes++;
        check(swipes >= 1 && swipes <= 3, "sort swipes " + swipes);
        AiAction f = d.actions.get(0);
        check(f.x > 0 && f.x < 1000 && f.y == 1000f, "sort coords " + f.x + "," + f.y);
        // первый ход легален
        List<int[]> legal = SortCore.legalMoves(st, 4);
        boolean found = false;
        for (int[] m : legal) {
            String note = "колба " + (m[0] + 1) + " → колба " + (m[1] + 1);
            if (note.equals(f.note)) found = true;
        }
        check(found, "sort first move legal: " + f.note);
        // уже решено
        d = GamePlans.fromServer(Json.parse(flasksJson(new String[] {"aaaa", "bbbb", ""}, 4)), obs(AiTask.SORT), 3);
        check(d.status == AiDecision.DONE, "sort solved → DONE");
        // скрытые клетки
        d = GamePlans.fromServer(Json.parse(flasksJson(new String[] {"a?ab", "bba?", "", ""}, 4)), obs(AiTask.SORT), 3);
        check(d.status == AiDecision.ACT || d.status == AiDecision.NEED_USER || d.status == AiDecision.DONE, "sort reveal handled " + d.status);
        // мусор
        d = GamePlans.fromServer(Json.parse(flasksJson(new String[] {"aaaaaa", "b", ""}, 4)), obs(AiTask.SORT), 3);
        check(d.status == AiDecision.ERROR, "sort overfull → ERROR");
        d = GamePlans.fromServer(Json.parse("{\"kind\":\"reading\",\"reading\":{\"flasks\":[]}}"), obs(AiTask.SORT), 3);
        check(d.status == AiDecision.NEED_USER, "sort none → NEED_USER");

        // приключения
        final int[][] got = new int[1][];
        final boolean[] gotBoss = {false};
        final Map<Integer, AdvCore.Own> owned = new HashMap<Integer, AdvCore.Own>();
        for (int id = 1; id <= 8; id++) owned.put(id, new AdvCore.Own(2, false));
        AdvLink.source = new AdvLink.Source() {
            public Map<Integer, AdvCore.Own> owned() { return owned; }
            public void apply(int[] f, boolean b) { got[0] = f; gotBoss[0] = b; }
        };
        String adv = "{\"kind\":\"reading\",\"reading\":{\"enemies\":[\"fighter\",\"shooter\",\"scout\",\"fighter\",\"fighter\",\"shooter\",\"scout\",\"\",\"fighter\"],\"boss\":false}}";
        d = GamePlans.fromServer(Json.parse(adv), obs(AiTask.ADV), 3);
        check(d.status == AiDecision.DONE && d.message.startsWith("Отряд:"), "adv squad message: " + d.message);
        check(got[0] != null && got[0][0] == 0 && got[0][1] == 1 && got[0][2] == 2 && got[0][7] == -1 && !gotBoss[0], "adv formation applied");
        owned.clear();
        d = GamePlans.fromServer(Json.parse(adv), obs(AiTask.ADV), 3);
        check(d.status == AiDecision.DONE && d.message.contains("муравьёв"), "adv no ants: " + d.message);
        d = GamePlans.fromServer(Json.parse("{\"kind\":\"reading\",\"reading\":{\"enemies\":[\"\",\"\",\"\",\"\",\"\",\"\",\"\",\"\",\"\"]}}"), obs(AiTask.ADV), 3);
        check(d.status == AiDecision.NEED_USER, "adv empty → NEED_USER");
        AdvLink.source = null;
        d = GamePlans.fromServer(Json.parse(adv), obs(AiTask.ADV), 3);
        check(d.status == AiDecision.ERROR, "adv no source → ERROR");
        System.out.println("ai new tasks ok=" + ok + " bad=" + bad);
        if (bad > 0) System.exit(1);
    }
}
