package ru.antlegion.helper.android;

import android.graphics.Bitmap;

import ru.antlegion.helper.ai.AiBrain;
import ru.antlegion.helper.ai.AiDecision;
import ru.antlegion.helper.ai.AiObservation;
import ru.antlegion.helper.ai.AiTask;
import ru.antlegion.helper.ai.CellClassifier;

/**
 * Strictly on-device screen inspection. No HTTP, API key, model provider or quota.
 * This first stage verifies board geometry and cell-color separability; game-specific
 * piece/state decoding is enabled only after it has enough evidence.
 */
final class LocalVisionBrain implements AiBrain {
    private volatile int generation;

    @Override public String name() { return "локальное распознавание экрана"; }
    @Override public boolean ready() { return true; }
    @Override public boolean requiresAccess() { return false; }
    @Override public String notReadyReason() { return "Локальный анализатор готов."; }

    @Override public void decide(final AiObservation obs, final Callback cb) {
        final int run=++generation;
        Thread worker=new Thread(new Runnable() {
            @Override public void run() {
                AiDecision result;
                try {
                    Bitmap image=(Bitmap)obs.frame;
                    int rows=0,cols=0,clusters=0;
                    if(obs.task==AiTask.TETRA){rows=9;cols=9;clusters=2;}
                    else if(obs.task==AiTask.TRAP){rows=5;cols=5;clusters=2;}
                    else if(obs.task==AiTask.FLOWER){rows=7;cols=5;clusters=5;}
                    else {
                        result=AiDecision.waitAndLook("Для этого режима локальный распознаватель ещё настраивается. Снимок никуда не отправлялся.");
                        if(run==generation)cb.done(result);
                        return;
                    }
                    LocalGridVision.Result grid=LocalGridVision.detect(image,rows,cols);
                    if(grid==null) {
                        result=AiDecision.waitAndLook("Локально ищу игровое поле "+rows+"×"+cols+". Уверенно найти сетку пока не удалось.");
                    } else {
                        CellClassifier.Colors colors=CellClassifier.cluster(grid.rgb,clusters);
                        if(colors==null) result=AiDecision.waitAndLook("Сетка "+rows+"×"+cols+" найдена, но цвета клеток прочитать не удалось. Жду следующего устойчивого кадра.");
                        else {
                            int[] counts=new int[clusters];
                            for(int label:colors.labels)if(label>=0&&label<clusters)counts[label]++;
                            int present=0;
                            for(int count:counts)if(count>0)present++;
                            if(present<2) result=AiDecision.waitAndLook("Сетка "+rows+"×"+cols+" найдена, но клетки пока недостаточно различимы. Жду изменения экрана.");
                            else if(obs.task==AiTask.TETRA) {
                                int background=0;
                                for(int count:counts)background=Math.max(background,count);
                                int occupied=81-background;
                                result=AiDecision.waitAndLook("Поле Тетрамино 9×9 найдено. Локально выделено примерно "+occupied+" занятых клеток; продолжаю распознавать фигуры в лотке.");
                            } else if(obs.task==AiTask.TRAP) {
                                int background=0;
                                for(int count:counts)background=Math.max(background,count);
                                int opened=25-background;
                                result=AiDecision.waitAndLook("Поле 5×5 найдено. По цветам выделено примерно "+opened+" отличающихся клеток; уточняю, какие из них открыты и какой режим выбран.");
                            } else {
                                result=AiDecision.waitAndLook("Цветочная доска 5×7 найдена. Локально выделено "+present+" цветовых групп; уточняю тип войск и порядок цветов.");
                            }
                        }
                    }
                } catch(Throwable e) {
                    result=AiDecision.error("Ошибка локального распознавания: "+e.getClass().getSimpleName());
                }
                if(run==generation)cb.done(result);
            }
        },"ant-local-vision");
        worker.setDaemon(true);
        worker.start();
    }

    @Override public void cancel() { generation++; }
}
