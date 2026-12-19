package ru.antlegion.helper.core;

/**
 * Все тексты страницы «Мудрость муравьёв: тетрамино» (index.html + tetramino.js) для приложения.
 * Без Android, Java 8. Тексты, где в вебе сказано про пробел, в приложении заменены на кнопку ⏸
 * (на телефоне клавиатуры нет).
 *
 * Формат INSTRUCTION (массив строк, каждая строка — один блок):
 *   "# Заголовок"          — заголовок раздела
 *   "## Подзаголовок"      — подзаголовок (название кнопки в разделе «Управление»)
 *   "1. Текст"             — пункт нумерованного списка (номер уже в тексте; жирная часть до « — » отдельно не размечена)
 *   "• Текст"              — пункт маркированного списка
 *   "T: a | b | c"         — строка таблицы; первая строка таблицы — шапка
 *   всё остальное          — обычный абзац
 */
public final class TetraTexts {
    private TetraTexts() { }

    // ---------------------------------------------------------------- заголовки
    public static final String PAGE_TITLE = "Мастер тетрамино — решатель головоломки «Мудрость муравьёв»";
    public static final String EYEBROW = "Мудрость муравьёв";
    public static final String HEADING = "Тетрамино";
    public static final String SCORE_LABEL = "Очки";

    // ---------------------------------------------------------------- подсказки-шаги под полем
    public static final String[] STEPS = {
        "Отметьте на поле занятые клетки — так, как в игре.",
        "Нажмите на фигуры под полем и выберите те, что выпали.",
        "Нажмите ▶ — AI подсветит, куда ставить каждую фигуру."
    };

    // ---------------------------------------------------------------- подписи кнопок и элементов
    public static final String HOME = "Главная";
    public static final String ZOOM_OUT = "Уменьшить";
    public static final String ZOOM_IN = "Увеличить";
    public static final String SETTINGS = "Настройки";
    public static final String NEW_GAME = "Новая игра";
    public static final String REPEAT = "Повтор";
    public static final String REPEAT_DISABLED_TITLE = "Нет сохранённых состояний для повторения";
    public static final String REPEAT_ENABLED_TITLE = "Повтор: вернуть состояние до последнего размещения";
    public static final String HELP = "Инструкция";
    public static final String CLOSE = "Закрыть";
    public static final String BOARD_TITLE = "Игровое поле. Коснитесь квадрата, чтобы добавить или удалить блок.";
    public static final String DECK_TITLE = "Фигуры, которые у вас есть в наличии. Нажмите на фигуру, чтобы выбрать другие.";

    public static final String PLAY_PAUSE = "Пауза";
    public static final String PLAY_RESUME = "Продолжить";
    public static final String PLAY_START = "Выставить (запустить AI)";

    public static final String[] SLOT_NAMES = {"янтарная", "зелёная", "голубая"};

    /** «Ход: 2 / 3» */
    public static String moveCounter(int shown, int total) {
        return "Ход: " + shown + " / " + total;
    }

    // ---------------------------------------------------------------- окно выбора фигур
    public static final String PIECES_TITLE = "Выберите до 3 фигур";
    public static final String PIECES_TRAY_LABEL = "Ваши фигуры:";
    public static final String PIECES_PLACE = "Разместить и запустить AI";

    public static String piecesCounter(int n) {
        return n + "/3";
    }

    /** подпись ячейки колоды: «Фигура 2: Квадрат. Нажмите, чтобы выбрать другие фигуры» */
    public static String deckSlotLabel(int slot, String pieceNameOrNull) {
        if (pieceNameOrNull == null) return "Фигура " + (slot + 1) + ": пусто. Нажмите, чтобы выбрать фигуры";
        return "Фигура " + (slot + 1) + ": " + pieceNameOrNull + ". Нажмите, чтобы выбрать другие фигуры";
    }

    // ---------------------------------------------------------------- настройки
    public static final String SETTINGS_TITLE = "Настройки";
    public static final String SET_SECTION_GAME = "Игровой процесс";
    public static final String SET_AUTOPAUSE = "Автопауза";
    public static final String SET_AUTOPAUSE_HINT = "Пауза после подсветки каждого хода";
    public static final String SET_SECTION_SPEED = "Скорость игры";
    public static final String SET_SPEED_SLOW = "Медленно";
    public static final String SET_SPEED_FAST = "Быстро";
    public static final String SET_SECTION_VIEW = "Отображение фигур";
    public static final String SET_COLUMNS = "Колонок в окне выбора";
    /** значения 3 / 4 / 6 */
    public static final int[] COLUMN_VALUES = {3, 4, 6};
    public static final String[] COLUMN_LABELS = {"3 — крупно", "4 — средне", "6 — компактно"};
    public static final String SET_ZOOM = "Масштаб";
    public static final String SET_ZOOM_RESET = "Сброс";
    public static final String SET_SECTION_HELP = "Помощь и поддержка";
    public static final String SET_HELP_BTN = "Инструкция";
    public static final String SET_VK_SOON = "Чат ВК — скоро";
    public static final String SET_SUPPORT_SOON = "Поддержать — скоро";

    public static String speedLabel(int s) {
        return s <= 3 ? "Медленно" : s <= 7 ? "Средне" : "Быстро";
    }

    public static String zoomLabel(int percent) {
        return percent + "%";
    }

