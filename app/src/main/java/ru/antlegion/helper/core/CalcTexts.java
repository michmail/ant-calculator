package ru.antlegion.helper.core;

/**
 * Ant Legion Helper — все статические тексты страницы «Калькулятор постройки войск»
 * (buff-calculator/index.html и buff.js) и её окон. Без Android, Java 8.
 *
 * Правила:
 *  - Тексты слово в слово как на сайте. Исключение — три места, где сайт говорит про браузер/курсор
 *    (HINT_TIER, FAQ_ANSWERS[3], INSTRUCTION «Настройки»): в приложении они заменены, тест сверяет их с сайтом
 *    после этой же замены.
 *  - Буква «Т» в названиях тиров — кириллическая (U+0422), как на сайте.
 *  - Абзацы — в String[]: строка "# Заголовок" — заголовок раздела, всё остальное — абзац.
 *    Внутри абзаца **текст** — жирный (на сайте &lt;b&gt;), символ перевода строки \n — &lt;br&gt;.
 *    Строки пунктов инструкции со значком начинаются с самого значка («★ Самые выгодные …»).
 *  - Константы F_* — фрагменты, из которых CalcCore собирает выводимые строки (как в buff.js),
 *    MSG_* — тексты alert/confirm страницы.
 */
public final class CalcTexts {
    private CalcTexts() { }

    // ---------------------------------------------------------------- шапка страницы
    public static final String PAGE_TITLE = "Калькулятор войск Ant Legion — расчёт ресурсов и ускорений";
    public static final String HEADING = "Калькулятор постройки войск";
    public static final String BADGE_BETA = "BETA";
    public static final String INTRO = "Прокачивайте войска без лишних трат: калькулятор покажет ресурсы и ускорения для закрытия бафа на пне.";

    // ---------------------------------------------------------------- панель кнопок
    public static final String BTN_INSTRUCTION = "Инструкция";
    public static final String BTN_LOSS = "Потери для бафа";
    public static final String BTN_RECOVERY = "Восстановление войск";
    public static final String BTN_SCORPION = "Компоненты скорпиона";
    public static final String BTN_RESET = "Сбросить настройки";

    // ---------------------------------------------------------------- параметры
    public static final String PARAMS_TITLE = "Параметры";
    public static final String LABEL_TROOP_TYPE = "Тип войск";
    /** значения select#troopType (сохраняются в настройках) */
    public static final String[] TROOP_TYPE_VALUES = {"fighter", "archer", "scout", "carrier"};
    public static final String[] TROOP_TYPE_LABELS = {"Боец", "Стрелок", "Разведчик", "Носильщик"};
    public static final String LABEL_MODE = "Режим расчёта";
    /** [0] — «time», [1] — «buff» */
    public static final String[] MODE_LABELS = {"По времени", "По бафу"};
    public static final String LABEL_SPEEDUP = "Ускорения (часов)";
    public static final String HINT_SPEEDUP = "Сколько часов ускорений вы готовы потратить на строительство";
    public static final String LABEL_POWER_BUFF = "Баф мощи";
    public static final String HINT_POWER_BUFF = "Сколько мощи нужно набрать для закрытия бафа";
    public static final String LABEL_TIER = "Уровень (Тир)";
    /** На сайте: «… Наведите курсор, чтобы увидеть мощь и ММ.» */
    public static final String HINT_TIER = "Значок рядом с тиром — эффективность: ★ ✓ ! ×. Нажмите и удерживайте тир, чтобы увидеть мощь и ММ.";
    public static final String LABEL_BUILD_TIME = "Время строительства (сек/юнит)";
    public static final String LABEL_RESOURCES = "Стоимость одного юнита";
    /** Пища, Листья, Вода, Грибы — и в параметрах, и в блоке результата «Ресурсы» */
    public static final String[] RES_LABELS = {"Пища", "Листья", "Вода", "Грибы"};
    public static final String BTN_CALCULATE = "Рассчитать строительство";

    // ---------------------------------------------------------------- результат
    public static final String RESULT_KICKER = "Результат";
    public static final String[] STAT_LABELS = {"Юнитов", "Мощь", "Часов", "Дней"};
    public static final String[] BLOCK_TITLES = {"Ресурсы", "Время строительства", "Мощь и эффективность"};
    public static final String[] ROWS_TIME = {"На один юнит", "Всего секунд", "Часов", "Дней"};
    public static final String[] ROWS_POWER = {
        "Мощь за юнит", "ММ за юнит", "Коэффициент эффективности", "Целевая мощь", "Всего мощи", "Юнитов для цели"
    };

