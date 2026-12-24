package ru.antlegion.helper.android;

import android.graphics.Bitmap;
import ru.antlegion.helper.ai.GridDetector;

/** Android adapter for the pure-Java local grid detector. */
public final class LocalGridVision {
    public static final class Result {
        public final int rows,cols,left,top,cell;
        public final int[][] rgb;
        public final double confidence;
        Result(GridDetector.Result r) {
            rows=r.rows;cols=r.cols;left=r.left;top=r.top;cell=r.cell;rgb=r.rgb;confidence=r.confidence;
        }
        public float centerX(int c){return left+(c+.5f)*cell;}
        public float centerY(int r){return top+(r+.5f)*cell;}
        public float[] rect(int width,int height){return new float[]{left/(float)width,top/(float)height,cols*cell/(float)width,rows*cell/(float)height};}
    }
    private LocalGridVision(){}
    public static Result detect(Bitmap bitmap,int rows,int cols){
        if(bitmap==null||bitmap.isRecycled())return null;
        int w=bitmap.getWidth(),h=bitmap.getHeight();
        int[] pixels=new int[w*h];
        bitmap.getPixels(pixels,0,w,0,0,w,h);
        GridDetector.Result r=GridDetector.detect(pixels,w,h,rows,cols);
        return r==null?null:new Result(r);
    }
}
