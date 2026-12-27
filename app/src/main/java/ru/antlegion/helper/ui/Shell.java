package ru.antlegion.helper.ui;

import ru.antlegion.helper.core.CalcTexts;

/**
 * Оболочка приложения: шапка, главный экран, настройки и переходы между инструментами.
 * Одна и та же оболочка работает и в окне приложения, и в плавающей панели МОД.
 */
public final class Shell implements Ui.Screen {
    /** Что оболочке нужно от Android (разное для окна приложения и панели МОД). */
    public interface Platform {
        boolean isOverlay();

        void openUrl(String url);

        void toast(String text);

        boolean modRunning();

        boolean overlayAllowed();

        /** Запустить МОД (в окне приложения: проверить разрешения, запустить сервис, свернуться). */
        void modStart();

        void modStop();

        /** Панель МОД: свернуть в шарик. */
        void collapse();

        void requestOverlayPermission();

        void requestBatterySettings();

        /** Проверить наличие обновления приложения. */
        void checkUpdates();

        String version();

        /** Буфер обмена (для экспорта/импорта «Цветочной доски»). */
        void copyText(String text);

        String pasteText();

        /** Захват экрана: идёт ли он, запуск (системный запрос), остановка, снимок в галерею, состояние для показа. */
        boolean captureRunning();

        void captureStart();

        void captureStop();

        void captureSnapshot();

        String captureStatus();

        /** Стереть все снимки экрана, сохранённые приложением. */
        void captureDeleteSnapshots();
    }

    public static final int HOME = 0, CALC = 1, TETRA = 2, SETTINGS = 3, TRAP = 4, FLOWER = 5, AI = 6, SORT = 7, HEX = 8, AMBER = 9, LEGACY = 10, ADV = 11;
    public static final float HEADER_H = 50f;

    private final AppCore core;
    private final Platform pf;
    private final CalcScreen calc;
    private final TetraScreen tetra;
    private final TrapScreen trap;
    private final FlowerScreen flower;
    private final AiScreen ai;
    private final SortScreen sort;
    private final HexScreen hex;
    private final AmberScreen amber;
    private final LegacyScreen legacy;
    private final AdvScreen adv;
    public int screen = HOME;
    private boolean backReq;
    private String lastSettings = "";

    public Shell(AppCore core, Platform pf) {
        this.core = core;
        this.pf = pf;
        this.calc = new CalcScreen(core);
        this.tetra = new TetraScreen(core);
        this.trap = new TrapScreen(core);
        this.flower = new FlowerScreen(core, pf);
        this.ai = new AiScreen(core, pf);
        this.sort = new SortScreen(core, this);
        this.hex = new HexScreen(core, pf);
        this.amber = new AmberScreen(core);
        this.legacy = new LegacyScreen(core);
        this.adv = new AdvScreen(core, this);
        lastSettings = core.settings.encode();
    }

    public TetraScreen tetraScreen() {
        return tetra;
    }

    public TrapScreen trapScreen() {
        return trap;
    }

    public FlowerScreen flowerScreen() {
        return flower;
    }

    public void open(int s) {
        screen = s;
    }

    private boolean childModal() {
        switch (screen) {
            case CALC: return calc.modalOpen();
            case TETRA: return tetra.modalOpen();
            case TRAP: return trap.modalOpen();
            case FLOWER: return flower.modalOpen();
            case SORT: return sort.modalOpen();
            case HEX: return hex.modalOpen();
            case AMBER: return amber.modalOpen();
            case LEGACY: return legacy.modalOpen();
            case ADV: return adv.modalOpen();
            default: return false;
        }
    }

    /** Можно ли «вернуться» внутри оболочки (закрыть окно или уйти на главный экран). */
    public boolean canGoBack() {
        return screen != HOME || childModal();
    }

    public void requestBack() {
        backReq = true;
        core.invalidate();
    }

