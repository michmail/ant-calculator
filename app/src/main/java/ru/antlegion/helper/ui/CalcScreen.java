package ru.antlegion.helper.ui;

import java.util.List;

import ru.antlegion.helper.core.CalcCore;
import ru.antlegion.helper.core.CalcTexts;
import ru.antlegion.helper.core.Fmt;

/** Экран «Калькулятор постройки войск»: все блоки и окна страницы сайта. */
final class CalcScreen {
    private static final int M_NONE = 0, M_INSTR = 1, M_LOSS = 2, M_REC = 3, M_TROOP = 4, M_SC = 5,
        M_CONF_RESET = 6, M_CONF_SC_CLEAR = 7, M_CONF_SC_RESET = 8;

    private final AppCore core;
    private int modal = M_NONE;
    private final boolean[] faqOpen = new boolean[8];
    private boolean scCalc;
    private String troopErr;

    CalcScreen(AppCore core) {
        this.core = core;
    }

    boolean modalOpen() {
        return modal != M_NONE;
    }

    void closeModal(Ui ui) {
        modal = M_NONE;
        troopErr = null;
        ui.blur();
    }

    void frame(Ui ui) {
        CalcModel m = core.calc;
        float h = ui.availH() - ui.y;
        ui.enabled = modal == M_NONE;
        ui.scrollBegin("calc", h);
        body(ui, m);
        ui.scrollEnd();
        ui.enabled = true;
        modals(ui, m);
    }

    private void small(Ui ui, String s) {
        ui.label(s, Ui.T_SMALL, true, Theme.MUTED);
    }

    // ------------------------------------------------------------------ страница

    private void body(Ui ui, CalcModel m) {
        float tw = ui.textW(CalcTexts.HEADING, Ui.T_TITLE, true);
        if (tw + 64 < ui.w) {
            ui.fillRRect(ui.x + tw + 8, ui.y + 6, 46, 18, 9, Theme.ST_TEST_BG);
            ui.textC(CalcTexts.BADGE_BETA, ui.x + tw + 31, ui.y + 15, 10.5f, true, Theme.ST_TEST_TX);
        }
        ui.label(CalcTexts.HEADING, Ui.T_TITLE, true, Theme.INK);
        ui.body(CalcTexts.INTRO);
        ui.space(4);

        ui.row(1, 1);
        ui.cell(0);
        if (ui.button(CalcTexts.BTN_INSTRUCTION, Icons.HELP, Ui.SECONDARY, 46)) modal = M_INSTR;
        ui.cell(1);
        if (ui.button(CalcTexts.BTN_LOSS, 0, Ui.SECONDARY, 46)) modal = M_LOSS;
        ui.rowEnd();
        ui.row(1, 1);
        ui.cell(0);
        if (ui.button(CalcTexts.BTN_RECOVERY, 0, Ui.SECONDARY, 46)) modal = M_REC;
        ui.cell(1);
        if (ui.button(CalcTexts.BTN_SCORPION, 0, Ui.SECONDARY, 46)) modal = M_SC;
        ui.rowEnd();

        params(ui, m);
        results(ui, m);
        efficiency(ui);
        strategy(ui);
        faq(ui);

        ui.cardBegin();
        ui.body(CalcTexts.SUPPORT_TEXT);
        ui.row(1, 1);
        ui.cell(0);
        ui.buttonOn(CalcTexts.SUPPORT_CHAT, Ui.SECONDARY, false);
        ui.cell(1);
        ui.buttonOn(CalcTexts.SUPPORT_DONATE, Ui.SECONDARY, false);
        ui.rowEnd();
        ui.cardEnd();

        if (ui.button(CalcTexts.BTN_RESET, 0, Ui.GHOST, 44)) modal = M_CONF_RESET;
        ui.label(CalcTexts.FOOTER_COPY, Ui.T_SMALL, true, Theme.MUTED);
        ui.label("Неофициальное приложение для игроков. Не связано с разработчиками игры.", Ui.T_SMALL, false, Theme.MUTED);
        ui.space(24);
    }