    // ---------------------------------------------------------------- тайминги (из tetramino.js)
    public static final int ZOOM_MIN = 50, ZOOM_MAX = 150, ZOOM_STEP = 10;
    public static final int CLEAR_MS = 420;
    public static final int AFTER_CLEAR_MS = 240;
    public static final int NO_CLEAR_MS = 140;

    /** Пауза между ходами AI (мс) для скорости 1..10. */
    public static int delayMs(int speed) {
        return (int) Math.round(1800 - (speed - 1) * (1650.0 / 9));
    }

    // ---------------------------------------------------------------- статусы
    public static final String STATUS_INITIAL = "Отметьте занятые клетки на поле, выберите фигуры и нажмите ▶.";
    public static final String STATUS_BUSY = "Идёт расстановка. Нажмите ⏸, чтобы остановить, и потом правьте поле.";
    public static final String STATUS_BUSY_WEB = "Идёт расстановка. Нажмите ⏸ или пробел, чтобы остановить, и потом правьте поле.";
    public static final String STATUS_DECK_SET = "Фигуры выбраны. Нажмите ▶, чтобы AI подобрал ходы.";
    public static final String STATUS_DECK_EMPTY = "Колода пуста.";
    public static final String STATUS_NO_ROOM = "Фигуры некуда поставить — свободных мест не хватает. Проверьте отметки на поле.";
    public static final String STATUS_PAUSED = "Пауза. Нажмите ▶, чтобы продолжить.";
    public static final String STATUS_ABORTED = "Остановлено. Оставшиеся фигуры — в колоде, нажмите ▶, чтобы подобрать ходы заново.";
    public static final String STATUS_REPEAT_RESTORED = "Состояние до последней расстановки восстановлено. Нажмите ▶ — AI предложит другой вариант.";
    public static final String STATUS_NEW_GAME = "Новая игра. Отметьте занятые клетки на поле, выберите фигуры и нажмите ▶.";
    public static final String STATUS_RESTORED = "Игра восстановлена. Продолжайте или начните новую.";
    public static final String CONFIRM_NEW_GAME = "Начать новую игру? Поле, фигуры и очки будут сброшены.";
    public static final String CONFIRM_YES = "Начать заново";
    public static final String CONFIRM_NO = "Отмена";

    /** «Поместятся не все фигуры: 2 из 3.» */
    public static String statusPartial(int placed, int total) {
        return "Поместятся не все фигуры: " + placed + " из " + total + ".";
    }

    /** «Ход 1 из 3: фигура 2 (зелёная) — на подсвеченное место.» (+ «Нажмите ▶, когда поставите.» при автопаузе) */
    public static String statusHint(int step, int total, int slot, boolean autoPause) {
        return "Ход " + (step + 1) + " из " + total + ": фигура " + (slot + 1) + " (" + SLOT_NAMES[slot]
            + ") — на подсвеченное место" + (autoPause ? ". Нажмите ▶, когда поставите." : ".");
    }

    /** Итог расстановки: «Готово: 3 фигуры поставлены, +18 очков. Выберите следующие фигуры.» */
    public static String statusFinish(int total, int gained, int left) {
        String msg = "Готово: " + total + " " + plural(total, "фигура поставлена", "фигуры поставлены", "фигур поставлено");
        msg += gained > 0 ? ", +" + gained + " " + plural(gained, "очко", "очка", "очков") + "." : ".";
        if (left > 0) msg += " Не поместились: " + left + ".";
        else msg += " Выберите следующие фигуры.";
        return msg;
    }

    /** Русское склонение: 1 фигура, 2 фигуры, 5 фигур. */
    public static String plural(int n, String one, String few, String many) {
        int m = Math.abs(n) % 100, d = m % 10;
        if (m > 10 && m < 20) return many;
        if (d > 1 && d < 5) return few;
        if (d == 1) return one;
        return many;
    }

    // ---------------------------------------------------------------- инструкция
    public static final String INSTRUCTION_TITLE = "Инструкция по игре Tetramino AI";
    public static final String INSTRUCTION_OK = "Понятно";

    public static final String[] INSTRUCTION = {
        "# Цель игры",
        "Расположить фигуры тетрамино на игровом поле 9×9 клеток, заполняя строки, столбцы и квадраты 3×3 для получения очков.",
        "# Как начать игру",
        "1. Отметьте поле — коснитесь клеток, которые заняты в вашей игре",
        "2. Выберите 3 фигуры — нажмите на любую из трёх ячеек под игровой доской",
        "3. Выберите фигуры — в окне нажмите на нужные из доступных (до трёх)",
        "4. Нажмите «Выставить» — AI покажет, куда ставить каждую фигуру",
        "# Управление",
        "## Пауза/Выставить",
        "Останавливает или возобновляет автоматическую игру AI.",
        "## Повтор",
        "Отменяет последнее размещение фигур и возвращает их в колоду.",
        "## Новая игра",
        "Полностью сбрасывает игру к начальному состоянию.",
        "## Настройки",
        "Масштаб, скорость, автопауза, плотность грида.",
        "# Очки",
        "T: Действие | Очки | Описание",
        "T: Строка | +9 | Все 9 клеток в строке заполнены",
        "T: Столбец | +9 | Все 9 клеток в столбце заполнены",
        "T: Квадрат 3×3 | +9 | Все 9 клеток в квадрате 3×3 заполнены",
        "# Советы",
        "• Используйте «Повтор», если AI сделал неудачный ход — он предложит другой вариант",
        "• Нажмите ⏸ для экстренной остановки всех процессов"
    };
}
