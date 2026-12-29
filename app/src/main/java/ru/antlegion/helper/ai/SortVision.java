package ru.antlegion.helper.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import ru.antlegion.helper.core.SortCore;

/** Распознавание колб Water Sort. Цвета калибруются по текущему кадру, а не по фиксированной палитре. */
public final class SortVision {
    private SortVision() {}

    public static final class Flask {
        public float x, top, bottom, width;
        public String colors = "";
        public float confidence;
    }

    public static final class Reading {
        public final List<Flask> flasks = new ArrayList<Flask>();
        public int capacity = 4;
        public float confidence;
        public String[] state() {
            String[] out = new String[flasks.size()];
            for (int i=0;i<out.length;i++) out[i]=flasks.get(i).colors;
            return out;
        }
    }

    private static final float[] TOP_X={.138f,.285f,.429f,.574f,.716f,.861f};
    private static final float[] BOTTOM_X={.356f,.501f,.646f};

    private static int pixel(int[] p,int w,int h,int x,int y) {
        return p[Math.max(0,Math.min(h-1,y))*w+Math.max(0,Math.min(w-1,x))];
    }
    private static int ch(int c,int shift) { return (c>>shift)&255; }
    private static int dist(int a,int b) {
        int r=ch(a,16)-ch(b,16),g=ch(a,8)-ch(b,8),bl=ch(a,0)-ch(b,0);
        return r*r+g*g+bl*bl;
    }
    private static int median(List<Integer> a) {
        if(a.isEmpty()) return 0;
        Collections.sort(a);
        return a.get(a.size()/2);
    }
    private static int sample(int[] p,int w,int h,int cx,int cy,int rx,int ry) {
        ArrayList<Integer> rs=new ArrayList<Integer>(),gs=new ArrayList<Integer>(),bs=new ArrayList<Integer>();
        int sx=Math.max(1,rx/3), sy=Math.max(1,ry/3);
        for(int y=cy-ry;y<=cy+ry;y+=sy) for(int x=cx-rx;x<=cx+rx;x+=sx) {
            int c=pixel(p,w,h,x,y);
            rs.add(ch(c,16)); gs.add(ch(c,8)); bs.add(ch(c,0));
        }
        return (median(rs)<<16)|(median(gs)<<8)|median(bs);
    }

    private static final class Cell {
        int rgb;
        int flask, level;
        boolean occupied;
        Cell(int rgb,int flask,int level,boolean occupied) {
            this.rgb=rgb; this.flask=flask; this.level=level; this.occupied=occupied;
        }
    }
    private static final class Cluster {
        double r,g,b;
        int n;
        Cluster(int c) { r=ch(c,16); g=ch(c,8); b=ch(c,0); n=1; }
        int rgb() { return ((int)Math.round(r)<<16)|((int)Math.round(g)<<8)|(int)Math.round(b); }
        void add(int c) {
            n++; r+=(ch(c,16)-r)/n; g+=(ch(c,8)-g)/n; b+=(ch(c,0)-b)/n;
        }
    }

    /** Ищет светлые горизонтальные ободки колб. При неудаче использует проверенную геометрию игры. */
    private static List<Float> rimCenters(int[] p,int w,int h,float ny) {
        int y0=Math.round(ny*h), from=Math.max(0,y0-Math.max(2,h/350)), to=Math.min(h-1,y0+Math.max(2,h/350));
        boolean[] hit=new boolean[w];
        for(int x=0;x<w;x++) {
            for(int y=from;y<=to;y++) {
                int c=pixel(p,w,h,x,y), r=ch(c,16),g=ch(c,8),b=ch(c,0);
                int max=Math.max(r,Math.max(g,b)), min=Math.min(r,Math.min(g,b));
                if(max>158 && max-min<105) { hit[x]=true; break; }
            }
        }
        ArrayList<Float> centers=new ArrayList<Float>();
        int x=0;
        while(x<w) {
            if(!hit[x]) { x++; continue; }
            int a=x,last=x;
            while(x<w) {
                if(hit[x]) last=x;
                else if(x-last>Math.max(3,w/180)) break;
                x++;
            }
            int width=last-a+1;
            if(width>=w*.035f && width<=w*.14f) centers.add((a+last)/(2f*w));
            x=Math.max(x,last+1);
        }
        return centers;
    }

    private static List<Float> centers(int[] p,int w,int h,float row,float[] fallback) {
        List<Float> found=rimCenters(p,w,h,row);
        if(found.size()>=1 && found.size()<=SortCore.MAX_FLASKS) return found;
        ArrayList<Float> out=new ArrayList<Float>();
        for(float x:fallback) out.add(x);
        return out;
    }