    private static int indexOf(String[] a, String v) {
        for (int i = 0; i < a.length; i++) if (a[i].equals(v)) return i;
        return 0;
    }

    private void params(Ui ui, CalcModel m) {
        ui.cardBegin();
        ui.heading(CalcTexts.PARAMS_TITLE);

        small(ui, CalcTexts.LABEL_TROOP_TYPE);
        int ti = ui.segmented(CalcTexts.TROOP_TYPE_LABELS, indexOf(CalcTexts.TROOP_TYPE_VALUES, m.troopType));
        m.troopType = CalcTexts.TROOP_TYPE_VALUES[ti];

        small(ui, CalcTexts.LABEL_MODE);
        boolean time = CalcCore.MODE_TIME.equals(m.mode);
        int mi = ui.segmented(CalcTexts.MODE_LABELS, time ? 0 : 1);
        m.mode = mi == 0 ? CalcCore.MODE_TIME : CalcCore.MODE_BUFF;
        time = mi == 0;

        if (time) {
            small(ui, CalcTexts.LABEL_SPEEDUP);
            m.speedup = ui.numField("speedup", m.speedup, "ч", true, 14);
            ui.hint(CalcTexts.HINT_SPEEDUP);
        } else {
            small(ui, CalcTexts.LABEL_POWER_BUFF);
            m.powerBuff = ui.numField("powerBuff", m.powerBuff, null, true, 16);
            ui.hint(CalcTexts.HINT_POWER_BUFF);
        }
        ui.space(4);

        small(ui, CalcTexts.LABEL_TIER);
        m.tier = Widgets.tierGrid(ui, m.tier);
        ui.hint("Значок в углу тира — эффективность: звезда — самые выгодные, галочка — выгодные, «!» — средние, крестик — менее выгодные.");
        ui.space(4);

        small(ui, CalcTexts.LABEL_BUILD_TIME);
        m.buildTime = ui.numField("buildTime", m.buildTime, "сек", true, 12);

        small(ui, CalcTexts.LABEL_RESOURCES);
        String[] ids = {"food", "leaves", "water", "mush"};
        String[] vals = {m.food, m.leaves, m.water, m.mush};
        for (int r = 0; r < 2; r++) {
            ui.row(1, 1);
            for (int c = 0; c < 2; c++) {
                int k = r * 2 + c;
                ui.cell(c);
                ui.hint(CalcTexts.RES_LABELS[k]);
                vals[k] = ui.numField(ids[k], vals[k], null, true, 12);
            }
            ui.rowEnd();
        }
        m.food = vals[0];
        m.leaves = vals[1];
        m.water = vals[2];
        m.mush = vals[3];
        ui.cardEnd();
    }

    private void results(Ui ui, CalcModel m) {
        CalcCore.MainResult r = CalcCore.computeMain(m.mode, m.tier, m.speedup, m.powerBuff, m.buildTime, m.food, m.leaves, m.water, m.mush);
        ui.cardBegin();
        ui.label(CalcTexts.RESULT_KICKER.toUpperCase(), Ui.T_SMALL, true, Theme.ACCENT_TEXT);
        ui.label(r.modeTitle, Ui.T_BIG, true, Theme.INK);
        int[] acc = {Theme.AMBER, Theme.LEAF_HI, 0xFF6F4BCF, 0xFF2F86C4};
        boolean four = ui.w >= 420;
        int n = r.stats.size();
        if (four) {
            ui.row(1, 1, 1, 1);
            for (int i = 0; i < 4; i++) {
                ui.cell(i);
                Widgets.tile(ui, r.stats.get(i).label, r.stats.get(i).value, acc[i]);
            }
            ui.rowEnd();
        } else {
            for (int rr = 0; rr < n; rr += 2) {
                ui.row(1, 1);
                for (int c = 0; c < 2 && rr + c < n; c++) {
                    ui.cell(c);
                    Widgets.tile(ui, r.stats.get(rr + c).label, r.stats.get(rr + c).value, acc[rr + c]);
                }
                ui.rowEnd();
            }
        }
        for (int g = 0; g < r.groups.size(); g++) {
            CalcCore.Group gr = r.groups.get(g);
            ui.fillCircle(ui.x + 5, ui.y + 11, 5, gr.color);
            float ox = ui.x, ow = ui.w;
            ui.x += 16;
            ui.w -= 16;
            ui.label(gr.title, Ui.T_BODY, true, Theme.INK);
            ui.x = ox;
            ui.w = ow;
            Widgets.kvRows(ui, gr.rows);
        }
        ui.cardEnd();
    }

