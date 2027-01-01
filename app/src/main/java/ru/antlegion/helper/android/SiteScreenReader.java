package ru.antlegion.helper.android;

import android.graphics.Bitmap;
import ru.antlegion.helper.ai.AiDecision;
import ru.antlegion.helper.ai.AiAction;
import ru.antlegion.helper.ai.BlockBlastVision;
import ru.antlegion.helper.ai.TetraVision;
import ru.antlegion.helper.ai.TetraPlanner;
import ru.antlegion.helper.ai.MahjongVision;
import ru.antlegion.helper.core.MahjongCore;
import ru.antlegion.helper.core.MahjongSolver;
import ru.antlegion.helper.core.FlowerCore;
import ru.antlegion.helper.core.TetraCore;

import java.util.ArrayList;
import java.util.List;

/**
 * Локальные профили чтения экранов, составленные по публичной разметке и правилам Ant Legion Helper.
 * Не обращается к сети. Любая неоднозначность приводит к WAIT, а не к выдуманному состоянию.
 */
final class SiteScreenReader {
    private SiteScreenReader() {}

    static AiDecision flower(Bitmap image) {
        LocalGridVision.Result g = LocalGridVision.detect(image, FlowerCore.ROWS, FlowerCore.COLS);
        if (g == null) return AiDecision.waitAndLook("Цветочная доска: не удалось уверенно найти сетку 5×7.");
        FlowerCore f = new FlowerCore();
        int recognized = 0, unknown = 0;
        for (int i=0;i<FlowerCore.TOTAL;i++) {
            int color = nearestFlower(g.rgb[i]);
            f.board[i] = color;
            if (color >= 0) recognized++; else unknown++;
        }
        if (recognized < 24) return AiDecision.waitAndLook("Цветочная доска 5×7 найдена, но цвета распознаны недостаточно уверенно ("+recognized+"/35).");
        StringBuilder out = new StringBuilder("Локально распознана цветочная доска 5×7. Цветов: "+recognized+"/35.");
        String[] units = FlowerCore.SOLDIERS;
        boolean any = false;
        for (String unit : units) {
            f.soldiers.clear();
            f.soldiers.add(unit);
            f.recalc();
            if (!f.used.isEmpty()) {
                any = true;
                out.append("\n").append(unitName(unit)).append(":");
                for (Integer id : f.used) {
                    FlowerCore.Combo c = FlowerCore.comboById(id);
                    if (c != null) out.append("\n• ").append(c.description);
                }
            }
        }
        if (!any) out.append("\nСовпадений комбинаций не найдено.");
        if (unknown > 0) out.append("\nНеуверенных клеток: ").append(unknown).append(" — проверьте распознавание.");
        out.append("\nРаспознано на устройстве; для выбора подсказки учитываются все три типа войск, так как активная кнопка не всегда читается с игрового кадра.");
        return AiDecision.done(out.toString());
    }

    private static volatile MahjongVision.Reading mahjongShown;
    private static volatile long mahjongHash;

    /** covered=false — только светлые плитки и лоток: этого хватает, чтобы заметить ход. */
    private static MahjongVision.Reading mahjongRead(Bitmap image, boolean covered) {
        int w=image.getWidth(), h=image.getHeight();
        int[] pixels=buffer(w*h);
        image.getPixels(pixels,0,w,0,0,w,h);
        return covered ? MahjongVision.read(pixels,w,h) : MahjongVision.readBright(pixels,w,h);
    }

    /** Состояние поля для AiHelper: анимированный фон его не меняет. */
    static Long mahjongState(Bitmap image) {
        MahjongVision.Reading now=mahjongRead(image,false);
        if(now==null) return Long.valueOf(-1L);
        MahjongVision.Reading old=mahjongShown;
        if(old!=null && same(old,now)) return Long.valueOf(mahjongHash);
        return Long.valueOf(hash(now));
    }

    /** Не зависит от порядка плиток: он может меняться на пару пикселей. */
    private static long hash(MahjongVision.Reading r) {
        long v=r.trayTypes.size()*1000003L;
        for(MahjongCore.Tile t:r.tiles) {
            long one=Math.round(t.x/(t.w/3f))*7919L+Math.round(t.y/(t.h/3f))*104729L+color(r.types.get(t.type));
            v+=one*one;
        }
        for(int t:r.trayTypes) { long c=color(r.types.get(t))+13; v+=c*c*c; }
        return v;
    }

