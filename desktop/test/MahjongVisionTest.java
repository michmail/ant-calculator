import java.util.List;
import ru.antlegion.helper.ai.MahjongVision;

public final class MahjongVisionTest {
    public static void main(String[] args) {
        int w=828,h=1792,tw=Math.round(w*.132f),th=Math.round(tw*1.045f);
        int[] p=new int[w*h];
        java.util.Arrays.fill(p,0xff3d5634);
        int[][] pos={{350,270},{180,450},{350,450},{520,450},{70,630},{240,630},{410,630},{580,630},{350,810}};
        int[] colors={0xffd12d2d,0xffe6b52c,0xff35a6cf};
        for(int i=0;i<pos.length;i++) {
            int x=pos[i][0],y=pos[i][1],color=colors[i%3];
            for(int yy=y;yy<y+th;yy++) for(int xx=x;xx<x+tw;xx++) {
                boolean edge=xx<x+4||xx>=x+tw-4||yy<y+4||yy>=y+th-4;
                p[yy*w+xx]=edge?0xff777777:0xfff0f0f0;
            }
            for(int yy=y+th/3;yy<y+2*th/3;yy++) for(int xx=x+tw/3;xx<x+2*tw/3;xx++) p[yy*w+xx]=color;
        }
        MahjongVision.Reading r=MahjongVision.read(p,w,h);
        check(r!=null,"synthetic board should be detected");
        check(r.tiles.size()==9,"expected 9 board tiles, got "+r.tiles.size());
        check(r.trayTypes.isEmpty(),"empty tray should remain empty");
        System.out.println("MahjongVisionTest OK");
    }
    private static void check(boolean ok,String message) { if(!ok) throw new AssertionError(message); }
}