    /** {название, категория, статус на сайте, описание, экран (0 — пока нет в приложении)} — как на главной странице сайта. */
    private static final String[][] TOOLS = {
        {"Калькулятор постройки войск", "Продвинутый калькулятор", "Тестирование",
            "Прокачивайте войска без лишних трат: калькулятор покажет ресурсы и ускорения для закрытия бафа на пне.", "1"},
        {"Мудрость муравьев: тетрамино", "Тактическая игра", "Готово",
            "Собирайте тетрамино, просчитывайте ходы и тренируйте тактическое мышление в коротких увлекательных партиях.", "2"},
        {"Муравьи в ловушке", "Тактическая игра", "Готово",
            "Соберите линии из пяти клеток, избегайте ловушек и проверьте, насколько далеко заведёт вас стратегия.", "4"},
        {"Цветочная Доска", "Конструктор узоров", "Готово",
            "Находите сильные комбинации и расставляйте цветы на доске так, чтобы каждый ход работал на результат.", "5"},
        {"Наследия Ant Legion", "Справочник наследий", "Готово",
            "Подберите наследия под свою армию: быстрый поиск, фильтры и готовые ориентиры для стратегии.", "10"},
        {"AI-помощник Приключений", "AI-помощник прохождения", "Тестирование",
            "AI-помощник подскажет лучший ход в «Приключениях», поможет пройти сложные этапы и не терять темп.", "11"},
        {"Сортировка Колб", "Головоломка", "Тестирование",
            "Разливайте цвета по колбам, находите идеальную последовательность ходов и решайте головоломку без спешки.", "7"},
        {"Уничтожение блоков", "Головоломка", "Тестирование",
            "Планируйте расширение на поле из шестиугольных плит: точный расчёт ходов и больше контроля над каждым решением.", "8"},
        {"Симулятор получения наследий", "Симулятор", "Тестирование",
            "Узнайте, какие наследия можно получить в Пещере развития, и испытайте удачу в симуляторе.", "9"},
    };

    // ------------------------------------------------------------------ кадр

    @Override
    public void frame(Ui ui) {
        if (backReq) {
            backReq = false;
            if (screen == CALC && calc.modalOpen()) calc.closeModal(ui);
            else if (screen == TETRA && tetra.modalOpen()) tetra.closeModal();
            else if (screen == TRAP && trap.modalOpen()) trap.closeModal();
            else if (screen == FLOWER && flower.modalOpen()) flower.closeModal(ui);
            else if (screen == SORT && sort.modalOpen()) sort.closeModal();
            else if (screen == HEX && hex.modalOpen()) hex.closeModal(ui);
            else if (screen == AMBER && amber.modalOpen()) amber.closeModal(ui);
            else if (screen == LEGACY && legacy.modalOpen()) legacy.closeModal();
            else if (screen == ADV && adv.modalOpen()) adv.closeModal();
            else if (screen != HOME) screen = HOME;
        }
        boolean overlay = pf.isOverlay();
        if (overlay) {
            ui.fillRRect(0, 0, ui.W, ui.H, 18f, Theme.BG);
            ui.strokeRRect(0.75f, 0.75f, ui.W - 1.5f, ui.H - 1.5f, 18f, 1.5f, Theme.LINE_STRONG);
        } else {
            ui.fillRect(0, 0, ui.W, ui.H, Theme.BG);
        }
        header(ui, overlay);
        ui.x = 12;
        ui.w = ui.W - 24;
        ui.y = HEADER_H + 4;
        ui.enabled = true;
        ai_bar = aiTaskOf(screen) != null && ui.keypadH() == 0f;
        ui.bottomReserve = ai_bar ? AI_BAR_H : 0f;
        switch (screen) {
            case CALC: calc.frame(ui); break;
            case TETRA: tetra.frame(ui); break;
            case TRAP: trap.frame(ui); break;
            case FLOWER: flower.frame(ui); break;
            case AI: ai.frame(ui); break;
            case SORT: sort.frame(ui); break;
            case HEX: hex.frame(ui); break;
            case AMBER: amber.frame(ui); break;
            case LEGACY: legacy.frame(ui); break;
            case ADV: adv.frame(ui); break;
            case SETTINGS: settings(ui); break;
            default: home(ui); break;
        }
        ui.bottomReserve = 0f;
        if (ai_bar && !childModal()) aiBar(ui, aiTaskOf(screen));
        String sig = core.settings.encode();
        if (!sig.equals(lastSettings)) {
            lastSettings = sig;
            core.invalidate();
        }
    }

