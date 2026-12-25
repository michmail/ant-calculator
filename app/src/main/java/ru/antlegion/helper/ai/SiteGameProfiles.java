package ru.antlegion.helper.ai;

/**
 * Геометрия, палитры и игровые инварианты Ant Legion Helper.
 * Значения перенесены из публичных HTML/CSS/JS-описаний разделов сайта; это reference-профили
 * для локального распознавателя, а не утверждение, что каждый экран игры пиксельно идентичен сайту.
 */
public final class SiteGameProfiles {
    private SiteGameProfiles() {}

    public static final class Tetra {
        public static final int ROWS=9, COLS=9, SLOTS=3, TRAY_ROWS=5, TRAY_COLS=5;
        public static final int BOX=3, SHAPE_COUNT=61;
        public static final int FILLED_RGB=0xC6A259;
    }
    public static final class Trap {
        public static final int ROWS=5, COLS=5, MAX_MOVES=16, LINE_LENGTH=5, TOTAL_LINES=12, TARGET_LINES=5, SCHEMES=8;
        public static final int FRONT_RGB=0x1C1A10, BACK_RGB=0x24221A, MARK_RGB=0xC6A259;
        public static final String MODE_AVOID="avoid", MODE_CREATE="create";
    }
    public static final class Flower {
        public static final int ROWS=5, COLS=7, CELLS=35;
        public static final String[] IDS={"white","blue","purple","yellow","red"};
        public static final int[] RGB={0xF5F5F5,0x3B82F6,0x8B5CF6,0xF59E0B,0xEF4444};
        public static final int MIN_COMBO=3, MAX_COMBO=4;
        public static int classify(int[] rgb) { return nearest(rgb, RGB, 3L*105*105); }
    }
    public static final class Sort {
        public static final int MIN_FLASKS=3, MAX_FLASKS=18, DEFAULT_CAPACITY=4, COLORS_COUNT=14;
        public static final String KEYS="abcdefghijklmn";
        public static final int[] RGB={
            0xE53935,0xFB8C00,0xFDD835,0x9CCC3C,0x2E9E4F,0x14B8A6,0x4FC3F7,
            0x2962FF,0x7E3FF2,0xF06292,0x8D5A3B,0x9E9E9E,0xF5F5F5,0x3A3A3F
        };
        public static int classify(int[] rgb) { return nearest(rgb, RGB, 3L*90*90); }
    }
    public static final class Hex {
        public static final int RADIUS=3, ROWS=7, CELLS=37, TRAY_SLOTS=3, COLORS=6, BURN=10, GOAL=80;
        public static final int[] RGB={0xE53935,0x2962FF,0x2E9E4F,0xFDD835,0x7E3FF2,0xFB8C00};
        public static final int[] ROW_LENGTHS={4,5,6,7,6,5,4};
        public static final int STACK_MAX=30;
    }
    public static final class Adventures {
        public static final int ROWS=3, COLS=3, ENEMIES=9, SQUAD=5, BOSS_INDEX=4;
    }
    public static final class Calculator {
        public static final int FIRST_TIER=1, LAST_TIER=13;
    }
    public static final class Legacy {
        public static final int ANT_TYPES=46, LEGACY_COUNT=184;
    }

    private static int nearest(int[] rgb,int[] palette,long maxDistance) {
        if(rgb==null||rgb.length<3)return -1;
        int best=-1;long bestD=Long.MAX_VALUE,second=Long.MAX_VALUE;
        for(int i=0;i<palette.length;i++) {
            int[] p=rgb(palette[i]);
            long dr=rgb[0]-p[0],dg=rgb[1]-p[1],db=rgb[2]-p[2];
            long d=dr*dr+dg*dg+db*db;
            if(d<bestD){second=bestD;bestD=d;best=i;}else if(d<second)second=d;
        }
        return bestD<=maxDistance && (second==Long.MAX_VALUE || second-bestD>300) ? best : -1;
    }

    /** Возвращает RGB-компоненты site palette без альфа-канала. */
    public static int[] rgb(int color) {
        return new int[]{(color>>>16)&255,(color>>>8)&255,color&255};
    }
}
