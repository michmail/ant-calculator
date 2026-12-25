package ru.antlegion.helper.ai;

/**
 * Каталог 61 фигуры Tetramino, перенесённый из публичной таблицы RAW_SHAPES Ant Legion Helper.
 * Координаты нормализованы при чтении; повороты обрабатывает TetraCore/TetraPlanner.
 */
public final class SiteTetraShapes {
    private SiteTetraShapes() {}
    public static final int[][][] ALL = new int[][][] {
        new int[][] {new int[] {0, 0}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}},
        new int[][] {new int[] {0, 0}, new int[] {1, 0}},
        new int[][] {new int[] {0, 0}, new int[] {1, 1}},
        new int[][] {new int[] {1, 0}, new int[] {0, 1}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {0, 2}},
        new int[][] {new int[] {0, 0}, new int[] {1, 0}, new int[] {2, 0}},
        new int[][] {new int[] {0, 0}, new int[] {1, 1}, new int[] {2, 2}},
        new int[][] {new int[] {2, 0}, new int[] {1, 1}, new int[] {0, 2}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {1, 0}},
        new int[][] {new int[] {0, 0}, new int[] {1, 0}, new int[] {1, 1}},
        new int[][] {new int[] {0, 1}, new int[] {1, 0}, new int[] {1, 1}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {1, 1}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {0, 2}, new int[] {0, 3}},
        new int[][] {new int[] {0, 0}, new int[] {1, 0}, new int[] {2, 0}, new int[] {3, 0}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {1, 0}, new int[] {1, 1}},
        new int[][] {new int[] {0, 0}, new int[] {1, 0}, new int[] {2, 0}, new int[] {2, 1}},
        new int[][] {new int[] {0, 2}, new int[] {1, 0}, new int[] {1, 1}, new int[] {1, 2}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {1, 1}, new int[] {2, 1}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {0, 2}, new int[] {1, 0}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {1, 0}, new int[] {2, 0}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {0, 2}, new int[] {1, 2}},
        new int[][] {new int[] {0, 1}, new int[] {1, 1}, new int[] {2, 0}, new int[] {2, 1}},
        new int[][] {new int[] {0, 0}, new int[] {1, 0}, new int[] {1, 1}, new int[] {1, 2}},
        new int[][] {new int[] {0, 1}, new int[] {1, 0}, new int[] {1, 1}, new int[] {1, 2}},
        new int[][] {new int[] {0, 0}, new int[] {1, 0}, new int[] {1, 1}, new int[] {2, 0}},
        new int[][] {new int[] {0, 1}, new int[] {1, 0}, new int[] {1, 1}, new int[] {2, 1}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {0, 2}, new int[] {1, 1}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {1, 1}, new int[] {1, 2}},
        new int[][] {new int[] {0, 1}, new int[] {1, 0}, new int[] {1, 1}, new int[] {2, 0}},
        new int[][] {new int[] {0, 0}, new int[] {1, 0}, new int[] {1, 1}, new int[] {2, 1}},
        new int[][] {new int[] {0, 1}, new int[] {0, 2}, new int[] {1, 0}, new int[] {1, 1}},
        new int[][] {new int[] {0, 0}, new int[] {1, 1}, new int[] {2, 2}, new int[] {3, 3}},
        new int[][] {new int[] {3, 0}, new int[] {2, 1}, new int[] {1, 2}, new int[] {0, 3}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {0, 2}, new int[] {0, 3}, new int[] {0, 4}},
        new int[][] {new int[] {0, 0}, new int[] {1, 0}, new int[] {2, 0}, new int[] {3, 0}, new int[] {4, 0}},
        new int[][] {new int[] {0, 0}, new int[] {1, 0}, new int[] {1, 1}, new int[] {1, 2}, new int[] {2, 0}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {0, 2}, new int[] {1, 1}, new int[] {2, 1}},
        new int[][] {new int[] {0, 1}, new int[] {1, 1}, new int[] {2, 0}, new int[] {2, 1}, new int[] {2, 2}},
        new int[][] {new int[] {0, 2}, new int[] {1, 0}, new int[] {1, 1}, new int[] {1, 2}, new int[] {2, 2}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {0, 2}, new int[] {1, 0}, new int[] {1, 2}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {1, 1}, new int[] {2, 0}, new int[] {2, 1}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {1, 0}, new int[] {2, 0}, new int[] {2, 1}},
        new int[][] {new int[] {0, 0}, new int[] {0, 2}, new int[] {1, 0}, new int[] {1, 1}, new int[] {1, 2}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {0, 2}, new int[] {1, 0}, new int[] {2, 0}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {0, 2}, new int[] {1, 2}, new int[] {2, 2}},
        new int[][] {new int[] {0, 2}, new int[] {1, 2}, new int[] {2, 0}, new int[] {2, 1}, new int[] {2, 2}},
        new int[][] {new int[] {0, 0}, new int[] {1, 0}, new int[] {2, 0}, new int[] {2, 1}, new int[] {2, 2}},
        new int[][] {new int[] {0, 1}, new int[] {1, 0}, new int[] {1, 1}, new int[] {1, 2}, new int[] {2, 1}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {1, 1}, new int[] {2, 1}, new int[] {3, 1}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {1, 0}, new int[] {2, 0}, new int[] {3, 0}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {0, 2}, new int[] {0, 3}, new int[] {1, 0}},
        new int[][] {new int[] {0, 3}, new int[] {1, 0}, new int[] {1, 1}, new int[] {1, 2}, new int[] {1, 3}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {0, 2}, new int[] {0, 3}, new int[] {1, 3}},
        new int[][] {new int[] {0, 0}, new int[] {1, 0}, new int[] {1, 1}, new int[] {1, 2}, new int[] {1, 3}},
        new int[][] {new int[] {0, 1}, new int[] {1, 1}, new int[] {2, 1}, new int[] {3, 0}, new int[] {3, 1}},
        new int[][] {new int[] {0, 0}, new int[] {1, 0}, new int[] {2, 0}, new int[] {3, 0}, new int[] {3, 1}},
        new int[][] {new int[] {0, 0}, new int[] {0, 1}, new int[] {1, 1}, new int[] {2, 1}, new int[] {2, 2}},
        new int[][] {new int[] {0, 1}, new int[] {0, 2}, new int[] {1, 1}, new int[] {2, 0}, new int[] {2, 1}},
        new int[][] {new int[] {0, 0}, new int[] {1, 0}, new int[] {1, 1}, new int[] {1, 2}, new int[] {2, 2}},
        new int[][] {new int[] {0, 2}, new int[] {1, 0}, new int[] {1, 1}, new int[] {1, 2}, new int[] {2, 0}}
    };
    public static final class Match {
        public final int[][] shape;
        public final int mismatches;
        public final int offsetRow, offsetCol;
        Match(int[][] shape,int mismatches,int row,int col) {
            this.shape=shape;this.mismatches=mismatches;this.offsetRow=row;this.offsetCol=col;
        }
    }

    /** Сопоставляет 5×5 изображение предпросмотра с центрированными фигурами сайта. */
    public static Match match(boolean[][] mask) {
        if(mask==null||mask.length!=5)return null;
        for(boolean[] row:mask)if(row==null||row.length!=5)return null;
        Match best=null;
        for(int[][] raw:ALL) {
            int minR=5,minC=5,maxR=-1,maxC=-1;
            for(int[] p:raw){minR=Math.min(minR,p[0]);minC=Math.min(minC,p[1]);maxR=Math.max(maxR,p[0]);maxC=Math.max(maxC,p[1]);}
            int[][] shape=new int[raw.length][2];
            for(int i=0;i<raw.length;i++){shape[i][0]=raw[i][0]-minR;shape[i][1]=raw[i][1]-minC;}
            int h=maxR-minR+1,w=maxC-minC+1;
            if(h>5||w>5)continue;
            for(int ro=0;ro<=5-h;ro++)for(int co=0;co<=5-w;co++) {
                boolean[][] expected=new boolean[5][5];
                for(int[] p:shape)expected[ro+p[0]][co+p[1]]=true;
                int mismatch=0;
                for(int y=0;y<5;y++)for(int x=0;x<5;x++)if(mask[y][x]!=expected[y][x])mismatch++;
                if(best==null||mismatch<best.mismatches)best=new Match(shape,mismatch,ro,co);
                if(mismatch==0)return best;
            }
        }
        return best;
    }

}