    private static final float AI_BAR_H = 56f;
    private boolean ai_bar;

    private static ru.antlegion.helper.ai.AiTask aiTaskOf(int s) {
        switch (s) {
            case CALC: return ru.antlegion.helper.ai.AiTask.CALC;
            case TETRA: return ru.antlegion.helper.ai.AiTask.TETRA;
            case TRAP: return ru.antlegion.helper.ai.AiTask.TRAP;
            case FLOWER: return ru.antlegion.helper.ai.AiTask.FLOWER;
            case SORT: return ru.antlegion.helper.ai.AiTask.SORT;
            case HEX: return ru.antlegion.helper.ai.AiTask.HEX;
            case AMBER: return ru.antlegion.helper.ai.AiTask.AMBER;
            case LEGACY: return ru.antlegion.helper.ai.AiTask.LEGACY;
            case ADV: return ru.antlegion.helper.ai.AiTask.ADV;
            default: return null;
        }
    }

    /** Нижняя полоса на каждом экране инструмента: открывает «ИИ-подсказки» с уже выбранной игрой. */
    private void aiBar(Ui ui, ru.antlegion.helper.ai.AiTask task) {
        float y = ui.H - AI_BAR_H;
        ui.fillRect(0, y, ui.W, AI_BAR_H, Theme.PANEL);
        ui.fillRect(0, y, ui.W, 1f, Theme.LINE);
        ui.enabled = true;
        if (ui.btn(12, y + 8, ui.W - 24, AI_BAR_H - 16, "ИИ-подсказка по экрану", Icons.STAR, Ui.PRIMARY, true, false, Ui.T_BODY)) {
            core.ai.task = task;
            open(AI);
        }
        ui.tagLast("aibar");
    }

    private String title() {
        switch (screen) {
            case CALC: return "Калькулятор войск";
            case TETRA: return "Тетрамино";
            case TRAP: return "Муравьи в ловушке";
            case FLOWER: return "Цветочная доска";
            case AI: return "ИИ-подсказки";
            case SORT: return "Сортировка колб";
            case HEX: return "Уничтожение блоков";
            case AMBER: return "Симулятор наследий";
            case LEGACY: return "Наследия Ant Legion";
            case ADV: return "Помощник Приключений";
            case SETTINGS: return "Настройки МОД";
            default: return Config.APP_NAME;
        }
    }

    private void header(Ui ui, boolean overlay) {
        boolean on = !childModal();
        ui.fillRect(overlay ? 2 : 0, overlay ? 2 : 0, ui.W - (overlay ? 4 : 0), HEADER_H - (overlay ? 2 : 0), Theme.PANEL);
        ui.fillRect(0, HEADER_H - 1, ui.W, 1f, Theme.LINE);
        float bs = 40f, by = (HEADER_H - bs) / 2f + (overlay ? 1 : 0);
        float left = 8f;
        if (screen != HOME) {
            if (ui.btn(left, by, bs, bs, null, Icons.BACK, Ui.GHOST, on, false, Ui.T_BODY)) screen = HOME;
        } else {
            ui.fillCircle(left + bs / 2f, HEADER_H / 2f, 17f, Theme.AMBER);
            Icons.ant(ui, left + bs / 2f, HEADER_H / 2f, 26f, Theme.ON_AMBER);
        }
        left += bs + 4;
        float right = ui.W - 8f;
        if (overlay) {
            right -= bs;
            if (ui.btn(right, by, bs, bs, null, Icons.POWER, Ui.GHOST, on, false, Ui.T_BODY)) pf.modStop();
            right -= bs;
            if (ui.btn(right, by, bs, bs, null, Icons.COLLAPSE, Ui.GHOST, on, false, Ui.T_BODY)) pf.collapse();
            right -= bs;
            boolean big = core.settings.panelSize >= 2;
            if (ui.btn(right, by, bs, bs, null, big ? Icons.SHRINK : Icons.EXPAND, Ui.GHOST, on, false, Ui.T_BODY)) {
                core.settings.panelSize = (core.settings.panelSize + 1) % 3;
            }
            ui.setDragZone(left, 0, Math.max(0, right - left), HEADER_H);
        } else if (screen == HOME) {
            right -= bs;
            if (ui.btn(right, by, bs, bs, null, Icons.GEAR, Ui.GHOST, on, false, Ui.T_BODY)) screen = SETTINGS;
        }
        float tw = Math.max(40, right - left - 4);
        String t = title();
        float sz = Widgets.fit(ui, t, tw, Ui.T_BIG, true);
        ui.textMid(t, left, HEADER_H / 2f, sz, true, Theme.INK);
    }

