package ru.antlegion.helper.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import ru.antlegion.helper.core.MahjongCore;

/**
 * Dedicated reader for the triple-match fruit/food Mahjong board.
 * Detects the bright selectable cards on the board and the already selected
 * cards in the seven-slot tray. Covered dark cards are intentionally ignored:
 * the board is re-read after every move when a new card becomes exposed.
 */
public final class MahjongVision {
    private MahjongVision() {}

    public static final class Reading {
        public final List<MahjongCore.Tile> tiles;
        public final List<Integer> trayTypes;
        public final int width, height;
        public final float confidence;
        private Reading(List<MahjongCore.Tile> tiles, List<Integer> tray, int w, int h, float confidence) {
            this.tiles=tiles; this.trayTypes=tray; this.width=w; this.height=h; this.confidence=confidence;
        }
    }

    private static final class Face {
        int x,y,w,h,type;
        float score;
        float[] fp;
        Face(int x,int y,int w,int h,float score,float[] fp) {
            this.x=x; this.y=y; this.w=w; this.h=h; this.score=score; this.fp=fp;
        }
    }

    /** Reads selectable board cards and cards already occupying the bottom tray. */
    public static Reading read(int[] pixels,int width,int height) {
        if(pixels==null || width<300 || height<500 || pixels.length<(long)width*height) return null;
        // Размеры откалиброваны по реальному кадру IMG_5812: плитки почти квадратные, а не вытянутые.\n        int tw=Math.round(width*.132f), th=Math.round(tw*1.045f);
        if(tw<36 || th<40) return null;

        // Ищем поле в более широком диапазоне: положение поля зависит от верхней панели игры.
        List<Face> board=scan(pixels,width,height,tw,th,
            Math.round(height*.12f),Math.round(height*.62f));
        // Лоток расположен ниже поля; не смешиваем его плитки с игровым полем.
        List<Face> tray=scan(pixels,width,height,tw,th,
            Math.round(height*.82f),Math.round(height*.94f));
        if(board.isEmpty() || board.size()>100 || tray.size()>7) return null;

        List<Face> all=new ArrayList<Face>(board);
        all.addAll(tray);
        Collections.sort(all,new Comparator<Face>() {
            @Override public int compare(Face a,Face b) {
                if(a.y!=b.y) return a.y-b.y;
                return a.x-b.x;
            }
        });

        List<float[]> prototypes=new ArrayList<float[]>();
        for(Face f:all) {
            int best=-1; float distance=Float.MAX_VALUE;
            for(int i=0;i<prototypes.size();i++) {
                float d=distance(f.fp,prototypes.get(i));
                if(d<distance) { distance=d; best=i; }
            }
            if(best<0 || distance>.075f) {
                f.type=prototypes.size();
                prototypes.add(f.fp);
            } else f.type=best;
        }

        List<MahjongCore.Tile> tiles=new ArrayList<MahjongCore.Tile>();
        List<Integer> trayTypes=new ArrayList<Integer>();
        float quality=0;
        for(Face f:board) {
            tiles.add(new MahjongCore.Tile(f.type,f.x,f.y,f.w,f.h,0));
            quality+=f.score;
        }
        for(Face f:tray) trayTypes.add(f.type);
        if(tiles.isEmpty()) return null;
        return new Reading(tiles,trayTypes,width,height,quality/board.size());
    }

    private static List<Face> scan(int[] p,int w,int h,int tw,int th,int top,int bottom) {
        List<Face> candidates=new ArrayList<Face>();
        // Шаг в 1/5 размера плитки сохраняет перекрытие поиска, сокращая число проверок примерно в 7 раз.
        int stepX=Math.max(5,tw/5), stepY=Math.max(5,th/5);
        int left=Math.round(w*.02f), right=Math.round(w*.98f);
        top=Math.max(0,top); bottom=Math.min(h-th-1,bottom);
        for(int y=top;y<bottom;y+=stepY) {
            for(int x=left;x+tw<right;x+=stepX) {
                float score=faceScore(p,w,x,y,tw,th);
                if(score<.66f) continue;
                Face f=new Face(x,y,tw,th,score,fingerprint(p,w,x,y,tw,th));
                int duplicate=-1;
                for(int i=candidates.size()-1;i>=0;i--) {
                    Face old=candidates.get(i);
                    if(Math.abs(f.x-old.x)>tw || Math.abs(f.y-old.y)>th) continue;
                    if(iou(f,old)>.52f) { duplicate=i; break; }
                }
                if(duplicate<0) candidates.add(f);
                else if(score>candidates.get(duplicate).score) candidates.set(duplicate,f);
            }
        }
        Collections.sort(candidates,new Comparator<Face>() {
            @Override public int compare(Face a,Face b) { return Float.compare(b.score,a.score); }
        });
        List<Face> result=new ArrayList<Face>();
        for(Face f:candidates) {
            boolean near=false;
            for(Face a:result) {
                if(Math.abs(f.x-a.x)<tw*.90f && Math.abs(f.y-a.y)<th*.90f) { near=true; break; }
            }
            if(!near) result.add(f);
        }
        Collections.sort(result,new Comparator<Face>() {
            @Override public int compare(Face a,Face b) {
                if(a.y!=b.y) return a.y-b.y;
                return a.x-b.x;
            }
        });
        return result;
    }

