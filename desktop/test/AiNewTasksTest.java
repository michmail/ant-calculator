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

        // Цветочная доска: распознанная раскладка и количества цветков.
        String flowerBoard = "rrrr...............................";
        AiDecision flower = GamePlans.fromServer(Json.parse("{\"kind\":\"reading\",\"reading\":{\"unit\":\"shooter\",\"board\":\""
            + flowerBoard + "\"}}"), obs(AiTask.FLOWER), 3);
        check(flower.status == AiDecision.DONE && flower.message.contains("Атака солдата-стрелка +20%")
            && flower.message.contains("Расстановка 5×7"), "flower board reading: " + flower.message);
        flower = GamePlans.fromServer(Json.parse("{\"kind\":\"reading\",\"reading\":{\"unit\":\"shooter\",\"counts\":{\"red\":4}}}"),
            obs(AiTask.FLOWER), 3);
        check(flower.status == AiDecision.DONE && flower.message.contains("Атака солдата-стрелка +20%"),
            "flower counts reading: " + flower.message);
        flower = GamePlans.fromServer(Json.parse("{\"kind\":\"reading\",\"reading\":{\"unit\":\"shooter\",\"board\":\"bad\"}}"),
            obs(AiTask.FLOWER), 3);
        check(flower.status == AiDecision.ERROR, "flower invalid board rejected");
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
        // гекс: пустое поле, три группы
        {
            StringBuilder rows = new StringBuilder("[");
            for (int ri = 0; ri < 7; ri++) {
                int len = 7 - Math.abs(ri - 3);
                rows.append(ri > 0 ? "," : "").append("[");
                for (int k = 0; k < len; k++) {
                    int rr = ri - 3, q = Math.max(-3, -3 - rr) + k, dist = Math.max(Math.abs(q), Math.max(Math.abs(rr), Math.abs(-q - rr)));
                    String t = dist == 3 ? "h" : "o";
                    rows.append(k > 0 ? "," : "").append("{\"x\":").append(0.1 + 0.1 * k).append(",\"y\":").append(0.1 + 0.08 * ri).append(",\"t\":\"").append(t).append("\",\"s\":\"\"}");
                }
                rows.append("]");
            }
            rows.append("]");
            String hx = "{\"kind\":\"reading\",\"reading\":{\"rows\":" + rows + ",\"tray\":[{\"x\":0.2,\"y\":0.9,\"g\":\"abc\"},{\"x\":0.5,\"y\":0.9,\"g\":\"dd\"},{\"x\":0.8,\"y\":0.9,\"g\":\"e\"}]}}";
            d = GamePlans.fromServer(Json.parse(hx), obs(AiTask.HEX), 3);
            check(d.status == AiDecision.ACT, "hex ACT " + d.status + " " + d.message);
            int sw = 0;
            for (AiAction x : d.actions) if (x.type == AiAction.SWIPE) sw++;
            check(sw >= 1 && sw <= 3, "hex swipes " + sw);
            check(d.actions.get(0).y == 1800f, "hex from tray y=" + d.actions.get(0).y);
            d = GamePlans.fromServer(Json.parse("{\"kind\":\"reading\",\"reading\":{\"rows\":[],\"tray\":[]}}"), obs(AiTask.HEX), 3);
            check(d.status == AiDecision.NEED_USER, "hex no field → NEED_USER");
            d = GamePlans.fromServer(Json.parse(hx.replace("\"tray\":[{\"x\":0.2,\"y\":0.9,\"g\":\"abc\"},{\"x\":0.5,\"y\":0.9,\"g\":\"dd\"},{\"x\":0.8,\"y\":0.9,\"g\":\"e\"}]", "\"tray\":[]")), obs(AiTask.HEX), 3);
            check(d.status == AiDecision.NEED_USER, "hex no tray → NEED_USER");
        }
        // янтарь и наследия
        final int[] am = {-1, -1};
        AppLink.amber = new AppLink.Amber() {
            public String apply(int t, int p) { am[0] = t; am[1] = p; return "ok " + t + "/" + p; }
        };
        d = GamePlans.fromServer(Json.parse("{\"kind\":\"reading\",\"reading\":{\"type\":2,\"progress\":55}}"), obs(AiTask.AMBER), 3);
        check(d.status == AiDecision.DONE && d.message.equals("ok 2/55") && am[0] == 2 && am[1] == 55, "amber " + d.message);
        d = GamePlans.fromServer(Json.parse("{\"kind\":\"reading\",\"reading\":{\"type\":7,\"progress\":55}}"), obs(AiTask.AMBER), 3);
        check(d.status == AiDecision.NEED_USER, "amber bad type");
        final List<String> got2 = new ArrayList<String>();
        AppLink.legacy = new AppLink.Legacy() {
            public String apply(List<String> n) { got2.addAll(n); return "ok " + n.size(); }
        };
        d = GamePlans.fromServer(Json.parse("{\"kind\":\"reading\",\"reading\":{\"names\":[\"А\",\" Б \",\"\"]}}"), obs(AiTask.LEGACY), 3);
        check(d.status == AiDecision.DONE && got2.size() == 2 && got2.get(1).equals("Б"), "legacy names " + got2);
        d = GamePlans.fromServer(Json.parse("{\"kind\":\"reading\",\"reading\":{\"names\":[]}}"), obs(AiTask.LEGACY), 3);
        check(d.status == AiDecision.NEED_USER, "legacy empty");
        check(AiTask.byId("hex") == AiTask.HEX && AiTask.byId("amber") == AiTask.AMBER && AiTask.byId("legacy") == AiTask.LEGACY, "new task ids");
        // Тетрамино: планировщик должен вернуть легальный первый ход после поиска по последовательности.
        {
            int[] board = new int[81];
            int[][][] pieces = new int[][][] {
                {{0,0},{0,1},{0,2}},
                {{0,0},{1,0},{1,1}},
                {{0,0},{0,1},{1,0},{1,1}}
            };
            TetraPlanner.Move move = TetraPlanner.best(board, pieces, false);
            check(move != null && move.slot >= 0 && move.slot < 3, "tetra sequence returns a move");
            if (move != null) {
                check(TetraCore.canPlace(board, move.shape, move.r, move.c), "tetra sequence first move is legal");
            }
            int[] blocked = new int[81];
            java.util.Arrays.fill(blocked, 1);
            check(TetraPlanner.best(blocked, pieces, false) == null, "tetra blocked board has no move");
        }
        // Локальное распознавание сетки: синтетическое поле 9×9 без сети и внешних моделей.
        {
            int w=480,h=480;
            int[] pixels=new int[w*h];
            java.util.Arrays.fill(pixels,0xFFB8B8B8);
            int left=60,top=60,cell=40;
            for(int y=top;y<=top+9*cell;y++) for(int x=left;x<=left+9*cell;x++) {
                if((x-left)%cell<2 || (y-top)%cell<2) pixels[y*w+x]=0xFF202020;
            }
            GridDetector.Result grid=GridDetector.detect(pixels,w,h,9,9);
            check(grid!=null,"local grid detector finds 9x9");
            if(grid!=null) {
                check(Math.abs(grid.left-left)<=4 && Math.abs(grid.top-top)<=4,"local grid detector origin");
                check(Math.abs(grid.cell-cell)<=3,"local grid detector cell size");
            }
            int[] flowerPixels=new int[w*h];
            java.util.Arrays.fill(flowerPixels,0xFFB8B8B8);
            int fx=60,fy=60;
            for(int y=fy;y<=fy+5*cell;y++)for(int x=fx;x<=fx+7*cell;x++)
                if((x-fx)%cell<2||(y-fy)%cell<2)flowerPixels[y*w+x]=0xFF202020;
            GridDetector.Result rectangular=GridDetector.detect(flowerPixels,w,h,5,7);
            check(rectangular!=null,"local grid detector finds flower 5x7 board");
            if(rectangular!=null)check(Math.abs(rectangular.left-fx)<=4&&Math.abs(rectangular.top-fy)<=4,"local flower grid origin");
        }
        // Контрольные параметры всех экранов взяты из профилей публичного сайта.
        {
            check(SiteGameProfiles.Tetra.ROWS == 9 && SiteGameProfiles.Tetra.SLOTS == 3
                && SiteGameProfiles.Tetra.SHAPE_COUNT == 61, "site tetra profile");
            check(SiteGameProfiles.Trap.ROWS == 5 && SiteGameProfiles.Trap.MAX_MOVES == 16
                && SiteGameProfiles.Trap.TOTAL_LINES == 12 && SiteGameProfiles.Trap.SCHEMES == 8, "site trap profile");
            check(SiteGameProfiles.Flower.ROWS == 5 && SiteGameProfiles.Flower.COLS == 7
                && SiteGameProfiles.Flower.RGB.length == 5, "site flower profile");
            check(SiteGameProfiles.Sort.MIN_FLASKS == 3 && SiteGameProfiles.Sort.MAX_FLASKS == 18
                && SiteGameProfiles.Sort.RGB.length == 14, "site sort profile");
            check(SiteGameProfiles.Hex.ROWS == 7 && SiteGameProfiles.Hex.CELLS == 37
                && SiteGameProfiles.Hex.TRAY_SLOTS == 3, "site hex profile");
            check(SiteGameProfiles.Adventures.ENEMIES == 9 && SiteGameProfiles.Adventures.SQUAD == 5,
                "site adventures profile");
            check(SiteGameProfiles.Calculator.LAST_TIER == 13 && SiteGameProfiles.Legacy.LEGACY_COUNT == 184,
                "site calculator and legacy profiles");
        }
        // Каталог фигур с сайта: 61 шаблон, каждая фигура не больше пяти клеток.
        {
            check(SiteTetraShapes.ALL.length == 61, "site Tetramino catalog has 61 pieces");
            boolean valid = true;
            for (int[][] shape : SiteTetraShapes.ALL) {
                if (shape == null || shape.length < 1 || shape.length > 5
                    || TetraCore.height(shape) > 5 || TetraCore.width(shape) > 5) valid = false;
            }
            check(valid, "site Tetramino shapes fit 5x5 tray");
            boolean[][] centered = new boolean[5][5];
            centered[1][1]=true; centered[1][2]=true; centered[1][3]=true; centered[2][2]=true;
            SiteTetraShapes.Match match = SiteTetraShapes.match(centered);
            check(match != null && match.mismatches == 0 && match.shape.length == 4,
                "site Tetramino centered preview matching");
        }
        // Локальная цветовая сегментация клеток без OCR и сети.
        {
            int[][] colors={{240,20,20},{235,25,18},{20,30,235},{25,35,230},{20,220,30},{25,215,35}};
            CellClassifier.Colors clustered=CellClassifier.cluster(colors,3);
            check(clustered!=null && clustered.labels.length==6,"cell color clustering returns labels");
            if(clustered!=null) {
                check(clustered.labels[0]==clustered.labels[1],"red cells share a cluster");
                check(clustered.labels[2]==clustered.labels[3],"blue cells share a cluster");
                check(clustered.labels[4]==clustered.labels[5],"green cells share a cluster");
            }
        }
        System.out.println("ai new tasks ok=" + ok + " bad=" + bad);
        if (bad > 0) System.exit(1);
    }
}
