package ru.antlegion.helper.core;

/** Каталог наследий (данные как на сайте; ДЕМО — настоящие 184 наследия и 46 муравьёв вписываются сюда же). */
public final class LegacyData {
    private LegacyData() {}

    public static final boolean DEMO = true;
    public static final String[] TROOPS = {"Боец", "Стрелок", "Разведчик", "Мирный"};
    public static final String[] RARITIES = {"Обычное", "Хорошее", "Редкое", "Эпическое", "Мифическое"};
    public static final String[] ARMIES = {"малая", "средняя", "большая"};

    public static final class Ant {
        public final int id;
        public final String name, troop;

        Ant(int id, String name, String troop) {
            this.id = id;
            this.name = name;
            this.troop = troop;
        }
    }

    public static final class Legacy {
        public final int id, rarity, ant;
        public final String name, troop, kind, army, effect;
        public final boolean exclusive, size;

        Legacy(int id, String name, String troop, int rarity, String kind, String army, boolean exclusive, boolean size, int ant, String effect) {
            this.id = id;
            this.name = name;
            this.troop = troop;
            this.rarity = rarity;
            this.kind = kind;
            this.army = army;
            this.exclusive = exclusive;
            this.size = size;
            this.ant = ant;
            this.effect = effect;
        }

        public boolean peace() {
            return "peace".equals(kind);
        }
    }

    public static final Ant[] ANTS = {
        new Ant(1, "Муравей 1", "Боец"),
        new Ant(2, "Муравей 2", "Стрелок"),
        new Ant(3, "Муравей 3", "Разведчик"),
        new Ant(4, "Муравей 4", "Мирный"),
        new Ant(5, "Муравей 5", "Боец"),
        new Ant(6, "Муравей 6", "Стрелок"),
        new Ant(7, "Муравей 7", "Разведчик"),
        new Ant(8, "Муравей 8", "Мирный"),
        new Ant(9, "Муравей 9", "Боец"),
        new Ant(10, "Муравей 10", "Стрелок"),
        new Ant(11, "Муравей 11", "Разведчик"),
        new Ant(12, "Муравей 12", "Мирный")
    };

    public static final Legacy[] LEGACIES = {
        new Legacy(1, "Стойкость", "Боец", 3, "combat", "", false, false, 0, "Бонус (пример)"),
        new Legacy(2, "Ярость", "Боец", 4, "combat", "малая", false, true, 0, "Бонус (пример)"),
        new Legacy(3, "Закалка", "Боец", 0, "combat", "средняя", false, false, 0, "Бонус (пример)"),
        new Legacy(4, "Натиск", "Боец", 1, "combat", "большая", false, false, 0, "Бонус (пример)"),
        new Legacy(5, "Броня", "Боец", 2, "combat", "", false, true, 0, "Бонус (пример)"),
        new Legacy(6, "Выносливость", "Боец", 2, "combat", "малая", true, false, 7, "Бонус (пример)"),
        new Legacy(7, "Меткость", "Стрелок", 1, "combat", "", false, false, 0, "Бонус (пример)"),
        new Legacy(8, "Дальнобойность", "Стрелок", 2, "combat", "малая", false, true, 0, "Бонус (пример)"),
        new Legacy(9, "Прицел", "Стрелок", 2, "combat", "средняя", false, false, 0, "Бонус (пример)"),
        new Legacy(10, "Залп", "Стрелок", 3, "combat", "большая", false, false, 0, "Бонус (пример)"),
        new Legacy(11, "Скорострельность", "Стрелок", 4, "combat", "", false, true, 0, "Бонус (пример)"),
        new Legacy(12, "Бдительность", "Стрелок", 0, "combat", "малая", true, false, 1, "Бонус (пример)"),
        new Legacy(13, "Скорость", "Разведчик", 2, "combat", "", false, false, 0, "Бонус (пример)"),
        new Legacy(14, "Манёвр", "Разведчик", 3, "combat", "малая", false, true, 0, "Бонус (пример)"),
        new Legacy(15, "Зоркость", "Разведчик", 4, "combat", "средняя", false, false, 0, "Бонус (пример)"),
        new Legacy(16, "Налёт", "Разведчик", 0, "combat", "большая", false, false, 0, "Бонус (пример)"),
        new Legacy(17, "Хитрость", "Разведчик", 1, "combat", "", false, true, 0, "Бонус (пример)"),
        new Legacy(18, "Тропа", "Разведчик", 2, "combat", "малая", true, false, 7, "Бонус (пример)"),
        new Legacy(19, "Сбор", "Мирный", 0, "peace", "", false, false, 0, "Бонус (пример)"),
        new Legacy(20, "Запас", "Мирный", 1, "peace", "", false, false, 0, "Бонус (пример)"),
        new Legacy(21, "Урожай", "Мирный", 2, "peace", "", false, false, 0, "Бонус (пример)"),
        new Legacy(22, "Строительство", "Мирный", 2, "peace", "", false, false, 0, "Бонус (пример)"),
        new Legacy(23, "Забота", "Мирный", 3, "peace", "", false, false, 0, "Бонус (пример)"),
        new Legacy(24, "Щедрость", "Мирный", 4, "peace", "", false, false, 0, "Бонус (пример)")
    };

    public static Ant ant(int id) {
        for (Ant a : ANTS) if (a.id == id) return a;
        return null;
    }
}