    private void efficiency(Ui ui) {
        ui.cardBegin();
        ui.heading(CalcTexts.EFF_TITLE);
        ui.hint(Txt.clean(CalcTexts.EFF_LEDE));
        ui.space(4);
        List<CalcCore.EffGroup> groups = CalcCore.effGroups();
        for (int g = 0; g < groups.size(); g++) {
            CalcCore.EffGroup eg = groups.get(g);
            int col = Theme.tone(eg.tone);
            Widgets.effSymbol(ui, eg.symbol, ui.x + 9, ui.y + 11, 12f, col);
            ui.text(eg.name + " " + eg.range, ui.x + 24, ui.y, Ui.T_BODY, true, Theme.INK);
            ui.y += Ui.lineH(Ui.T_BODY) + 4;
            float cx = ui.x, cy = ui.y;
            for (int i = 0; i < eg.chips.size(); i++) {
                String c = eg.chips.get(i);
                float cw = ui.textW(c, 12.5f, false) + 18;
                if (cx + cw > ui.x + ui.w) {
                    cx = ui.x;
                    cy += 32;
                }
                ui.fillRRect(cx, cy, cw, 26, 13, Theme.PANEL2);
                ui.strokeRRect(cx + 0.5f, cy + 0.5f, cw - 1, 25, 13, 1f, Theme.alpha(col, 140));
                ui.textC(c, cx + cw / 2f, cy + 13, 12.5f, false, Theme.INK);
                cx += cw + 6;
            }
            ui.y = cy + 26 + 10;
        }
        ui.cardEnd();
    }

    private void strategy(Ui ui) {
        ui.cardBegin();
        ui.heading(CalcTexts.STRAT_TITLE);
        ui.body(Txt.clean(CalcTexts.STRAT_LEDE));
        for (int i = 0; i < CalcTexts.STRAT_ITEM_TITLES.length; i++) {
            ui.space(4);
            ui.label(CalcTexts.STRAT_ITEM_TITLES[i], Ui.T_BODY, true, Theme.ACCENT_TEXT);
            ui.body(Txt.clean(CalcTexts.STRAT_ITEM_TEXTS[i]));
        }
        ui.cardEnd();
    }

    private void faq(Ui ui) {
        ui.heading(CalcTexts.FAQ_TITLE);
        for (int i = 0; i < CalcTexts.FAQ_QUESTIONS.length; i++) {
            String q = Txt.clean(CalcTexts.FAQ_QUESTIONS[i]);
            java.util.List<String> lines = ui.wrap(q, ui.w - 48, Ui.T_BODY, true);
            float lh = Ui.lineH(Ui.T_BODY), h = lines.size() * lh + 22;
            boolean fq = ui.btn(ui.x, ui.y, ui.w, h, null, 0, Ui.SECONDARY, true, false, Ui.T_BODY);
            ui.tagLast(q);
            if (fq) faqOpen[i] = !faqOpen[i];
            for (int k = 0; k < lines.size(); k++) ui.text(lines.get(k), ui.x + 14, ui.y + 11 + k * lh, Ui.T_BODY, true, Theme.INK);
            float cx = ui.x + ui.w - 20, cy = ui.y + h / 2f;
            if (faqOpen[i]) ui.polyline(new float[] {cx - 5, cy + 3, cx, cy - 3, cx + 5, cy + 3}, 2f, Theme.ACCENT_TEXT);
            else ui.polyline(new float[] {cx - 5, cy - 3, cx, cy + 3, cx + 5, cy - 3}, 2f, Theme.ACCENT_TEXT);
            ui.y += h + 6;
            if (faqOpen[i]) {
                float ox = ui.x, ow = ui.w;
                ui.x += 6;
                ui.w -= 12;
                ui.body(Txt.clean(CalcTexts.FAQ_ANSWERS[i]));
                ui.x = ox;
                ui.w = ow;
                ui.space(6);
            }
        }
        ui.space(4);
    }

