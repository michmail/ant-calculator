package ru.antlegion.helper.android;

import android.graphics.Bitmap;
import ru.antlegion.helper.ai.AiDecision;
import ru.antlegion.helper.ai.AiAction;
import ru.antlegion.helper.ai.SiteTetraShapes;
import ru.antlegion.helper.ai.TetraPlanner;
import ru.antlegion.helper.core.FlowerCore;
import ru.antlegion.helper.core.TetraCore;

import java.util.ArrayList;
import java.util.List;

/**
 * Локальные профили чтения экранов, составленные по публичной разметке и правилам Ant Legion Helper.
 * Не обращается к сети. Любая неоднозначность приводит к WAIT, а не к выдуманному состоянию.
 */
final class SiteScreenReader {
    private static final int AMBER = 0xC6A259;
    private static final int DARK = 0x1C1A10;
    private SiteScreenReader() {}

    static AiDecision flower(Bitmap image) {
        LocalGridVision.Result g = LocalGridVision.detect(image, FlowerCore.ROWS, FlowerCore.COLS);
        if (g == null) return AiDecision.waitAndLook("Цветочная доска: не удалось уверенно найти сетку 5×7.");
        FlowerCore f = new FlowerCore();
        int recognized = 0, unknown = 0;
        for (int i=0;i<FlowerCore.TOTAL;i++) {
            int color = nearestFlower(g.rgb[i]);
            f.board[i] = color;
            if (color >= 0) recognized++; else unknown++;
        }
        if (recognized < 24) return AiDecision.waitAndLook("Цветочная доска 5×7 найдена, но цвета распознаны недостаточно уверенно ("+recognized+"/35).");
        StringBuilder out = new StringBuilder("Локально распознана цветочная доска 5×7. Цветов: "+recognized+"/35.");
        String[] units = FlowerCore.SOLDIERS;
        boolean any = false;
        for (String unit : units) {
            f.soldiers.clear();
            f.soldiers.add(unit);
            f.recalc();
            if (!f.used.isEmpty()) {
                any = true;
                out.append("\n").append(unitName(unit)).append(":");
                for (Integer id : f.used) {
                    FlowerCore.Combo c = FlowerCore.comboById(id);
                    if (c != null) out.append("\n• ").append(c.description);
                }
            }
        }
        if (!any) out.append("\nСовпадений комбинаций не найдено.");
        if (unknown > 0) out.append("\nНеуверенных клеток: ").append(unknown).append(" — проверьте распознавание.");
        out.append("\nРаспознано на устройстве; для выбора подсказки учитываются все три типа войск, так как активная кнопка не всегда читается с игрового кадра.");
        return AiDecision.done(out.toString());
    }

    private static String unitName(String id) {
        if ("scout".equals(id)) return "Разведчик";
        if ("fighter".equals(id)) return "Боец";
        return "Стрелок";
    }

    private static int nearestFlower(int[] rgb) {
        int best=-1; long bestD=Long.MAX_VALUE, second=Long.MAX_VALUE;
        for(int i=0;i<FlowerCore.COLOR_RGB.length;i++) {
            int c=FlowerCore.COLOR_RGB[i];
            int[] p={(c>>16)&255,(c>>8)&255,c&255};
            long d=dist(rgb,p);
            if(d<bestD){second=bestD;bestD=d;best=i;} else if(d<second) second=d;
        }
        // SVG-иконки могут занимать не всю площадь ячейки; допускаем умеренное смешение с фоном.
        if(bestD>3L*105*105 || (second-bestD)<3L*10*10) return -1;
        return best;
    }

