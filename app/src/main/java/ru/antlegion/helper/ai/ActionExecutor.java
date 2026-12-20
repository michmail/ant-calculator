package ru.antlegion.helper.ai;

import java.util.List;

/** Чем агент нажимает в игре (на Android — служба специальных возможностей). Координаты — пиксели экрана. */
public interface ActionExecutor {
    interface Done {
        void done(boolean ok, String error);
    }

    boolean ready();

    String notReadyReason();

    /** Пакет приложения, которое сейчас на экране; null — неизвестно или это само приложение-помощник. */
    String foregroundPackage();

    void run(List<AiAction> screenActions, Done cb);

    void cancel();
}