    // ------------------------------------------------------------------ главный экран

    private void badge(Ui ui, float x, float y, String status) {
        int bg = Theme.ST_DEV_BG, fg = Theme.ST_DEV_TX;
        if ("Готово".equals(status)) {
            bg = Theme.ST_READY_BG;
            fg = Theme.ST_READY_TX;
        } else if ("Тестирование".equals(status)) {
            bg = Theme.ST_TEST_BG;
            fg = Theme.ST_TEST_TX;
        }
        float w = ui.textW(status, 11f, true) + 16;
        ui.fillRRect(x - w, y, w, 20, 10, bg);
        ui.textC(status, x - w / 2f, y + 10, 11f, true, fg);
    }

    private void home(Ui ui) {
        float h = ui.availH() - ui.y;
        ui.scrollBegin("home", h);
        if (!pf.isOverlay()) modCard(ui);
        aiCard(ui);
        // Карточки инструментов временно скрыты; исходные экраны и логика сохранены.
        if (false) {
        ui.heading("Инструменты");
        for (int i = 0; i < TOOLS.length; i++) {
            String[] t = TOOLS[i];
            int target = Integer.parseInt(t[4]);
            boolean live = target != 0;
            float tw = ui.w - 24;
            float lh1 = ui.textHeight(t[0], tw - 96, Ui.T_BODY, true);
            String desc = live ? t[3] : t[3] + "\nСкоро в приложении.";
            float lh2 = ui.textHeight(desc, tw, Ui.T_SMALL + 0.5f, false);
            float ch = 12 + Math.max(lh1, 22f) + 16 + lh2 + 12;
            boolean click = ui.btn(ui.x, ui.y, ui.w, ch, null, 0, Ui.SECONDARY, live, false, Ui.T_BODY);
            ui.tagLast(t[0]);
            float cx = ui.x + 12, cy = ui.y + 12;
            for (String ln : ui.wrap(t[0], tw - 96, Ui.T_BODY, true)) {
                ui.text(ln, cx, cy, Ui.T_BODY, true, live ? Theme.INK : Theme.MUTED);
                cy += Ui.lineH(Ui.T_BODY);
            }
            badge(ui, ui.x + ui.w - 10, ui.y + 11, t[2]);
            cy = ui.y + 12 + Math.max(lh1, 22f);
            ui.text(t[1], cx, cy, Ui.T_SMALL, false, Theme.ACCENT_TEXT);
            cy += 16;
            for (String ln : ui.wrap(desc, tw, Ui.T_SMALL + 0.5f, false)) {
                ui.text(ln, cx, cy, Ui.T_SMALL + 0.5f, false, Theme.INK2);
                cy += Ui.lineH(Ui.T_SMALL + 0.5f);
            }
            ui.y += ch + 8;
            if (click) screen = target;
        }
        }
        ui.space(4);
        captureCard(ui);
        ui.cardBegin();
        ui.heading("Подписка и доступ");
        ui.body("Оплата подписки — только через браузер на сайте. Аккаунты и доступы появятся позже.");
        if (ui.button("Открыть страницу подписки", Ui.SECONDARY)) {
            if (Config.SUBSCRIBE_URL.length() == 0) pf.toast("Оплата подписки появится позже");
            else pf.openUrl(Config.SUBSCRIBE_URL);
        }
        ui.cardEnd();
        if (!pf.isOverlay()) helpCard(ui);
        ui.label(CalcTexts.FOOTER_COPY, Ui.T_SMALL, true, Theme.MUTED);
        ui.label("Версия " + pf.version() + ". Неофициальное приложение для игроков, не связано с разработчиками игры.", Ui.T_SMALL, false, Theme.MUTED);
        ui.space(20);
        ui.scrollEnd();
    }

