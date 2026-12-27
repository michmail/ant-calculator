package ru.antlegion.helper.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import ru.antlegion.helper.core.MahjongCore;

/**
 * Conservative local reader for the triple-match Mahjong layout.
 * It detects repeated light tile faces and compares their artwork using normalized
 * color-cell fingerprints. Ambiguous or incomplete boards are rejected.
 */
public final class MahjongVision {
    private MahjongVision() {}

    public static final class Reading {
        public final List<MahjongCore.Tile> tiles;
        public final int[] typeByTile;
        public final int width, height;
        public final float confidence;
        private Reading(List<MahjongCore.Tile> tiles, int[] types, int w, int h, float confidence) {
            this.tiles = tiles; this.typeByTile = types;
            this.width = w; this.height = h; this.confidence = confidence;
        }
    }

    private static final class Face {
        int x, y, w, h, layer, type;
        float score;
        float[] fingerprint;
        Face(int x, int y, int w, int h, float score, float[] fp) {
            this.x=x; this.y=y; this.w=w; this.h=h; this.score=score; this.fingerprint=fp;
        }
    }

    /** Returns null unless a sufficiently clear board-like collection of tiles is visible. */
    public static Reading read(int[] pixels, int width, int height) {
        if (pixels == null || width < 300 || height < 500 || pixels.length < width * height) return null;
        int tileW = Math.round(width * .132f);
        int tileH = Math.round(height * .067f);
        if (tileW < 35 || tileH < 35) return null;
        int left = Math.round(width * .025f), right = Math.round(width * .975f);
        int top = Math.round(height * .145f), bottom = Math.round(height * .56f);
        int sx = Math.max(3, tileW / 16), sy = Math.max(3, tileH / 14);
        List<Face> found = new ArrayList<Face>();
        for (int y=top; y+tileH<bottom; y+=sy) {
            for (int x=left; x+tileW<right; x+=sx) {
                float score = faceScore(pixels,width,height,x,y,tileW,tileH);
                if (score < .69f) continue;
                float[] fp = fingerprint(pixels,width,x,y,tileW,tileH);
                Face candidate = new Face(x,y,tileW,tileH,score,fp);
                boolean duplicate=false;
                for (Face old:found) {
                    if (iou(candidate,old) > .48f) {
                        if (candidate.score > old.score) {
                            found.remove(old);
                            break;
                        }
                        duplicate=true;
                        break;
                    }
                }
                if (!duplicate) found.add(candidate);
            }
        }
        if (found.size() < 9 || found.size() > 160) return null;
        Collections.sort(found,new Comparator<Face>() {
            @Override public int compare(Face a, Face b) { return Float.compare(b.score,a.score); }
        });
        // Keep only candidates with a distinct center; overlapping scans of the same tile are suppressed.
        List<Face> faces = new ArrayList<Face>();
        for (Face f:found) {
            boolean near=false;
            for (Face a:faces) if (Math.abs(f.x-a.x)<tileW*.42f && Math.abs(f.y-a.y)<tileH*.42f) { near=true; break; }
            if (!near) faces.add(f);
        }
        if (faces.size() < 9 || faces.size() > 100) return null;

        // A face whose center is hidden by another detected face belongs to a lower layer.
        int maxCovered=0;
        int[] covered=new int[faces.size()];
        for (int i=0;i<faces.size();i++) {
            Face a=faces.get(i);
            for (int j=0;j<faces.size();j++) if (i!=j) {
                Face b=faces.get(j);
                if (a.x+a.w*.5f > b.x+2 && a.x+a.w*.5f < b.x+b.w-2
                    && a.y+a.h*.5f > b.y+2 && a.y+a.h*.5f < b.y+b.h-2) covered[i]++;
            }
            maxCovered=Math.max(maxCovered,covered[i]);
        }
        for (int i=0;i<faces.size();i++) faces.get(i).layer=maxCovered-covered[i];

        // Assign identity by nearest visual fingerprint. Reject weakly separated identities.
        List<float[]> prototypes = new ArrayList<float[]>();
        for (Face f:faces) {
            int best=-1; float distance=Float.MAX_VALUE;
            for (int i=0;i<prototypes.size();i++) {
                float d=distance(f.fingerprint,prototypes.get(i));
                if (d<distance) { distance=d; best=i; }
            }
            if (best<0 || distance>.105f) {
                f.type=prototypes.size();
                prototypes.add(f.fingerprint);
            } else {
                f.type=best;
            }
        }
        int[] counts=new int[prototypes.size()];
        for (Face f:faces) counts[f.type]++;
        // Triple-match boards should contain complete sets; unknown singletons make the plan unsafe.
        int complete=0, singleton=0;
        for (int n:counts) { if (n>=3) complete+=n; else singleton+=n; }
        if (complete < 9 || singleton > 2) return null;

        List<MahjongCore.Tile> tiles=new ArrayList<MahjongCore.Tile>();
        int[] types=new int[faces.size()];
        float quality=0;
        for (int i=0;i<faces.size();i++) {
            Face f=faces.get(i);
            types[i]=f.type;
            tiles.add(new MahjongCore.Tile(f.type,f.x,f.y,f.w,f.h,f.layer));
            quality+=f.score;
        }
        return new Reading(tiles,types,width,height,quality/faces.size());
    }

    private static float faceScore(int[] p,int w,int h,int x,int y,int tw,int th) {
        if (x<0||y<0||x+tw>=w||y+th>=h) return 0;
        int bright=0, samples=0, border=0, borderSamples=0;
        // White card frame and a light face; artwork itself may have any colors.
        for (int yy=0;yy<5;yy++) for (int xx=0;xx<5;xx++) {
            int px=x+tw*xx/4, py=y+th*yy/4;
            int c=p[py*w+px];
            if (luma(c)>188) bright++;
            samples++;
        }
        for (int k=0;k<12;k++) {
            int xx=x+tw*k/11, yy=y+th*k/11;
            int[] q={p[(y+2)*w+xx],p[(y+th-3)*w+xx],p[yy*w+x+2],p[yy*w+x+tw-3]};
            for (int c:q) { if(luma(c)>195) border++; borderSamples++; }
        }
        float face=bright/(float)samples, edge=border/(float)borderSamples;
        return .45f*face+.55f*edge;
    }

    private static float[] fingerprint(int[] p,int w,int x,int y,int tw,int th) {
        float[] out=new float[48];
        int n=0;
        for(int gy=0;gy<4;gy++) for(int gx=0;gx<4;gx++) {
            long r=0,g=0,b=0; int count=0;
            int x0=x+tw*(gx*2+1)/10, x1=x+tw*(gx*2+2)/10;
            int y0=y+th*(gy*2+1)/10, y1=y+th*(gy*2+2)/10;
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
