import ru.antlegion.helper.ui.*;

/** Новые экраны: тетрамино (61 фигура, рисование), ловушка, цветочная доска, захват экрана. */
public class Shots4 {
    static void drag(Harness h, float x1, float y1, float x2, float y2) { h.drag(x1, y1, x2, y2); }

    public static void main(String[] a) throws Exception {
        Harness h = new Harness(360, 720, false, true);
        h.save("60_home");
        h.ui.scrollTo("home", 900); h.frame(false); h.save("61_home_bottom");
        h.ui.scrollTo("home", 0);
        h.tapLabel("Мудрость муравьев: тетрамино");
        h.frame(true);
        var t = h.shell.tetraScreen();
        h.save("62_tetra_init");
        // красим ряд пальцем и стираем одну клетку
        float cs = (t.boardSide - 10) / 9f;
        float y0 = t.boardY + 5 + 8 * cs + cs / 2, x0 = t.boardX + 5 + cs / 2;
        drag(h, x0, y0, x0 + 7 * cs, y0);
        float y1 = t.boardY + 5 + 6 * cs + cs / 2;
        drag(h, x0, y1, x0 + 6 * cs, y1);
        drag(h, x0 + 2 * cs, y1, x0 + 2 * cs, y1 + 2 * cs);
        int filled = 0; for (int v : h.core.tetra.board) if (v != 0) filled++;
        System.out.println("tetra filled=" + filled + " (ожидается 7+7+... )");
        h.save("63_tetra_painted");
        h.tapLabel("Рисование");
        h.frame(true);
        float[] s0 = t.slotRect[0], s1 = t.slotRect[1];
        float pad = Math.max(5f, s0[2] * 0.08f), dcs = (s0[2] - 2 * pad) / 5f;
        drag(h, s0[0] + pad + dcs * 0.5f, s0[1] + pad + dcs * 0.5f, s0[0] + pad + dcs * 3.5f, s0[1] + pad + dcs * 0.5f);
        drag(h, s1[0] + pad + dcs * 2.5f, s1[1] + pad + dcs * 0.5f, s1[0] + pad + dcs * 2.5f, s1[1] + pad + dcs * 4.5f);
        System.out.println("deck0=" + (h.core.tetra.deck[0] == null ? 0 : h.core.tetra.deck[0].length) + " deck1=" + (h.core.tetra.deck[1] == null ? 0 : h.core.tetra.deck[1].length) + " (макс 5)");
        h.save("64_tetra_draw");
        h.tapLabel("Выбор фигур");
        h.frame(true);
        float[] s2 = t.slotRect[2];
        h.tap(s2[0] + s2[2] / 2, s2[1] + s2[3] / 2);
        h.save("65_tetra_pick");
        h.tapLabel("shape5"); h.tapLabel("shape20"); h.tapLabel("shape40");
        h.save("66_tetra_pick_sel");
        h.tapLabel("Разместить 3/3");
        h.save("67_tetra_deck");
        h.tapLabel("Расставить");
        h.advance(900);
        h.save("68_tetra_run");
        h.advance(6000);
        System.out.println("tetra moves=" + h.core.tetra.moves + "/" + h.core.tetra.totalMoves + " score=" + h.core.tetra.score + " running=" + h.core.tetra.running);
        h.save("69_tetra_done");
        h.tapLabel("Повтор");
        h.tapLabel("icon8".equals("x") ? "x" : "Настройки");
        h.save("70_tetra_settings");
        h.tapLabel("Закрыть");

        // ловушка
        Harness t2 = new Harness(360, 720, false, true);
        t2.tapLabel("Муравьи в ловушке");
        t2.frame(true);
        var ts = t2.shell.trapScreen();
        t2.save("71_trap_init");
        float tcs = (ts.boardSide - 24 - 24) / 5f;
        int[][] clicks = {{0,0},{0,1},{0,2},{1,1},{2,2},{3,3},{4,4},{1,3},{3,1}};
        for (int[] c : clicks) t2.tap(ts.boardX + 12 + c[1] * (tcs + 6) + tcs / 2, ts.boardY + 12 + c[0] * (tcs + 6) + tcs / 2);
        System.out.println("trap moves=" + t2.core.trap.g.moves + " opened=" + t2.core.trap.g.openedCells);
        t2.save("72_trap_play");
        t2.tapLabel("Создать");
        t2.save("73_trap_confirm");
        t2.tapLabel("Сменить");
        t2.save("74_trap_create");
        t2.tapLabel("Инструкция");
        t2.save("75_trap_instr");
        t2.tapLabel("Закрыть");
        t2.ui.scrollTo("trap", 600); t2.frame(false);
        t2.save("76_trap_scrolled");

        // цветочная доска
        Harness f = new Harness(360, 720, false, true);
        f.shell.open(5);
        f.frame(true);
        f.save("77_flower_init");
        f.ui.scrollTo("flower", 560); f.frame(false); f.save("77b_flower_settings");
        f.tapLabel("plus0"); f.tapLabel("plus0"); f.tapLabel("plus0"); f.tapLabel("plus0");
        f.tapLabel("plus1"); f.tapLabel("plus1"); f.tapLabel("plus1");
        f.tapLabel("plus2"); f.tapLabel("plus2"); f.tapLabel("plus3"); f.tapLabel("plus3"); f.tapLabel("plus3");
        f.tapLabel("plus4"); f.tapLabel("plus4");
        f.tapLabel("Найти");
        f.ui.scrollTo("flower", 0); f.frame(false);
        f.save("78_flower_found");
        System.out.println("flower placed=" + f.core.flower.f.placed() + " combos=" + f.core.flower.f.used.size() + " power=" + f.core.flower.f.totalPower());
        f.ui.scrollTo("flower", 520); f.frame(false); f.save("79_flower_scroll");
        f.ui.scrollTo("flower", 5000); f.frame(false);
        f.tapLabel("Лучшая");
        f.ui.scrollTo("flower", 0); f.frame(false);
        f.save("80_flower_best");
        f.tapLabel("Оптимальные"); f.save("81_flower_presets"); f.tapLabel("icon6");
        f.ui.scrollTo("flower", 5000); f.frame(false);
        f.tapLabel("Все комб."); f.save("82_flower_all"); f.tapLabel("icon6");
        f.ui.scrollTo("flower", 0); f.frame(false);
        f.tapLabel("Экспорт / Импорт"); f.save("83_flower_export");
        f.tapLabel("Копировать");
        System.out.println("clip=" + f.clip);
        f.tapLabel("Импорт");
        f.tapLabel("Вставить из буфера и импортировать");
        System.out.println("import note: board=" + f.core.flower.f.exportJson() + " toasts=" + f.toasts);
        f.save("84_flower_import");
        f.tapLabel("icon6");
        f.tapLabel("Инструкция"); f.save("85_flower_instr");

        // оверлей
        Harness o = new Harness(300, 400, true, true);
        o.shell.open(2); o.frame(true); o.save("86_ovl_tetra");
        o.shell.open(4); o.save("87_ovl_trap");
        o.shell.open(5); o.save("88_ovl_flower");
        Harness l = new Harness(560, 300, true, true);
        l.shell.open(2); l.frame(true); l.save("89_land_tetra");
        l.shell.open(4); l.frame(true); l.save("90_land_trap");
        l.shell.open(5); l.frame(true); l.save("91_land_flower");
        Harness w = new Harness(360, 720, false, false);
        w.shell.open(2); w.frame(true); w.save("92_light_tetra");
        w.shell.open(5); w.frame(true); w.save("93_light_flower");
        w.shell.open(4); w.frame(true); w.save("94_light_trap");
    }
}
