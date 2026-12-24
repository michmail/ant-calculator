public class Shots {
    static void scrollTo(Harness h, String id, float off) { h.ui.scrollTo(id, off); h.frame(false); }

    public static void main(String[] a) throws Exception {
        Harness h = new Harness(360, 720, false, true);
        h.tapLabel("Калькулятор постройки войск");
        h.save("10_calc_top");
        scrollTo(h, "calc", 560); h.save("11_calc_mid");
        scrollTo(h, "calc", 1100); h.save("12_calc_res");
        scrollTo(h, "calc", 1700); h.save("13_calc_eff");
        scrollTo(h, "calc", 2500); h.save("14_calc_faq");
        scrollTo(h, "calc", 0);
        // ввод числа
        h.tapLabel("field:buildTime");
        h.typeNumber("45.5");
        h.save("15_calc_keypad");
        h.tapLabel("ok");
        // режим по бафу и тир 7
        h.tapLabel("По бафу");
        h.tapLabel("Т7");
        h.save("16_calc_buff");
        // окна
        h.tapLabel("Инструкция"); h.save("20_instr"); h.tapLabel("Понятно");
        h.tapLabel("Потери для бафа"); h.save("21_loss"); h.tapLabel("Закрыть");
        h.tapLabel("Восстановление войск"); h.save("22_rec_empty");
        h.tapLabel("Добавить войска"); h.save("23_troop");
        h.tapLabel("Т7"); h.tapLabel("field:troopCount"); h.typeNumber("25000"); h.save("24_troop_kp");
        h.tapLabel("ok"); h.tapLabel("Добавить");
        h.tapLabel("Добавить войска"); h.tapLabel("Т10"); h.tapLabel("Добавить");
        h.save("25_rec_list");
        scrollTo(h, "modal:Восстановление войск", 400); h.save("26_rec_result");
        h.tapLabel("Закрыть");
        h.tapLabel("Компоненты скорпиона"); h.save("27_sc_top");
        h.tapLabel("Т5".equals("x") ? "x" : "К5"); // целевой/текущий — первая найденная
        h.save("28_sc_pick");
        h.tapLabel("+100 зелёных");
        scrollTo(h, "modal:Компоненты скорпиона", 300); h.save("29_sc_mid");
        h.tapLabel("Рассчитать");
        scrollTo(h, "modal:Компоненты скорпиона", 800); h.save("30_sc_res");
    }
}
