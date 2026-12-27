import java.util.ArrayList;
import java.util.List;
import ru.antlegion.helper.core.MahjongCore;

public final class MahjongCoreTest {
    public static void main(String[] args) {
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
}
