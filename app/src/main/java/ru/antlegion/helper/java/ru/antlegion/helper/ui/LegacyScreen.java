package ru.antlegion.helper.ui;

import java.util.ArrayList;
import java.util.List;

import ru.antlegion.helper.core.LegacyData;

/** Экран «Наследия Ant Legion»: каталог наследий и муравьёв, фильтры, «Мои наследия», советник, подбор янтаря. */
public final class LegacyScreen {
    private static final int M_NONE = 0, M_INSTR = 1, M_MINE = 2, M_ADVICE = 3, M_AMBER = 4;

    private final AppCore core;
    private int modal = M_NONE;
    private boolean more;
    private java.util.HashSet<Integer> tmp = new java.util.HashSet<Integer>();
    private int tmpTroop;
    private int ambSel = -1;
    private double[] ambEst;
    private int ambEstFor = -2;

    LegacyScreen(AppCore core) {
        this.core = core;
    }

    boolean modalOpen() {
        return modal != M_NONE;
    }

    void closeModal() {
        modal = M_NONE;
    }

    private static final String[] INSTRUCTION = {
        "# Как пользоваться",
        "1. В каталоге фильтруйте наследия по типу войск и редкости. «Ещё фильтры» добавляют вид (боевое / мирное), размер армии, эксклюзивность, бонус к размеру армии и «только ещё не полученные».",
        "2. Переключатель «Муравьи» показывает всех муравьёв и их эксклюзивные наследия.",
        "3. «Мои наследия»: выберите основной тип войск и отметьте полученные. «Все снять» очищает отметки, «Сохранить» запоминает их на телефоне. Отметить наследие можно и прямо в карточке.",
        "4. «Советник» подскажет, какие из недостающих наследий ценнее всего для вашего типа войск.",
        "5. «Подбор янтаря» покажет, какой янтарь открывать ради нужного наследия и сколько попыток это в среднем займёт.",
    };

    void frame(Ui ui) {
        float top = ui.y, areaH = ui.availH() - ui.y;
        ui.enabled = modal == M_NONE;
        ui.scrollBegin("legacy", areaH);
        body(ui, core.legacy, top, areaH);
        ui.scrollEnd();
        ui.enabled = true;
        switch (modal) {
            case M_INSTR: {
                ui.modalBegin("Инструкция", 0);
                ui.doc(INSTRUCTION);
                ui.space(6);
                boolean ok = ui.button("Понятно", Ui.PRIMARY);
                if (ui.modalEnd() || ok) modal = M_NONE;
                break;
            }
            case M_MINE: mineModal(ui, core.legacy); break;
            case M_ADVICE: adviceModal(ui, core.legacy); break;
            case M_AMBER: amberModal(ui, core.legacy); break;
            default: break;
        }
    }

    private void body(Ui ui, LegacyModel m, float vTop, float vH) {
        if (LegacyData.DEMO) {
            Widgets.notice(ui, "Демонстрационные данные", "Каталог работает полностью, но в нём пока примерные записи. Настоящие наследия и муравьёв вписывают в данные приложения.");
        }
        ui.row(1f, 1.2f);
        ui.cell(0);
        if (ui.btn(ui.x, ui.y, ui.w, 38, "Инструкция", 0, Ui.SECONDARY, true, false, Ui.T_SMALL)) modal = M_INSTR;
        ui.cell(1);
        if (ui.btn(ui.x, ui.y, ui.w, 38, "Мои наследия · " + m.ownedCount(), 0, Ui.PRIMARY, true, false, Ui.T_SMALL)) openMine(m);
        ui.y += 38;
        ui.rowEnd();
        ui.y += ui.gap;
        ui.row(1f, 1f);
        ui.cell(0);
        if (ui.btn(ui.x, ui.y, ui.w, 38, "Советник", 0, Ui.SECONDARY, true, false, Ui.T_SMALL)) modal = M_ADVICE;
        ui.cell(1);
        if (ui.btn(ui.x, ui.y, ui.w, 38, "Подбор янтаря", 0, Ui.SECONDARY, true, false, Ui.T_SMALL)) {
            ambSel = -1;
            modal = M_AMBER;
        }
        ui.y += 38;
        ui.rowEnd();
        ui.y += ui.gap;

        ui.cardBegin();
        ui.heading("Каталог");
        int v = ui.segmented(new String[] {"Наследия", "Муравьи"}, m.antsView ? 1 : 0);
        m.antsView = v == 1;
        if (!m.antsView) filters(ui, m);
        ui.cardEnd();

        if (!m.antsView) {
            List<LegacyData.Legacy> list = m.list();
            ui.label("Найдено: " + list.size() + " из " + LegacyData.LEGACIES.length + " · Получено: " + m.ownedCount(), Ui.T_SMALL, true, Theme.MUTED);
            if (list.isEmpty()) ui.hint("Ничего не найдено — измените фильтры.");
            for (LegacyData.Legacy l : list) legacyCard(ui, m, l, vTop, vH);
        } else {
            ui.label("Муравьёв: " + LegacyData.ANTS.length, Ui.T_SMALL, true, Theme.MUTED);
            for (LegacyData.Ant a : LegacyData.ANTS) antCard(ui, a, vTop, vH);
        }
        ui.space(12);
    }

