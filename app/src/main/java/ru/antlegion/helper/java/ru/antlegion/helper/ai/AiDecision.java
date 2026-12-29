package ru.antlegion.helper.ai;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Ответ ИИ-движка на один кадр. */
public final class AiDecision {
    /** ACT — выполнить действия; WAIT — подождать и снова посмотреть; DONE — задача выполнена; NEED_USER — нужна помощь человека; ERROR — сбой. */
    public static final int ACT = 0, WAIT = 1, DONE = 2, NEED_USER = 3, ERROR = 4;

    public final int status;
    public final String message;
    public final List<AiAction> actions;

    private AiDecision(int status, String message, List<AiAction> actions) {
        this.status = status;
        this.message = message == null ? "" : message;
        this.actions = Collections.unmodifiableList(actions);
    }

    public static AiDecision act(String message, AiAction... actions) {
        return new AiDecision(ACT, message, new ArrayList<AiAction>(Arrays.asList(actions)));
    }

    public static AiDecision act(String message, List<AiAction> actions) {
        return new AiDecision(ACT, message, new ArrayList<AiAction>(actions));
    }

    public static AiDecision waitAndLook(String message) {
        return new AiDecision(WAIT, message, new ArrayList<AiAction>());
    }

    public static AiDecision done(String message) {
        return new AiDecision(DONE, message, new ArrayList<AiAction>());
    }

    public static AiDecision needUser(String message) {
        return new AiDecision(NEED_USER, message, new ArrayList<AiAction>());
    }

    public static AiDecision error(String message) {
        return new AiDecision(ERROR, message, new ArrayList<AiAction>());
    }
}
