package ru.antlegion.helper.android;

import android.graphics.Bitmap;

/**
 * Локальный детектор игровых сеток. Не использует сеть, OCR или генеративные модели.
 * Ищет периодические границы клеток по контрастным проекциям, затем читает центры клеток.
 * Координаты результата относятся к исходному Bitmap.
 */
public final class LocalGridVision {
    public static final class Result {
        public final int rows, cols;
        public final int left, top, cell;
        public final int[][] rgb;
        public final double confidence;
        Result(int rows, int cols, int left, int top, int cell, int[][] rgb, double confidence) {
            this.rows=rows; this.cols=cols; this.left=left; this.top=top;
            this.cell=cell; this.rgb=rgb; this.confidence=confidence;
        }
        public float centerX(int c) { return left + (c + .5f) * cell; }
        public float centerY(int r) { return top + (r + .5f) * cell; }
        public float[] rect(int width, int height) {
            return new float[]{left/(float)width, top/(float)height,
                cols*cell/(float)width, rows*cell/(float)height};
        }
    }

    private LocalGridVision() {}

    public static Result detect(Bitmap bitmap, int rows, int cols) {
        if (bitmap == null || bitmap.isRecycled() || rows < 2 || cols < 2) return null;
        int w=bitmap.getWidth(), h=bitmap.getHeight();
        if (w < cols*12 || h < rows*12) return null;
        int[] pixels = new int[w*h];
        bitmap.getPixels(pixels,0,w,0,0,w,h);
        double[] vx=new double[w], hy=new double[h];
        // Проекции контраста. Шаг 2 уменьшает влияние мелких текстур и ускоряет обработку.
        for (int y=2; y<h-2; y+=2) for (int x=2; x<w-2; x+=2) {
            int p=pixels[y*w+x];
            vx[x] += Math.abs(luma(p)-luma(pixels[y*w+x-2])) + Math.abs(luma(p)-luma(pixels[y*w+x+2]));
            hy[y] += Math.abs(luma(p)-luma(pixels[(y-2)*w+x])) + Math.abs(luma(p)-luma(pixels[(y+2)*w+x]));
        }
        normalize(vx); normalize(hy);
        Axis ax=bestAxis(vx, cols, w), ay=bestAxis(hy, rows, h);
        if (ax==null || ay==null) return null;
        double confidence=Math.min(ax.score,ay.score);
        if (confidence < 0.075) return null;
        int cellX=(ax.end-ax.start)/cols, cellY=(ay.end-ay.start)/rows;
        if (Math.abs(cellX-cellY) > Math.max(4, Math.max(cellX,cellY)*0.18)) return null;
        int cell=(cellX+cellY)/2;
        int[][] rgb=new int[rows*cols][3];
        for (int r=0;r<rows;r++) for (int c=0;c<cols;c++) {
            int x=ax.start+(int)((c+.5)*cellX), y=ay.start+(int)((r+.5)*cellY);
            int color=meanCell(pixels,w,h,x,y,Math.max(2,cell/5));
            int i=r*cols+c;
            rgb[i][0]=(color>>16)&255; rgb[i][1]=(color>>8)&255; rgb[i][2]=color&255;
        }
        return new Result(rows,cols,ax.start,ay.start,cell,rgb,confidence);
    }

    private static final class Axis {
        int start,end; double score;
        Axis(int s,int e,double v){start=s;end=e;score=v;}
    }

    private static Axis bestAxis(double[] projection,int count,int size) {
        int minGap=Math.max(8,size/(count*2));
        int maxGap=size/count;
        Axis best=null;
        // Search line spacing and origin; score all expected grid boundaries.
        for (int gap=minGap; gap<=maxGap; gap+=Math.max(1,gap/28)) {
            int span=gap*count;
            if (span>size*0.92) continue;
            int startMin=(int)(size*.025), startMax=size-span-(int)(size*.025);
            int stride=Math.max(2,gap/5);
            for (int start=startMin;start<=startMax;start+=stride) {
                double sum=0, side=0;
                for(int k=0;k<=count;k++) {
                    int pos=start+k*gap;
                    sum+=peak(projection,pos,Math.max(2,gap/12));
                }
                for(int k=0;k<count;k++) {
                    int pos=start+(int)((k+.5)*gap);
                    side+=peak(projection,pos,Math.max(2,gap/12));
                }
                double score=sum/(count+1)-side/count*.55;
                if(best==null || score>best.score) best=new Axis(start,start+span,score);
            }
        }
        return best;
    }

    private static double peak(double[] a,int p,int radius) {
        double v=0;
        for(int i=Math.max(0,p-radius);i<=Math.min(a.length-1,p+radius);i++) v=Math.max(v,a[i]);
        return v;
    }

    private static void normalize(double[] a) {
        double max=0;
        for(double v:a) if(v>max) max=v;
        if(max<=0) return;
        for(int i=0;i<a.length;i++) a[i]/=max;
    }

    private static int meanCell(int[] p,int w,int h,int cx,int cy,int radius) {
        long rr=0,gg=0,bb=0,n=0;
        for(int y=Math.max(0,cy-radius);y<=Math.min(h-1,cy+radius);y+=2)
            for(int x=Math.max(0,cx-radius);x<=Math.min(w-1,cx+radius);x+=2) {
                int c=p[y*w+x]; rr+=(c>>16)&255; gg+=(c>>8)&255; bb+=c&255; n++;
            }
        if(n==0)return 0;
        return (int)(rr/n)<<16 | (int)(gg/n)<<8 | (int)(bb/n);
    }

    private static int luma(int c) {
        return (((c>>16)&255)*299+((c>>8)&255)*587+(c&255)*114)/1000;
    }
}
