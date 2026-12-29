package ru.antlegion.helper.android;

import android.graphics.Bitmap;
import ru.antlegion.helper.ai.AiDecision;
import ru.antlegion.helper.ai.AiAction;
import ru.antlegion.helper.ai.BlockBlastVision;
import ru.antlegion.helper.ai.TetraVision;
import ru.antlegion.helper.ai.TetraPlanner;
import ru.antlegion.helper.ai.MahjongVision;
import ru.antlegion.helper.ai.SortVision;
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


    private static SortVision.Reading sortRead(Bitmap image) {
        if (image == null) return null;
        int w=image.getWidth(), h=image.getHeight();
        int[] pixels=buffer(w*h);
        image.getPixels(pixels,0,w,0,0,w,h);
        return SortVision.read(pixels,w,h);
    }

    static Long sortState(Bitmap image) {
        SortVision.Reading r=sortRead(image);
        if (r==null) return Long.valueOf(-1L);
        long hash=0xcbf29ce484222325L;
        for (String flask:r.state()) {
            hash=(hash ^ flask.hashCode())*0x100000001b3L;
        }
        return Long.valueOf(hash);
    }

    static AiDecision sort(Bitmap image) {
        SortVision.Reading reading=sortRead(image);
        if (reading==null) return AiDecision.waitAndLook("Колбы: не удалось уверенно определить границы колб. Уберите меню и дождитесь окончания анимации.");
        String[] flasks=reading.state();
        ru.antlegion.helper.core.SortCore.Analysis analysis=
            ru.antlegion.helper.core.SortCore.analyze(flasks,reading.capacity);
        if (!analysis.errors.isEmpty()) {
            return AiDecision.waitAndLook("Колбы найдены ("+flasks.length+"), но распознавание цветов пока не прошло проверку: "+analysis.errors.get(0));
        }
        if (analysis.unknown>0) return AiDecision.waitAndLook("Колбы найдены, но часть оттенков распознана неуверенно. Переместите палец/меню с поля и повторите.");
        if (analysis.total==0) return AiDecision.waitAndLook("Колбы найдены, но жидкости не видно.");
        ru.antlegion.helper.core.SortCore.Solution solution=
            ru.antlegion.helper.core.SortCore.solve(flasks,reading.capacity,false,250000);
        if (!solution.ok) return AiDecision.waitAndLook("Состояние колб распознано, но решение не найдено в пределах лимита поиска. Проверьте поле.");
        if (!ru.antlegion.helper.core.SortCore.verify(flasks,solution.moves,reading.capacity,false)) {
            return AiDecision.waitAndLook("Проверка последовательности не пройдена — ход не показываю.");
        }
        if (solution.moves.isEmpty()) return AiDecision.done("Колбы уже отсортированы.");
        ArrayList<AiAction> actions=new ArrayList<AiAction>();
        int shown=Math.min(3,solution.moves.size());
        for (int i=0;i<shown;i++) {
            int[] m=solution.moves.get(i);
            SortVision.Flask from=reading.flasks.get(m[0]), to=reading.flasks.get(m[1]);
            float sy=from.bottom-(from.bottom-from.top)*.5f;
            float dy=to.bottom-(to.bottom-to.top)*.5f;
            actions.add(AiAction.swipe(from.x,sy,to.x,dy,450,
                "Ход "+(i+1)+": колба "+(m[0]+1)+" → колба "+(m[1]+1)));
        }
        return AiDecision.act("Распознано колб: "+flasks.length+". Найден и проверен план из "+solution.moves.size()+" переливаний. Первые ходы отмечены стрелками.",actions);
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

    private static synchronized BlockBlastVision.Reading blocksRead(Bitmap image) {
        int w = image.getWidth(), h = image.getHeight();
        int[] p = buffer(w * h);
        image.getPixels(p, 0, w, 0, 0, w, h);
        return BlockBlastVision.read(p, w, h);
    }

    /** Отпечаток поля «Блокбаста»: меняется, только когда меняются блоки или полоски; null — поля нет. */
    static Long blocksState(Bitmap image) {
        BlockBlastVision.Reading r = blocksRead(image);
        if (r == null) return null;
        long hash = 0xcbf29ce484222325L;
        for (int row : r.rows) hash = (hash ^ row) * 0x100000001b3L;
        return Long.valueOf((hash ^ r.next) * 0x100000001b3L);
    }

    static AiDecision blocks(Bitmap image) {
        return BlockBlastVision.decide(blocksRead(image));
    }

    static Long tetraState(Bitmap image) {
        TetraVision.Reading s=shown;
        if(s==null) return null;
        int w=image.getWidth(), h=image.getHeight();
        int[] pixels=buffer(w*h);
        image.getPixels(pixels,0,w,0,0,w,h);
        TetraVision.Reading now=TetraVision.peek(pixels,w,h);
        if(now==null) return Long.valueOf(-1L); // ушли из мини-игры или идёт анимация
        // непонятная фигура в лотке (палец поверх) — не повод убирать подсказку
        if(!now.piecesOk || !TetraVision.changed(s,now)) return Long.valueOf(TetraVision.stateHash(s));
        return Long.valueOf(TetraVision.stateHash(now));
    }

    static AiDecision tetra(Bitmap image) {
        shown=null;
        int w=image.getWidth(), h=image.getHeight();
        int[] pixels=buffer(w*h);
        image.getPixels(pixels,0,w,0,0,w,h);
        TetraVision.Reading v=TetraVision.read(pixels,w,h);
        if(v==null) return AiDecision.waitAndLook("Тетрамино: поле 9×9 не найдено. Откройте мини-игру целиком.");
        if(!v.piecesOk) return AiDecision.waitAndLook("Поле найдено, фигуры читаются неуверенно — подождите, пока закончится анимация.");
        TetraPlanner.Move move=TetraPlanner.best(v.board,v.pieces,false);
        if(move==null) return AiDecision.waitAndLook("Ни одна из фигур в лотке не помещается (или лоток пуст).");
        shown=v;
        TetraPlanner.Geometry geo=new TetraPlanner.Geometry();
        geo.boardX=v.left; geo.boardY=v.top; geo.boardSide=v.cell*TetraCore.SIZE;
        for(int i=0;i<3;i++){geo.slotX[i]=v.slotX[i];geo.slotY[i]=v.slotY[i];}
        List<AiAction> actions=new ArrayList<AiAction>();
        actions.add(TetraPlanner.toAction(move,geo));
        return AiDecision.act("Поставьте обведённую фигуру в подсвеченное место.",actions);
    }
}
