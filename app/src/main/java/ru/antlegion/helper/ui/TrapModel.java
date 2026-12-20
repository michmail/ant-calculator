package ru.antlegion.helper.ui;

import java.util.Random;

import ru.antlegion.helper.core.TrapCore;

/** «Муравьи в ловушке»: партия (TrapCore) и её сохранение — как localStorage на сайте. */
public final class TrapModel {
    public final TrapCore g;
    private String saved = "";

    public TrapModel() {
        final Random r = new Random();
        g = new TrapCore(new TrapCore.Rnd() {
            @Override
            public double next() {
                return r.nextDouble();
            }
        });
        g.start(TrapCore.AVOID);
    }

    void load(AppCore.Store s) {
        String mode = s.get("trap.mode", TrapCore.AVOID);
        g.start(mode);
        String st = s.get("trap.state", "");
        if (st.length() > 0 && !g.decode(st)) g.start(mode);
        saved = signature();
    }

    private String signature() {
        return g.mode + "#" + g.encode();
    }

    void saveIfChanged(AppCore.Store s) {
        String sig = signature();
        if (!sig.equals(saved)) {
            saved = sig;
            s.put("trap.mode", g.mode);
            s.put("trap.state", g.encode());
        }
    }
}
