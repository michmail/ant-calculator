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
        /** Для каждой плитки: номера плиток, которые её накрывают (у светлых пусто). */
        public final List<int[]> blockers = new ArrayList<int[]>();
        /** true — плитка светлая, её можно нажать сейчас. */
        public boolean[] free = new boolean[0];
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
        if(min>=188 && max-min<=26) return true;
        return r>165 && b>185 && g<150; // наша же рамка подсказки (цвет 0xE040FB), она лежит внутри плитки
    }

    public static Reading read(int[] p,int w,int h) {
        return read(p,w,h,true);
    }

    /** Быстрое чтение без затемнённых плиток — для проверки, изменилось ли поле. */
    public static Reading readBright(int[] p,int w,int h) {
        return read(p,w,h,false);
    }

    private static byte[] maskBuffer;
    private static int[] queueBuffer;

    private static synchronized Reading read(int[] p,int w,int h,boolean covered) {
        if(p==null || w<300 || h<500 || p.length<(long)w*h) return null;
        int top=h*7/100, bottom=h*96/100;
        if(maskBuffer==null || maskBuffer.length!=w*h) { maskBuffer=new byte[w*h]; queueBuffer=new int[w*h]; }
        byte[] mask=maskBuffer;
        java.util.Arrays.fill(mask,(byte)0);
        for(int i=top*w;i<bottom*w;i++) if(face(p[i])) mask[i]=1;

        int[] queue=queueBuffer;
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
        List<MahjongCore.Tile> inTray=new ArrayList<MahjongCore.Tile>();
        for(int[] b:boxes) {
            float[] fp=picture(p,w,b);
            if(fp==null) continue; // пустое белое пятно без картинки
            int type=find(types,fp);
            if(type<0) { type=types.size(); types.add(fp); }
            if(b[1]>=trayTop) {
                tray.add(type);
                inTray.add(new MahjongCore.Tile(type,b[0],b[1],b[2],b[3],0));
            }
            else {
                tiles.add(new MahjongCore.Tile(type,b[0],b[1],b[2],b[3],0));
                reveal.add(hidden(p,w,h,b));
            }
        }
        if(tiles.isEmpty() || tray.size()>7) return null;
        float[] rv=new float[reveal.size()];
        for(int i=0;i<rv.length;i++) rv[i]=reveal.get(i);
        if(!covered) return new Reading(tiles,tray,rv,types,w,h,1f);
        return addCovered(p,w,h,tiles,inTray,tray,rv,types,side);
    }

    // ---------------------------------------------------------- затемнённые (закрытые) плитки

    /** Во сколько раз игра затемняет закрытую плитку. */
    private static final float SHADE = .40f;
    private static final int Q = MahjongTemplates.SIZE/2;
    private static final float CELL_LIMIT = .125f;
    /** Встроенные образцы плюс те, что увидены на новых уровнях: [картинка][пиксель*3], 0..255. */
    private static final List<int[]> LIBRARY = new ArrayList<int[]>();

    /** Сколько картинок держим всего: встроенные плюс недавно выученные. */
    private static final int LIMIT = 24;
    /** Новая картинка с прошлого кадра: в память она попадает, только если увидена дважды. */
    private static final List<int[]> PENDING = new ArrayList<int[]>();
    private static final List<Integer> USED = new ArrayList<Integer>();
    private static int frame;

    private static float distance(int[][] quarters,int[] tpl) {
        float d=0;
        for(int q=0;q<4;q++) d+=quadrant(quarters[q],tpl,q,1f)/4;
        return d;
    }

    private static int nearest(int[][] quarters,List<int[]> list) {
        int best=-1; float bd=.07f;
        for(int i=0;i<list.size();i++) {
            float d=distance(quarters,list.get(i));
            if(d<bd) { bd=d; best=i; }
        }
        return best;
    }

    /** Запоминает картинку, увиденную на двух кадрах; когда места нет, забывает самую давнюю из выученных. */
    private static void learn(List<int[]> seen) {
        List<int[]> lib=library();
        List<int[]> waiting=new ArrayList<int[]>();
        for(int[] tpl:seen) {
            int[][] quarters=quarters(tpl);
            if(nearest(quarters,lib)>=0) continue;
            if(nearest(quarters,PENDING)<0) { waiting.add(tpl); continue; }
            if(lib.size()<LIMIT) { lib.add(tpl); USED.add(frame); continue; }
            int old=MahjongTemplates.COUNT;
            for(int i=old+1;i<lib.size();i++) if(USED.get(i)<USED.get(old)) old=i;
            if(USED.get(old)==frame) continue;
            lib.set(old,tpl); USED.set(old,frame);
        }
        PENDING.clear();
        PENDING.addAll(waiting);
    }

    private static int[][] quarters(int[] tpl) {
        int[][] out=new int[4][Q*Q*3];
        for(int q=0;q<4;q++) for(int y=0;y<Q;y++)
            System.arraycopy(tpl,((y+(q>>1)*Q)*MahjongTemplates.SIZE+(q&1)*Q)*3,out[q],y*Q*3,Q*3);
        return out;
    }

    private static synchronized List<int[]> library() {
        if(LIBRARY.isEmpty()) {
            byte[] d=MahjongTemplates.data();
            int size=MahjongTemplates.SIZE*MahjongTemplates.SIZE*3;
            for(int t=0;t<MahjongTemplates.COUNT;t++) {
                int[] m=new int[size];
                for(int i=0;i<size;i++) m[i]=d[t*size+i]&255;
                LIBRARY.add(m);
                USED.add(0);
            }
        }
        return LIBRARY;
    }

    /** Средний цвет по прямоугольникам сетки n×n. */
    private static int[] sample(int[] p,int w,int h,float left,float top,float wide,float high,int n) {
        int[] out=new int[n*n*3];
        for(int gy=0;gy<n;gy++) for(int gx=0;gx<n;gx++) {
            int x0=Math.round(left+wide*gx/n), x1=Math.max(x0+1,Math.round(left+wide*(gx+1)/n));
            int y0=Math.round(top+high*gy/n), y1=Math.max(y0+1,Math.round(top+high*(gy+1)/n));
            int r=0,g=0,b=0,c=0;
            for(int y=Math.max(0,y0);y<Math.min(h,y1);y++) for(int x=Math.max(0,x0);x<Math.min(w,x1);x++) {
                int v=p[y*w+x]; r+=(v>>16)&255; g+=(v>>8)&255; b+=v&255; c++;
            }
            if(c==0) c=1;
            int k=(gy*n+gx)*3;
            out[k]=r/c; out[k+1]=g/c; out[k+2]=b/c;
        }
        return out;
    }

    /** Насколько кусок экрана похож на четверть q образца при яркости shade: 0 — совпадает. */
    private static float quadrant(int[] cell,int[] tpl,int q,float shade) {
        int ox=(q&1)*Q, oy=(q>>1)*Q;
        float d=0;
        for(int y=0;y<Q;y++) for(int x=0;x<Q;x++) for(int c=0;c<3;c++) {
            d+=Math.abs(cell[(y*Q+x)*3+c]/shade - tpl[((y+oy)*MahjongTemplates.SIZE+x+ox)*3+c]);
        }
        return d/(Q*Q*3*255f);
    }

    /**
     * Плитки лежат на сетке с шагом в полплитки, поэтому в каждой клетке сетки видна ровно одна четверть
     * самой верхней плитки. По четвертям восстанавливаются закрытые плитки и то, кто кого накрывает.
     */
    private static Reading addCovered(int[] p,int w,int h,List<MahjongCore.Tile> bright,List<MahjongCore.Tile> inTray,
                                      List<Integer> tray,
                                      float[] brightReveal,List<float[]> types,int side) {
        final float hx=side*.522f, hy=side*.559f;
        // начало сетки — по медиане всех светлых плиток, чтобы одна неточная не сдвигала всё
        float ax=origin(bright,true,hx)-side*.018f, ay=origin(bright,false,hy)-side*.03f;
        int iMin=-(int)(ax/hx), iMax=(int)((w-ax)/hx)+1;
        int jMin=-(int)((ay-h*.09f)/hy), jMax=(int)((h*.78f-ay)/hy);
        int cols=iMax-iMin+2, rows=jMax-jMin+2;
        if(cols<=0 || rows<=0 || cols>60 || rows>60) return null;

        // тип плитки = номер картинки в библиотеке, поэтому он одинаков во всех кадрах
        List<int[]> lib=library();
        List<MahjongCore.Tile> known=new ArrayList<MahjongCore.Tile>(bright);
        known.addAll(inTray); // картинки из лотка тоже нужны, чтобы узнать такие же затемнённые
        int[] libType=new int[known.size()];
        // образцы этого кадра: память плюс незнакомые картинки, которые видны сейчас
        List<int[]> templates;
        synchronized(MahjongVision.class) {
            frame++;
            templates=new ArrayList<int[]>(library());
            int remembered=templates.size();
            List<int[]> fresh=new ArrayList<int[]>();
            for(int n=0;n<known.size();n++) {
                MahjongCore.Tile t=known.get(n);
                float x0=t.x-side*.018f, y0=t.y-side*.03f;
                int[][] quarters=new int[4][];
                for(int q=0;q<4;q++) quarters[q]=sample(p,w,h,x0+(q&1)*hx,y0+(q>>1)*hy,hx,hy,Q);
                int best=nearest(quarters,templates);
                if(best<0) {
                    best=templates.size();
                    templates.add(sample(p,w,h,x0,y0,2*hx,2*hy,MahjongTemplates.SIZE));
                    fresh.add(templates.get(best));
                } else if(best<remembered) USED.set(best,frame);
                libType[n]=best;
            }
            learn(fresh);
        }
        types.clear();
        for(int[] tpl:templates) types.add(picture(tpl));
        List<MahjongCore.Tile> typed=new ArrayList<MahjongCore.Tile>();
        for(int n=0;n<bright.size();n++) {
            MahjongCore.Tile t=bright.get(n);
            typed.add(new MahjongCore.Tile(libType[n],t.x,t.y,t.w,t.h,0));
        }
        tray=new ArrayList<Integer>();
        for(int n=bright.size();n<known.size();n++) tray.add(libType[n]);
        bright=typed;

        // кто виден в каждой клетке: -1 ничего, иначе номер позиции
        int[] owner=new int[cols*rows];
        java.util.Arrays.fill(owner,-1);
        java.util.Map<Integer,float[]> votes=new java.util.LinkedHashMap<Integer,float[]>();
        java.util.Set<Integer> lit=new java.util.HashSet<Integer>();
        List<Integer> litPos=new ArrayList<Integer>();
        for(MahjongCore.Tile t:bright) {
            int i=Math.round((t.x-side*.018f-ax)/hx)-iMin, j=Math.round((t.y-side*.03f-ay)/hy)-jMin;
            if(i<0 || j<0 || i>cols-2 || j>rows-2) { litPos.add(-1); continue; }
            int pos=j*cols+i;
            litPos.add(pos); lit.add(pos);
            for(int q=0;q<4;q++) owner[(j+(q>>1))*cols+i+(q&1)]=pos;
        }
        for(int j=0;j<rows;j++) for(int i=0;i<cols;i++) {
            if(owner[j*cols+i]>=0) continue;
            float x=ax+(i+iMin)*hx, y=ay+(j+jMin)*hy;
            if(x<-hx*.2f || x+hx>w+hx*.2f || y<h*.08f || y+hy>h*.80f) continue;
            // быстрый отсев фона: в клетке плитки много серого или тёмной картинки
            int cx=Math.min(w-1,Math.max(0,Math.round(x+hx/2))), cy=Math.min(h-1,Math.max(0,Math.round(y+hy/2)));
            if(luma(p[cy*w+cx])>150) continue;
            int[] cell=sample(p,w,h,x,y,hx,hy,Q);
            float best=CELL_LIMIT; int bq=-1;
            float[] ds=new float[templates.size()*4];
            for(int t=0;t<templates.size();t++) for(int q=0;q<4;q++) {
                float d=quadrant(cell,templates.get(t),q,SHADE);
                ds[t*4+q]=d;
                if(d<best) { best=d; bq=q; }
            }
            if(bq<0) continue;
            int oi=i-(bq&1), oj=j-(bq>>1);
            if(oi<0 || oj<0) continue;
            int pos=oj*cols+oi;
            if(lit.contains(pos)) continue;
            owner[j*cols+i]=pos;
            float[] v=votes.get(pos);
            if(v==null) { v=new float[templates.size()]; votes.put(pos,v); }
            for(int t=0;t<templates.size();t++) v[t]+=ds[t*4+bq];
        }

        List<MahjongCore.Tile> all=new ArrayList<MahjongCore.Tile>(bright);
        List<Integer> positions=new ArrayList<Integer>(litPos);
        for(java.util.Map.Entry<Integer,float[]> e:votes.entrySet()) {
            float[] v=e.getValue();
            int best=0;
            for(int t=1;t<v.length;t++) if(v[t]<v[best]) best=t;
            int oi=e.getKey()%cols+iMin, oj=e.getKey()/cols+jMin;
            all.add(new MahjongCore.Tile(best,ax+oi*hx+side*.018f,ay+oj*hy+side*.03f,side,bright.get(0).h,0));
            positions.add(e.getKey());
        }
        if(all.size()>128) return null;

        java.util.Map<Integer,Integer> index=new java.util.HashMap<Integer,Integer>();
        for(int i=0;i<positions.size();i++) if(positions.get(i)>=0) index.put(positions.get(i),i);
        Reading out=new Reading(all,tray,java.util.Arrays.copyOf(brightReveal,all.size()),types,w,h,1f);
        out.free=new boolean[all.size()];
        for(int n=0;n<all.size();n++) {
            out.free[n]=n<bright.size();
            int pos=positions.get(n);
            java.util.Set<Integer> over=new java.util.LinkedHashSet<Integer>();
            if(!out.free[n] && pos>=0) {
                for(int q=0;q<4;q++) {
                    int cell=pos+(q&1)+(q>>1)*cols;
                    if(cell<owner.length && owner[cell]>=0 && owner[cell]!=pos) over.add(index.get(owner[cell]));
                }
            }
            int[] list=new int[over.size()];
            int k=0;
            for(int v:over) list[k++]=v;
            out.blockers.add(list);
        }
        return out;
    }

    private static float origin(List<MahjongCore.Tile> tiles,boolean horizontal,float step) {
        float first=horizontal?tiles.get(0).x:tiles.get(0).y;
        float[] off=new float[tiles.size()];
        for(int i=0;i<off.length;i++) {
            float d=(horizontal?tiles.get(i).x:tiles.get(i).y)-first;
            off[i]=d-Math.round(d/step)*step;
        }
        java.util.Arrays.sort(off);
        return first+off[off.length/2];
    }

    /** Приводит образец из библиотеки к тому же виду, что и картинка светлой плитки. */
    private static float[] picture(int[] tpl) {
        int n=MahjongTemplates.SIZE;
        float[] out=new float[GRID*GRID*3];
        for(int gy=0;gy<GRID;gy++) for(int gx=0;gx<GRID;gx++) {
            int x=Math.min(n-1,(int)(n*(.16f+(gx+.5f)*.068f))), y=Math.min(n-1,(int)(n*(.16f+(gy+.5f)*.068f)));
            for(int c=0;c<3;c++) out[(gy*GRID+gx)*3+c]=tpl[(y*n+x)*3+c]/255f;
        }
        return out;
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

    private static int luma(int c) {
        return (((c>>16)&255)*299+((c>>8)&255)*587+(c&255)*114)/1000;
    }
}
