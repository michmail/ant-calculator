package ru.antlegion.helper.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import ru.antlegion.helper.core.MahjongCore;

/**
 * Чтение поля тройного маджонга.
 * Доступные плитки в игре ярко-белые, закрытые — затемнённые, поэтому ищем связные белые пятна
 * размером с плитку. Одинаковые картинки группируются по цвету центра плитки.
 */
public final class MahjongVision {
    private MahjongVision() {}

    public static final class Reading {
        public final List<MahjongCore.Tile> tiles;
        public final List<Integer> trayTypes;
        /** Для каждой плитки поля: сколько затемнённых (закрытых) плиток видно вокруг, 0..1. */
        public final float[] reveal;
        /** Образец картинки для каждого номера типа. */
        public final List<float[]> types;
        public final int width, height;
        public final float confidence;
        private Reading(List<MahjongCore.Tile> tiles, List<Integer> tray, float[] reveal, List<float[]> types,
                        int w, int h, float confidence) {
            this.tiles=tiles; this.trayTypes=tray; this.reveal=reveal; this.types=types;
            this.width=w; this.height=h; this.confidence=confidence;
        }
    }

    private static final int GRID = 10;
    private static final float SAME = .065f;

    /** Белое лицо свободной плитки: очень светлое и почти без цвета (фон — жёлто-зелёный). */
    private static boolean face(int c) {
        int r=(c>>16)&255,g=(c>>8)&255,b=c&255;
        int max=Math.max(r,Math.max(g,b)), min=Math.min(r,Math.min(g,b));
        return min>=188 && max-min<=26;
    }

    public static Reading read(int[] p,int w,int h) {
        if(p==null || w<300 || h<500 || p.length<(long)w*h) return null;
        int top=h*7/100, bottom=h*96/100;
        byte[] mask=new byte[w*h];
        for(int i=top*w;i<bottom*w;i++) if(face(p[i])) mask[i]=1;

        int[] queue=new int[w*(bottom-top)];
        List<int[]> boxes=new ArrayList<int[]>();
        for(int start=top*w;start<bottom*w;start++) {
            if(mask[start]!=1) continue;
            int head=0,tail=0,x0=w,x1=0,y0=h,y1=0;
            queue[tail++]=start; mask[start]=2;
            while(head<tail) {
                int i=queue[head++], x=i%w, y=i/w;
                if(x<x0)x0=x; if(x>x1)x1=x; if(y<y0)y0=y; if(y>y1)y1=y;
                if(x>0 && mask[i-1]==1) { mask[i-1]=2; queue[tail++]=i-1; }
                if(x<w-1 && mask[i+1]==1) { mask[i+1]=2; queue[tail++]=i+1; }
                if(mask[i-w]==1) { mask[i-w]=2; queue[tail++]=i-w; }
                if(i+w<w*h && mask[i+w]==1) { mask[i+w]=2; queue[tail++]=i+w; }
            }
            int bw=x1-x0+1, bh=y1-y0+1;
            if(bh<w*.085f || bh>w*.17f || bw<w*.085f) continue;
            if(tail<bw*bh*.38f) continue;
            // соседние плитки могли слипнуться по горизонтали
            int parts=Math.max(1,Math.round(bw/(float)bh));
            float each=bw/(float)parts, ratio=each/bh;
            if(parts>7 || ratio<.82f || ratio>1.2f) continue;
            for(int k=0;k<parts;k++) boxes.add(new int[]{x0+Math.round(k*each),y0,Math.round(each),bh});
        }
        if(boxes.isEmpty() || boxes.size()>120) return null;

        // все плитки на экране одного размера — отсеиваем случайные светлые пятна
        int[] sizes=new int[boxes.size()];
        for(int i=0;i<sizes.length;i++) sizes[i]=boxes.get(i)[2];
        java.util.Arrays.sort(sizes);
        int side=sizes[sizes.length/2];
        for(int i=boxes.size()-1;i>=0;i--) if(Math.abs(boxes.get(i)[2]-side)>side*.14f) boxes.remove(i);

        final int row=Math.max(1,side/2);
        Collections.sort(boxes,new Comparator<int[]>() {
            @Override public int compare(int[] a,int[] b) {
                int ay=(a[1]+row/2)/row, by=(b[1]+row/2)/row;
                return ay!=by ? ay-by : a[0]-b[0];
            }
        });

        List<float[]> types=new ArrayList<float[]>();
        List<MahjongCore.Tile> tiles=new ArrayList<MahjongCore.Tile>();
        List<Integer> tray=new ArrayList<Integer>();
        List<Float> reveal=new ArrayList<Float>();
        int trayTop=h*80/100;
        for(int[] b:boxes) {
            float[] fp=picture(p,w,b);
            if(fp==null) continue; // пустое белое пятно без картинки
            int type=find(types,fp);
            if(type<0) { type=types.size(); types.add(fp); }
            if(b[1]>=trayTop) tray.add(type);
            else {
                tiles.add(new MahjongCore.Tile(type,b[0],b[1],b[2],b[3],0));
                reveal.add(hidden(p,w,h,b));
            }
        }
        if(tiles.isEmpty() || tray.size()>7) return null;
        float[] rv=new float[reveal.size()];
        for(int i=0;i<rv.length;i++) rv[i]=reveal.get(i);
        return new Reading(tiles,tray,rv,types,w,h,1f);
    }

