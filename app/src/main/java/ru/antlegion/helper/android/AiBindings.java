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

        // Локальное распознавание: кадры остаются на устройстве, сетевых запросов нет.\n        core.ai.setBrain(new LocalVisionBrain());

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
                // шарик и панель не должны попасть в кадр: прячем, ждём перерисовку, берём кадр, возвращаем
                OverlayService.setAutomationHidden(true);
                main.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        cap.grabFresh(500L, new ScreenCapture.FrameListener() {
                            @Override
                            public void onFrame(Bitmap b) {
                                OverlayService.setAutomationHidden(false);
                                if (b == null) cb.onFrame(null, 0, 0, 1f);
                                else cb.onFrame(b, b.getWidth(), b.getHeight(), cap.scale());
                            }
                        });
                    }
                }, 150L);
            }

            @Override
            public void release(Object frame) {
                if (frame instanceof Bitmap) {
                    try {
                        ((Bitmap) frame).recycle();
                    } catch (RuntimeException ignored) {
                    }
                }
            }
        });
    }
}