    // ---------------------------------------------------------------- эффективность тиров
    public static final String EFF_TITLE = "Эффективность тиров (ММ / Мощь)";
    public static final String EFF_LEDE = "Чем выше коэффициент, тем больше ММ даёт каждая единица мощи. Значки: **★** — от 2.1, **✓** — от 2.0, **!** — от 1.8, **×** — ниже.";
    /** по группам: высокие, выгодные, средние, менее выгодные */
    public static final String[] EFF_GROUP_SYMBOLS = {"★", "✓", "!", "×"};
    public static final String[] EFF_GROUP_NAMES = {"Самые выгодные", "Выгодные", "Средние", "Менее выгодные"};
    public static final String[] EFF_GROUP_RANGES = {"(от 2.1)", "(от 2.0)", "(от 1.8)", "(ниже 1.8)"};

    // ---------------------------------------------------------------- стратегия по Т7
    public static final String STRAT_TITLE = "Стратегия по Т7";
    public static final String STRAT_LEDE = "Т7 — самый выгодный тир по эффективности (2.20 ММ на единицу мощи). Есть два способа им распорядиться:";
    public static final String[] STRAT_ITEM_TITLES = {"Перетренировка на ивентах", "Копить и отправлять на баф"};
    public static final String[] STRAT_ITEM_TEXTS = {
        "Перетренировывайте Т7 в ивентах, где засчитываются только ускорения.",
        "Накапливайте Т7 и отправляйте их на баф, когда лазареты заполнены."
    };

    // ---------------------------------------------------------------- частые вопросы
    public static final String FAQ_TITLE = "Частые вопросы";
    public static final String[] FAQ_QUESTIONS = {
        "Как работают два режима расчёта?",
        "Что такое эффективность и значки ★ ✓ ! ×?",
        "Откуда брать стоимость и время строительства?",
        "Сохраняются ли мои настройки?",
        "Для чего окна «Потери для бафа», «Восстановление войск» и «Компоненты скорпиона»?"
    };
    /** На сайте в ответе 4: «… в этом браузере …» */
    public static final String[] FAQ_ANSWERS = {
        "**По времени**: вы указываете часы ускорений, калькулятор делит их на время строительства одного юнита (округляя вниз) и показывает, сколько юнитов, ресурсов и мощи это даст.\n"
            + "**По бафу**: вы указываете нужную мощь, калькулятор делит её на мощь юнита выбранного тира (округляя вверх) и показывает, сколько юнитов, ресурсов и времени понадобится.",
        "Эффективность — это ММ одного юнита, делённые на его мощь. Чем она выше, тем выгоднее тир: ★ — от 2.1, ✓ — от 2.0, ! — от 1.8, × — ниже 1.8. Мощь и ММ конкретного тира видны во всплывающей подсказке на кнопке тира.",
        "Из игры: откройте строительство нужного тира и перепишите стоимость одного юнита в четырёх ресурсах и время в секундах. Ресурсы можно оставить нулями, если важны только время и мощь.",
        "Да, все значения автоматически сохраняются в приложении и возвращаются при следующем заходе. Кнопка «Сбросить настройки» вверху страницы очищает всё сохранённое.",
        "**Потери для бафа** показывают, сколько мощи и ММ даст потеря войск выбранного тира при заданном свободном месте в Пещере. **Восстановление войск** считает секреции, время и алмазы для лечения войск. **Компоненты скорпиона** считают, сколько зелёных компонентов нужно, чтобы поднять скорпиона до нужного уровня."
    };

    // ---------------------------------------------------------------- связь, подвал
    public static final String SUPPORT_TEXT = "Нашли ошибку или есть идея, как улучшить калькулятор?";
    public static final String SUPPORT_CHAT = "Чат — скоро";
    public static final String SUPPORT_DONATE = "Поддержать — скоро";
    public static final String FOOTER_COPY = "ANT LEGION HELPER 2025–2026";
    public static final String FOOTER_NOTE = "Неофициальный сайт для игроков. Не связан с разработчиками игры Ant Legion.";

