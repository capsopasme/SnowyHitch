package io.github.capsopasme.snowyhitch.app;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.Log;
import android.view.Choreographer;
import android.view.DisplayCutout;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

import io.github.capsopasme.snowyhitch.game.Assets;
import io.github.capsopasme.snowyhitch.game.Game;
import io.github.capsopasme.snowyhitch.game.Tex;

/**
 * 画面与主循环：每个垂直同步推进一次逻辑并重画；暂停页静止后停止调度。
 * 启动时素材在后台线程里解码，期间显示一张空的方格纸。
 */
final class GameView extends View implements Choreographer.FrameCallback {
    private static final String TAG = "SnowyHitch";

    private final CanvasGfx gfx;
    private final Paint loading = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Game game; // 素材准备好之前为 null
    private float scale = 1.5f;
    private long last, lastDraw, statSince;
    private float worst;
    private int frames;
    private boolean running, scheduled, logged;

    GameView(Context ctx, Prefs prefs, Audio audio) {
        super(ctx);
        gfx = new CanvasGfx();
        Haptics haptics = new Haptics(ctx);
        long start = SystemClock.uptimeMillis();
        AssetManager app = ctx.getAssets();
        new Thread(() -> {
            Assets assets = Assets.bake(name -> load(app, name));
            Log.i(TAG, "素材生成用时 " + (SystemClock.uptimeMillis() - start) + " ms");
            post(() -> ready(prefs, audio, haptics, assets));
        }, "art").start();
    }

    /** 解码 assets/art/ 里的一张贴图 */
    private static Tex load(AssetManager assets, String name) {
        try (InputStream in = assets.open("art/" + name + ".webp")) {
            Bitmap b = BitmapFactory.decodeStream(in);
            if (b == null) throw new IllegalStateException("贴图解码失败: " + name);
            b.setHasMipMap(true);
            b.prepareToDraw();
            Tex t = new Tex(name, b.getWidth(), b.getHeight());
            t.cache = b;
            return t;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void ready(Prefs prefs, Audio audio, Haptics haptics, Assets assets) {
        game = new Game(prefs, new Game.Platform() {
            @Override
            public void sfx(int id, float volume, float rate) {
                if (game == null || game.sfxOn) audio.sfx(id, volume, rate);
            }

            @Override
            public void haptic(int strength) {
                if (game != null && game.vibOn) haptics.play(strength);
            }

            @Override
            public void loop(float ski) {
                audio.loop(game != null && game.sfxOn ? ski : 0);
            }

            @Override
            public void music(int level) {
                audio.music(game != null && !game.musicOn ? 0 : level);
            }
        }, System.nanoTime(), assets);
        audio.music(game.musicOn ? 1 : 0);
        resize(getRootWindowInsets());
        last = 0;
        schedule();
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
        if (game != null) game.pause();
        running = false;
        scheduled = false;
        Choreographer.getInstance().removeFrameCallback(this);
    }

    boolean back() {
        if (game == null) return false;
        boolean used = game.back();
        schedule();
        return used;
    }

    private void schedule() {
        if (running && !scheduled && game != null) {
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
        if (game == null) return;
        float l = 0, r = 0;
        DisplayCutout c = insets == null ? null : insets.getDisplayCutout();
        if (c != null) {
            l = c.getSafeInsetLeft() / scale;
            r = c.getSafeInsetRight() / scale;
        }
        game.resize(getWidth() / scale, l, r);
        invalidate();
    }

    /** 帧间隔统计，暂停菜单里的「帧率」开关显示它 */
    private void measure() {
        long now = System.nanoTime();
        if (lastDraw != 0 && now - lastDraw < 500_000_000L) {
            float ms = (now - lastDraw) * 1e-6f;
            worst = Math.max(worst, ms);
            frames++;
        }
        lastDraw = now;
        if (statSince == 0) statSince = now;
        if (now - statSince >= 1_000_000_000L) {
            game.fps = frames * 1e9f / (now - statSince);
            game.worstMs = worst;
            statSince = now;
            frames = 0;
            worst = 0;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (game == null) {
            canvas.drawColor(0xFFF7F4E1);
            loading.setColor(0xFFCFE3E1);
            float cell = 45 * scale;
            for (float x = 0; x < getWidth(); x += cell) canvas.drawRect(x, 0, x + 1.7f * scale, getHeight(), loading);
            for (float y = 0; y < getHeight(); y += cell) canvas.drawRect(0, y, getWidth(), y + 1.7f * scale, loading);
            return;
        }
        measure();
        canvas.save();
        canvas.scale(scale, scale);
        gfx.begin(canvas);
        game.render(gfx);
        canvas.restore();
        if (!logged) {
            logged = true;
            Log.i(TAG, "首帧已绘制"); // CI 的模拟器冒烟测试靠这一行确认画面起来了
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (game == null) return true;
        int i = e.getActionIndex();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                requestUnbufferedDispatch(e); // 触点一到就送，不等下一帧，手势更跟手
                // fall through
            case MotionEvent.ACTION_POINTER_DOWN:
                game.down(e.getPointerId(i), e.getX(i) / scale, e.getY(i) / scale);
                break;
            case MotionEvent.ACTION_MOVE:
                for (int k = 0; k < e.getPointerCount(); k++) {
                    game.move(e.getPointerId(k), e.getX(k) / scale, e.getY(k) / scale);
                }
                break;
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_UP:
                game.up(e.getPointerId(i), e.getX(i) / scale, e.getY(i) / scale);
                break;
            case MotionEvent.ACTION_CANCEL:
                game.cancel();
                break;
            default:
                return true;
        }
        schedule();
        return true;
    }
}