    // ------------------------------------------------------------------ окна

    private void modals(Ui ui, CalcModel m) {
        switch (modal) {
            case M_INSTR: instruction(ui); break;
            case M_LOSS: loss(ui, m); break;
            case M_REC: recovery(ui, m); break;
            case M_TROOP:
                ui.enabled = false;
                recovery(ui, m);
                ui.enabled = true;
                troop(ui, m);
                break;
            case M_SC: scorpion(ui, m); break;
            case M_CONF_RESET: {
                int r = Widgets.confirm(ui, CalcTexts.BTN_RESET, CalcTexts.MSG_CONFIRM_RESET, "Сбросить", "Отмена");
                if (r == 1) {
                    m.reset();
                    scCalc = false;
                    closeModal(ui);
                } else if (r == -1) closeModal(ui);
                break;
            }
            case M_CONF_SC_CLEAR: {
                ui.enabled = false;
                scorpion(ui, m);
                ui.enabled = true;
                int r = Widgets.confirm(ui, CalcTexts.SC_CLEAR, CalcTexts.MSG_CONFIRM_CLEAR, "Очистить", "Отмена");
                if (r == 1) {
                    m.sc = m.sc.cleared();
                    modal = M_SC;
                } else if (r == -1) modal = M_SC;
                break;
            }
            case M_CONF_SC_RESET: {
                ui.enabled = false;
                scorpion(ui, m);
                ui.enabled = true;
                int r = Widgets.confirm(ui, CalcTexts.SC_RESET, CalcTexts.MSG_CONFIRM_SCORPION_RESET, "Сбросить", "Отмена");
                if (r == 1) {
                    m.sc = m.sc.reset();
                    scCalc = false;
                    modal = M_SC;
                } else if (r == -1) modal = M_SC;
                break;
            }
            default: break;
        }
    }

    private void instruction(Ui ui) {
        ui.modalBegin(CalcTexts.INSTRUCTION_TITLE, 0);
        ui.doc(CalcTexts.INSTRUCTION);
        ui.space(6);
        boolean ok = ui.button(CalcTexts.INSTRUCTION_OK, Ui.PRIMARY);
        if (ui.modalEnd() || ok) closeModal(ui);
    }

    private void loss(Ui ui, CalcModel m) {
        ui.modalBegin(CalcTexts.LOSS_TITLE, 0);
        ui.body(CalcTexts.LOSS_INTRO);
        small(ui, CalcTexts.LOSS_TIER_LABEL);
        m.lossTier = Widgets.tierGrid(ui, m.lossTier);
        small(ui, CalcTexts.LOSS_CAVE_LABEL);
        m.cave = ui.numField("cave", m.cave, null, true, 14);
        CalcCore.LossResult lr = CalcCore.computeLoss(m.lossTier, m.cave);
        ui.cardBegin();
        Widgets.kvRows(ui, lr.rows);
        ui.cardEnd();
        boolean close = ui.button(CalcTexts.LOSS_CLOSE, Ui.PRIMARY);
        if (ui.modalEnd() || close) closeModal(ui);
    }

