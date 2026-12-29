package ru.antlegion.helper.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import ru.antlegion.helper.core.SortCore;

/**
 * Распознавание Water Sort для игрового поля с колбами на природном фоне.
 * Координаты нормализованы относительно скриншота: масштабирование экрана не мешает.
 */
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
            for (int i = 0; i < out.length; i++) out[i] = flasks.get(i).colors;
            return out;
        }
    }

    private static int pixel(int[] p,int w,int h,int x,int y) {
        return p[Math.max(0,Math.min(h-1,y))*w+Math.max(0,Math.min(w-1,x))];
    }
    private static int channel(int c,int shift) { return (c>>shift)&255; }
    private static int dist(int a,int b) {
        int r=channel(a,16)-channel(b,16), g=channel(a,8)-channel(b,8), bl=channel(a,0)-channel(b,0);
        return r*r+g*g+bl*bl;
    }
    private static int median(List<Integer> a) {
        if(a.isEmpty()) return 0;
        Collections.sort(a);
        return a.get(a.size()/2);
    }
    private static int sample(int[] p,int w,int h,int cx,int cy,int rx,int ry) {
        ArrayList<Integer> rs=new ArrayList<Integer>(),gs=new ArrayList<Integer>(),bs=new ArrayList<Integer>();
        for(int y=cy-ry;y<=cy+ry;y+=Math.max(1,ry/3))
            for(int x=cx-rx;x<=cx+rx;x+=Math.max(1,rx/3)) {
                int c=pixel(p,w,h,x,y);
                rs.add(channel(c,16)); gs.add(channel(c,8)); bs.add(channel(c,0));
            }
        return median(rs)<<16 | median(gs)<<8 | median(bs);
    }
    private static char classify(int rgb) {
        int best=Integer.MAX_VALUE, at=-1;
        for(int i=0;i<SortCore.ARGB.length;i++) {
            int d=dist(rgb,SortCore.ARGB[i]);
            if(d<best){best=d;at=i;}
        }
        // Текстуры и освещение дают отклонения; слишком далёкий цвет не угадываем.
        return best>3*112*112 ? SortCore.UNKNOWN : SortCore.KEYS.charAt(at);
    }

    private static final float[] TOP_X={.138f,.285f,.429f,.574f,.716f,.861f};
    private static final float[] BOTTOM_X={.356f,.501f,.646f};

    private static Flask readFlask(int[] p,int w,int h,float nx,float nt,float nb) {
        int cx=Math.round(nx*w), top=Math.round(nt*h), bottom=Math.round(nb*h);
        int cell=Math.max(2,(bottom-top)/4);
        int halfWidth=Math.max(5,Math.round(w*.022f));
        Flask f=new Flask();
        f.x=cx; f.top=top; f.bottom=bottom; f.width=halfWidth*2;
        StringBuilder layers=new StringBuilder();
        int good=0, occupied=0;
        // Читаем снизу вверх — так устроено состояние SortCore.
        for(int level=0;level<4;level++) {
            int cy=bottom-Math.round((level+.5f)*cell);
            int rgb=sample(p,w,h,cx,cy,halfWidth,Math.max(2,cell/5));
            int bgL=sample(p,w,h,cx-halfWidth*2-5,cy,Math.max(2,halfWidth/4),Math.max(2,cell/5));
            int bgR=sample(p,w,h,cx+halfWidth*2+5,cy,Math.max(2,halfWidth/4),Math.max(2,cell/5));
            int bg=(channel(bgL,16)+channel(bgR,16))/2<<16
                | (channel(bgL,8)+channel(bgR,8))/2<<8
                | (channel(bgL,0)+channel(bgR,0))/2;
            // Пустая прозрачная колба показывает фон. Жидкость отличается от фона.
            if(dist(rgb,bg)<3*38*38) continue;
            char color=classify(rgb);
            if(color==SortCore.UNKNOWN) {
                layers.append(SortCore.UNKNOWN);
                occupied++;
            } else {
                layers.append(color);
                occupied++; good++;
            }
        }
        f.colors=layers.toString();
        f.confidence=occupied==0 ? 1f : good/(float)occupied;
        return f;
    }

    public static Reading read(int[] p,int w,int h) {
        if(p==null||w<240||h<400||p.length<w*h) return null;
        Reading out=new Reading();
        // Геометрия подтверждена скриншотом игры: шесть верхних и три нижних колбы.
        for(float x:TOP_X) out.flasks.add(readFlask(p,w,h,x,.306f,.444f));
        for(float x:BOTTOM_X) out.flasks.add(readFlask(p,w,h,x,.522f,.660f));
        int total=0,known=0;
        for(Flask f:out.flasks) {
            total+=f.colors.length();
            for(int i=0;i<f.colors.length();i++) if(f.colors.charAt(i)!=SortCore.UNKNOWN) known++;
        }
        // Не принимаем пустое поле или кадр, где распознана лишь часть колб.
        if(total<8) return null;
        out.confidence=known/(float)Math.max(1,total);
        return out.confidence>=.70f ? out : null;
    }
}