    private static int color(float[] fp) {
        float[] m=new float[3];
        for(int i=0;i<fp.length;i++) m[i%3]+=fp[i];
        int out=0;
        for(float f:m) out=out*16+Math.round(f/(fp.length/3)*12);
        return out;
    }

    private static boolean samePicture(MahjongVision.Reading a,int i,MahjongVision.Reading b,int j) {
        return MahjongVision.find(java.util.Collections.singletonList(a.types.get(i)),b.types.get(j))==0;
    }

    private static boolean same(MahjongVision.Reading a,MahjongVision.Reading b) {
        if(a.tiles.size()!=b.tiles.size() || a.trayTypes.size()!=b.trayTypes.size()) return false;
        for(int i=0;i<a.trayTypes.size();i++)
            if(!samePicture(a,a.trayTypes.get(i),b,b.trayTypes.get(i))) return false;
        for(MahjongCore.Tile p:a.tiles) {
            boolean found=false;
            for(MahjongCore.Tile q:b.tiles) {
                if(Math.abs(p.x-q.x)<p.w/4f && Math.abs(p.y-q.y)<p.h/4f) { found=samePicture(a,p.type,b,q.type); break; }
            }
            if(!found) return false;
        }
        return true;
    }

    static AiDecision mahjong(Bitmap image) {
        if (image == null) return AiDecision.waitAndLook("Маджонг: ожидаю кадр игры.");
        mahjongShown=null;
        MahjongVision.Reading r=mahjongRead(image,true);
        if (r==null) return AiDecision.waitAndLook("Маджонг: не вижу плиток. Откройте поле целиком.");
        int n=r.tiles.size();
        int[] type=new int[n];
        for(int i=0;i<n;i++) type[i]=r.tiles.get(i).type;
        // сначала путь с запасной ячейкой в лотке (на случай невидимых плиток), если его нет — все 7
        MahjongSolver.Plan plan=MahjongSolver.solve(type,r.blockers,r.free,r.trayTypes,6,250);
        if(!plan.complete) plan=MahjongSolver.solve(type,r.blockers,r.free,r.trayTypes,7,600);
        MahjongVision.Reading seen=mahjongRead(image,false);
        if(seen!=null) { mahjongHash=hash(seen); mahjongShown=seen; }
        // подсвечиваем ближайшие ходы плана, пока они светлые (нажимаются прямо сейчас)
        List<AiAction> actions=new ArrayList<AiAction>();
        for (int i:plan.moves) {
            if(!r.free[i] || actions.size()==3) break;
            MahjongCore.Tile tile=r.tiles.get(i);
            AiAction action=AiAction.tap(tile.x+tile.w/2f,tile.y+tile.h/2f,"Нажмите обведённую плитку");
            action.cells=new float[0][3];
            action.source=new float[] {tile.x, tile.y, tile.w, tile.h};
            actions.add(action);
        }
        if (actions.isEmpty()) {
            return AiDecision.waitAndLook("Безопасного хода нет. Используйте «Возврат» или «Обновление».");
        }
        String text=plan.complete ? "Путь найден: нажимайте по номерам."
            : "Нажимайте по номерам (путь до конца пока не найден).";
        return AiDecision.act(text,actions);
    }

    private static String unitName(String id) {
        if ("scout".equals(id)) return "Разведчик";
        if ("fighter".equals(id)) return "Боец";
        return "Стрелок";
    }

    private static int nearestFlower(int[] rgb) {
        return ru.antlegion.helper.ai.SiteGameProfiles.Flower.classify(rgb);
    }

    /** Позиция, для которой сейчас показана обводка. */
    private static int[] pixelBuffer;

    /** Один буфер кадра на все проверки (вызывается только из потока распознавания). */
    private static synchronized int[] buffer(int size) {
        if(pixelBuffer==null || pixelBuffer.length!=size) pixelBuffer=new int[size];
        return pixelBuffer;
    }

    private static volatile TetraVision.Reading shown;

    /** Подсказка на экране больше не соответствует полю (считает последняя проверка состояния). */
    private static volatile boolean outdated;

