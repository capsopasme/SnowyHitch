package io.github.capsopasme.snowyhitch.app;

import android.content.Context;
import android.content.SharedPreferences;

import io.github.capsopasme.snowyhitch.game.Store;

final class Prefs implements Store {
    private final SharedPreferences sp;

    Prefs(Context ctx) {
        sp = ctx.getSharedPreferences("save", Context.MODE_PRIVATE);
    }

    @Override
    public int get(String key, int def) {
        return sp.getInt(key, def);
    }

    @Override
    public void put(String key, int value) {
        if (sp.contains(key) && sp.getInt(key, 0) == value) return;
        sp.edit().putInt(key, value).apply();
    }
}
