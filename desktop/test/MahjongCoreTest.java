import java.util.ArrayList;
import java.util.List;
import ru.antlegion.helper.core.MahjongCore;

public final class MahjongCoreTest {
    public static void main(String[] args) {
        adviseChecks();
        triplesClearAndSolve();
        coveredTilesBecomeAvailable();
        fullTrayDoesNotInventAMove();
        existingTrayPairIsCounted();
        System.out.println("MahjongCoreTest OK");
    }

    private static void triplesClearAndSolve() {
        List<MahjongCore.Tile> tiles = new ArrayList<MahjongCore.Tile>();
        tiles.add(new MahjongCore.Tile(7, 0, 0, 20, 20, 0));
        tiles.add(new MahjongCore.Tile(7, 30, 0, 20, 20, 0));
        tiles.add(new MahjongCore.Tile(7, 60, 0, 20, 20, 0));
        MahjongCore.Plan p = MahjongCore.plan(tiles, 7);
        check(p.solved && p.movesPlanned == 3 && p.firstMove >= 0, "three equal tiles should clear");
    }

    private static void coveredTilesBecomeAvailable() {
        List<MahjongCore.Tile> tiles = new ArrayList<MahjongCore.Tile>();
        tiles.add(new MahjongCore.Tile(1, 0, 0, 40, 40, 0));
        tiles.add(new MahjongCore.Tile(2, 0, 0, 40, 40, 1));
        tiles.add(new MahjongCore.Tile(1, 50, 0, 40, 40, 0));
        tiles.add(new MahjongCore.Tile(1, 100, 0, 40, 40, 0));
        MahjongCore.Plan p = MahjongCore.plan(tiles, 7);
        check(p.firstMove >= 0, "a top tile should be selectable first");
    }

    private static void fullTrayDoesNotInventAMove() {
        List<MahjongCore.Tile> tiles = new ArrayList<MahjongCore.Tile>();
        for (int i = 0; i < 4; i++) tiles.add(new MahjongCore.Tile(i, i * 30, 0, 20, 20, 0));
        MahjongCore.Plan p = MahjongCore.plan(tiles, 3);
        check(!p.solved, "four unique tiles cannot be cleared with a three-slot tray");
    }

    private static void existingTrayPairIsCounted() {
        List<MahjongCore.Tile> tiles = new ArrayList<MahjongCore.Tile>();
        tiles.add(new MahjongCore.Tile(7, 0, 0, 20, 20, 0));
        List<Integer> tray = new ArrayList<Integer>();
        tray.add(7); tray.add(7);
        MahjongCore.Plan p = MahjongCore.plan(tiles, tray, 7);
        check(p.solved && p.movesPlanned == 1 && p.trayUsed == 0,
            "a board tile must complete a pair already in the tray");
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void adviseChecks() {
        java.util.List<MahjongCore.Tile> t=new java.util.ArrayList<MahjongCore.Tile>();
        int[] types={0,1,1,2,0,0};
        for(int i=0;i<types.length;i++) t.add(new MahjongCore.Tile(types[i],i*100,0,90,90,0));
        float[] rv=new float[types.length];
        MahjongCore.Advice a=MahjongCore.advise(t,java.util.Arrays.asList(1),rv,7,-1);
        if(!a.triple || a.moves.length!=2 || t.get(a.moves[0]).type!=1) throw new AssertionError("pair from tray first");
        a=MahjongCore.advise(t,java.util.Collections.<Integer>emptyList(),rv,7,-1);
        if(!a.triple || a.moves.length!=3 || t.get(a.moves[0]).type!=0) throw new AssertionError("full triple");
        a=MahjongCore.advise(t,java.util.Arrays.asList(3,3,4,4,5,2),rv,7,-1);
        if(a.triple || a.moves.length!=0) throw new AssertionError("no blind move with one free slot");
        System.out.println("Mahjong advise OK");
    }
}
