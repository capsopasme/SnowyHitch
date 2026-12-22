package io.github.capsopasme.snowyhitch.app;

import android.content.Context;
import android.graphics.Canvas;
import android.view.Choreographer;
import android.view.DisplayCutout;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

import io.github.capsopasme.snowyhitch.game.Game;

/** 画面与主循环：每个垂直同步推进一次逻辑并重画；暂停页静止后停止调度。 */
final class GameView extends View implements Choreographer.FrameCallback {
    private final Game game;
    private final Audio audio;
    private final CanvasGfx gfx = new CanvasGfx();
    private float scale = 1.5f;
    private long last;
    private boolean running, scheduled;

    GameView(Context ctx, Prefs prefs, Audio audio) {
        super(ctx);
        this.audio = audio;
        Haptics haptics = new Haptics(ctx);
        game = new Game(prefs, new Game.Platform() {
            @Override
            public void sfx(int id, float volume, float rate) {
                if (GameView.this.game == null || GameView.this.game.sfxOn) audio.sfx(id, volume, rate);
            }

            @Override
            public void haptic(int strength) {
                if (GameView.this.game != null && GameView.this.game.vibOn) haptics.play(strength);
            }

            @Override
            public void loops(float ski, float rumble) {
                boolean on = GameView.this.game != null && GameView.this.game.sfxOn;
                audio.loops(on ? ski : 0, on ? rumble : 0);
            }

            @Override
            public void music(int level) {
                audio.music(GameView.this.game != null && !GameView.this.game.musicOn ? 0 : level);
            }
        }, System.nanoTime());
        if (game.musicOn) audio.music(1);
        else audio.music(0);
    }

    Game game() {
        return game;
    }

    void start() {
        running = true;
        last = 0;
        schedule();
    }

    void stop() {
        game.pause();
        running = false;
        scheduled = false;
        Choreographer.getInstance().removeFrameCallback(this);
    }

    boolean back() {
        boolean used = game.back();
        schedule();
        return used;
    }

    private void schedule() {
        if (running && !scheduled) {
            scheduled = true;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    @Override
    public void doFrame(long now) {
        scheduled = false;
        if (!running) return;
        boolean playing = game.screen == Game.PLAY;
        // 菜单界面限到约 60 帧，省电
        if (!playing && last != 0 && now - last < 14_000_000L) {
            schedule();
            return;
        }
        float dt = last == 0 ? 0 : (now - last) * 1e-9f;
        last = now;
        game.update(dt);
        setKeepScreenOn(game.screen == Game.PLAY);
        invalidate();
        if (game.still()) last = 0;
        else schedule();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        resize(getRootWindowInsets());
    }

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        resize(insets);
        return super.onApplyWindowInsets(insets);
    }

    private void resize(WindowInsets insets) {
        if (getHeight() == 0) return;
        scale = getHeight() / 720f;
        float l = 0, r = 0;
        DisplayCutout c = insets == null ? null : insets.getDisplayCutout();
        if (c != null) {
            l = c.getSafeInsetLeft() / scale;
            r = c.getSafeInsetRight() / scale;
        }
        game.resize(getWidth() / scale, l, r);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.save();
        canvas.scale(scale, scale);
        gfx.begin(canvas);
        game.render(gfx);
        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                requestUnbufferedDispatch(e);
                // fall through
            case MotionEvent.ACTION_POINTER_DOWN: {
                int i = e.getActionIndex();
                game.down(e.getX(i) / scale, e.getY(i) / scale);
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                game.up();
                break;
            default:
                return true;
        }
        schedule();
        return true;
    }
}