    private void recovery(Ui ui, CalcModel m) {
        ui.modalBegin(CalcTexts.REC_TITLE, 0);
        ui.body(CalcTexts.REC_INTRO);
        small(ui, CalcTexts.REC_CONDENSATION_LABEL);
        m.condensation = ui.numField("cond", m.condensation, null, true, 12);

        small(ui, CalcTexts.REC_DAILY_LABEL);
        String dp = ui.numField("dailyPts", m.dailyPoints, CalcTexts.REC_DAILY_META, false, 4);
        m.dailyPoints = ui.isFocused("dailyPts") ? dp : CalcCore.dailyPointsFieldValue(dp);
        int[] q = CalcCore.quickPoints();
        float g = 6f, bw = (ui.w - g * 4) / 5f;
        for (int i = 0; i < 5; i++) {
            boolean sel = Fmt.int0(m.dailyPoints) == q[i];
            if (ui.btn(ui.x + i * (bw + g), ui.y, bw, 36, CalcTexts.REC_QUICK_LABELS[i], 0, Ui.CHIP, true, sel, 13f)) {
                m.dailyPoints = String.valueOf(q[i]);
                ui.blur();
            }
        }
        ui.y += 36 + 6;
        ui.label(CalcCore.dailyQuestsTotalLine(m.dailyPoints), Ui.T_BODY, true, Theme.ACCENT_TEXT);
        ui.hint(CalcTexts.REC_DAILY_HINT);
        ui.space(4);

        small(ui, CalcTexts.REC_TROOPS_LABEL);
        List<CalcCore.TroopEntry> ents = CalcCore.troopEntries(m.troops);
        if (ents.isEmpty()) {
            ui.hint(CalcTexts.REC_TROOPS_EMPTY);
        } else {
            for (int i = 0; i < ents.size(); i++) {
                CalcCore.TroopEntry e = ents.get(i);
                float h = 54f;
                ui.fillRRect(ui.x, ui.y, ui.w, h, 12, Theme.PANEL2);
                Widgets.effSymbol(ui, e.symbol, ui.x + 18, ui.y + 17, 12f, Widgets.effColor(e.tier));
                ui.textMid(e.title, ui.x + 34, ui.y + 17, Ui.T_BODY, true, Theme.INK);
                ui.textMid(e.meta, ui.x + 12, ui.y + 38, Ui.T_SMALL, false, Theme.MUTED);
                if (ui.btn(ui.x + ui.w - 44, ui.y + 7, 36, 40, null, Icons.CLOSE, Ui.GHOST, true, false, Ui.T_BODY)) {
                    m.troops = CalcCore.removeTroop(m.troops, i);
                    break;
                }
                ui.y += h + 6;
            }
        }
        if (ui.button(CalcTexts.REC_ADD_TROOP, Icons.PLUS, Ui.SECONDARY, 44)) {
            modal = M_TROOP;
            troopErr = null;
            ui.blur();
        }

        CalcCore.RecoveryResult r = CalcCore.computeRecovery(m.troops, m.condensation, m.dailyPoints);
        if (r.state == CalcCore.REC_OK) {
            ui.cardBegin();
            Widgets.kvRows(ui, r.rows);
            if (!r.rates.isEmpty()) {
                ui.label(CalcTexts.REC_RATES_TITLE, Ui.T_BODY, true, Theme.INK);
                for (int i = 0; i < r.rates.size(); i++) Widgets.kv(ui, r.rates.get(i).tierLabel, r.rates.get(i).text, Theme.INK);
            }
            ui.cardEnd();
        } else if (r.state == CalcCore.REC_KEEP) {
            ui.hint("Укажите конденсацию больше нуля — тогда появится расчёт.");
        }
        boolean close = ui.button(CalcTexts.REC_CLOSE, Ui.PRIMARY);
        if (ui.modalEnd() || close) {
            if (modal == M_REC) closeModal(ui);
        }
    }

    private void troop(Ui ui, CalcModel m) {
        ui.modalBegin(CalcTexts.TROOP_TITLE, 340f);
        small(ui, CalcTexts.TROOP_TIER_LABEL);
        m.modalTier = Widgets.tierGrid(ui, m.modalTier);
        small(ui, CalcTexts.TROOP_COUNT_LABEL);
        m.troopCount = ui.numField("troopCount", m.troopCount, null, false, 12);
        if (troopErr != null) ui.label(troopErr, Ui.T_BODY, true, Theme.tone(CalcCore.TONE_BAD));
        ui.row(1, 1);
        ui.cell(0);
        boolean cancel = ui.button(CalcTexts.TROOP_CANCEL, Ui.SECONDARY);
        ui.cell(1);
        boolean add = ui.button(CalcTexts.TROOP_ADD, Ui.PRIMARY);
        ui.rowEnd();
        boolean closeReq = ui.modalEnd();
        if (add) {
            CalcCore.AddTroopResult ar = CalcCore.addTroop(m.troops, m.modalTier, m.troopCount);
            if (ar.error != null) {
                troopErr = ar.error;
            } else {
                m.troops = ar.troops;
                troopErr = null;
                modal = M_REC;
                ui.blur();
            }
        } else if (cancel || closeReq) {
            troopErr = null;
            modal = M_REC;
            ui.blur();
        }
    }

