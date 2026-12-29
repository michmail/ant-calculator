package ru.antlegion.helper.android;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;

import ru.antlegion.helper.ai.FrameSource;
import ru.antlegion.helper.ui.AppCore;

/** Привязка ИИ-подсказок к Android: кадры берутся из захвата экрана, ответы приходят с вашего ИИ-сервера. */
final class AiBindings {
    private AiBindings() {}

    static void install(final Context c, AppCore core) {
        final Handler main = new Handler(Looper.getMainLooper());

        // Локальное распознавание: кадры остаются на устройстве, сетевых запросов нет.
        final LocalVisionBrain brain = new LocalVisionBrain();
        core.ai.setBrain(brain);

        core.ai.setFrameSource(new FrameSource() {
            @Override
            public boolean ready() {
                return ScreenCapture.get().isActive();
            }

            @Override
            public String notReadyReason() {
                return "Захват экрана выключен — включите его на главном экране";
            }

            @Override
            public void grab(final FrameCallback cb) {
                final ScreenCapture cap = ScreenCapture.get();
                // Не скрываем окна поверх игры при каждом кадре: это вызывало заметное мигание
                // панели и контуров. Берём актуальный кадр напрямую, не трогая видимость интерфейса.
                cap.grabFresh(120L, new ScreenCapture.FrameListener() {
                    @Override
                    public void onFrame(final Bitmap b) {
                        if (b == null) {
                            cb.onFrame(null, 0, 0, 1f);
                            return;
                        }
                        final int w = b.getWidth(), h = b.getHeight();
                        brain.prepare(b, core.ai.task, new Runnable() {
                            @Override public void run() {
                                cb.onFrame(b, w, h, cap.scale()); // AiHelper сам переведёт в основной поток
                            }
                        });
                    }
                });
            }

            @Override
            public void release(Object frame) {
                if (frame instanceof Bitmap) ScreenCapture.get().reuse((Bitmap) frame);
            }
        });
    }
}
