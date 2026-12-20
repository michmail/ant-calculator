package ru.antlegion.helper.android;

import android.content.Context;
import android.content.SharedPreferences;

import ru.antlegion.helper.ui.AppCore;

/** Хранилище настроек и данных калькулятора. */
public final class PrefsStore implements AppCore.Store {
    private final SharedPreferences sp;

    public PrefsStore(Context c) {
        sp = c.getSharedPreferences("ant_helper", Context.MODE_PRIVATE);
    }

    @Override
    public String get(String key, String def) {
        try {
            return sp.getString(key, def);
        } catch (RuntimeException e) {
            return def;
        }
    }

    @Override
    public void put(String key, String value) {
        sp.edit().putString(key, value).apply();
    }
}
