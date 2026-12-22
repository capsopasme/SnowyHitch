package io.github.capsopasme.snowyhitch.app;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.Display;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.window.OnBackInvokedDispatcher;

import io.github.capsopasme.snowyhitch.game.Game;

public final class MainActivity extends Activity {
    private GameView view;
    private Audio audio;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Window w = getWindow();
        w.setDecorFitsSystemWindows(false);
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        w.setAttributes(lp);

        audio = new Audio(this);
        view = new GameView(this, new Prefs(this), audio);
        setContentView(view);
        requestHighRefresh();
        hideBars();

        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::handleBack);
        }
    }

    private void handleBack() {
        if (!view.back()) finish();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        handleBack();
    }

    /** HyperOS 上光靠 preferredRefreshRate 不一定生效，这里同时指定显示模式并关掉省电降帧 */
    private void requestHighRefresh() {
        Window w = getWindow();
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.preferredRefreshRate = 120;
        Display d = getDisplay();
        if (d != null) {
            Display.Mode cur = d.getMode();
            Display.Mode best = null;
            for (Display.Mode m : d.getSupportedModes()) {
                if (m.getPhysicalWidth() != cur.getPhysicalWidth() || m.getPhysicalHeight() != cur.getPhysicalHeight()) {
                    continue;
                }
                if (best == null || Math.abs(m.getRefreshRate() - 120) < Math.abs(best.getRefreshRate() - 120)) best = m;
            }
            if (best != null) lp.preferredDisplayModeId = best.getModeId();
        }
        w.setAttributes(lp);
        if (Build.VERSION.SDK_INT >= 35) {
            view.setRequestedFrameRate(120);
            w.setFrameRatePowerSavingsBalanced(false);
        }
    }

    private void hideBars() {
        WindowInsetsController c = getWindow().getInsetsController();
        if (c != null) {
            c.hide(WindowInsets.Type.systemBars());
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) hideBars();
        else view.game().pause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        audio.resume();
        view.start();
    }

    @Override
    protected void onPause() {
        view.stop();
        audio.pause();
        Game g = view.game();
        g.world.missions.save();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        audio.release();
        super.onDestroy();
    }
}