    private static void readRow(int[] p,int w,int h,Reading out,List<Cell> cells,
                                List<Float> xs,float nt,float nb) {
        for(float nx:xs) {
            int cx=Math.round(nx*w), top=Math.round(nt*h), bottom=Math.round(nb*h);
            int cell=Math.max(2,(bottom-top)/out.capacity);
            int halfWidth=Math.max(5,Math.round(w*.022f));
            Flask f=new Flask();
            f.x=cx; f.top=top; f.bottom=bottom; f.width=halfWidth*2;
            int fi=out.flasks.size();
            for(int level=0;level<out.capacity;level++) {
                int cy=bottom-Math.round((level+.5f)*cell);
                int rgb=sample(p,w,h,cx,cy,halfWidth,Math.max(2,cell/5));
                int left=sample(p,w,h,cx-halfWidth*2-5,cy,Math.max(2,halfWidth/4),Math.max(2,cell/5));
                int right=sample(p,w,h,cx+halfWidth*2+5,cy,Math.max(2,halfWidth/4),Math.max(2,cell/5));
                int bg=(((ch(left,16)+ch(right,16))/2)<<16)
                    |(((ch(left,8)+ch(right,8))/2)<<8)|((ch(left,0)+ch(right,0))/2);
                // Прозрачная пустая клетка показывает фон. Оттенок жидкости отличается от фона.
                boolean occupied=dist(rgb,bg)>3*42*42;
                cells.add(new Cell(rgb,fi,level,occupied));
            }
            out.flasks.add(f);
        }
    }

    /** Динамическая кластеризация: каждому уникальному оттенку кадра назначается свой ID. */
    private static boolean assignColors(Reading out,List<Cell> cells) {
        ArrayList<Cluster> palette=new ArrayList<Cluster>();
        int[] assigned=new int[cells.size()];
        final int threshold=42*42*3;
        for(int i=0;i<cells.size();i++) {
            Cell c=cells.get(i);
            if(!c.occupied) { assigned[i]=-1; continue; }
            int best=-1, bestD=Integer.MAX_VALUE;
            for(int k=0;k<palette.size();k++) {
                int d=dist(c.rgb,palette.get(k).rgb());
                if(d<bestD) { bestD=d; best=k; }
            }
            if(best<0 || bestD>threshold) {
                if(palette.size()>=SortCore.KEYS.length()) return false;
                palette.add(new Cluster(c.rgb)); best=palette.size()-1;
            } else palette.get(best).add(c.rgb);
            assigned[i]=best;
        }
        for(int i=0;i<cells.size();i++) {
            Cell c=cells.get(i);
            if(c.level>=0 && assigned[i]>=0) {
                Flask f=out.flasks.get(c.flask);
                char id=SortCore.KEYS.charAt(assigned[i]);
                char[] a=new char[out.capacity];
                // Индекс уровня 0 — нижняя клетка; состояние SortCore хранится снизу вверх.
                if(f.colors.length()==0) {
                    for(int z=0;z<out.capacity;z++) a[z]='\u0000';
                    f.colors=new String(a);
                }
                a=f.colors.toCharArray(); a[c.level]=id; f.colors=new String(a);
            }
        }
        boolean[] emptySeen=new boolean[out.flasks.size()];
        for(Cell cell:cells) {
            if(!cell.occupied) emptySeen[cell.flask]=true;
            else if(emptySeen[cell.flask]) return false; // жидкость не может висеть над пустой клеткой
        }
        for(Flask f:out.flasks) {
            StringBuilder b=new StringBuilder();
            for(int i=0;i<f.colors.length();i++) {
                char color=f.colors.charAt(i);
                if(color!='\u0000') b.append(color);
                else break; // жидкости должны занимать нижние клетки подряд
            }
            f.colors=b.toString();
            f.confidence=1f;
        }
        return true;
    }

    public static Reading read(int[] p,int w,int h) {
        if(p==null||w<240||h<400||p.length<w*h) return null;
        Reading out=new Reading();
        List<Float> top=centers(p,w,h,.298f,TOP_X);
        List<Float> bottom=centers(p,w,h,.514f,BOTTOM_X);
        if(top.size()+bottom.size()<SortCore.MIN_FLASKS
                || top.size()+bottom.size()>SortCore.MAX_FLASKS) return null;
        ArrayList<Cell> cells=new ArrayList<Cell>();
        readRow(p,w,h,out,cells,top,.306f,.444f);
        readRow(p,w,h,out,cells,bottom,.522f,.660f);
        if(!assignColors(out,cells)) return null;
        int total=0;
        for(Flask f:out.flasks) total+=f.colors.length();
        if(total<8) return null;
        // Не принимаем кадр, если жидкость распознана с пропусками между занятыми уровнями.
        for(Flask f:out.flasks) {
            boolean gap=false;
            for(int i=0;i<out.capacity;i++) {
                // Проверка заполненности выполняется по исходным cell-записям ниже.
            }
        }
        out.confidence=1f;
        return out;
    }
}
