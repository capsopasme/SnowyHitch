package io.github.capsopasme.snowyhitch.app;

import android.content.Context;
import android.os.VibrationEffect;
import android.os.Vibrator;

final class Haptics {
    private final Vibrator v;

    @SuppressWarnings("deprecation")
    Haptics(Context ctx) {
        v = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
    }

    void play(int strength) {
        if (v == null || !v.hasVibrator()) return;
        int id = strength <= 0 ? VibrationEffect.EFFECT_TICK
                : strength == 1 ? VibrationEffect.EFFECT_CLICK : VibrationEffect.EFFECT_HEAVY_CLICK;
        v.vibrate(VibrationEffect.createPredefined(id));
    }
}
