package ru.antlegion.helper.ui;

import ru.antlegion.helper.core.FlowerCore;

/** «Цветочная доска»: доска и счётчики цветков (FlowerCore) с сохранением между запусками. */
public final class FlowerModel {
    public final FlowerCore f = new FlowerCore();
    private String saved = "";

    private String signature() {
        StringBuilder sb = new StringBuilder(f.exportJson()).append('|');
        for (int c : f.counts) sb.append(c).append(',');
        return sb.append('|').append(f.mode).toString();
    }

    void load(AppCore.Store s) {
        f.importJson(s.get("flower.board", ""));
        String[] cs = s.get("flower.counts", "").split(",");
        for (int i = 0; i < 5 && i < cs.length; i++) f.counts[i] = AppCore.clamp(AppCore.parse(cs[i], 0), 0, 99);
        if ("power".equals(s.get("flower.mode", "combos"))) f.mode = "power";
        saved = signature();
    }

    void saveIfChanged(AppCore.Store s) {
        String sig = signature();
        if (sig.equals(saved)) return;
        saved = sig;
        s.put("flower.board", f.exportJson());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 5; i++) sb.append(i > 0 ? "," : "").append(f.counts[i]);
        s.put("flower.counts", sb.toString());
        s.put("flower.mode", f.mode);
    }
}
