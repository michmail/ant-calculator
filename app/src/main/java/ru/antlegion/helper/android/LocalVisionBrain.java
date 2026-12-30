package ru.antlegion.helper.android;

import android.graphics.Bitmap;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

import ru.antlegion.helper.ai.AiBrain;
import ru.antlegion.helper.ai.AiDecision;
import ru.antlegion.helper.ai.AiObservation;
import ru.antlegion.helper.ai.LocalBrain;
import ru.antlegion.helper.ai.AiTask;

/**
 * Strictly on-device screen inspection. No HTTP, API key, model provider or quota.
 * This first stage verifies board geometry and cell-color separability; game-specific
 * piece/state decoding is enabled only after it has enough evidence.
 */
final class LocalVisionBrain implements LocalBrain {
    private volatile int generation;
    /** Всё распознавание идёт в одном фоновом потоке: окна не подвисают, память переиспользуется. */
    private final ExecutorService work = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "ant-local-vision");
            t.setDaemon(true);
            return t;
        }
    });
    private volatile Object preparedFrame;
    private volatile AiTask preparedTask;
    private volatile Long preparedState;
    private volatile boolean preparedOutdated;

    /** Заранее посчитать состояние кадра в фоне; then вызывается из фонового потока. */
    void prepare(final Object frame, final AiTask task, final Runnable then) {
        work.execute(new Runnable() {
            @Override public void run() {
                Long state = null;
                boolean old = false;
                try {
                    state = compute(frame, task);
                    old = (task == AiTask.TETRA || task == AiTask.BLOCKS) && SiteScreenReader.outdated();
                } catch (Throwable ignored) {
                }
                preparedOutdated = old;
                preparedState = state;
                preparedTask = task;
                preparedFrame = frame;
                then.run();
            }
        });
    }

    @Override public Long fingerprint(Object frame, AiTask task) {
        if (frame == preparedFrame && task == preparedTask) return preparedState;
        return compute(frame, task);
    }

    @Override public boolean outdated(Object frame, AiTask task) {
        return frame == preparedFrame && task == preparedTask && preparedOutdated;
    }

    private static Long compute(Object frame, AiTask task) {
        if (!(frame instanceof Bitmap)) return null;
        if (task == AiTask.MAHJONG) return SiteScreenReader.mahjongState((Bitmap) frame);
        if (task == AiTask.BLOCKS) return SiteScreenReader.blocksState((Bitmap) frame);
        if (task == AiTask.TETRA) return SiteScreenReader.tetraState((Bitmap) frame);
        return null;
    }

    @Override public String name() { return "локальное распознавание экрана"; }
    @Override public boolean ready() { return true; }
    @Override public boolean requiresAccess() { return false; }
    @Override public String notReadyReason() { return "Локальный анализатор готов."; }

    @Override public void decide(final AiObservation obs, final Callback cb) {
        final int run=++generation;
        work.execute(new Runnable() {
            @Override public void run() {
                AiDecision result;
                try {
                    Bitmap image=(Bitmap)obs.frame;
                    if (obs.task == AiTask.TETRA) {
                        result = SiteScreenReader.tetra(image, obs.rotate);
                    } else if (obs.task == AiTask.BLOCKS) {
                        result = SiteScreenReader.blocks(image);
                    } else if (obs.task == AiTask.MAHJONG) {
                        result = SiteScreenReader.mahjong(image);
                    } else if (obs.task == AiTask.FLOWER) {
                        result = SiteScreenReader.flower(image);
                    } else if (obs.task == AiTask.TRAP) {
                        LocalGridVision.Result grid = LocalGridVision.detect(image, 5, 5);
                        result = grid == null
                            ? AiDecision.waitAndLook("Ловушка: ищу поле 5×5 по профилю сайта.")
                            : AiDecision.waitAndLook("Поле ловушки 5×5 найдено. Сверяю состояние клеток и переключатель режима; пока не выдаю ход, чтобы не перепутать «Избегать» и «Создать».");
                    } else {
                        result = AiDecision.waitAndLook("Профиль этого раздела VI-MIX загружен; локальное чтение его игровых элементов ещё не прошло проверку.");
                    }
                } catch(Throwable e) {
                    result=AiDecision.error("Ошибка локального распознавания: "+e.getClass().getSimpleName());
                }
                if(run==generation)cb.done(result);
            }
        });
    }

    @Override public void cancel() { generation++; }
}
