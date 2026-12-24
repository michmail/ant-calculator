package ru.antlegion.helper.ui;

import ru.antlegion.helper.ai.AiAccess;
import ru.antlegion.helper.ai.AiHelper;
import ru.antlegion.helper.ai.AiTask;

/**
 * Экран «ИИ-подсказки»: пользователь выбирает игру, ИИ по картинке экрана показывает поверх игры, что и куда нажать.
 * Приложение само ничего не нажимает — нажимает пользователь.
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
        AiHelper ai = core.ai;
        float h = ui.availH() - ui.y;
        ui.scrollBegin("ai", h);
        if (ai.state() != AiHelper.IDLE) {
            controlCard(ui);
            taskCard(ui, false);
        } else {
            taskCard(ui, true);
            controlCard(ui);
        }
        if (ai.task == AiTask.FLOWER) manualFlowerCard(ui);
        if (ai.task == AiTask.TRAP) manualTrapCard(ui);
        if (ai.task == AiTask.SORT) manualSortCard(ui);
        if (ai.task == AiTask.TETRA) manualTetraCard(ui);
        autoCard(ui);
        condCard(ui);
        if (Config.AI_REQUIRE_TOKEN) accessCard(ui);
        tariffCard(ui);
        noteCard(ui);
        ui.space(20);
        ui.scrollEnd();
    }

    /** Причина, мешающая подсказке: ИИ/захват/тариф или выключенный МОД (подсказки рисуются поверх игры службой МОД). */
    private String problem() {
        String p = core.ai.problem();
        if (p == null && !pf.modRunning()) p = "Включите МОД на главном экране — подсказки рисуются поверх игры";
        return p;
    }

    private void controlCard(Ui ui) {
        AiHelper ai = core.ai;
        boolean busy = ai.busy(), showing = ai.showing();
        ui.cardBegin(Theme.PANEL, showing ? Theme.LEAF : Theme.AMBER_EDGE);
        ui.heading("ИИ-подсказки");
        String st = ai.status();
        if (st != null && st.length() > 0) ui.label(st, Ui.T_BODY, true, showing ? Theme.LEAF_INK : Theme.INK2);
        if (showing) {
            if (ai.message().length() > 0) ui.body(ai.message());
            for (String ln : ai.lines()) ui.label(ln, Ui.T_SMALL, false, Theme.INK2);
        }
        String problem = problem();
        if (!busy && problem != null) ui.label("Пока нельзя: " + problem, Ui.T_SMALL, false, Theme.WARN_TX);
        ui.row(1.4f, 1f);
        ui.cell(0);
        String label = pf.isOverlay() ? "Подсказать" : "Подсказать через 5 с";
        if (ui.buttonOn(label, Ui.PRIMARY, !busy && problem == null)) {
            if (pf.isOverlay()) {
                if (ai.request()) pf.collapse();
            } else if (ai.requestIn(5000)) {
                pf.toast("Откройте игру — подсказка появится через 5 секунд");
            }
        }
        ui.cell(1);
        if (ui.buttonOn("Скрыть", Ui.SECONDARY, busy || showing)) ai.clear();
        ui.rowEnd();
        ui.hint("Приложение само ничего не нажимает: метки показывают, куда нажать вам. Подсказать можно и кнопкой в уведомлении.");
        ui.cardEnd();
    }

    private void taskCard(Ui ui, boolean editable) {
        AiHelper ai = core.ai;
        boolean was = ui.enabled;
        if (!editable) ui.enabled = false;
        ui.cardBegin();
        ui.heading("В какой игре подсказывать");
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
            ui.hint(ai.goal == AiTask.GOAL_AUTO ? "ИИ сам сравнит мощь и силу и подскажет выгоднее."
                : ai.goal == AiTask.GOAL_POWER ? "ИИ будет подсказывать так, чтобы выросла мощь." : "ИИ будет подсказывать так, чтобы выросла сила.");
        }
        if (ai.task == AiTask.TETRA) {
            ai.rotateAllowed = ui.toggle("Фигуры можно поворачивать нажатием", ai.rotateAllowed);
            ui.hint("Включайте, только если в игре фигура поворачивается касанием. ИИ показывает до трёх ходов сразу, по номерам.");
        }
        ui.cardEnd();
        ui.enabled = was;
    }

    // Ручная доска 5×5 для локальной подсказки в режиме «Муравьи в ловушке».
    private final boolean[] manualTrapOpened = new boolean[25];
    private boolean manualTrapCreate = false;
    private int manualTrapScheme = 1;

    private void manualTrapCard(Ui ui) {
        ui.cardBegin();
        ui.heading("Муравьи в ловушке — ручной режим");
        ui.hint("Отметьте открытые клетки на поле 5×5. Подсказка рассчитывается на устройстве, без сервера.");
        ui.row(1,1);
        ui.cell(0); if (ui.buttonOn("Избегать", Ui.CHIP, !manualTrapCreate)) manualTrapCreate = false;
        ui.cell(1); if (ui.buttonOn("Создать линии", Ui.CHIP, manualTrapCreate)) manualTrapCreate = true;
        ui.rowEnd();
        if (manualTrapCreate) {
            ui.label("Номер схемы (1–8)", Ui.T_SMALL, false, Theme.INK2);
            String v = ui.numField("trap-manual-scheme", String.valueOf(manualTrapScheme), null, false, 1);
            try { manualTrapScheme = Math.max(1, Math.min(8, Integer.parseInt(v))); } catch (Exception ignored) { manualTrapScheme = 1; }
        }
        float gap = 4f;
        float cellW = (ui.w - gap * 4) / 5f;
        for (int row = 0; row < 5; row++) for (int col = 0; col < 5; col++) {
            int i = row * 5 + col;
            float bx = ui.x + col * (cellW + gap), by = ui.y + row * 38f;
            if (ui.btn(bx, by, cellW, 34f, manualTrapOpened[i] ? "О" : "·", 0, Ui.CHIP, true, manualTrapOpened[i], Ui.T_BODY)) manualTrapOpened[i] = !manualTrapOpened[i];
        }
        ui.y += 5 * 38f + ui.gap;
        ui.row(1,1);
        ui.cell(0); if (ui.button("Очистить", Ui.SECONDARY)) java.util.Arrays.fill(manualTrapOpened, false);
        ui.cell(1); if (ui.button("Рассчитать", Ui.PRIMARY)) core.ai.solveTrapManually(manualTrapOpened.clone(), manualTrapCreate, manualTrapScheme);
        ui.rowEnd();
        ui.cardEnd();
    }

    // Локальный ручной ввод цветочной доски: работает без сервера и OCR.
    private final String[] flowerColors = {"", "white", "blue", "purple", "yellow", "red"};
    private final String[] flowerMarks = {"·", "Б", "С", "Ф", "Ж", "К"};
    private final java.util.ArrayList<Object> manualFlowerBoard = new java.util.ArrayList<Object>();
    private String manualFlowerUnit = "scout";

    private void manualFlowerCard(Ui ui) {
        if (manualFlowerBoard.isEmpty()) for (int i = 0; i < 35; i++) manualFlowerBoard.add(null);
        ui.cardBegin();
        ui.heading("Цветочная доска — ручной режим");
        ui.hint("Работает без интернета и распознавания. Нажимайте клетки, чтобы выбрать цвет: пусто → белый → синий → фиолетовый → жёлтый → красный.");
        ui.row(1,1,1);
        ui.cell(0); if (ui.buttonOn("Разведчик", Ui.CHIP, true) && !"scout".equals(manualFlowerUnit)) manualFlowerUnit = "scout";
        ui.cell(1); if (ui.buttonOn("Боец", Ui.CHIP, true) && !"fighter".equals(manualFlowerUnit)) manualFlowerUnit = "fighter";
        ui.cell(2); if (ui.buttonOn("Стрелок", Ui.CHIP, true) && !"shooter".equals(manualFlowerUnit)) manualFlowerUnit = "shooter";
        ui.rowEnd();
        float gap = 4f;
        float cellW = (ui.w - gap * 6) / 7f;
        for (int row = 0; row < 5; row++) {
            for (int col = 0; col < 7; col++) {
                int i = row * 7 + col;
                String value = manualFlowerBoard.get(i) == null ? "" : String.valueOf(manualFlowerBoard.get(i));
                int state = 0;
                for (int k = 1; k < flowerColors.length; k++) if (flowerColors[k].equals(value)) state = k;
                String mark = flowerMarks[state];
                float bx = ui.x + col * (cellW + gap);
                float by = ui.y + row * 38f;
                if (ui.btn(bx, by, cellW, 34f, mark, 0, Ui.CHIP, true, state != 0, Ui.T_BODY)) {
                    int next = (state + 1) % flowerColors.length;
                    manualFlowerBoard.set(i, next == 0 ? null : flowerColors[next]);
                }
            }
        }
        ui.y += 5 * 38f + ui.gap;
        ui.row(1,1);
        ui.cell(0);
        if (ui.button("Очистить", Ui.SECONDARY)) for (int i = 0; i < 35; i++) manualFlowerBoard.set(i, null);
        ui.cell(1);
        if (ui.button("Рассчитать", Ui.PRIMARY)) core.ai.solveFlowerManually(manualFlowerUnit, new java.util.ArrayList<Object>(manualFlowerBoard));
        ui.rowEnd();
        ui.cardEnd();
    }

    // Ручной ввод поля Тетрамино 9×9 и трёх фигур-пресетов.
    private final boolean[] manualTetraBoard = new boolean[81];
    private final int[] manualTetraPieces = {1, 2, 3};
    private final String[] tetraPieceNames = {"нет", "квадрат", "линия", "угол", "Т-фигура"};
    private void manualTetraCard(Ui ui) {
        ui.cardBegin();
        ui.heading("Тетрамино — ручной режим");
        ui.hint("Отметьте занятые клетки поля. Для каждого слота выберите форму из списка. Это локальная подсказка, не распознавание экрана.");
        ui.label("Фигуры в трёх слотах", Ui.T_BODY, true, Theme.INK2);
        ui.row(1,1,1);
        for (int i = 0; i < 3; i++) {
            final int slot = i;
            ui.cell(i);
            if (ui.button(tetraPieceNames[manualTetraPieces[i]], Ui.CHIP)) manualTetraPieces[slot] = (manualTetraPieces[slot] + 1) % tetraPieceNames.length;
        }
        ui.rowEnd();
        float gap = 3f, cellW = (ui.w - gap * 8) / 9f;
        for (int row = 0; row < 9; row++) for (int col = 0; col < 9; col++) {
            final int index = row * 9 + col;
            float bx = ui.x + col * (cellW + gap), by = ui.y + row * 34f;
            if (ui.btn(bx, by, cellW, 31f, manualTetraBoard[index] ? "■" : "·", 0, Ui.CHIP, true, manualTetraBoard[index], Ui.T_BODY)) manualTetraBoard[index] = !manualTetraBoard[index];
        }
        ui.y += 9 * 34f + ui.gap;
        ui.row(1,1);
        ui.cell(0);
        if (ui.button("Очистить поле", Ui.SECONDARY)) java.util.Arrays.fill(manualTetraBoard, false);
        ui.cell(1);
        if (ui.button("Рассчитать", Ui.PRIMARY)) {
            int[][][] shapes = new int[3][][];
            int[][][] presets = {
                null,
                {{0,0},{0,1},{1,0},{1,1}},
                {{0,0},{0,1},{0,2}},
                {{0,0},{1,0},{1,1}},
                {{0,0},{0,1},{0,2},{1,1}}
            };
            for (int i = 0; i < 3; i++) if (manualTetraPieces[i] > 0) shapes[i] = presets[manualTetraPieces[i]];
            core.ai.solveTetraManually(manualTetraBoard.clone(), shapes, false);
        }
        ui.rowEnd();
        ui.cardEnd();
    }

    // Ручной ввод сортировки: 8 колб по 4 ячейки, без OCR и сети.
    private final char[][] manualSortCells = new char[8][4];
    private final char[] sortColors = {' ', 'a', 'b', 'c', 'd', 'e', 'f'};
    private final String[] sortMarks = {"·", "К", "О", "Ж", "З", "С", "Ф"};
    private void manualSortCard(Ui ui) {
        ui.cardBegin();
        ui.heading("Сортировка колб — ручной режим");
        ui.hint("Заполните видимые слои в каждой колбе. Нажатие циклически меняет цвет. Порядок слоёв: снизу вверх.");
        float gap = 4f, cellW = (ui.w - gap * 7) / 8f;
        for (int layer = 3; layer >= 0; layer--) {
            for (int flask = 0; flask < 8; flask++) {
                int f = flask, l = layer;
                char value = manualSortCells[f][l];
                int state = 0;
                for (int k = 1; k < sortColors.length; k++) if (sortColors[k] == value) state = k;
                float bx = ui.x + flask * (cellW + gap), by = ui.y + (3 - layer) * 38f;
                if (ui.btn(bx, by, cellW, 34f, sortMarks[state], 0, Ui.CHIP, true, state != 0, Ui.T_BODY)) {
                    manualSortCells[f][l] = sortColors[(state + 1) % sortColors.length];
                }
            }
        }
        ui.y += 4 * 38f + ui.gap;
        ui.row(1,1);
        ui.cell(0);
        if (ui.button("Очистить", Ui.SECONDARY)) for (int f = 0; f < 8; f++) java.util.Arrays.fill(manualSortCells[f], ' ');
        ui.cell(1);
        if (ui.button("Рассчитать", Ui.PRIMARY)) {
            String[] flasks = new String[8];
            for (int f = 0; f < 8; f++) {
                StringBuilder value = new StringBuilder();
                for (int l = 0; l < 4; l++) if (manualSortCells[f][l] != ' ') value.append(manualSortCells[f][l]);
                flasks[f] = value.toString();
            }
            core.ai.solveSortManually(flasks, 4);
        }
        ui.rowEnd();
        ui.cardEnd();
    }

    private void autoCard(Ui ui) {
        AiHelper ai = core.ai;
        ui.cardBegin();
        ui.heading("Обновление");
        ai.autoRefresh = ui.toggle("Обновлять подсказки сами", ai.autoRefresh);
        ui.hint(ai.autoRefresh ? "ИИ сам смотрит на экран и обновляет метки (не больше " + AiHelper.AUTO_MAX + " раз подряд). Нажимаете вы."
            : "Метки появляются по кнопке «Подсказать».");
        if (ai.autoRefresh) {
            ui.label("Каждые " + ai.refreshSec + " с", Ui.T_BODY, false, Theme.INK2);
            ai.refreshSec = Math.round(ui.slider("airefresh", ai.refreshSec, 3, 15, 1));
        }
        ui.cardEnd();
    }

    private void condCard(Ui ui) {
        AiHelper ai = core.ai;
        AiAccess acc = ai.access();
        ui.cardBegin();
        ui.heading("Что нужно");
        boolean cap = pf.captureRunning();
        check(ui, "Захват экрана", cap, cap ? "Включён: ИИ видит экран игры" : "Выключен: ИИ не видит игру");
        if (!cap && ui.button("Включить захват", Icons.PLAY, Ui.SECONDARY, 44)) pf.captureStart();
        boolean mod = pf.modRunning();
        check(ui, "МОД", mod, mod ? "Включён: метки рисуются поверх игры" : "Выключен: включите на главном экране");
        boolean brain = ai.brain().ready();
        check(ui, "ИИ-сервер: " + ai.brain().name(), brain, brain ? "Адрес задан; распознавание проверяется отдельно" : ai.brain().notReadyReason());
        check(ui, "Тариф: " + acc.planName(), acc.allowed(), acc.describe());
        ui.space(6);
        if (ui.buttonOn(core.net.busy() ? "Проверяю…" : "Проверить связь с ИИ-сервером", Ui.SECONDARY, !core.net.busy())) core.net.start();
        for (String ln : core.net.lines()) ui.label(ln, Ui.T_SMALL, false, Theme.INK2);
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
                core.ai.clear();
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

    private void tariffCard(Ui ui) {
        ui.cardBegin();
        ui.heading("Тариф");
        ui.body("Сейчас ИИ-подсказки бесплатные: " + AiAccess.FREE_STEPS_PER_DAY + " запросов в сутки. Платный тариф без ограничений появится позже.");
        if (ui.button("Платный тариф", Ui.SECONDARY)) pf.toast("Платный тариф появится позже");
        ui.cardEnd();
    }

    private void noteCard(Ui ui) {
        ui.cardBegin();
        ui.heading("Как это работает");
        ui.doc(new String[] {
            "- Вы открываете игру и нажимаете «Подсказать» (в панели или в уведомлении). ИИ смотрит на экран и рисует метки с номерами: куда нажать и куда перетащить.",
            "- Приложение ничего не нажимает за вас и не управляет игрой. Метки не мешают нажимать: касания проходят сквозь них.",
            "- Кадр игры отправляется на ваш ИИ-сервер для разбора и на телефоне не сохраняется.",
        });
        ui.cardEnd();
    }
}