    /** A real tile has a continuous pale inner frame; background fragments do not. */
    private static float faceScore(int[] p,int w,int x,int y,int tw,int th) {
        int inside=0,total=0;
        for(int gy=0;gy<7;gy++) for(int gx=0;gx<7;gx++) {
            int px=x+Math.round(tw*(.10f+gx*.133f));
            int py=y+Math.round(th*(.09f+gy*.137f));
            if(pale(p[py*w+px])) inside++;
            total++;
        }
        int edge=0,edgeTotal=0;
        float[] q={.16f,.50f,.84f};
        for(float t:q) {
            if(pale(p[(y+Math.round(th*.14f))*w+x+Math.round(tw*t)])) edge++;
            if(pale(p[(y+Math.round(th*.86f))*w+x+Math.round(tw*t)])) edge++;
            if(pale(p[(y+Math.round(th*t))*w+x+Math.round(tw*.14f)])) edge++;
            if(pale(p[(y+Math.round(th*t))*w+x+Math.round(tw*.86f)])) edge++;
            edgeTotal+=4;
        }
        float border=edge/(float)edgeTotal;
        if(border<.78f) return 0f;\n        if(inside<total*.32f) return 0f;
        return .55f*(inside/(float)total)+.45f*border;
    }

    private static boolean pale(int c) {
        int r=(c>>16)&255,g=(c>>8)&255,b=c&255;
        int max=Math.max(r,Math.max(g,b)), min=Math.min(r,Math.min(g,b));
        return luma(c)>172 && max-min<82;
    }

    /** Central 60% of the picture, sampled as a 6x6 RGB grid to distinguish artwork. */
    private static float[] fingerprint(int[] p,int w,int x,int y,int tw,int th) {
        float[] out=new float[108];
        int n=0;
        for(int gy=0;gy<6;gy++) for(int gx=0;gx<6;gx++) {
            long r=0,g=0,b=0; int count=0;
            int x0=x+Math.round(tw*(.20f+gx*.10f));
            int x1=x+Math.round(tw*(.20f+(gx+1)*.10f));
            int y0=y+Math.round(th*(.20f+gy*.10f));
            int y1=y+Math.round(th*(.20f+(gy+1)*.10f));
            for(int yy=y0;yy<y1;yy+=2) for(int xx=x0;xx<x1;xx+=2) {
                int c=p[yy*w+xx]; r+=(c>>16)&255; g+=(c>>8)&255; b+=c&255; count++;
            }
            if(count==0) count=1;
            out[n++]=r/(float)count/255f;
            out[n++]=g/(float)count/255f;
            out[n++]=b/(float)count/255f;
        }
        return out;
    }

    private static float distance(float[] a,float[] b) {
        float d=0;
        for(int i=0;i<a.length;i++) d+=Math.abs(a[i]-b[i]);
        return d/a.length;
    }
    private static int luma(int c) {
        return (((c>>16)&255)*299+((c>>8)&255)*587+(c&255)*114)/1000;
    }
    private static float iou(Face a,Face b) {
        int iw=Math.max(0,Math.min(a.x+a.w,b.x+b.w)-Math.max(a.x,b.x));
        int ih=Math.max(0,Math.min(a.y+a.h,b.y+b.h)-Math.max(a.y,b.y));
        float inter=iw*ih, union=a.w*a.h+b.w*b.h-inter;
        return union<=0?0:inter/union;
    }
}