    /** Номер похожей картинки или -1. */
    public static int find(List<float[]> types,float[] fp) {
        int best=-1; float dist=SAME;
        for(int i=0;i<types.size();i++) {
            float d=0; float[] o=types.get(i);
            for(int k=0;k<o.length;k++) d+=Math.abs(o[k]-fp[k]);
            d/=o.length;
            if(d<dist) { dist=d; best=i; }
        }
        return best;
    }

    private static float[] picture(int[] p,int w,int[] b) {
        float[] out=new float[GRID*GRID*3];
        int n=0, colored=0;
        for(int gy=0;gy<GRID;gy++) for(int gx=0;gx<GRID;gx++) {
            int x0=b[0]+Math.round(b[2]*(.16f+gx*.068f)), x1=b[0]+Math.round(b[2]*(.16f+(gx+1)*.068f));
            int y0=b[1]+Math.round(b[3]*(.16f+gy*.068f)), y1=b[1]+Math.round(b[3]*(.16f+(gy+1)*.068f));
            int r=0,g=0,bl=0,count=0;
            for(int y=y0;y<y1;y++) for(int x=x0;x<x1;x++) {
                int c=p[y*w+x]; r+=(c>>16)&255; g+=(c>>8)&255; bl+=c&255; count++;
                if(!face(c)) colored++;
            }
            if(count==0) count=1;
            out[n++]=r/(float)count/255f;
            out[n++]=g/(float)count/255f;
            out[n++]=bl/(float)count/255f;
        }
        return colored<b[2]*b[3]*.05f ? null : out;
    }

    private static float hidden(int[] p,int w,int h,int[] b) {
        int m=b[2]*45/100, dark=0, total=0;
        for(int y=Math.max(0,b[1]-m);y<Math.min(h,b[1]+b[3]+m);y+=3) {
            for(int x=Math.max(0,b[0]-m);x<Math.min(w,b[0]+b[2]+m);x+=3) {
                if(x>=b[0] && x<b[0]+b[2] && y>=b[1] && y<b[1]+b[3]) continue;
                int c=p[y*w+x], r=(c>>16)&255,g=(c>>8)&255,bl=c&255;
                int max=Math.max(r,Math.max(g,bl)), min=Math.min(r,Math.min(g,bl));
                total++;
                if(max-min<=16 && min>=40 && max<=120) dark++;
            }
        }
        return total==0 ? 0f : dark/(float)total;
    }
}