    private void filters(Ui ui, LegacyModel m) {
        ui.label("Тип войск", Ui.T_SMALL, true, Theme.MUTED);
        String[] tr = new String[LegacyData.TROOPS.length + 1];
        tr[0] = "Все";
        for (int i = 0; i < LegacyData.TROOPS.length; i++) tr[i + 1] = LegacyData.TROOPS[i];
        m.troop = Widgets.chips(ui, tr, m.troop + 1) - 1;
        ui.label("Редкость", Ui.T_SMALL, true, Theme.MUTED);
        String[] rr = new String[LegacyData.RARITIES.length + 1];
        rr[0] = "Все";
        for (int i = 0; i < LegacyData.RARITIES.length; i++) rr[i + 1] = LegacyData.RARITIES[i];
        m.rar = Widgets.chips(ui, rr, m.rar + 1) - 1;
        if (ui.btn(ui.x, ui.y, ui.w, 38, more ? "Меньше фильтров" : "Ещё фильтры", 0, Ui.GHOST, true, false, Ui.T_BODY)) more = !more;
        ui.y += 38 + ui.gap;
        if (more) {
            ui.label("Вид", Ui.T_SMALL, true, Theme.MUTED);
            int k = m.kind.length() == 0 ? 0 : "combat".equals(m.kind) ? 1 : 2;
            k = ui.segmented(new String[] {"Все", "Боевое", "Мирное"}, k);
            m.kind = k == 0 ? "" : k == 1 ? "combat" : "peace";
            ui.label("Размер армии", Ui.T_SMALL, true, Theme.MUTED);
            String[] ar = new String[LegacyData.ARMIES.length + 1];
            ar[0] = "Любой";
            int sel = 0;
            for (int i = 0; i < LegacyData.ARMIES.length; i++) {
                ar[i + 1] = LegacyData.ARMIES[i];
                if (LegacyData.ARMIES[i].equals(m.army)) sel = i + 1;
            }
            sel = Widgets.chips(ui, ar, sel);
            m.army = sel == 0 ? "" : LegacyData.ARMIES[sel - 1];
            m.excl = ui.toggle("Только эксклюзивные", m.excl);
            m.size = ui.toggle("С бонусом к размеру армии", m.size);
            m.missing = ui.toggle("Только ещё не полученные", m.missing);
        }
        if (ui.button("Сбросить фильтры", Ui.GHOST)) m.resetFilters();
    }

    // ------------------------------------------------------------------ карточки

    private static String[] tagsOf(LegacyData.Legacy l, LegacyData.Ant ant) {
        ArrayList<String> t = new ArrayList<String>();
        t.add(LegacyData.RARITIES[l.rarity]);
        t.add(l.troop);
        t.add(l.peace() ? "Мирное" : "Боевое");
        if (l.army != null && l.army.length() > 0) t.add("Армия: " + l.army);
        if (l.exclusive) t.add("Эксклюзив" + (ant != null ? ": " + ant.name : ""));
        if (l.size) t.add("+ размер армии");
        return t.toArray(new String[0]);
    }

