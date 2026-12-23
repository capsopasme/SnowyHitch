package io.github.capsopasme.snowyhitch.game;

/** 界面状态机、输入、HUD 与菜单，以及顿帧、慢动作这些打击感。声音和震动通过 Platform 交给宿主。 */
public final class Game implements World.Listener {
    public static final int TITLE = 0, PLAY = 1, PAUSE = 2, OVER = 3;

    public static final int S_JUMP = 0, S_LAND = 1, S_PERFECT = 2, S_FLIP = 3, S_BELL = 4, S_CRASH = 5,
            S_SMASH = 6, S_MOUNT = 7, S_DISMOUNT = 8, S_BOOST = 9, S_STOMP = 10, S_OVER = 11, S_SHIELD = 12,
            S_POWER = 13, S_MISSION = 14, S_GRIND = 15, S_AIRJUMP = 16, S_CLICK = 17;

    public interface Platform {
        void sfx(int id, float volume, float rate);

        /** 0 轻点，1 中等，2 重击 */
        void haptic(int strength);

        /** 滑雪声与雪崩轰鸣的音量（0~1），每帧调用 */
        void loops(float ski, float rumble);

        /** 背景音乐：0 停，1 轻声，2 正常 */
        void music(int level);
    }

    private static final int B_NONE = 0, B_PAUSE = 1, B_RESUME = 2, B_RESTART = 3, B_HOME = 4, B_MUSIC = 5,
            B_SFX = 6, B_VIB = 7, B_SCARF = 8, B_FPS = 9;

    // 围巾用的几种颜料：朱砂、石青、藤黄、紫、靛蓝、月白、墨、胭脂
    private static final int[] SCARF = {0xFFC63A2B, 0xFF2E7A8C, 0xFFD9A036, 0xFF6B4F9E, 0xFF2F5599, 0xFFF4F1E8,
            0xFF2A2B33, 0xFFC9506A};
    private static final int[] SCARF_LEVEL = {0, 1, 2, 3, 4, 5, 7, 9};

    public final World world;
    private final Store store;
    private final Platform host;
    private final Assets assets;
    private final Scene scene;

    public int screen = TITLE;
    public float width = 1600;
    private float insetL, insetR;
    private float uiT, screenT;
    private long seed;
    private boolean newBest;
    private int best, bestScore, totalBells;
    public boolean musicOn, sfxOn, vibOn, showFps;
    private int scarf;

    /** 宿主量到的帧率和最慢一帧（毫秒），只在打开“帧率”时显示 */
    public float fps, worstMs;

    private float hitStop, slowTime, slowLength, slowScale = 1;

    private final float[][] btn = new float[12][5]; // l,t,r,b,id
    private int btnCount;
    private final Shape s = new Shape(64);
    private final float[] u = new float[Shaders.U];

    public Game(Store store, Platform host, long seed, Assets assets) {
        this.store = store;
        this.host = host;
        this.seed = seed;
        this.assets = assets;
        world = new World(store, this);
        scene = new Scene(world, assets);
        best = store.get("best", 0);
        bestScore = store.get("best_score", 0);
        totalBells = store.get("bells", 0);
        musicOn = store.get("music", 1) == 1;
        sfxOn = store.get("sfx", 1) == 1;
        vibOn = store.get("vib", 1) == 1;
        showFps = store.get("fps", 0) == 1;
        scarf = store.get("scarf", 0) % SCARF.length;
        scene.rig.scarfColor = SCARF[scarf];
        toTitle();
    }

    public void resize(float w, float insetLeft, float insetRight) {
        boolean changed = Math.abs(w - width) > 0.5f;
        width = w;
        insetL = insetLeft;
        insetR = insetRight;
        if (changed && screen == TITLE) scene.reset(w);
    }

    private void toTitle() {
        screen = TITLE;
        screenT = 0;
        seed = seed * 6364136223846793005L + 1442695040888963407L;
        world.reset(seed);
        clearTimeFx();
        scene.reset(width);
        host.loops(0, 0);
        host.music(1);
    }

    private void startRun() {
        if (screen != TITLE) {
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            world.reset(seed);
            scene.reset(width);
        }
        clearTimeFx();
        screen = PLAY;
        screenT = 0;
        newBest = false;
        world.start();
        store.put("runs", store.get("runs", 0) + 1);
        host.music(2);
        host.sfx(S_BOOST, 0.5f, 1.2f);
    }

    public void pause() {
        if (screen == PLAY && !world.over) {
            screen = PAUSE;
            screenT = 0;
            world.release();
            host.loops(0, 0);
            host.music(1);
        }
    }