    private void scorpion(Ui ui, CalcModel m) {
        ui.modalBegin(CalcTexts.SC_TITLE, 0);
        ui.hint(CalcTexts.SC_SUB);
        CalcCore.ScorpionState s = m.sc;
        CalcCore.ScorpionView v = CalcCore.scorpionView(s);

        small(ui, CalcTexts.SC_CURRENT_LABEL);
        s = levelRow(ui, s, true);
        ui.label(v.currentTitle + " (" + v.currentName + ")", Ui.T_BODY, true, v.currentColor);
        small(ui, CalcTexts.SC_TARGET_LABEL);
        s = levelRow(ui, s, false);
        ui.label(v.targetTitle + " (" + v.targetName + ")", Ui.T_BODY, true, v.targetColor);
        v = CalcCore.scorpionView(s);

        ui.cardBegin();
        Widgets.kv(ui, CalcTexts.SC_SUMMARY_LABELS[0], v.levelsCount, Theme.INK);
        Widgets.kv(ui, CalcTexts.SC_SUMMARY_LABELS[1], v.componentsCount, Theme.INK);
        Widgets.kv(ui, CalcTexts.SC_SUMMARY_LABELS[2], v.maxComponentLevel, Theme.INK);
        ui.cardEnd();

        ui.heading(CalcTexts.SC_COMPONENTS_TITLE);
        if (v.noComponentsMessage != null) {
            ui.hint(v.noComponentsMessage);
        } else {
            for (int i = 0; i < v.cards.size(); i++) {
                CalcCore.ComponentCard cc = v.cards.get(i);
                float h = 76f;
                ui.fillRRect(ui.x, ui.y, ui.w, h, 12, Theme.PANEL2);
                float bx = ui.x + 10, by = ui.y + 9;
                ui.fillRRect(bx, by, 34, 26, 8, cc.color);
                ui.textC(cc.shortName, bx + 17, by + 13, 12f, true, Widgets.onColor(cc.color));
                ui.textMid(cc.levelLabel, bx + 40, by + 13, Ui.T_SMALL + 1, true, Theme.INK);
                float fx = ui.x + 128, fw = Math.max(60, ui.w - 128 - 10 - 38 - 4);
                float ox = ui.x, oy = ui.y, ow = ui.w;
                if (ui.btn(ui.x + 90, by - 2, 34, 30, null, Icons.MINUS, Ui.SECONDARY, true, false, 14f)) s = s.changeComponent(cc.level, -1);
                ui.x = fx;
                ui.w = fw;
                ui.y = by - 5;
                String nv = ui.numField("sc" + cc.level, cc.quantityText, null, false, 9);
                ui.x = ox;
                ui.w = ow;
                ui.y = oy;
                if (!nv.equals(cc.quantityText)) s = s.withComponentInput(cc.level, nv);
                if (ui.btn(fx + fw + 4, by - 2, 34, 30, null, Icons.PLUS, Ui.SECONDARY, true, false, 14f)) s = s.changeComponent(cc.level, 1);
                ui.textMid(cc.equivalent, ui.x + 12, ui.y + 58, Ui.T_SMALL, false, Theme.MUTED);
                ui.y += h + 6;
            }
        }
        ui.label(CalcTexts.SC_TOTAL_PARTS[0] + v.totalCount + CalcTexts.SC_TOTAL_PARTS[1] + v.totalGreen + CalcTexts.SC_TOTAL_PARTS[2],
            Ui.T_BODY, true, Theme.ACCENT_TEXT);

        ui.row(1, 1);
        ui.cell(0);
        if (ui.button(CalcTexts.SC_ADD_GREEN, Ui.SECONDARY)) s = s.addGreen100();
        ui.cell(1);
        boolean clear = ui.button(CalcTexts.SC_CLEAR, Ui.SECONDARY);
        ui.rowEnd();
        ui.row(1, 1);
        ui.cell(0);
        boolean reset = ui.button(CalcTexts.SC_RESET, Ui.SECONDARY);
        ui.cell(1);
        if (ui.button(CalcTexts.SC_CALC, Ui.PRIMARY)) scCalc = true;
        ui.rowEnd();

        m.sc = s;
        if (scCalc) scorpionResult(ui, s);
        boolean closeReq = ui.modalEnd();
        if (clear) {
            modal = M_CONF_SC_CLEAR;
            ui.blur();
        } else if (reset) {
            modal = M_CONF_SC_RESET;
            ui.blur();
        } else if (closeReq && modal == M_SC) {
            closeModal(ui);
        }
    }