    private void legacyCard(Ui ui, LegacyModel m, LegacyData.Legacy l, float vTop, float vH) {
        LegacyData.Ant ant = l.ant > 0 ? LegacyData.ant(l.ant) : null;
        String[] tags = tagsOf(l, ant);
        float pad = 12f, tw = ui.w - 2 * pad;
        boolean own = m.own.contains(l.id);
        float nameW = tw - 96f;
        float nameH = Math.max(30f, ui.textHeight(l.name, nameW, Ui.T_BODY, true));
        float pillH = Widgets.pillsH(ui, tags, tw);
        float effH = l.effect != null && l.effect.length() > 0 ? ui.textHeight(l.effect, tw, Ui.T_SMALL + 0.5f, false) + 4 : 0;
        float h = pad + nameH + 4 + pillH + effH + pad - 6;
        if (ui.y + h < vTop - 4 || ui.y > vTop + vH + 4) {
            ui.y += h + 8;
            return;
        }
        float x0 = ui.x, y0 = ui.y;
        ui.fillRRect(x0, y0, ui.w, h, 14, own ? Theme.mix(Theme.PANEL, Theme.LEAF, 0.15f) : Theme.PANEL);
        ui.fillRRect(x0, y0 + 10, 4, h - 20, 2, Widgets.Q_COL[l.rarity]);
        ui.strokeRRect(x0 + 0.5f, y0 + 0.5f, ui.w - 1, h - 1, 14, 1f, own ? Theme.LEAF : Theme.LINE);
        float ly = y0 + pad;
        for (String ln : ui.wrap(l.name, nameW, Ui.T_BODY, true)) {
            ui.text(ln, x0 + pad + 4, ly, Ui.T_BODY, true, Theme.INK);
            ly += Ui.lineH(Ui.T_BODY);
        }
        float ox = ui.x, ow = ui.w, oy = ui.y;
        if (ui.btn(x0 + ui.w - pad - 86, y0 + 8, 86, 32, own ? "Получено" : "Отметить", 0, own ? Ui.PRIMARY : Ui.SECONDARY, true, false, Ui.T_SMALL)) {
            m.toggle(l.id);
        }
        ui.tagLast("own" + l.id);
        ui.x = x0 + pad;
        ui.w = tw;
        ui.y = y0 + pad + nameH + 4;
        int[] bg = new int[tags.length], fg = new int[tags.length];
        for (int i = 0; i < tags.length; i++) {
            bg[i] = i == 0 ? Widgets.qBg(l.rarity) : Theme.PANEL3;
            fg[i] = Theme.INK;
        }
        Widgets.pills(ui, tags, bg, fg);
        if (effH > 0) {
            float yy = ui.y - 6 + 4;
            for (String ln : ui.wrap(l.effect, tw, Ui.T_SMALL + 0.5f, false)) {
                ui.text(ln, ui.x, yy, Ui.T_SMALL + 0.5f, false, Theme.INK2);
                yy += Ui.lineH(Ui.T_SMALL + 0.5f);
            }
        }
        ui.x = ox;
        ui.w = ow;
        ui.y = oy + h + 8;
    }

    private void antCard(Ui ui, LegacyData.Ant a, float vTop, float vH) {
        ArrayList<LegacyData.Legacy> ex = new ArrayList<LegacyData.Legacy>();
        for (LegacyData.Legacy l : LegacyData.LEGACIES) if (l.ant == a.id) ex.add(l);
        float pad = 12f;
        float h = pad + 22 + 6 + 26 + Math.max(1, ex.size()) * 22 + pad;
        if (ui.y + h < vTop - 4 || ui.y > vTop + vH + 4) {
            ui.y += h + 8;
            return;
        }
        float x0 = ui.x, y0 = ui.y;
        ui.fillRRect(x0, y0, ui.w, h, 14, Theme.PANEL);
        ui.strokeRRect(x0 + 0.5f, y0 + 0.5f, ui.w - 1, h - 1, 14, 1f, Theme.LINE);
        ui.text(a.name, x0 + pad, y0 + pad, Ui.T_BODY, true, Theme.INK);
        float pw = ui.textW(a.troop, Ui.T_SMALL, true) + 18;
        ui.fillRRect(x0 + pad, y0 + pad + 26, pw, 22, 11, Theme.PANEL3);
        ui.textC(a.troop, x0 + pad + pw / 2f, y0 + pad + 37, Ui.T_SMALL, true, Theme.INK);
        float yy = y0 + pad + 54;
        if (ex.isEmpty()) {
            ui.text("Эксклюзивных наследий нет", x0 + pad, yy, Ui.T_SMALL + 0.5f, false, Theme.MUTED);
        }
        for (LegacyData.Legacy l : ex) {
            ui.fillCircle(x0 + pad + 6, yy + 8, 5, Widgets.Q_COL[l.rarity]);
            ui.text(l.name + " · " + LegacyData.RARITIES[l.rarity], x0 + pad + 18, yy, Ui.T_SMALL + 0.5f, false, Theme.INK2);
            yy += 22;
        }
        ui.y = y0 + h + 8;
    }

