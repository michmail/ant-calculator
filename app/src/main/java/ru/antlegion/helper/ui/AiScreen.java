package ru.antlegion.helper.ui;

import ru.antlegion.helper.ai.AiAccess;
import ru.antlegion.helper.ai.AiAgent;
import ru.antlegion.helper.ai.AiTask;

/**
 * Экран «ИИ-помощник»: пользователь выбирает задачу, а ИИ по картинке экрана сам принимает решения и нажимает в игре.
 * Сам движок ИИ подключается позже (core.ai.setBrain); здесь — выбор задачи, проверка условий, запуск и остановка.
 */
public final class AiScreen {
    private final AppCore core;
    private final Shell.Platform pf;

    AiScreen(AppCore core, Shell.Platform pf) {
        this.core = core;
        this.pf = pf;
    }

    private void check(Ui ui, String title, boolean ok, String detail) {
        float lh = Ui.lineH(Ui.T_BODY);
        ui.fillCircle(ui.x + 8, ui.y + lh / 2f + 1, 6f, ok ? Theme.LEAF : Theme.CLAY);
        float ox = ui.x, ow = ui.w;
        ui.x += 22;
        ui.w -= 22;
        ui.label(title, Ui.T_BODY, true, Theme.INK);
        if (detail != null && detail.length() > 0) ui.label(detail, Ui.T_SMALL, false, ok ? Theme.LEAF_INK : Theme.WARN_TX);
        ui.x = ox;
        ui.w = ow;
        ui.space(2);
    }

    void frame(Ui ui) {
        AiAgent ai = core.ai;
        boolean active = ai.active();
        float h = ui.availH() - ui.y;
        ui.scrollBegin("ai", h);
        if (active) {
            controlCard(ui);
            taskCard(ui, false);
        } else {
            taskCard(ui, true);
            controlCard(ui);
        }
        condCard(ui);
        if (Config.AI_REQUIRE_TOKEN) accessCard(ui);
        modeCard(ui, !active);
        logCard(ui);
        tariffCard(ui);
        noteCard(ui);
        ui.space(20);
        ui.scrollEnd();
    }

    private void condCard(Ui ui) {
        AiAgent ai = core.ai;
        AiAccess acc = ai.access();
        ui.cardBegin();
        ui.heading("Что нужно для автопилота");
        boolean cap = pf.captureRunning();
        check(ui, "Захват экрана", cap, cap ? "Включён: ИИ видит экран игры" : "Выключен: ИИ не видит игру");
        if (!cap && ui.button("Включить захват", Icons.PLAY, Ui.SECONDARY, 44)) pf.captureStart();
        boolean taps = ai.tapsReady();
        check(ui, "Управление нажатиями", taps, taps ? "Служба включена" : "Служба выключена: ИИ не сможет нажимать");
        if (!taps) {
            if (ui.button("Открыть настройки службы", Ui.SECONDARY)) pf.openAccessibilitySettings();
            ui.hint("Откроются «Специальные возможности». Найдите «Ant Legion Helper — нажатия» и включите её.");
        }
        boolean brain = ai.brain().ready();
        check(ui, "ИИ-сервер: " + ai.brain().name(), brain, brain ? "Готов к работе" : ai.brain().notReadyReason());
        check(ui, "Тариф: " + acc.planName(), acc.allowed(), acc.describe());
        ui.cardEnd();
    }

    private void accessCard(Ui ui) {
        AiAccess acc = core.ai.access();
        ui.cardBegin();
        ui.heading("Доступ к ИИ");
        ui.label("Токен: " + acc.tokenMasked(), Ui.T_BODY, true, acc.token().length() > 0 ? Theme.LEAF_INK : Theme.WARN_TX);
        ui.hint("Токен выдаётся после оплаты подписки (или пробный). Скопируйте его и нажмите «Вставить».");
        ui.row(1.3f, 1f);
        ui.cell(0);
        if (ui.button("Вставить токен из буфера", Ui.SECONDARY)) {
            String t = pf.pasteText();
            if (t != null && t.trim().startsWith("ANT1.")) {
                acc.setToken(t);
                core.ai.stop(null);
                pf.toast("Токен сохранён");
                core.invalidate();
            } else if (t != null) {
                pf.toast("В буфере не токен");
            }
        }
        ui.cell(1);
        if (ui.buttonOn("Удалить", Ui.GHOST, acc.token().length() > 0)) {
            acc.setToken("");
            core.invalidate();
        }
        ui.rowEnd();
        ui.cardEnd();
    }

    private void taskCard(Ui ui, boolean editable) {
        AiAgent ai = core.ai;
        boolean was = ui.enabled;
        if (!editable) ui.enabled = false;
        ui.cardBegin();
        ui.heading("Что делать ИИ");
        AiTask[] all = AiTask.ALL;
        float bw = (ui.w - ui.gap) / 2f, bh = 48f;
        for (int i = 0; i < all.length; i++) {
            float bx = ui.x + (i % 2) * (bw + ui.gap), by = ui.y + (i / 2) * (bh + ui.gap);
            if (ui.btn(bx, by, bw, bh, all[i].title, 0, Ui.CHIP, true, ai.task == all[i], Ui.T_BODY)) ai.task = all[i];
        }
        ui.y += ((all.length + 1) / 2) * (bh + ui.gap);
        ui.body(ai.task.hint);
        if (ai.task.hasGoal) {
            ui.label("Что важнее", Ui.T_BODY, false, Theme.INK2);
            ai.goal = ui.segmented(AiTask.GOAL_NAMES, ai.goal);
            ui.hint(ai.goal == AiTask.GOAL_AUTO ? "ИИ сам сравнит мощь и силу и выберет выгоднее."
                : ai.goal == AiTask.GOAL_POWER ? "ИИ будет расставлять так, чтобы выросла мощь." : "ИИ будет расставлять так, чтобы выросла сила.");
        }
        ui.cardEnd();
        ui.enabled = was;
    }