    static AiDecision tetra(Bitmap image) {
        LocalGridVision.Result g = LocalGridVision.detect(image, TetraCore.SIZE, TetraCore.SIZE);
        if (g == null) return AiDecision.waitAndLook("Тетрамино: не удалось уверенно найти поле 9×9.");
        int[] board = new int[81];
        int filled=0;
        int[] target={ (AMBER>>16)&255,(AMBER>>8)&255,AMBER&255 };
        int[] empty={ (DARK>>16)&255,(DARK>>8)&255,DARK&255 };
        for(int i=0;i<81;i++) {
            long df=dist(g.rgb[i],target), de=dist(g.rgb[i],empty);
            if(df<3L*100*100 && df<de) { board[i]=1; filled++; }
            else board[i]=0;
        }
        // По CSS сайта три слота равной ширины; каждый предпросмотр — таблица 5×5.
        int[][][] pieces=new int[3][][];
        float[] slotX=new float[3],slotY=new float[3];
        float boardSide=g.cell*TetraCore.SIZE;
        float[] centers={g.left+boardSide*.15f,g.left+boardSide*.5f,g.left+boardSide*.85f};
        for(int slot=0;slot<3;slot++) {
            PieceMatch m=findPiece(image,g,centers[slot],boardSide);
            if(m==null) return AiDecision.waitAndLook("Поле 9×9 найдено, но фигура "+(slot+1)+" в лотке пока не распознана достаточно уверенно.");
            pieces[slot]=m.shape;
            slotX[slot]=centers[slot];
            slotY[slot]=m.centerY;
        }
        TetraPlanner.Move move=TetraPlanner.best(board,pieces,false);
        if(move==null) return AiDecision.done("Распознаны поле и три фигуры, но легального размещения нет.");
        TetraPlanner.Geometry geo=new TetraPlanner.Geometry();
        geo.boardX=g.left; geo.boardY=g.top; geo.boardSide=boardSide;
        for(int i=0;i<3;i++){geo.slotX[i]=slotX[i];geo.slotY[i]=slotY[i];}
        List<AiAction> actions=new ArrayList<AiAction>();
        actions.add(TetraPlanner.toAction(move,geo));
        return AiDecision.act("Тетрамино: поле 9×9 и три фигуры распознаны локально. Занято клеток: "+filled+". Лучший найденный ход: фигура "+(move.slot+1)+", строка "+(move.r+1)+", столбец "+(move.c+1)+".",actions);
    }

    private static final class PieceMatch {
        final int[][] shape; final float centerY; final int score;
        PieceMatch(int[][] s,float y,int score){shape=s;centerY=y;this.score=score;}
    }

    private static PieceMatch findPiece(Bitmap b, LocalGridVision.Result g, float centerX, float boardSide) {
        int cell=g.cell;
        PieceMatch best=null;
        int minUnit=Math.max(7,(int)(cell*.36)), maxUnit=Math.max(minUnit+1,(int)(cell*.68));
        int minTop=g.top+g.rows*cell+2, maxTop=Math.min(b.getHeight()-minUnit*5-2,g.top+g.rows*cell+(int)(cell*2.6));
        for(int unit=minUnit;unit<=maxUnit;unit+=Math.max(1,cell/40)) {
            for(int top=minTop;top<=maxTop;top+=Math.max(2,cell/12)) {
                boolean[][] mask=new boolean[5][5]; int count=0;
                for(int r=0;r<5;r++) for(int c=0;c<5;c++) {
                    int x=Math.round(centerX+(c-2)*unit), y=top+Math.round((r+.5f)*unit);
                    int[] rgb=mean(b,x,y,Math.max(2,unit/6));
                    boolean on=dist(rgb,new int[]{198,162,89})<3L*85*85;
                    mask[r][c]=on; if(on)count++;
                }
                if(count<1||count>5) continue;
                int[][] shape=null; int mismatchBest=999;
                for(int[][] candidate:SiteTetraShapes.ALL) {
                    int[][] n=TetraCore.normalize(candidate);
                    if(TetraCore.height(n)>5||TetraCore.width(n)>5) continue;
                    boolean[][] expected=new boolean[5][5];
                    for(int[] p:n) expected[p[0]][p[1]]=true;
                    int mismatch=0;
                    for(int r=0;r<5;r++)for(int c=0;c<5;c++)if(mask[r][c]!=expected[r][c])mismatch++;
                    if(mismatch<mismatchBest){mismatchBest=mismatch;shape=n;}
                    if(mismatch==0)break;
                }
                int score=100-mismatchBest*7;
                if(shape!=null && (best==null||score>best.score)) best=new PieceMatch(shape,top+2.5f*unit,score);
            }
        }
        return best!=null&&best.score>=86?best:null;
    }

    private static int[] mean(Bitmap b,int cx,int cy,int radius) {
        long r=0,g=0,bl=0,n=0;
        for(int y=Math.max(0,cy-radius);y<=Math.min(b.getHeight()-1,cy+radius);y+=2)
            for(int x=Math.max(0,cx-radius);x<=Math.min(b.getWidth()-1,cx+radius);x+=2) {
                int p=b.getPixel(x,y);r+=(p>>16)&255;g+=(p>>8)&255;bl+=p&255;n++;
            }
        return n==0?new int[]{0,0,0}:new int[]{(int)(r/n),(int)(g/n),(int)(bl/n)};
    }

    private static long dist(int[] a,int[] b) {
        long r=a[0]-b[0],g=a[1]-b[1],bl=a[2]-b[2];
        return r*r+g*g+bl*bl;
    }
}