    // ------------------------------------------------------------------ окна

    private void openMine(LegacyModel m) {
        tmp = new java.util.HashSet<Integer>(m.own);
        tmpTroop = m.mainTroop;
        modal = M_MINE;
    }

    private void mineModal(Ui ui, LegacyModel m) {
        ui.modalBegin("Мои наследия", 0);
        ui.label("Основной тип войск", Ui.T_BODY, true, Theme.INK);
        tmpTroop = ui.segmented(new String[] {"Боец", "Стрелок", "Разведчик"}, tmpTroop);
        ui.hint("Показаны наследия этого типа и мирные. Отметьте те, что уже получены.");
        ui.label("Отмечено: " + tmp.size(), Ui.T_SMALL, true, Theme.MUTED);
        ui.row(1f, 1f);
        ui.cell(0);
        boolean all = ui.button("Отметить все", Ui.SECONDARY);
        ui.cell(1);
        boolean none = ui.button("Все снять", Ui.SECONDARY);
        ui.rowEnd();
        if (all) for (LegacyData.Legacy l : LegacyData.LEGACIES) if (LegacyModel.forTroop(l, tmpTroop)) tmp.add(l.id);
        if (none) tmp.clear();
        ArrayList<LegacyData.Legacy> list = new ArrayList<LegacyData.Legacy>();
        for (LegacyData.Legacy l : LegacyData.LEGACIES) if (LegacyModel.forTroop(l, tmpTroop)) list.add(l);
        java.util.Collections.sort(list, new java.util.Comparator<LegacyData.Legacy>() {
            @Override
            public int compare(LegacyData.Legacy a, LegacyData.Legacy b) {
                return b.rarity - a.rarity;
            }
        });
        for (LegacyData.Legacy l : list) {
            boolean on = tmp.contains(l.id);
            float by = ui.y;
            if (ui.btn(ui.x, by, ui.w, 48, null, 0, Ui.SECONDARY, true, false, Ui.T_BODY)) {
                if (!tmp.remove(l.id)) tmp.add(l.id);
            }
            ui.tagLast("mine" + l.id);
            if (on) ui.strokeRRect(ui.x + 1, by + 1, ui.w - 2, 46, 12, 2.5f, Theme.LEAF_HI);
            ui.strokeRRect(ui.x + 12, by + 13, 22, 22, 6, 2f, on ? Theme.LEAF_HI : Theme.LINE_STRONG);
            if (on) Icons.draw(ui, Icons.CHECK, ui.x + 23, by + 24, 16, Theme.LEAF_HI);
            ui.text(l.name, ui.x + 44, by + 6, Ui.T_BODY, true, Theme.INK);
            ui.text(l.troop + " · " + (l.peace() ? "мирное" : "боевое") + " · " + LegacyData.RARITIES[l.rarity], ui.x + 44, by + 26, Ui.T_SMALL, false, Theme.MUTED);
            ui.y += 48 + 6;
        }
        ui.space(6);
        ui.row(1f, 1f);
        ui.cell(0);
        boolean cancel = ui.button("Отмена", Ui.SECONDARY);
        ui.cell(1);
        boolean save = ui.button("Сохранить", Ui.PRIMARY);
        ui.rowEnd();
        boolean close = ui.modalEnd();
        if (save) {
            m.own.clear();
            m.own.addAll(tmp);
            m.mainTroop = tmpTroop;
            modal = M_NONE;
        } else if (cancel || close) modal = M_NONE;
    }

