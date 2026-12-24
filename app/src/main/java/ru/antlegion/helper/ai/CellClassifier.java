package ru.antlegion.helper.ai;

/** Offline RGB clustering for cell-based mini-games. */
public final class CellClassifier {
    public static final class Colors {
        public final int[] labels;
        public final int[][] centers;
        Colors(int[] labels,int[][] centers){this.labels=labels;this.centers=centers;}
    }
    private CellClassifier(){}

    /** Deterministic farthest-point initialized k-means; returns -1 for invalid input. */
    public static Colors cluster(int[][] rgb,int k){
        if(rgb==null||rgb.length==0||k<1||k>rgb.length)return null;
        for(int[] c:rgb)if(c==null||c.length<3)return null;
        int[][] centers=new int[k][3];
        centers[0]=rgb[0].clone();
        for(int n=1;n<k;n++){
            int far=0;long farDist=-1;
            for(int i=0;i<rgb.length;i++){
                long nearest=Long.MAX_VALUE;
                for(int j=0;j<n;j++)nearest=Math.min(nearest,distance(rgb[i],centers[j]));
                if(nearest>farDist){farDist=nearest;far=i;}
            }
            centers[n]=rgb[far].clone();
        }
        int[] labels=new int[rgb.length];
        for(int iter=0;iter<20;iter++){
            boolean changed=false;
            long[][] sums=new long[k][3];int[] counts=new int[k];
            for(int i=0;i<rgb.length;i++){
                int best=0;long bd=Long.MAX_VALUE;
                for(int j=0;j<k;j++){long d=distance(rgb[i],centers[j]);if(d<bd){bd=d;best=j;}}
                if(labels[i]!=best)changed=true;
                labels[i]=best;counts[best]++;
                for(int c=0;c<3;c++)sums[best][c]+=rgb[i][c];
            }
            for(int j=0;j<k;j++)if(counts[j]>0)for(int c=0;c<3;c++)centers[j][c]=(int)(sums[j][c]/counts[j]);
            if(!changed&&iter>0)break;
        }
        return new Colors(labels,centers);
    }
    public static long distance(int[] a,int[] b){
        long r=a[0]-b[0],g=a[1]-b[1],bl=a[2]-b[2];
        return r*r+g*g+bl*bl;
    }
}