    private void aiCard(Ui ui) {
        boolean on = core.ai.showing();
        ui.cardBegin(Theme.PANEL, on ? Theme.LEAF : Theme.AMBER_EDGE);
        ui.heading("ИИ-подсказки");
        ui.body("ИИ смотрит на экран игры и рисует поверх неё, что и куда нажать: Тетрамино, калькулятор войск, ловушка, "
            + "цветочная доска, сортировка колб, приключения. Нажимаете вы сами — приложение ничего не нажимает. Сначала бесплатно.");
        String st = core.ai.status();
        if ((on || core.ai.busy()) && st.length() > 0) ui.label(st, Ui.T_SMALL, true, Theme.LEAF_INK);
        if (ui.button("Открыть ИИ-подсказки", Icons.STAR, Ui.PRIMARY, 48)) screen = AI;
        ui.cardEnd();
    }

    private void captureCard(Ui ui) {
        boolean on = pf.captureRunning();
        ui.cardBegin(Theme.PANEL, on ? Theme.LEAF : Theme.LINE);
        ui.heading("Захват экрана");
        ui.body("Приложение получает картинку экрана — ИИ по ней понимает, что происходит в игре. "
            + "Кадры остаются на телефоне и никуда не отправляются.");
        String st = pf.captureStatus();
        if (st != null && st.length() > 0) ui.label(st, Ui.T_SMALL, true, on ? Theme.LEAF_INK : Theme.MUTED);
        if (!on) {
            if (ui.button("Включить захват", Icons.PLAY, Ui.PRIMARY, 48)) pf.captureStart();
            ui.hint("Android спросит разрешение — выберите «Весь экран». Игры с защитой от записи могут показывать чёрный кадр.");
        } else {
            ui.row(1.2f, 1f);
            ui.cell(0);
            if (ui.button("Снимок в галерею", Ui.SECONDARY)) pf.captureSnapshot();
            ui.cell(1);
            if (ui.button("Выключить", Ui.DANGER)) pf.captureStop();
            ui.rowEnd();
        }
        if (ui.button("Удалить сохранённые снимки", Ui.GHOST)) pf.captureDeleteSnapshots();
        ui.hint("Снимки удаляются сами через сутки. ИИ-подсказки кадры на телефоне не сохраняют.");
        ui.cardEnd();
    }

    private void modCard(Ui ui) {
        boolean running = pf.modRunning();
        ui.cardBegin(Theme.PANEL, running ? Theme.LEAF : Theme.AMBER_EDGE);
        ui.heading("МОД поверх игры");
        if (running) {
            ui.label("МОД работает: над экраном висит полупрозрачный шарик. Откройте игру и коснитесь шарика — инструменты откроются поверх игры.",
                Ui.T_BODY, false, Theme.LEAF_INK);
            if (ui.button("Остановить МОД", Icons.POWER, Ui.SECONDARY, 48)) pf.modStop();
        } else {
            ui.body("Нажмите «МОД»: приложение свернётся, а поверх экрана появится полупрозрачный круглый шарик. Он остаётся поверх игры, "
                + "а по касанию открывает все инструменты.");
            if (ui.button("МОД", Icons.ANT, Ui.PRIMARY, 64)) pf.modStart();
            if (!pf.overlayAllowed()) {
                ui.label("Нужно разрешение «Поверх других приложений» — при первом нажатии откроются настройки телефона.",
                    Ui.T_SMALL, false, Theme.WARN_TX);
            }
        }
        ui.cardEnd();
    }