    // ---------------------------------------------------------------- окно «Инструкция»
    public static final String INSTRUCTION_TITLE = "Как пользоваться калькулятором";
    /** На сайте в разделе «Настройки»: «… сохраняются автоматически в вашем браузере …» */
    public static final String[] INSTRUCTION = {
        "# Режим «По времени»",
        "Введите, сколько часов ускорений у вас есть, и время строительства одного юнита. Калькулятор покажет, сколько юнитов вы успеете построить, сколько на это уйдёт ресурсов и какую мощь они дадут.",
        "# Режим «По бафу»",
        "Введите мощь, которую нужно набрать для бафа. Калькулятор покажет, сколько юнитов выбранного тира для этого нужно, а также время и ресурсы на их постройку.",
        "# Тиры и значки эффективности",
        "★ Самые выгодные тиры — эффективность от 2.1",
        "✓ Выгодные — от 2.0",
        "! Средние — от 1.8",
        "× Наименее выгодные — ниже 1.8",
        "# Ресурсы",
        "В поля «Пища», «Листья», «Вода» и «Грибы» впишите стоимость **одного** юнита из игры. Если ресурсы не важны, оставьте нули.",
        "# Настройки",
        "Все значения сохраняются автоматически в приложении. Кнопка «Сбросить настройки» в верхней панели возвращает всё к начальным значениям."
    };
    public static final String INSTRUCTION_OK = "Понятно";

    // ---------------------------------------------------------------- окно «Потери для бафа»
    public static final String LOSS_TITLE = "Потери для бафа";
    public static final String LOSS_INTRO = "Сколько войск можно потерять и сколько мощи и ММ это даст.";
    public static final String LOSS_TIER_LABEL = "Тир войск";
    public static final String LOSS_CAVE_LABEL = "Свободное место в Пещере";
    public static final String[] LOSS_ROWS = {"Можно потерять", "Мощь за юнит", "ММ за юнит", "Эффективность", "Всего мощи"};
    public static final String LOSS_CLOSE = "Закрыть";
    public static final String LOSS_CALC = "Рассчитать";

    // ---------------------------------------------------------------- окно «Восстановление войск»
    public static final String REC_TITLE = "Восстановление войск";
    public static final String REC_INTRO = "Сколько секреций, времени и алмазов нужно, чтобы восстановить войска.";
    public static final String REC_CONDENSATION_LABEL = "Конденсация (секр/час)";
    public static final String REC_DAILY_LABEL = "Ежедневные секреции";
    public static final String REC_DAILY_META = "очков (макс. 195)";
    /** «= <b>195K</b> секр/день»: [0] до числа, [1] после */
    public static final String[] REC_DAILY_TOTAL_PARTS = {"= ", " секр/день"};
    /** быстрый выбор очков: значения — CalcCore.QUICK_POINTS */
    public static final String[] REC_QUICK_LABELS = {"0", "50", "100", "150", "Макс"};
    public static final String REC_DAILY_HINT = "1 очко = 1000 секреций, максимум 195 000 в сутки";
    public static final String REC_TROOPS_LABEL = "Список войск";
    public static final String REC_TROOPS_EMPTY = "Добавьте войска для восстановления";
    public static final String REC_ADD_TROOP = "Добавить войска";
    public static final String[] REC_ROWS = {"Всего секреций", "Ежедневные секреции", "Требуется часов", "Требуется дней", "Нужно алмазов"};
    public static final String REC_RATES_TITLE = "Ставки алмазов";
    public static final String REC_CLOSE = "Закрыть";
    public static final String REC_CALC = "Рассчитать восстановление";

    // ---------------------------------------------------------------- окно «Добавить войска»
    public static final String TROOP_TITLE = "Добавить войска";
    public static final String TROOP_TIER_LABEL = "Тир войск";
    public static final String TROOP_COUNT_LABEL = "Количество войска";
    public static final String TROOP_CANCEL = "Отмена";
    public static final String TROOP_ADD = "Добавить";

