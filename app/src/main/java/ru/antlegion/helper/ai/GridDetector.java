package ru.antlegion.helper.ai;

/** Pure-Java periodic grid detector. Pixels are ARGB; no Android or network dependency. */
public final class GridDetector {
    public static final class Result {
        public final int rows, cols, left, top, cell;
        public final int[][] rgb;
        public final double confidence;
        Result(int rows,int cols,int left,int top,int cell,int[][] rgb,double confidence) {
            this.rows=rows;this.cols=cols;this.left=left;this.top=top;this.cell=cell;this.rgb=rgb;this.confidence=confidence;
        }
    }
    private GridDetector() {}

    public static Result detect(int[] pixels,int w,int h,int rows,int cols) {
        if(pixels==null||w<cols*12||h<rows*12||pixels.length<w*h||rows<2||cols<2)return null;
        double[] vx=new double[w],hy=new double[h];
        for(int y=2;y<h-2;y+=2)for(int x=2;x<w-2;x+=2){
            int p=pixels[y*w+x];
            vx[x]+=Math.abs(luma(p)-luma(pixels[y*w+x-2]))+Math.abs(luma(p)-luma(pixels[y*w+x+2]));
            hy[y]+=Math.abs(luma(p)-luma(pixels[(y-2)*w+x]))+Math.abs(luma(p)-luma(pixels[(y+2)*w+x]));
        }
        normalize(vx);normalize(hy);
        Axis ax=bestAxis(vx,cols,w),ay=bestAxis(hy,rows,h);
        if(ax==null||ay==null)return null;
        double confidence=Math.min(ax.score,ay.score);
        if(confidence<0.075)return null;
        int cellX=(ax.end-ax.start)/cols,cellY=(ay.end-ay.start)/rows;
        if(Math.abs(cellX-cellY)>Math.max(4,Math.max(cellX,cellY)*0.18))return null;
        int cell=(cellX+cellY)/2;
        int[][] rgb=new int[rows*cols][3];
        for(int r=0;r<rows;r++)for(int c=0;c<cols;c++){
            int x=ax.start+(int)((c+.5)*cellX),y=ay.start+(int)((r+.5)*cellY);
            int color=meanCell(pixels,w,h,x,y,Math.max(2,cell/5)),i=r*cols+c;
            rgb[i][0]=(color>>16)&255;rgb[i][1]=(color>>8)&255;rgb[i][2]=color&255;
        }
        return new Result(rows,cols,ax.start,ay.start,cell,rgb,confidence);
    }
    private static final class Axis {int start,end;double score;Axis(int s,int e,double v){start=s;end=e;score=v;}}
    private static Axis bestAxis(double[] p,int count,int size){
        int minGap=Math.max(8,size/(count*2)),maxGap=size/count;Axis best=null;
        for(int gap=minGap;gap<=maxGap;gap+=Math.max(1,gap/28)){
            int span=gap*count;if(span>size*.92)continue;
            int lo=(int)(size*.025),hi=size-span-(int)(size*.025),stride=Math.max(2,gap/5);
            for(int start=lo;start<=hi;start+=stride){
                double sum=0,side=0;
                for(int k=0;k<=count;k++)sum+=peak(p,start+k*gap,Math.max(2,gap/12));
                for(int k=0;k<count;k++)side+=peak(p,start+(int)((k+.5)*gap),Math.max(2,gap/12));
                double score=sum/(count+1)-side/count*.55;
                if(best==null||score>best.score)best=new Axis(start,start+span,score);
            }
        }
        return best;
    }
    private static double peak(double[] a,int p,int r){double v=0;for(int i=Math.max(0,p-r);i<=Math.min(a.length-1,p+r);i++)v=Math.max(v,a[i]);return v;}
    private static void normalize(double[] a){double m=0;for(double v:a)if(v>m)m=v;if(m>0)for(int i=0;i<a.length;i++)a[i]/=m;}
    private static int meanCell(int[] p,int w,int h,int cx,int cy,int rad){
        long r=0,g=0,b=0,n=0;
        for(int y=Math.max(0,cy-rad);y<=Math.min(h-1,cy+rad);y+=2)for(int x=Math.max(0,cx-rad);x<=Math.min(w-1,cx+rad);x+=2){
            int c=p[y*w+x];r+=(c>>16)&255;g+=(c>>8)&255;b+=c&255;n++;
        }
        return n==0?0:((int)(r/n)<<16)|((int)(g/n)<<8)|(int)(b/n);
    }
    private static int luma(int c){return (((c>>16)&255)*299+((c>>8)&255)*587+(c&255)*114)/1000;}
}