    private void modeCard(Ui ui, boolean editable) {
        AiAgent ai = core.ai;
        boolean was = ui.enabled;
        if (!editable) ui.enabled = false;
        ui.cardBegin();
        ui.heading("Режим");
        ai.confirmEach = ui.toggle("Подтверждать каждый шаг", ai.confirmEach);
        ui.hint(ai.confirmEach ? "ИИ покажет, что собирается сделать, и ждёт вашего «Подтвердить»."
            : "Полный автопилот: ИИ нажимает сам. Остановить можно кнопкой «Стоп» или в уведомлении.");
        if (ai.task == AiTask.TETRA) {
            ai.rotateAllowed = ui.toggle("Фигуры можно поворачивать нажатием", ai.rotateAllowed);
            ui.hint("Включайте, только если в игре фигура поворачивается касанием. ИИ делает до трёх ходов за один запрос.");
        }
        ui.label("Пауза между шагами: " + (ai.stepDelayMs / 1000f) + " с", Ui.T_BODY, false, Theme.INK2);
        ai.stepDelayMs = Math.round(ui.slider("aidelay", ai.stepDelayMs / 100f, 5, 50, 5)) * 100;
        ui.label("Не больше шагов за запуск: " + ai.maxSteps, Ui.T_BODY, false, Theme.INK2);
        ai.maxSteps = Math.round(ui.slider("aisteps", ai.maxSteps, 5, 100, 5));
        ui.cardEnd();
        ui.enabled = was;
    }

    private void controlCard(Ui ui) {
        AiAgent ai = core.ai;
        boolean active = ai.active();
        ui.cardBegin(Theme.PANEL, active ? Theme.LEAF : Theme.AMBER_EDGE);
        ui.heading("Автопилот");
        String st = ai.status();
        if (st != null && st.length() > 0) ui.label(st, Ui.T_BODY, true, active ? Theme.LEAF_INK : Theme.INK2);
        if (!active) {
            String problem = ai.problem();
            if (problem != null) ui.label("Пока нельзя запустить: " + problem, Ui.T_SMALL, false, Theme.WARN_TX);
            if (ui.buttonOn("Старт", Ui.PRIMARY, problem == null)) {
                if (ai.start()) {
                    if (pf.isOverlay() && !ai.confirmEach) pf.collapse();
                    else if (!pf.isOverlay()) pf.toast("Откройте игру — ИИ начнёт, когда она появится на экране");
                }
            }
        } else if (ai.state() == AiAgent.CONFIRM) {
            ui.label(ai.pendingMessage().length() > 0 ? ai.pendingMessage() : "ИИ предлагает действие:", Ui.T_BODY, false, Theme.INK);
            for (String ln : ai.pendingLines()) ui.label("• " + ln, Ui.T_SMALL, false, Theme.INK2);
            ui.row(1f, 1f);
            ui.cell(0);
            if (ui.button("Подтвердить", Icons.CHECK, Ui.PRIMARY, 48)) ai.confirm();
            ui.cell(1);
            if (ui.button("Пропустить", Ui.SECONDARY)) ai.skip();
            ui.rowEnd();
            if (ui.button("Стоп", Icons.CLOSE, Ui.DANGER, 44)) ai.stop("Остановлено вами");
        } else {
            ui.row(1f, 1f);
            ui.cell(0);
            if (ai.state() == AiAgent.PAUSED) {
                if (ui.button("Продолжить", Icons.PLAY, Ui.PRIMARY, 48)) ai.resume();
            } else if (ui.button("Пауза", Icons.PAUSE, Ui.SECONDARY, 48)) {
                ai.pause();
            }
            ui.cell(1);
            if (ui.button("Стоп", Icons.CLOSE, Ui.DANGER, 48)) ai.stop("Остановлено вами");
            ui.rowEnd();
        }
        if (active) ui.hint("Шаг " + ai.step() + " из " + ai.maxSteps + (ai.gamePackage() != null ? "" : ". Жду, когда откроется игра."));
        ui.cardEnd();
    }

    private void logCard(Ui ui) {
        String[] lines = core.ai.logLines(12);
        if (lines.length == 0) return;
        ui.cardBegin();
        ui.heading("Журнал");
        for (String ln : lines) ui.label(ln, Ui.T_SMALL, false, Theme.INK2);
        if (ui.button("Очистить", Ui.GHOST)) core.ai.clearLog();
        ui.cardEnd();
    }

    private void tariffCard(Ui ui) {
        ui.cardBegin();
        ui.heading("Тариф");
        ui.body("Сейчас ИИ-помощник бесплатный: " + AiAccess.FREE_STEPS_PER_DAY + " шагов в сутки. Платный тариф без ограничений появится позже.");
        if (ui.button("Платный тариф", Ui.SECONDARY)) pf.toast("Платный тариф появится позже");
        ui.cardEnd();
    }

    private void noteCard(Ui ui) {
        ui.cardBegin();
        ui.heading("Важно");
        ui.doc(new String[] {
            "- ИИ нажимает в игре только после вашего «Старт» и сразу останавливается по «Стоп», в уведомлении или если игра ушла с экрана.",
            "- Захват экрана и нажатия работают только на телефоне. Служба нажатий не читает содержимое экранов.",
            "- Кадр игры отправляется на ваш ИИ-сервер для разбора и на телефоне не сохраняется.",
            "- Автоматические нажатия могут нарушать правила игры. Используйте на свой риск; для осторожного начала включите «Подтверждать каждый шаг».",
        });
        ui.cardEnd();
    }
}