    static boolean outdated() {
        return outdated;
    }

    /** Сколько проверок подряд поле не видно. */
    private static int lost;

    /** «Поля не видно»: значение меняется раз в восемь проверок, чтобы изредка запускать полный поиск заново. */
    private static Long lost() {
        return Long.valueOf(-1L - lost++ / 8);
    }

    private static int[] pixels(Bitmap image) {
        int w = image.getWidth(), h = image.getHeight();
        int[] p = buffer(w * h);
        image.getPixels(p, 0, w, 0, 0, w, h);
        return p;
    }

    /** Позиция «Блокбаста», для которой сейчас показана рамка. */
    private static volatile BlockBlastVision.Reading shownBlocks;
    private static long dragPrint, dragSince;
    private static long fallingPrint;
    private static int moving;

    private static long hash(BlockBlastVision.Reading r) {
        long hash = 0xcbf29ce484222325L;
        for (int row : r.rows) hash = (hash ^ row) * 0x100000001b3L;
        return (hash ^ r.next) * 0x100000001b3L;
    }

    /** Отличается только один ряд и почти тем же числом клеток: блок тащат пальцем, рамка ещё нужна. */
    private static boolean dragging(BlockBlastVision.Reading was, BlockBlastVision.Reading now) {
        if (was.next != now.next) return false;
        int rows = 0;
        for (int i = 0; i < was.rows.length; i++) {
            if (was.rows[i] == now.rows[i]) continue;
            rows++;
            if (Math.abs(Integer.bitCount(was.rows[i] & 0xFF) - Integer.bitCount(now.rows[i] & 0xFF)) > 1) return false;
        }
        return rows == 1;
    }

    /**
     * Красное мигание на последнем ходу: часть кадров читается плохо или никак, а поле на них то же самое.
     * held — поле, которому сейчас верим; chosen — по нему посчитать ход для текущего кадра.
     */
    private static BlockBlastVision.Reading held, chosen;
    /** Отпечатки последних красных кадров: новому полю среди мигания верим, когда оно прочиталось дважды. */
    private static final long[] redSeen = new long[6];
    private static int redCount, redRecently, unsure;

    /** true — этот кадр пропустить и оставить прежнее поле вместе с подсказкой. */
    private static boolean skip(BlockBlastVision.Reading now) {
        if (now != null && now.tinted) redRecently = 12;
        else if (redRecently > 0) redRecently--;
        if (held == null) return false;
        // сколько таких кадров подряд можно пропустить: без мигания это один случайный кадр
        int patience = redRecently > 0 ? 12 : 1;
        if (now == null) return unsure++ < patience;
        if (redRecently == 0) return false;
        if (now.moving || now.tint > .7f) return unsure++ < patience;
        if (!now.tinted) return false;
        boolean same = java.util.Arrays.equals(now.rows, held.rows);
        // те же блоки: полоски под красным слоем могут пропадать, подсказку из-за этого не меняем
        if (same && (now.next == 0 || now.tint >= .2f)) {
            unsure = 0;
            return true;
        }
        if (same || now.tint < .2f) return false;
        long print = hash(now);
        for (long seen : redSeen) if (seen == print) return false;
        redSeen[redCount++ % redSeen.length] = print;
        return unsure++ < patience;
    }

    /** Отпечаток поля «Блокбаста»: меняется, только когда меняются блоки или полоски. */
    static synchronized Long blocksState(Bitmap image) {
        BlockBlastVision.Reading now = BlockBlastVision.peek(pixels(image), image.getWidth(), image.getHeight());
        BlockBlastVision.Reading was = shownBlocks;
        chosen = null;
        if (skip(now)) {
            outdated = false;
            lost = 0;
            chosen = held;
            return Long.valueOf(hash(held));
        }
        if (now == null) {
            outdated = true;
            held = null;
            return lost();
        }
        lost = 0;
        // посреди движения значение каждый раз новое, чтобы подсказка не считалась по такому кадру
        // (не дольше нескольких секунд: вдруг это не движение, а постоянный эффект на поле)
        if (now.moving && moving++ < 10) {
            outdated = was != null;
            return Long.valueOf(Long.MIN_VALUE / 2 + moving);
        }
        if (!now.moving) moving = 0;
        long print = hash(now);
        outdated = was != null && hash(was) != print;
        if (outdated && dragging(was, now)) {
            // дольше двух секунд на месте — это уже не перетаскивание, а новая позиция
            long time = System.currentTimeMillis();
            if (dragPrint != print) {
                dragPrint = print;
                dragSince = time;
            }
            if (time - dragSince < 2000) {
                outdated = false;
                chosen = was;
                return Long.valueOf(hash(was));
            }
        }
        unsure = 0;
        held = chosen = now;
        return Long.valueOf(print);
    }

