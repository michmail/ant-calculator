package ru.antlegion.helper.ai;

/** Заглушка, пока ИИ-движок не подключён. */
public final class NoBrain implements AiBrain {
    @Override
    public String name() {
        return "не подключён";
    }

    @Override
    public boolean ready() {
        return false;
    }

    @Override
    public String notReadyReason() {
        return "ИИ-движок ещё не подключён";
    }

    @Override
    public void decide(AiObservation obs, Callback cb) {
        cb.done(AiDecision.error(notReadyReason()));
    }

    @Override
    public void cancel() {
    }
}
