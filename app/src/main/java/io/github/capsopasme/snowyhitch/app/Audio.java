package io.github.capsopasme.snowyhitch.app;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.SoundPool;

import io.github.capsopasme.snowyhitch.R;
import io.github.capsopasme.snowyhitch.game.Game;

/** 音效用 SoundPool，背景音乐用 MediaPlayer 循环。手机里正在放别的音乐时不播背景音乐。 */
final class Audio {
    private final Context ctx;
    private final SoundPool pool;
    private final int[] ids = new int[18];
    private final int ski, rumble;
    private int skiStream, rumbleStream;
    private float skiVol = -1, rumbleVol = -1;
    private MediaPlayer music;
    private int level;
    private boolean paused = true, otherMusic;
    private final AudioManager manager;

    Audio(Context ctx) {
        this.ctx = ctx;
        manager = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        AudioAttributes attr = attributes();
        pool = new SoundPool.Builder().setMaxStreams(10).setAudioAttributes(attr).build();
        int[] res = new int[ids.length];
        res[Game.S_JUMP] = R.raw.sfx_jump;
        res[Game.S_LAND] = R.raw.sfx_land;
        res[Game.S_PERFECT] = R.raw.sfx_perfect;
        res[Game.S_FLIP] = R.raw.sfx_flip;
        res[Game.S_BELL] = R.raw.sfx_bell;
        res[Game.S_CRASH] = R.raw.sfx_crash;
        res[Game.S_SMASH] = R.raw.sfx_smash;
        res[Game.S_MOUNT] = R.raw.sfx_mount;
        res[Game.S_DISMOUNT] = R.raw.sfx_dismount;
        res[Game.S_BOOST] = R.raw.sfx_boost;
        res[Game.S_STOMP] = R.raw.sfx_stomp;
        res[Game.S_OVER] = R.raw.sfx_over;
        res[Game.S_SHIELD] = R.raw.sfx_shield;
        res[Game.S_POWER] = R.raw.sfx_power;
        res[Game.S_MISSION] = R.raw.sfx_mission;
        res[Game.S_GRIND] = R.raw.sfx_grind;
        res[Game.S_AIRJUMP] = R.raw.sfx_airjump;
        res[Game.S_CLICK] = R.raw.sfx_click;
        for (int i = 0; i < res.length; i++) ids[i] = pool.load(ctx, res[i], 1);
        ski = pool.load(ctx, R.raw.loop_ski, 1);
        rumble = pool.load(ctx, R.raw.loop_rumble, 1);
        otherMusic = manager.isMusicActive();
    }

    private static AudioAttributes attributes() {
        return new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
    }

    void sfx(int id, float volume, float rate) {
        if (paused || id < 0 || id >= ids.length) return;
        float r = Math.max(0.5f, Math.min(2f, rate));
        pool.play(ids[id], volume, volume, 1, 0, r);
    }

    /** 持续音：音量为 0 时暂停，省电 */
    void loops(float s, float r) {
        if (paused) return;
        s *= 0.3f;
        r *= 0.8f;
        if (Math.abs(s - skiVol) > 0.02f || (s == 0) != (skiVol == 0)) {
            skiVol = s;
            skiStream = loop(ski, skiStream, s);
        }
        if (Math.abs(r - rumbleVol) > 0.02f || (r == 0) != (rumbleVol == 0)) {
            rumbleVol = r;
            rumbleStream = loop(rumble, rumbleStream, r);
        }
    }

    private int loop(int sound, int stream, float v) {
        if (v <= 0) {
            if (stream != 0) pool.pause(stream);
            return stream;
        }
        if (stream == 0) return pool.play(sound, v, v, 2, -1, 1);
        pool.setVolume(stream, v, v);
        pool.resume(stream);
        return stream;
    }

    void music(int newLevel) {
        level = newLevel;
        apply();
    }

    private void apply() {
        if (level <= 0 || paused || otherMusic) {
            if (music != null && music.isPlaying()) music.pause();
            return;
        }
        if (music == null) {
            music = MediaPlayer.create(ctx, R.raw.music, attributes(), manager.generateAudioSessionId());
            if (music == null) return;
            music.setLooping(true);
        }
        float v = level >= 2 ? 0.55f : 0.35f;
        music.setVolume(v, v);
        if (!music.isPlaying()) music.start();
    }

    void pause() {
        paused = true;
        pool.autoPause();
        apply();
    }

    void resume() {
        paused = false;
        if (music == null || !music.isPlaying()) otherMusic = manager.isMusicActive();
        pool.autoResume();
        skiVol = rumbleVol = -1;
        loops(0, 0);
        apply();
    }

    void release() {
        pool.release();
        if (music != null) {
            music.release();
            music = null;
        }
    }
}