    static synchronized AiDecision blocks(Bitmap image) {
        BlockBlastVision.Reading r = chosen != null ? chosen
            : BlockBlastVision.read(pixels(image), image.getWidth(), image.getHeight());
        // «блоки падают» второй раз подряд на той же позиции — это уже не анимация, подсказываем как есть
        boolean anyway = r != null && fallingPrint == hash(r);
        AiDecision d = BlockBlastVision.decide(r, anyway);
        fallingPrint = r != null && d.status == AiDecision.WAIT ? hash(r) : 0;
        shownBlocks = d.status == AiDecision.ACT ? r : null;
        return d;
    }

    /** Отпечаток «Тетрамино»: поле и фигуры. Бегущая строка и анимированный фон его не меняют. */
    static synchronized Long tetraState(Bitmap image) {
        TetraVision.Reading now = TetraVision.peek(pixels(image), image.getWidth(), image.getHeight());
        TetraVision.Reading s = shown;
        outdated = false;
        if (now == null) return lost(); // ушли из мини-игры, идёт анимация или поле ещё ни разу не найдено
        lost = 0;
        if (s == null) return Long.valueOf(TetraVision.stateHash(now) * 2 + (now.piecesOk ? 1 : 0));
        // непонятная фигура в лотке (палец поверх) — не повод убирать подсказку
        if (!now.piecesOk || !TetraVision.changed(s, now)) return Long.valueOf(TetraVision.stateHash(s) * 2 + 1);
        // исчезли занятые клетки — сгорела линия, старая подсказка уже не к месту
        for (int i = 0; i < s.board.length; i++) if (s.board[i] == 1 && now.board[i] == 0) outdated = true;
        return Long.valueOf(TetraVision.stateHash(now) * 2 + 1);
    }

    static synchronized AiDecision tetra(Bitmap image, boolean rotate) {
        shown = null;
        TetraVision.Reading v = TetraVision.read(pixels(image), image.getWidth(), image.getHeight());
        if(v==null) return AiDecision.waitAndLook("Тетрамино: поле 9×9 не найдено. Откройте мини-игру целиком.");
        if(!v.piecesOk) return AiDecision.waitAndLook("Поле найдено, фигуры читаются неуверенно — подождите, пока закончится анимация.");
        TetraPlanner.Move move=TetraPlanner.best(v.board,v.pieces,rotate);
        if(move==null) return AiDecision.waitAndLook("Ни одна из фигур в лотке не помещается (или лоток пуст).");
        shown=v;
        TetraPlanner.Geometry geo=new TetraPlanner.Geometry();
        geo.boardX=v.left; geo.boardY=v.top; geo.boardSide=v.cell*TetraCore.SIZE;
        for(int i=0;i<3;i++){geo.slotX[i]=v.slotX[i];geo.slotY[i]=v.slotY[i];}
        AiAction action=TetraPlanner.toAction(move,geo);
        String text="Поставьте обведённую фигуру в подсвеченное место.";
        if(move.rot>0) {
            text="Поверните обведённую фигуру нажатием ("+move.rot+" раз) и поставьте в подсвеченное место.";
            // рамка в лотке — по тому, как фигура лежит сейчас, а не после поворота
            float sw=(TetraCore.width(v.pieces[move.slot])*.555f+.15f)*v.cell;
            float sh=(TetraCore.height(v.pieces[move.slot])*.555f+.15f)*v.cell;
            action.source=new float[] {v.slotX[move.slot]-sw/2,v.slotY[move.slot]-sh/2,sw,sh};
        }
        List<AiAction> actions=new ArrayList<AiAction>();
        actions.add(action);
        return AiDecision.act(text,actions);
    }
}