    private void resume() {
        screen = PLAY;
        screenT = 0;
        host.music(2);
    }

    /** @return true 表示游戏自己处理了返回键 */
    public boolean back() {
        if (screen == PLAY) {
            if (world.over) return true;
            pause();
            return true;
        }
        if (screen == PAUSE) {
            resume();
            return true;
        }
        if (screen == OVER) {
            toTitle();
            return true;
        }
        return false;
    }

    /** 画面是否可以定格（暂停页，或结算页停留久了），宿主停止刷新省电 */
    public boolean still() {
        return screen == PAUSE && screenT > 0.5f || screen == OVER && screenT > 3f;
    }

    // ---------------------------------------------------------------- 输入

    public void down(float x, float y) {
        int hit = B_NONE;
        for (int i = 0; i < btnCount; i++) {
            float[] b = btn[i];
            if (x >= b[0] && x <= b[2] && y >= b[1] && y <= b[3]) hit = (int) b[4];
        }
        if (hit != B_NONE) {
            press(hit);
            return;
        }
        if (screen == TITLE) {
            if (screenT > 0.25f) startRun();
        } else if (screen == PLAY) {
            world.press();
        }
    }

    public void up() {
        world.release();
    }

    private void press(int id) {
        host.sfx(S_CLICK, 0.7f, 1);
        host.haptic(0);
        switch (id) {
            case B_PAUSE:
                pause();
                break;
            case B_RESUME:
                resume();
                break;
            case B_RESTART:
                if (screen == PAUSE) finishRun();
                startRun();
                break;
            case B_HOME:
                if (screen == PAUSE) finishRun();
                toTitle();
                break;
            case B_MUSIC:
                musicOn = !musicOn;
                store.put("music", musicOn ? 1 : 0);
                host.music(screen == PLAY ? 2 : 1);
                screenT = Math.min(screenT, 0.3f);
                break;
            case B_SFX:
                sfxOn = !sfxOn;
                store.put("sfx", sfxOn ? 1 : 0);
                screenT = Math.min(screenT, 0.3f);
                break;
            case B_VIB:
                vibOn = !vibOn;
                store.put("vib", vibOn ? 1 : 0);
                if (vibOn) host.haptic(1);
                screenT = Math.min(screenT, 0.3f);
                break;
            case B_FPS:
                showFps = !showFps;
                store.put("fps", showFps ? 1 : 0);
                screenT = Math.min(screenT, 0.3f);
                break;
            case B_SCARF: {
                int lv = world.missions.level();
                int n = scarf;
                do {
                    n = (n + 1) % SCARF.length;
                } while (SCARF_LEVEL[n] > lv);
                scarf = n;
                scene.rig.scarfColor = SCARF[n];
                store.put("scarf", n);
                break;
            }
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 更新

    private void clearTimeFx() {
        hitStop = slowTime = slowLength = 0;
        slowScale = 1;
    }

    private void slow(float seconds, float scale) {
        slowTime = slowLength = seconds;
        slowScale = scale;
    }

    /** 本帧的游戏时间倍率 */
    private float timeScale(float real) {
        if (hitStop > 0) {
            hitStop -= real;
            return 0;
        }
        if (slowTime <= 0) return 1;
        slowTime -= real;
        float left = Math.max(0, slowTime / slowLength);
        // 后半段平滑地回到正常速度
        return slowScale + (1 - slowScale) * (1 - Noise.smooth(0, 0.6f, left));
    }

    public void update(float dt) {
        if (dt > 0.05f) dt = 0.05f;
        uiT += dt;
        screenT += dt;
        if (screen == PAUSE || screen == OVER && screenT > 0.2f) return;
        float scaled = dt * timeScale(dt);
        // 按帧长均分成不超过 9.5ms 的小步：120Hz 正好一帧一步，60Hz 一帧两步
        if (scaled > 0) {
            int n = (int) Math.ceil(scaled / 0.0095f);
            for (int i = 0; i < n; i++) world.step(scaled / n);
        }
        scene.update(scaled, dt, width, screen == TITLE);
        if (screen == PLAY) {
            Player p = world.p;
            float ski = !world.over && p.grounded && p.mount != Player.KITE ? (float) Math.min(1, p.speed / 1400) : 0;
            double gap = p.x - world.ax;
            float rumble = world.over ? Math.max(0, 1 - world.overT * 0.6f)
                    : (float) Math.max(0.06, Math.min(1, (1200 - gap) / 900));
            host.loops(ski, rumble);
            if (world.over && world.overT > 1.55f) {
                finishRun();
                screen = OVER;
                screenT = 0;
                host.loops(0, 0);
                host.music(1);
            }
        }
    }

    private void finishRun() {
        int m = world.meters(), sc = world.score();
        newBest = m > best && best > 0;
        if (m > best) {
            best = m;
            store.put("best", m);
        }
        if (sc > bestScore) {
            bestScore = sc;
            store.put("best_score", sc);
        }
        totalBells += world.bells;
        store.put("bells", totalBells);
        overMeters = m;
        overScore = sc;
        for (int i = 0; i < 3; i++) {
            overText[i] = world.missions.text(i);
            overDone[i] = world.missions.done[i];
            overProg[i] = world.missions.progress[i] / (float) world.missions.target(i);
        }
        overMult = world.missions.multiplier();
        world.missions.endRun();
    }

    private int overMeters, overScore, overMult;
    private final String[] overText = new String[3];
    private final boolean[] overDone = new boolean[3];
    private final float[] overProg = new float[3];

    @Override
    public void event(int e, int arg) {
        Player p = world.p;
        switch (e) {
            case World.E_JUMP:
                scene.rig.jump(false);
                host.sfx(S_JUMP, 0.55f, 1);
                break;
            case World.E_AIRJUMP:
                scene.rig.jump(true);
                host.sfx(S_AIRJUMP, 0.6f, arg == 0 ? 1.25f : 1.05f);
                host.haptic(0);
                break;
            case World.E_LAND:
                scene.rig.land(arg);
                if (arg > 250) scene.cam.impact(Math.min(300, (arg - 250) * 0.3f));
                if (arg > 850) scene.splash(p.x, p.y - 4, Math.min(1.1f, arg / 1500f), Col.a(scene.ink(), 0.45f));
                host.sfx(S_LAND, Math.min(1, 0.25f + arg / 1400f), 1);
                break;
            case World.E_PERFECT:
                host.sfx(S_PERFECT, 0.6f, 1);
                host.haptic(0);
                break;
            case World.E_FLIP:
                if (arg >= 2) {
                    slow(0.34f, 0.55f);
                    scene.cam.punch(1.1f);
                }
                scene.splash(p.x, p.y - 36, 0.7f + 0.18f * Math.min(3, arg), Col.a(0xFFC63A2B, 0.5f));
                host.sfx(S_FLIP, 0.8f, 1 + 0.12f * Math.min(4, arg - 1));
                host.haptic(1);
                break;
            case World.E_BELL:
                // 连续吃铃铛时音调沿五声音阶上行
                int[] penta = {0, 2, 4, 7, 9, 12, 14, 16};
                host.sfx(S_BELL, 0.5f, (float) Math.pow(2, penta[Math.min(arg - 1, penta.length - 1)] / 12.0));
                break;
            case World.E_CRASH:
                scene.rig.crash(world);
                hitStop = 0.075f;
                slow(0.55f, 0.45f);
                scene.cam.punch(1.6f);
                scene.cam.impact(190);
                scene.splash(p.x + 10, p.y - 26, 1.5f, Col.a(scene.ink(), 0.62f));
                host.sfx(S_CRASH, 1, 1);
                host.haptic(2);
                break;
            case World.E_SMASH:
                if (arg == Entity.CABIN) {
                    hitStop = 0.05f;
                    scene.cam.punch(0.9f);
                }
                scene.splash(p.x + 34, p.y - 30, arg == Entity.CABIN ? 1.8f : 0.75f,
                        Col.a(arg == Entity.SNOWMAN ? 0xFF6E7A90 : arg == Entity.ROCK ? scene.ink() : 0xFF6A3E22, 0.55f));
                host.sfx(S_SMASH, 0.8f, arg == Entity.SNOWMAN ? 1.4f : arg == Entity.CABIN ? 0.75f : 1);
                host.haptic(arg == Entity.CABIN ? 2 : 1);
                break;
            case World.E_MOUNT:
                scene.rig.mount();
                scene.cam.punch(1.0f);
                scene.splash(p.x, p.y - 34, 1.3f, Col.a(0xFFC63A2B, 0.4f));
                host.sfx(S_MOUNT, 0.9f, 1);
                host.haptic(1);
                break;
            case World.E_DISMOUNT:
                scene.rig.dismount();
                host.sfx(S_DISMOUNT, 0.8f, 1);
                host.haptic(1);
                break;
            case World.E_BOOST:
                scene.cam.punch(-1.4f);
                scene.splash(p.x, p.y - 36, 1.6f, Col.a(0xFFD99A2B, 0.6f));
                host.sfx(S_BOOST, 1, 1);
                host.haptic(2);
                break;
            case World.E_STOMP:
                hitStop = 0.065f;
                scene.cam.impact(420);
                scene.cam.punch(0.9f);
                scene.splash(p.x, p.y - 6, 2.0f, Col.a(scene.ink(), 0.55f));
                host.sfx(S_STOMP, 1, 1);
                host.haptic(2);
                break;
            case World.E_OVER:
                hitStop = 0.09f;
                slow(0.8f, 0.35f);
                scene.cam.punch(1.8f);
                host.sfx(S_OVER, 1, 1);
                host.haptic(2);
                host.music(0);
                break;
            case World.E_SHIELD:
                scene.splash(p.x, p.y - 36, 1.4f, Col.a(0xFF2E6F8E, 0.55f));
                host.sfx(S_SHIELD, 0.9f, 1);
                host.haptic(2);
                break;
            case World.E_POWER:
                scene.splash(p.x, p.y - 36, 0.9f, Col.a(0xFFC63A2B, 0.4f));
                host.sfx(S_POWER, 0.9f, 1);
                host.haptic(0);
                break;
            case World.E_MISSION:
                host.sfx(S_MISSION, 0.9f, 1);
                break;
            case World.E_GRIND:
                host.sfx(S_GRIND, 0.7f, 1);
                host.haptic(0);
                break;
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 绘制

    private int fg, soft, verm, green, paper;

    private void theme() {
        boolean dark = scene.night > 0.5f;
        fg = dark ? 0xFFEDE7D8 : 0xFF23242B;
        soft = dark ? 0xFFB6BDD0 : 0xFF66646A;
        verm = dark ? 0xFFE8634F : 0xFFB93524;
        green = dark ? 0xFF7FD0A8 : 0xFF2C6E52;
        paper = scene.paper();
    }

    public void render(Gfx g) {
        theme();
        btnCount = 0;
        if (screen == OVER) {
            overMenu(g);
        } else {
            scene.draw(g);
            if (screen == TITLE) title(g);
            else if (screen == PLAY) hud(g);
            else {
                pauseMenu(g);
            }
        }
        if (showFps) {
            String f = Math.round(fps) + " 帧/秒 · 最慢 " + Math.round(worstMs) + " 毫秒";
            text(g, f, width / 2, 712, 18, soft, Gfx.CENTER, false);
        }
    }

    private void button(float l, float t, float r, float b, int id) {
        if (btnCount >= btn.length) return;
        float[] a = btn[btnCount++];
        a[0] = l;
        a[1] = t;
        a[2] = r;
        a[3] = b;
        a[4] = id;
    }

    /** 带一圈纸色衬底的文字，压在画面上也看得清 */
    private void text(Gfx g, String str, float x, float y, float size, int color, int align, boolean bold) {
        int halo = Col.a(paper, 0.5f * (color >>> 24) / 255f);
        float o = Math.max(1.1f, size * 0.055f);
        g.text(str, x - o, y, size, halo, align, bold);
        g.text(str, x + o, y, size, halo, align, bold);
        g.text(str, x, y - o, size, halo, align, bold);
        g.text(str, x, y + o, size, halo, align, bold);
        g.text(str, x, y, size, color, align, bold);
    }

    private Shape box(float l, float t, float r, float b, float rad) {
        s.reset();
        s.move(l + rad, t).line(r - rad, t).quad(r, t, r, t + rad).line(r, b - rad).quad(r, b, r - rad, b)
                .line(l + rad, b).quad(l, b, l, b - rad).line(l, t + rad).quad(l, t, l + rad, t).close();
        return s;
    }

    /** 一方朱文小印 */
    private void seal(Gfx g, float cx, float cy, String chars, float size, float alpha) {
        int n = chars.length();
        float w = size * 1.5f, h = size * (n * 1.12f + 0.4f);
        g.fill(box(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2, 5), Col.a(0xFFB93524, alpha));
        g.stroke(box(cx - w / 2 + 4, cy - h / 2 + 4, cx + w / 2 - 4, cy + h / 2 - 4, 3), 1.4f, Col.a(0xFFF8EFE0, alpha));
        for (int i = 0; i < n; i++) {
            g.text(chars.substring(i, i + 1), cx, cy - h / 2 + size * (1.16f + i * 1.12f), size, Col.a(0xFFF8EFE0, alpha),
                    Gfx.CENTER, true);
        }
    }

    private void primary(Gfx g, String label, float cx, float cy, float w, int id) {
        float h = 68;
        g.fill(box(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2, 6), 0xFFB93524);
        g.text(label, cx, cy + 11, 31, 0xFFF8EFE0, Gfx.CENTER, true);
        button(cx - w / 2 - 12, cy - h / 2 - 10, cx + w / 2 + 12, cy + h / 2 + 10, id);
    }

    private void secondary(Gfx g, String label, float cx, float cy, float w, int id, int color) {
        float h = 68;
        g.stroke(box(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2, 6), 1.6f, Col.a(color, 0.65f));
        g.text(label, cx, cy + 10, 29, color, Gfx.CENTER, false);
        button(cx - w / 2 - 12, cy - h / 2 - 10, cx + w / 2 + 12, cy + h / 2 + 10, id);
    }

    private void toggle(Gfx g, float x, float y, String label, boolean on, int id) {
        int c = on ? fg : Col.a(soft, 0.65f);
        text(g, label, x, y, 26, c, Gfx.CENTER, false);
        if (on) g.line(x - 14, y + 14, x + 14, y + 14, 3, verm);
        else g.line(x - 30, y - 9, x + 30, y - 9, 1.6f, c);
        button(x - 44, y - 48, x + 44, y + 34, id);
    }

    private void toggles(Gfx g, float x, float y, boolean withFps) {
        toggle(g, x, y, "音乐", musicOn, B_MUSIC);
        toggle(g, x + 90, y, "音效", sfxOn, B_SFX);
        toggle(g, x + 180, y, "震动", vibOn, B_VIB);
        if (withFps) toggle(g, x + 270, y, "帧率", showFps, B_FPS);
    }

    private void meterLine(Gfx g, float l, float y, float w, float f, int color, float thick) {
        g.line(l, y, l + w, y, thick * 0.45f, Col.a(fg, 0.22f));
        if (f > 0.004f) {
            float x = l + w * Math.min(1, f);
            g.line(l, y, x, y, thick, color);
            g.circle(x, y, thick * 0.95f, color);
        }
    }

    private void heading(Gfx g, String label, float x, float y) {
        g.rect(x, y - 22, x + 6, y + 2, verm);
        text(g, label, x + 18, y, 30, fg, Gfx.LEFT, true);
    }

    private void missionList(Gfx g, float l, float t, float w) {
        for (int i = 0; i < 3; i++) {
            float y = t + i * 62;
            boolean done = world.missions.done[i];
            text(g, world.missions.text(i), l, y, 24, done ? green : fg, Gfx.LEFT, false);
            float prog = world.missions.progress[i] / (float) world.missions.target(i);
            meterLine(g, l, y + 16, w, done ? 1 : prog, done ? green : verm, 3.6f);
        }
    }

    private void title(Gfx g) {
        float in = Math.min(1, screenT / 0.9f);
        in = 1 - (1 - in) * (1 - in) * (1 - in);
        // 竖排题字
        float tx = insetL + 128;
        assets.glow.at(g, tx, 330, 0, 4.4f, 12f, Col.a(paper, 0.85f * in));
        String name = "雪地顺风车";
        for (int i = 0; i < name.length(); i++) {
            float a = Math.max(0, Math.min(1, screenT * 2.6f - i * 0.28f));
            g.text(name.substring(i, i + 1), tx, 138 + i * 92 + (1 - a) * 14, 84, Col.a(fg, a), Gfx.CENTER, true);
        }
        seal(g, tx + 80, 520, "顺风", 25, Math.max(0, Math.min(1, screenT * 2 - 1.6f)));
        String sub = "雪山邮差下坡记";
        for (int i = 0; i < sub.length(); i++) {
            text(g, sub.substring(i, i + 1), tx + 80, 118 + i * 30, 22, Col.a(soft, in), Gfx.CENTER, false);
        }

        float pulse = 0.55f + 0.45f * (float) Math.sin(uiT * 2.8f);
        float cx = width * 0.5f;
        assets.glow.at(g, cx, 650, 0, 6.6f, 1.6f, Col.a(paper, 0.85f * in));
        g.text("轻触出发", cx, 661, 32, Col.a(fg, (0.45f + 0.55f * pulse) * in), Gfx.CENTER, true);
        g.line(cx - 170, 650, cx - 96, 650, 1.5f, Col.a(fg, 0.4f * pulse * in));
        g.line(cx + 96, 650, cx + 170, 650, 1.5f, Col.a(fg, 0.4f * pulse * in));

        float r = width - insetR - 44, l = r - 420;
        assets.glow.at(g, (l + r) / 2, 190, 0, 10.5f, 7f, Col.a(paper, 0.9f * in));
        heading(g, "任务", l, 76);
        text(g, "等级 " + (world.missions.level() + 1) + " · 得分 ×" + world.missions.multiplier(), r, 74, 21, soft,
                Gfx.RIGHT, false);
        missionList(g, l, 136, r - l);

        if (best > 0) {
            text(g, "最远 " + best + " 米", insetL + 44, 682, 24, fg, Gfx.LEFT, false);
            assets.bell.at(g, insetL + 230, 672, 0, 0.82f, 0.82f, 0xFFFFFFFF);
            text(g, "" + totalBells, insetL + 250, 682, 24, fg, Gfx.LEFT, false);
        }
        float ty = 678;
        float bx = r - 236;
        assets.glow.at(g, r - 150, 668, 0, 6.6f, 1.8f, Col.a(paper, 0.9f * in));
        toggles(g, bx, ty, false);
        // 围巾颜色
        float sx = bx - 100;
        g.circle(sx, 668, 15, SCARF[scarf]);
        g.stroke(circle(sx, 668, 20), 1.6f, Col.a(fg, 0.6f));
        text(g, "围巾", sx - 30, 677, 24, soft, Gfx.RIGHT, false);
        button(sx - 96, 628, sx + 36, 710, B_SCARF);
    }

    private Shape circle(float x, float y, float r) {
        float k = r * 0.5523f;
        s.reset();
        s.move(x - r, y).cubic(x - r, y - k, x - k, y - r, x, y - r).cubic(x + k, y - r, x + r, y - k, x + r, y)
                .cubic(x + r, y + k, x + k, y + r, x, y + r).cubic(x - k, y + r, x - r, y + k, x - r, y).close();
        return s;
    }

    /** 规则里用的飘字颜色换成颜料色 */
    private int pigment(int c) {
        switch (c) {
            case 0xFFBDF5C8:
            case 0xFF9DFFB0:
                return green;
            case 0xFF9BE8FF:
                return scene.night > 0.5f ? 0xFF8FD0E4 : 0xFF23627F;
            case 0xFFFFC266:
            case 0xFFFFB347:
                return scene.night > 0.5f ? 0xFFF0B766 : 0xFF9A5A14;
            case 0xFFFFFFFF:
                return fg;
            default:
                return verm;
        }
    }

    private void hud(Gfx g) {
        Player p = world.p;
        float l = insetL + 40, r = width - insetR - 40;

        // 逼近的雪崩：左缘泛起朱砂
        double gap = p.x - world.ax;
        if (world.running && !world.over && gap < 900) {
            float danger = (float) Math.max(0, Math.min(1, (900 - gap) / 600));
            float blink = 0.65f + 0.35f * (float) Math.sin(uiT * (6 + danger * 10));
            assets.glow.at(g, -10, 380, 0, 1.6f + danger * 1.2f, 12f, Col.a(0xFFC63A2B, danger * blink * 0.8f));
            if (gap < 420) {
                seal(g, insetL + 46, 380, "快跑", 28, 0.6f + 0.4f * blink);
            }
        }

        assets.glow.at(g, l + 90, 80, 0, 6.2f, 3.3f, Col.a(paper, 0.72f));
        String m = world.meters() + "";
        text(g, m, l, 76, 58, fg, Gfx.LEFT, true);
        text(g, "米", l + g.textWidth(m, 58, true) + 8, 76, 24, soft, Gfx.LEFT, false);
        assets.bell.at(g, l + 10, 106, 0, 0.78f, 0.78f, 0xFFFFFFFF);
        text(g, "" + world.bells, l + 30, 116, 25, fg, Gfx.LEFT, false);
        if (world.missions.multiplier() > 1) {
            text(g, "×" + world.missions.multiplier(), l + 122, 116, 25, verm, Gfx.LEFT, true);
        }

        // 顺风槽
        float cx = width / 2, bw = 300;
        boolean boosting = world.boost > 0;
        float f = boosting ? world.boost / 5f : world.meter;
        assets.glow.at(g, cx, 46, 0, 7.4f, 1.3f, Col.a(paper, 0.75f));
        int mc = boosting ? Col.mix(0xFFD98A1F, 0xFFF2C14E, 0.5f + 0.5f * (float) Math.sin(uiT * 18)) : verm;
        meterLine(g, cx - bw / 2, 46, bw, f, mc, 5);
        text(g, boosting ? "冲刺" : "顺风", cx - bw / 2 - 18, 54, 22, boosting ? verm : fg, Gfx.RIGHT, boosting);

        // 坐骑与道具
        float ix = cx + bw / 2 + 44;
        if (p.mount != Player.NONE) {
            float frac = Math.max(0, p.mountT / Player.MOUNT_TIME[p.mount]);
            text(g, Player.MOUNT_NAMES[p.mount], cx, 88, 24, fg, Gfx.CENTER, true);
            meterLine(g, cx - 56, 102, 112, frac, frac < 0.25f ? verm : green, 3.4f);
            float shown = Player.MOUNT_TIME[p.mount] - p.mountT;
            if (shown < 3.5f) {
                float a = Math.min(1, (3.5f - shown) / 0.6f);
                text(g, Player.MOUNT_HINTS[p.mount], cx, 134, 21, Col.a(verm, a), Gfx.CENTER, false);
            }
        }
        if (world.magnet > 0) {
            chip(g, ix, 46, "磁", world.magnet / 10f, verm);
            ix += 58;
        }
        if (world.shield) chip(g, ix, 46, "护", 1, scene.night > 0.5f ? 0xFF8FD0E4 : 0xFF23627F);

        // 暂停
        float px = r - 14;
        g.line(px - 8, 44, px - 8, 68, 4.5f, fg);
        g.line(px + 8, 44, px + 8, 68, 4.5f, fg);
        button(px - 64, 0, px + 54, 120, B_PAUSE);

        // 开局提示
        int runs = store.get("runs", 0);
        if (world.time < 7 && runs <= 3 && !world.over) {
            float a = (float) Math.min(1, Math.min(world.time, 7 - world.time));
            assets.glow.at(g, width / 2, 668, 0, 16f, 1.8f, Col.a(paper, 0.92f * a));
            assets.glow.at(g, width / 2, 668, 0, 13f, 1.4f, Col.a(paper, a));
            g.text("轻点跳跃　·　空中按住翻跟头　·　落地前松手", width / 2, 677, 26, Col.a(fg, a), Gfx.CENTER, false);
        }

        // 飘字：最新的在最上面
        for (Fx.Label lb : world.fx.labels) {
            if (lb.t > lb.dur) continue;
            int rank = 0;
            for (Fx.Label o : world.fx.labels) {
                if (o != lb && o.t <= o.dur && (o.t < lb.t || o.t == lb.t && o.hashCode() < lb.hashCode())) rank++;
            }
            float a = Math.min(1, (lb.dur - lb.t) / 0.3f);
            float q = Math.min(1, lb.t / 0.2f);
            float pop = 1 + 0.28f * (1 - q) * (1 - q);
            text(g, lb.text, width * 0.5f, 178 + rank * 46 - lb.t * 10, lb.size * pop, Col.a(pigment(lb.color), a * (0.3f + 0.7f * q)),
                    Gfx.CENTER, true);
        }

        // 结束：墨/纸从主角处晕开
        if (world.over) {
            float q = Noise.smooth(0.5f, 1.5f, world.overT);
            if (q > 0) {
                boolean deep = world.fellInCrevasse;
                int c = deep ? 0xFF161C2B : paper;
                u[0] = (float) (world.p.x - scene.camX) * scene.zoom;
                u[1] = Math.min(680, (float) (world.p.y - scene.camY) * scene.zoom - 40);
                u[2] = q * ((float) Math.hypot(width, 720) + 340);
                u[3] = ((c >> 16) & 255) / 255f;
                u[4] = ((c >> 8) & 255) / 255f;
                u[5] = (c & 255) / 255f;
                u[6] = 1;
                g.effect(Shaders.BLOOM, null, 0, 0, width, 720, u, assets.noise);
                if (q >= 1) g.rect(0, 0, width, 720, c);
            }
        }
    }

    private void chip(Gfx g, float x, float y, String ch, float frac, int color) {
        g.circle(x, y, 20, Col.a(paper, 0.85f));
        g.stroke(circle(x, y, 20), 1.6f, Col.a(color, 0.35f));
        s.reset();
        int n = (int) Math.ceil(36 * Math.min(1, frac));
        for (int i = 0; i <= n; i++) {
            double an = -Math.PI / 2 + Math.PI * 2 * Math.min(frac, i / 36.0);
            float px = x + (float) Math.cos(an) * 20, py = y + (float) Math.sin(an) * 20;
            if (i == 0) s.move(px, py);
            else s.line(px, py);
        }
        g.stroke(s, 3, color);
        g.text(ch, x, y + 8, 22, color, Gfx.CENTER, true);
    }

    private void pauseMenu(Gfx g) {
        float in = Math.min(1, screenT / 0.25f);
        g.rect(0, 0, width, 720, Col.a(paper, 0.9f * in));
        g.grain(assets.paper, width, 720);
        float cx = width / 2;
        float left = cx - 260;
        text(g, "暂停", left, 168, 54, fg, Gfx.CENTER, true);
        primary(g, "继续", left, 278, 260, B_RESUME);
        secondary(g, "重新开始", left, 370, 260, B_RESTART, fg);
        secondary(g, "回到山顶", left, 462, 260, B_HOME, fg);
        toggles(g, left - 135, 570, true);
        g.line(cx, 130, cx, 590, 1.2f, Col.a(fg, 0.2f));
        heading(g, "任务", cx + 70, 168);
        missionList(g, cx + 70, 258, 380);
    }

    private void overMenu(Gfx g) {
        boolean deep = world.fellInCrevasse;
        int bg = deep ? 0xFF161C2B : paper;
        int ink = deep ? 0xFFEDE7D8 : fg;
        int sub = deep ? 0xFF98A2BC : soft;
        float in = Math.min(1, screenT / 0.6f);
        in = 1 - (1 - in) * (1 - in);
        g.rect(0, 0, width, 720, bg);
        // 底部一抹远山
        for (float x = 0; x < width; x += assets.mtnMid.w) {
            g.tex(assets.mtnMid, x, 470, x + assets.mtnMid.w, 470 + assets.mtnMid.h, Col.a(deep ? 0xFF53648C : scene.col[4], 0.5f * in));
        }
        g.grain(assets.paper, width, 720);

        float cx = width / 2, lc = cx - 250;
        int old = paper;
        paper = bg;
        text(g, deep ? "掉进了冰裂缝" : "被雪崩追上了", lc, 136, 30, Col.a(sub, in), Gfx.CENTER, false);
        String m = overMeters + "";
        float mw = g.textWidth(m, 132, true);
        text(g, m, lc - 16, 278 + (1 - in) * 24, 132, Col.a(ink, in), Gfx.CENTER, true);
        text(g, "米", lc - 16 + mw / 2 + 14, 278, 30, Col.a(sub, in), Gfx.LEFT, false);
        if (newBest) {
            float st = Math.max(0, Math.min(1, (screenT - 0.35f) * 5));
            if (st > 0) {
                g.save();
                g.translate(lc - 16 - mw / 2 - 62, 236);
                float k = 1 + (1 - st) * 0.8f;
                g.scale(k, k);
                g.rotate(-6);
                seal(g, 0, 0, "新纪录", 24, st);
                g.restore();
            }
        }
        text(g, "最远 " + best + " 米　·　得分 " + overScore + "（×" + overMult + "）", lc, 348, 25, Col.a(ink, in),
                Gfx.CENTER, false);
        assets.bell.at(g, lc - 34, 394, 0, 0.9f, 0.9f, Col.a(0xFFFFFFFF, in));
        text(g, "+" + world.bells, lc - 12, 404, 27, Col.a(deep ? 0xFFF2C14E : 0xFF9A5A14, in), Gfx.LEFT, true);

        g.line(cx + 6, 120, cx + 6, 420, 1.2f, Col.a(ink, 0.2f * in));
        g.rect(cx + 60, 118, cx + 66, 142, deep ? 0xFFE8634F : verm);
        text(g, "任务", cx + 78, 140, 30, Col.a(ink, in), Gfx.LEFT, true);
        for (int i = 0; i < 3; i++) {
            float y = 208 + i * 72;
            int c = overDone[i] ? (deep ? 0xFF7FD0A8 : green) : ink;
            text(g, (overDone[i] ? "✓ " : "") + overText[i], cx + 60, y, 24, Col.a(c, in), Gfx.LEFT, false);
            float q = overDone[i] ? 1 : overProg[i];
            g.line(cx + 60, y + 18, cx + 440, y + 18, 1.6f, Col.a(ink, 0.2f));
            if (q * in > 0.004f) g.line(cx + 60, y + 18, cx + 60 + 380 * Math.min(1, q * in), y + 18, 3.6f, overDone[i] ? c : (deep ? 0xFFE8634F : verm));
        }
        paper = old;
        if (screenT > 0.55f) {
            primary(g, "再来一次", cx + 140, 540, 300, B_RESTART);
            secondary(g, "回到山顶", cx - 190, 540, 240, B_HOME, ink);
        }
    }
}
