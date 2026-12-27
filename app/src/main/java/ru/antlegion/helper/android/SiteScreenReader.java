package ru.antlegion.helper.android;

import android.graphics.Bitmap;
import ru.antlegion.helper.ai.AiDecision;
import ru.antlegion.helper.ai.AiAction;
import ru.antlegion.helper.ai.TetraVision;
import ru.antlegion.helper.ai.TetraPlanner;
import ru.antlegion.helper.ai.MahjongVision;
import ru.antlegion.helper.core.MahjongCore;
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

    /** Локальное чтение тройного Mahjong: только уверенно найденная плитка получает подсказку. */
    static AiDecision mahjong(Bitmap image) {
        if (image == null) return AiDecision.waitAndLook("Маджонг: ожидаю кадр игры.");
        int w=image.getWidth(), h=image.getHeight();
        int[] pixels=new int[w*h];
        image.getPixels(pixels,0,w,0,0,w,h);
        MahjongVision.Reading reading=MahjongVision.read(pixels,w,h);
        if (reading==null) return AiDecision.waitAndLook("Маджонг: не удалось выделить светлые плитки. Покажите поле целиком без анимации.");
        MahjongCore.Plan plan=MahjongCore.plan(reading.tiles,reading.trayTypes,7);
        if (plan.firstMove<0 || reading.tiles.size()<=plan.firstMove) {
            return AiDecision.waitAndLook("Маджонг: найдено плиток "+reading.tiles.size()+", в лотке "+reading.trayTypes.size()+". Безопасный ход не подтверждён.");
        }
        MahjongCore.Tile tile=reading.tiles.get(plan.firstMove);
        AiAction action=AiAction.tap(tile.x+tile.w/2f,tile.y+tile.h/2f,
            "Маджонг: нажмите на обведённую плитку");
        // Рамка плитки рисуется тем же прозрачным слоем, что и фигуры Тетрамино.
        action.cells = new float[0][3];
        action.source = new float[] {tile.x, tile.y, tile.w, tile.h};
        return AiDecision.act("Маджонг: распознано плиток "+reading.tiles.size()+", в лотке "+reading.trayTypes.size()+". Выбран безопасный ход.",action);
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
    private static volatile TetraVision.Reading shown;

    static Long tetraState(Bitmap image) {
        TetraVision.Reading s=shown;
        if(s==null) return null;
        int w=image.getWidth(), h=image.getHeight();
        int[] pixels=new int[w*h];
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
        int[] pixels=new int[w*h];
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
