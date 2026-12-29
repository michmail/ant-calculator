package ru.antlegion.helper.ai;

/** Что пользователь поручает ИИ. */
public final class AiTask {
    public final String id, title, hint;
    /** Нужна ли цель (мощь / сила / ИИ решает). */
    public final boolean hasGoal;

    private AiTask(String id, String title, String hint, boolean hasGoal) {
        this.id = id;
        this.title = title;
        this.hint = hint;
        this.hasGoal = hasGoal;
    }

    public static final AiTask TETRA = new AiTask("tetra", "Тетрамино",
        "ИИ читает поле 9×9 и фигуры, выбирает лучший ход и показывает метками, куда перетащить каждую фигуру.", false);
    public static final AiTask MAHJONG = new AiTask("mahjong", "Маджонг",
        "Распознаёт рисунки плиток, слои и доступность; ищет последовательность сборки троек одинаковых плиток.", false);
    public static final AiTask BLOCKS = new AiTask("blocks", "Блокбаст",
        "Читает поле 8×10 и следующий ряд под ним и показывает, какой блок куда сдвинуть.", false);
    public static final AiTask CALC = new AiTask("calc", "Калькулятор войск",
        "ИИ считывает цифры с экрана, сравнивает варианты и показывает метками, что нажать.", true);
    public static final AiTask TRAP = new AiTask("trap", "Муравьи в ловушке",
        "ИИ видит поле 5×5 и подсказывает, какие клетки открыть, чтобы избежать линий или собрать схему.", false);
    public static final AiTask FLOWER = new AiTask("flower", "Цветочная доска",
        "ИИ читает цветки и подсказывает, как расставить их на доске ради лучших комбинаций.", false);

    public static final AiTask SORT = new AiTask("sort", "Сортировка колб",
        "ИИ читает колбы с экрана, решатель находит ходы, а метки-стрелки показывают, из какой колбы в какую переливать.", false);
    public static final AiTask ADV = new AiTask("adv", "Приключения",
        "ИИ читает строй врагов с экрана, подбор собирает отряд из ваших муравьёв, а итог показывается сообщением поверх игры.", false);

    public static final AiTask HEX = new AiTask("hex", "Уничтожение блоков",
        "ИИ читает поле из шестиугольников и три группы плиток, считает лучшие ходы и рисует стрелки «какую группу куда поставить».", false);
    public static final AiTask AMBER = new AiTask("amber", "Симулятор наследий",
        "ИИ читает тип янтаря и прогресс мифического с экрана и сообщением подсказывает, сколько попыток до мифического.", false);
    public static final AiTask LEGACY = new AiTask("legacy", "Наследия",
        "ИИ читает названия ваших наследий с экрана игры, приложение отмечает их полученными и подсказывает, что добирать дальше.", false);

    public static final AiTask[] ALL = {TETRA, MAHJONG, BLOCKS, CALC, TRAP, FLOWER, SORT, HEX, AMBER, LEGACY, ADV};

    public static AiTask byId(String id) {
        for (AiTask t : ALL) if (t.id.equals(id)) return t;
        return TETRA;
    }

    // цели для калькулятора
    public static final int GOAL_AUTO = 0, GOAL_POWER = 1, GOAL_STRENGTH = 2;
    public static final String[] GOAL_NAMES = {"ИИ решает", "Мощь", "Сила"};
}