    private CalcCore.ScorpionState levelRow(Ui ui, CalcCore.ScorpionState s, boolean current) {
        float g = 6f;
        int cols = 5;
        float cw = (ui.w - g * (cols - 1)) / cols, ch = 38f;
        int sel = current ? s.current : s.target;
        for (int lv = CalcCore.LEVEL_MIN; lv <= CalcCore.LEVEL_MAX; lv++) {
            int i = lv - 1, r = i / cols, c = i % cols;
            float bx = ui.x + c * (cw + g), by = ui.y + r * (ch + g);
            if (ui.btn(bx, by, cw, ch, CalcCore.levelShort(lv), 0, Ui.CHIP, true, lv == sel, 13f)) {
                s = current ? s.withCurrent(lv) : s.withTarget(lv);
            }
            ui.fillCircle(bx + 8, by + 8, 3.5f, CalcCore.levelColor(lv));
        }
        ui.y += 2 * (ch + g) - g + 6;
        return s;
    }

    private void scorpionResult(Ui ui, CalcCore.ScorpionState s) {
        CalcCore.ScorpionResult r = CalcCore.computeScorpion(s);
        if (r.hidden) return;
        ui.cardBegin();
        ui.label(Txt.clean(r.path), Ui.T_BIG, true, Theme.INK);
        ui.label(r.totalNeeded, Ui.T_BODY, true, Theme.ACCENT_TEXT);
        ui.space(4);
        ui.label(CalcTexts.SC_NEEDED_TITLE, Ui.T_BODY, true, Theme.INK);
        if (r.noNeedsMessage != null) ui.hint(r.noNeedsMessage);
        for (int i = 0; i < r.used.size(); i++) {
            CalcCore.NeedItem ni = r.used.get(i);
            ui.fillRRect(ui.x, ui.y, 4, 38, 2, ni.color);
            float ox = ui.x, ow = ui.w;
            ui.x += 12;
            ui.w -= 12;
            ui.textMid(ni.name, ui.x, ui.y + 10, Ui.T_BODY, true, Theme.INK);
            ui.textMid(ni.usedText, ui.x, ui.y + 28, Ui.T_SMALL, false, Theme.MUTED);
            ui.textRight(ni.greenText, ui.x + ui.w, ui.y + 19, Ui.T_BODY, true, Theme.ACCENT_TEXT);
            ui.x = ox;
            ui.w = ow;
            ui.y += 44;
        }
        ui.space(2);
        ui.label(CalcTexts.SC_GREEN_CALC_TITLE, Ui.T_BODY, true, Theme.INK);
        Widgets.kvRows(ui, r.calc);
        int tc = Theme.tone(r.finalTone);
        int bg = Theme.alpha(tc, 40);
        ui.cardBegin(bg, Theme.alpha(tc, 160));
        ui.label(r.finalTitle, Ui.T_BIG, true, tc);
        ui.label(r.finalDescription, Ui.T_BODY, false, Theme.INK2);
        ui.cardEnd();
        ui.cardEnd();
    }
}
