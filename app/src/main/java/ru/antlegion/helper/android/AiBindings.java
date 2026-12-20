package ru.antlegion.helper.android;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.util.List;

import ru.antlegion.helper.ai.ActionExecutor;
import ru.antlegion.helper.ai.AiAction;
import ru.antlegion.helper.ai.FrameSource;
import ru.antlegion.helper.ai.HttpNet;
import ru.antlegion.helper.ai.RemoteBrain;
import ru.antlegion.helper.ui.AppCore;
import ru.antlegion.helper.ui.Config;

/** Привязка ИИ-агента к Android: кадры берутся из захвата экрана, нажатия делает служба AutoTapService. */
final class AiBindings {
    private AiBindings() {}

    static void install(final Context c, AppCore core) {
        final Handler main = new Handler(Looper.getMainLooper());

        // ИИ-движок: ваш сервер (адрес в Config.AI_SERVER_URL). Кадр сжимается в JPEG прямо перед отправкой и нигде не хранится.
        RemoteBrain remote = new RemoteBrain(Config.AI_SERVER_URL, core.ai.access(), new RemoteBrain.FrameEncoder() {
            @Override
            public byte[] jpeg(Object frame, int maxSide) {
                Bitmap b = (Bitmap) frame;
                int w = b.getWidth(), h = b.getHeight();
                float k = Math.min(1f, maxSide / (float) Math.max(w, h));
                Bitmap s = k < 0.999f ? Bitmap.createScaledBitmap(b, Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)), true) : b;
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                s.compress(Bitmap.CompressFormat.JPEG, 72, o);
                if (s != b) s.recycle();
                return o.toByteArray();
            }
        }, new HttpNet());
        remote.requireToken = Config.AI_REQUIRE_TOKEN;
        core.ai.setBrain(remote);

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

        core.ai.setExecutor(new ActionExecutor() {
            @Override
            public boolean ready() {
                return AutoTapService.ready();
            }

            @Override
            public String notReadyReason() {
                return "Включите службу нажатий: Специальные возможности → Ant Legion Helper — нажатия";
            }

            @Override
            public String foregroundPackage() {
                return AutoTapService.foregroundPackage();
            }

            @Override
            public void run(List<AiAction> screenActions, Done cb) {
                AutoTapService.runActions(screenActions, cb);
            }

            @Override
            public void cancel() {
                AutoTapService.cancelActions();
            }
        });
    }
}