    // ---------------------------------------------------------------- окно «Компоненты скорпиона»
    public static final String SC_TITLE = "Компоненты скорпиона";
    public static final String SC_SUB = "Расчёт необходимых компонентов для улучшения скорпиона до нужного уровня";
    public static final String SC_CURRENT_LABEL = "Текущий уровень:";
    public static final String SC_TARGET_LABEL = "Целевой уровень:";
    /** «Уровней для улучшения: <b>N</b>», «Компонентов нужно: <b>N</b>», «Макс. уровень компонента: <b>N</b>» */
    public static final String[] SC_SUMMARY_LABELS = {"Уровней для улучшения:", "Компонентов нужно:", "Макс. уровень компонента:"};
    public static final String SC_COMPONENTS_TITLE = "Ваши компоненты";
    public static final String SC_ADD_GREEN = "+100 зелёных";
    public static final String SC_CLEAR = "Очистить";
    /** «Всего: <b>N</b> компонентов (<b>M</b> зелёных)»: части вокруг двух чисел */
    public static final String[] SC_TOTAL_PARTS = {"Всего: ", " компонентов (", " зелёных)"};
    public static final String SC_NEEDED_TITLE = "Необходимые компоненты:";
    public static final String SC_GREEN_CALC_TITLE = "Расчёт в зелёных компонентах:";
    public static final String SC_RESET = "Сбросить";
    public static final String SC_CALC = "Рассчитать";

    // ---------------------------------------------------------------- фрагменты вывода (buff.js)
    public static final String F_TIER_PREFIX = "Т";
    public static final String F_TITLE_TIME_PREFIX = "По времени: ";
    public static final String F_TITLE_TIME_SUFFIX = "ч";
    public static final String F_TITLE_BUFF_PREFIX = "По бафу: ";
    public static final String F_UNIT_SEC = " сек";
    public static final String F_UNIT_HOUR = " ч";
    public static final String F_UNIT_DAY = " д";
    public static final String F_PER_DAY = "/день";
    public static final String F_TIP_POWER = ": Мощь=";
    public static final String F_TIP_MM = ", ММ=";
    public static final String F_TIP_EFF = ", Эффективность=";
    public static final String F_TROOP_TITLE_MID = " войск: ";
    public static final String F_TROOP_DIAMONDS = "Алмазов: ";
    public static final String F_TROOP_EFF = " | Эффективность: ";
    public static final String F_LEVEL = "Уровень ";
    public static final String F_LEVEL_SHORT = "Ур.";
    public static final String F_LEVEL_SHORT_OPEN = " (Ур.";
    public static final String F_LEVEL_NAME_OPEN = " (Уровень ";
    public static final String F_PATH_ARROW = " → Уровень ";
    public static final String F_GREEN = " зеленых";
    public static final String F_EQUALS = "= ";
    public static final String F_TOTAL_NEEDED = "Всего нужно: ";
    public static final String F_USED = "Использовано: ";
    public static final String F_OF = " из ";
    public static final String F_CALC_NEED = "Для улучшения нужно зеленых:";
    public static final String F_CALC_AVAILABLE = "Можно получить из компонентов:";
    public static final String F_CALC_MISSING = "Не хватает:";
    public static final String F_CALC_SURPLUS = "Излишек:";
    public static final String F_FINAL_OK_TITLE = "Готово! Достаточно компонентов";
    public static final String F_FINAL_OK_1 = "Можно улучшить скорпиона с ";
    public static final String F_FINAL_OK_2 = " до ";
    public static final String F_FINAL_OK_3 = " уровня";
    public static final String F_FINAL_OK_USED = "Использовано зеленых: ";
    public static final String F_FINAL_BAD_TITLE = "Не хватает компонентов";
    public static final String F_FINAL_BAD_1 = "Нужно еще ";
    public static final String F_FINAL_BAD_2 = "Или соберите больше компонентов";
    public static final String F_NO_NEEDS = "Нет доступных компонентов для использования";
    public static final String F_NO_COMPONENTS = "Для выбранных уровней компоненты не требуются";

    // ---------------------------------------------------------------- диалоги страницы
    public static final String MSG_TROOP_COUNT = "Укажите количество войск";
    public static final String MSG_CONFIRM_RESET = "Вы уверены, что хотите сбросить все настройки?";
    public static final String MSG_CONFIRM_CLEAR = "Вы уверены, что хотите очистить все компоненты?";
    public static final String MSG_CONFIRM_SCORPION_RESET = "Вы уверены, что хотите сбросить все настройки калькулятора скорпиона?";

    // ---------------------------------------------------------------- помощники
    /** Убирает маркеры **жирного** (для TextView без разметки). */
    public static String stripBold(String s) {
        return s.replace("**", "");
    }
}
