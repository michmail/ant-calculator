package ru.antlegion.helper.android;

import android.graphics.Bitmap;

import ru.antlegion.helper.ai.AiBrain;
import ru.antlegion.helper.ai.AiDecision;
import ru.antlegion.helper.ai.AiObservation;
import ru.antlegion.helper.ai.AiTask;

/**
 * Strictly on-device screen inspection. No HTTP, API key, model provider or quota.
 * This first stage verifies board geometry and cell-color separability; game-specific
 * piece/state decoding is enabled only after it has enough evidence.
 */
final class LocalVisionBrain implements AiBrain {
    private volatile int generation;

    @Override public Long fingerprint(Object frame, AiTask task) {
        return task == AiTask.TETRA && frame instanceof Bitmap ? SiteScreenReader.tetraState((Bitmap) frame) : null;
    }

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
                    if (obs.task == AiTask.TETRA) {
                        result = SiteScreenReader.tetra(image);
                    } else if (obs.task == AiTask.MAHJONG) {
                        result = AiDecision.waitAndLook("Mahjong: режим троек выбран. Для точного чтения раскладки требуется привязать профиль конкретной игры; ход не предлагаю, пока плитки и перекрытия не распознаны уверенно.");
                    } else if (obs.task == AiTask.FLOWER) {
                        result = SiteScreenReader.flower(image);
                    } else if (obs.task == AiTask.TRAP) {
                        LocalGridVision.Result grid = LocalGridVision.detect(image, 5, 5);
                        result = grid == null
                            ? AiDecision.waitAndLook("Ловушка: ищу поле 5×5 по профилю сайта.")
                            : AiDecision.waitAndLook("Поле ловушки 5×5 найдено. Сверяю состояние клеток и переключатель режима; пока не выдаю ход, чтобы не перепутать «Избегать» и «Создать».");
                    } else {
                        result = AiDecision.waitAndLook("Профиль этого раздела Ant Legion Helper загружен; локальное чтение его игровых элементов ещё не прошло проверку.");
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