    private void adviceModal(Ui ui, LegacyModel m) {
        ui.modalBegin("Советник", 0);
        int t = m.mainTroop;
        int have = 0, all = 0;
        for (LegacyData.Legacy l : LegacyData.LEGACIES) {
            if (!LegacyModel.forTroop(l, t)) continue;
            all++;
            if (m.own.contains(l.id)) have++;
        }
        List<LegacyData.Legacy> miss = m.advice();
        ui.body("Основной тип войск: " + LegacyData.TROOPS[t] + ". Получено " + have + " из " + all + ". "
            + (miss.isEmpty() ? "Все наследия этого типа уже у вас." : "Вот что стоит добирать в первую очередь:"));
        for (int i = 0; i < Math.min(6, miss.size()); i++) {
            LegacyData.Legacy l = miss.get(i);
            ui.cardBegin();
            ui.label((i + 1) + ". " + l.name + " — " + LegacyData.RARITIES[l.rarity], Ui.T_BODY, true, Theme.INK);
            ui.label("Почему: " + LegacyModel.why(l, t) + ".", Ui.T_SMALL + 0.5f, false, Theme.INK2);
            ui.cardEnd();
        }
        ui.hint("Советник работает по правилам и без интернета. Основной тип войск меняется в «Мои наследия».");
        boolean ok = ui.button("Закрыть", Ui.PRIMARY);
        if (ui.modalEnd() || ok) modal = M_NONE;
    }

    private void amberModal(Ui ui, LegacyModel m) {
        ui.modalBegin("Подбор янтаря", 0);
        ArrayList<LegacyData.Legacy> list = new ArrayList<LegacyData.Legacy>();
        for (LegacyData.Legacy l : LegacyData.LEGACIES) if (!m.own.contains(l.id)) list.add(l);
        if (list.isEmpty()) for (LegacyData.Legacy l : LegacyData.LEGACIES) list.add(l);
        java.util.Collections.sort(list, new java.util.Comparator<LegacyData.Legacy>() {
            @Override
            public int compare(LegacyData.Legacy a, LegacyData.Legacy b) {
                return b.rarity - a.rarity;
            }
        });
        if (ambSel < 0 && !list.isEmpty()) ambSel = list.get(0).id;
        LegacyData.Legacy cur = null;
        for (LegacyData.Legacy l : LegacyData.LEGACIES) if (l.id == ambSel) cur = l;
        if (cur != null) {
            int at = AmberModel.amberFor(cur.rarity);
            if (ambEstFor != cur.id) {
                ambEst = core.amber.estimateFor(cur.rarity);
                ambEstFor = cur.id;
            }
            ui.cardBegin();
            ui.label(cur.name, Ui.T_BODY, true, Theme.INK);
            Widgets.kv(ui, "Нужное качество", LegacyData.RARITIES[cur.rarity], Theme.INK);
            Widgets.kv(ui, "Янтарь", ru.antlegion.helper.core.AmberData.TYPE_NAMES[at], Theme.ACCENT_TEXT);
            Widgets.kv(ui, "Попыток в среднем", ambEst[0] > 0 ? "≈ " + Math.round(ambEst[0]) : "—", Theme.INK);
            Widgets.kv(ui, "Самая долгая из проб", String.valueOf(Math.round(ambEst[1])), Theme.INK);
            ui.cardEnd();
            ui.hint("Расчёт — до выпадения любого наследия нужной редкости или выше (не конкретного). Шансы берутся из симулятора"
                + (core.amber.edited ? "." : " — пока примерные."));
        }
        ui.label("Какое наследие нужно", Ui.T_SMALL, true, Theme.MUTED);
        for (LegacyData.Legacy l : list) {
            if (ui.btn(ui.x, ui.y, ui.w, 44, l.name + " — " + LegacyData.RARITIES[l.rarity] + ", " + l.troop, 0, Ui.CHIP, true, l.id == ambSel, Ui.T_SMALL + 0.5f)) {
                ambSel = l.id;
                ambEstFor = -2;
            }
            ui.tagLast("amb" + l.id);
            ui.y += 44 + 6;
        }
        ui.space(6);
        boolean ok = ui.button("Закрыть", Ui.PRIMARY);
        if (ui.modalEnd() || ok) modal = M_NONE;
    }
}
