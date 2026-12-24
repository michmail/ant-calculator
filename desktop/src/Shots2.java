public class Shots2 {
    public static void main(String[] a) throws Exception {
        Harness h = new Harness(360, 720, false, true);
        h.tapLabel("Мудрость муравьёв: тетрамино");
        h.save("40_tetra_init");
        // отметим несколько клеток через поле
        var t = h.shell.tetraScreen();
        h.frame(true);
        float cs = (t.boardSide - 8) / 9f;
        int[][] marks = {{4,4},{4,5},{5,4},{0,0},{8,8},{3,3},{3,4},{3,5},{6,0},{6,1},{6,2},{7,0},{7,1},{7,2},{8,0},{8,1}};
        for (int[] m : marks) h.tap(t.boardX + 4 + m[1] * cs + cs / 2, t.boardY + 4 + m[0] * cs + cs / 2);
        h.save("41_tetra_marks");
        h.tapLabel("slot1");
        h.save("42_pieces");
        h.tapLabel("piece:T-up"); h.tapLabel("piece:L-0"); h.tapLabel("piece:I-h");
        h.save("43_pieces_sel");
        h.tapLabel("Разместить и запустить AI");
        h.save("44_started");
        h.advance(2600);
        h.save("45_running");
        h.advance(15000);
        h.save("46_done");
        h.tapLabel("Настройки");
        h.save("47_settings");
        h.tapLabel("Закрыть");
        h.tapLabel("Повтор");
        h.save("48_repeat");
        // оверлей: компактная панель
        Harness o = new Harness(300, 400, true, true);
        o.tapLabel("Калькулятор постройки войск");
        o.save("50_ovl_calc");
        o.tapLabel("field:buildTime");
        o.save("51_ovl_keypad");
        o.tapLabel("ok");
        o.shell.open(2);
        o.save("52_ovl_tetra");
        // горизонтальная панель
        Harness l = new Harness(560, 300, true, true);
        l.shell.open(2);
        l.frame(false);
        l.save("53_ovl_land_tetra");
        l.shell.open(1);
        l.save("54_ovl_land_calc");
        // светлая тема
        Harness w = new Harness(360, 720, false, false);
        w.tapLabel("Калькулятор постройки войск");
        w.save("55_light_calc");
    }
}
