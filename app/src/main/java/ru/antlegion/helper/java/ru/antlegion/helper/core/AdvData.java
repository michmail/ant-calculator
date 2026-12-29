package ru.antlegion.helper.core;

/** Данные помощника Приключений (как на сайте; ДЕМО — настоящих муравьёв, синергии и таблицу преимуществ вписать сюда). */
public final class AdvData {
    private AdvData() {}

    public static final boolean DEMO = true;
    public static final String[] TROOPS = {"Боец", "Стрелок", "Разведчик", "Мирный"};
    public static final String[] RANKS = {"Миф", "Эпик", "Фиол", "Син"};
    public static final String[] RANK_NAMES = {"Мифический", "Эпический", "Фиолетовый", "Синий"};
    /** COUNTERS[кто атакует][против кого] — множитель силы. */
    public static final double[][] COUNTERS = {
        {1, 1.3, 0.8, 1},
        {0.8, 1, 1.3, 1},
        {1.3, 0.8, 1, 1},
        {1, 1, 1, 1}
    };

    public static final class Ant {
        public final int id, troop, rank;
        public final String name;

        Ant(int id, String name, int troop, int rank) {
            this.id = id;
            this.name = name;
            this.troop = troop;
            this.rank = rank;
        }
    }

    public static final class Syn {
        public final int id, minStars, bonus;
        public final String name, desc;
        public final int[] need;

        Syn(int id, String name, int[] need, int minStars, int bonus, String desc) {
            this.id = id;
            this.name = name;
            this.need = need;
            this.minStars = minStars;
            this.bonus = bonus;
            this.desc = desc;
        }
    }

    public static final Ant[] ANTS = {
        new Ant(1, "Боец-1", 0, 0),
        new Ant(2, "Боец-2", 0, 1),
        new Ant(3, "Боец-3", 0, 1),
        new Ant(4, "Боец-4", 0, 2),
        new Ant(5, "Боец-5", 0, 3),
        new Ant(6, "Боец-6", 0, 2),
        new Ant(7, "Стрелок-1", 1, 0),
        new Ant(8, "Стрелок-2", 1, 1),
        new Ant(9, "Стрелок-3", 1, 2),
        new Ant(10, "Стрелок-4", 1, 1),
        new Ant(11, "Стрелок-5", 1, 3),
        new Ant(12, "Стрелок-6", 1, 2),
        new Ant(13, "Разведчик-1", 2, 0),
        new Ant(14, "Разведчик-2", 2, 1),
        new Ant(15, "Разведчик-3", 2, 2),
        new Ant(16, "Разведчик-4", 2, 1),
        new Ant(17, "Разведчик-5", 2, 3),
        new Ant(18, "Мирный-1", 3, 1),
        new Ant(19, "Мирный-2", 3, 2),
        new Ant(20, "Мирный-3", 3, 3)
    };

    public static final Syn[] SYNS = {
        new Syn(1, "Железный строй", new int[] {1, 2, 4}, 3, 6, "Три бойца в одном отряде"),
        new Syn(2, "Меткий залп", new int[] {7, 8}, 3, 5, "Два стрелка усиливают друг друга"),
        new Syn(3, "Налёт", new int[] {13, 14, 15}, 2, 5, "Разведчики наносят удар первыми"),
        new Syn(4, "Тыловое снабжение", new int[] {18, 1}, 2, 4, "Мирный муравей усиливает бойца"),
        new Syn(5, "Смешанный отряд", new int[] {3, 9, 14}, 3, 6, "Боец, стрелок и разведчик вместе")
    };

    public static double RANK_BASE_OF(int rank) {
        return AdvCore.RANK_BASE[Math.max(0, Math.min(rank, AdvCore.RANK_BASE.length - 1))];
    }

    public static Ant ant(int id) {
        for (Ant a : ANTS) if (a.id == id) return a;
        return null;
    }
}