    private void helpCard(Ui ui) {
        ui.cardBegin();
        ui.heading("Если МОД пропадает в игре");
        ui.doc(new String[] {
            "- Не закрывайте уведомление «МОД работает» — оно держит шарик живым.",
            "- Для Ant Helper в настройках телефона выберите батарею «Без ограничений» и разрешите работу в фоне и автозапуск.",
            "- На Xiaomi, Huawei, Oppo, Samsung закрепите приложение в списке недавних (значок замка).",
            "- Если шарик всё же пропал — откройте Ant Helper и снова нажмите «МОД».",
        });
        if (ui.button("Настройки батареи", Ui.SECONDARY)) pf.requestBatterySettings();
        ui.space(8);
        ui.heading("Техническая поддержка");
        ui.body("Если возникли вопросы или приложение работает неправильно — напишите нам на почту:");
        ui.label(Config.SUPPORT_EMAIL, Ui.T_BODY, true, Theme.ACCENT_TEXT);
        if (ui.button("Написать в поддержку", Ui.SECONDARY)) {
            pf.openUrl("mailto:" + Config.SUPPORT_EMAIL + "?subject=MIVIX%20-%20техническая%20поддержка");
        }
        ui.cardEnd();
    }

    // ------------------------------------------------------------------ настройки МОД

    private void settings(Ui ui) {
        AppCore.Settings st = core.settings;
        float h = ui.availH() - ui.y;
        ui.scrollBegin("settings", h);
        ui.cardBegin();
        ui.heading("Вид");
        boolean dark = ui.toggle("Тёмная тема", st.dark);
        if (dark != st.dark) {
            st.dark = dark;
            core.applyTheme();
        }
        ui.cardEnd();

        ui.cardBegin();
        ui.heading("Шарик");
        ui.label("Прозрачность шарика: " + (100 - st.bubbleAlpha) + "%", Ui.T_BODY, false, Theme.INK2);
        st.bubbleAlpha = 125 - Math.round(ui.slider("balpha", 125 - st.bubbleAlpha, 25, 100, 5));
        ui.label("Размер платформы: " + st.bubbleSize, Ui.T_BODY, false, Theme.INK2);
        st.bubbleSize = Math.round(ui.slider("bsize", st.bubbleSize, 36, 64, 2));
        ui.hint("Всю платформу можно перетаскивать пальцем за любое место; положение запоминается. Касание без движения открывает меню.");
        ui.cardEnd();

        ui.cardBegin();
        ui.heading("Панель инструментов");
        ui.label("Размер панели", Ui.T_BODY, false, Theme.INK2);
        st.panelSize = ui.segmented(new String[] {"Компактная", "Средняя", "Большая"}, st.panelSize);
        ui.label("Прозрачность панели: " + (100 - st.panelAlpha) + "%", Ui.T_BODY, false, Theme.INK2);
        st.panelAlpha = 150 - Math.round(ui.slider("palpha", 150 - st.panelAlpha, 50, 100, 5));
        ui.hint("Чем меньше непрозрачность, тем лучше видно игру под панелью. Размер можно менять и кнопкой в шапке панели.");
        ui.cardEnd();

        if (!pf.isOverlay()) {
            ui.cardBegin();
            ui.heading("Обновления");
            ui.body("Проверить наличие новой версии MIVIX и установить её через системный установщик Android.");
            if (ui.button("Проверить обновления", Ui.PRIMARY)) pf.checkUpdates();
            ui.cardEnd();

            ui.cardBegin();
            ui.heading("Разрешения");
            ui.label(pf.overlayAllowed() ? "«Поверх других приложений»: разрешено" : "«Поверх других приложений»: не разрешено",
                Ui.T_BODY, true, pf.overlayAllowed() ? Theme.LEAF_INK : Theme.WARN_TX);
            if (!pf.overlayAllowed() && ui.button("Дать разрешение", Ui.PRIMARY)) pf.requestOverlayPermission();
            if (ui.button("Настройки батареи", Ui.SECONDARY)) pf.requestBatterySettings();
            ui.cardEnd();
        }
        ui.space(20);
        ui.scrollEnd();
    }
}
