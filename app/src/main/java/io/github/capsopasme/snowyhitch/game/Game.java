package io.github.capsopasme.snowyhitch.game;

/** 界面状态机、手势输入、HUD 与菜单，以及顿帧、慢动作这些打击感。声音和震动通过 Platform 交给宿主。 */
public final class Game implements World.Listener {
    public static final int TITLE = 0, PLAY = 1, PAUSE = 2, OVER = 3, TASKS = 4;

    public static final int S_JUMP = 0, S_AIRJUMP = 1, S_LAND = 2, S_SLIDE = 3, S_SLASH = 4, S_KILL = 5, S_CLANG = 6,
            S_STOMP = 7, S_HURT = 8, S_REFLECT = 9, S_MOUNT = 10, S_DISMOUNT = 11, S_BOOST = 12, S_QUAKE = 13, S_OVER = 14,
            S_SHIELD = 15, S_POWER = 16, S_MISSION = 17, S_GRIND = 18, S_SMASH = 19, S_WARN = 20, S_STEP = 21, S_CLICK = 22,
            S_DODGE = 23, SOUNDS = 24;

    public interface Platform {
        void sfx(int id, float volume, float rate);

        /** 0 轻点，1 中等，2 重击 */
        void haptic(int strength);

        /** 滑铲、滑索时的沙沙声音量（0~1），每帧调用 */
        void loop(float ski);

        /** 背景音乐：0 停，1 轻声，2 正常 */
        void music(int level);
    }

    private static final int B_NONE = 0, B_PAUSE = 1, B_RESUME = 2, B_RESTART = 3, B_HOME = 4, B_MUSIC = 5, B_SFX = 6,
            B_VIB = 7, B_FPS = 8, B_START = 9, B_TASKS = 10, B_BACK = 11, B_SOUL = 20;

    // 魂火的颜色（死气、爪风、眼睛）：幽紫、月蓝、翠火、赤焰、金焰、绯樱、霜白、墨
    private static final int[] SOUL = {0xFF8E4BFF, 0xFF3F7BFF, 0xFF16B892, 0xFFF0403C, 0xFFF29A1F, 0xFFF0579E,
            0xFF7FA8D8, 0xFF4A4458};
    private static final int[] SOUL_LEVEL = {0, 1, 2, 3, 4, 5, 7, 9};

    private static final int INK = Foes.INK, SOFT = 0xFF6B6B60, RED = 0xFFE8473C, GREEN = 0xFF3C8A1A;

    public final World world;
    private final Store store;
    private final Platform host;
    private final Assets assets;
    private final Scene scene;

    public int screen = TITLE;
    private int cameFrom = TITLE;
    public float width = 1600;
    private float insetL, insetR;
    private float uiT, screenT;
    private long seed;
    private boolean newBest;
    private int best, runs;
    public boolean musicOn, sfxOn, vibOn, showFps;
    private int soul;

    /** 宿主量到的帧率和最慢一帧（毫秒），只在打开“帧率”时显示 */
    public float fps, worstMs;

    private float hitStop, slowTime, slowLength, slowScale = 1;
    private float comboPop = 9, hurtFlash, heartPop = 9, missionT = 9;
    private int shownCombo, lostHeart, missionSlot;
    private int lastStep;

    private final float[][] btn = new float[24][5]; // l,t,r,b,id
    private int btnCount;
    private int pressed = B_NONE;
    private final float[] spring = new float[32], springV = new float[32];
    private final Shape s = new Shape(64), s2 = new Shape(64);

    public Game(Store store, Platform host, long seed, Assets assets) {
        this.store = store;
        this.host = host;
        this.seed = seed;
        this.assets = assets;
        world = new World(store, this);
        scene = new Scene(world, assets);
        best = store.get("best2", 0);
        runs = store.get("runs2", 0);
        musicOn = store.get("music", 1) == 1;
        sfxOn = store.get("sfx", 1) == 1;
        vibOn = store.get("vib", 1) == 1;
        showFps = store.get("fps", 0) == 1;
        soul = store.get("soul", 0) % SOUL.length;
        scene.soul = SOUL[soul];
        java.util.Arrays.fill(spring, 1);
        toTitle();
    }

    public void resize(float w, float insetLeft, float insetRight) {
        boolean changed = Math.abs(w - width) > 0.5f;
        width = w;
        insetL = insetLeft;
        insetR = insetRight;
        if (changed && screen == TITLE) scene.reset(w);
    }

    private void go(int s) {
        screen = s;
        screenT = 0;
        pressed = B_NONE;
        finger = -1;
    }

    private void toTitle() {
        go(TITLE);
        seed = seed * 6364136223846793005L + 1442695040888963407L;
        world.reset(seed);
        clearTimeFx();
        scene.reset(width);
        host.loop(0);
        host.music(1);
    }

    private void startRun() {
        if (screen != TITLE) {
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            world.reset(seed);
            scene.reset(width);
        }
        clearTimeFx();
        go(PLAY);
        newBest = false;
        world.start();
        store.put("runs2", ++runs);
        host.music(2);
        host.sfx(S_BOOST, 0.45f, 1.25f);
    }

    public void pause() {
        if (screen == PLAY && !world.over) {
            go(PAUSE);
            host.loop(0);
            host.music(1);
        }
    }

    private void resume() {
        go(PLAY);
        host.music(2);
    }

    /** @return true 表示游戏自己处理了返回键 */
    public boolean back() {
        if (screen == PLAY) {
            if (!world.over) pause();
            return true;
        }
        if (screen == PAUSE) {
            resume();
            return true;
        }
        if (screen == TASKS) {
            go(cameFrom);
            return true;
        }
        if (screen == OVER) {
            toTitle();
            return true;
        }
        return false;
    }

    /** 画面是否可以定格（菜单停留久了），宿主停止刷新省电 */
    public boolean still() {
        return pressed == B_NONE && (screen == PAUSE && screenT > 0.8f || screen == OVER && screenT > 3f || screen == TASKS && screenT > 1f);
    }

    // ---------------------------------------------------------------- 手势

    private static final float SWIPE = 26, TURN = 34;
    private int finger = -1;
    private float ax, ay;       // 手势起点（方向反转后重新取）
    private float edge;         // 本次滑动走到的最远处
    private int fired;          // 0 还没触发，-1 刚触发上滑，1 下滑，2 横划
    private float lastY;

    public void down(int id, float x, float y) {
        int hit = B_NONE;
        for (int i = 0; i < btnCount; i++) {
            float[] b = btn[i];
            if (x >= b[0] && x <= b[2] && y >= b[1] && y <= b[3]) hit = (int) b[4];
        }
        if (hit != B_NONE) {
            pressed = hit;
            host.haptic(0);
            return;
        }
        if (screen == PLAY) {
            finger = id;
            ax = x;
            ay = lastY = y;
            fired = 0;
        }
    }

    public void move(int id, float x, float y) {
        if (screen != PLAY || id != finger) return;
        if (world.p.mount == Player.KITE) { // 骑风筝：手指上下拖就是高低
            world.steer((y - lastY) * 1.25f);
            if (Math.abs(y - ay) > SWIPE) fired = 2;
            lastY = y;
            return;
        }
        lastY = y;
        if (fired == 0) {
            float dx = x - ax, dy = y - ay;
            if (Math.abs(dy) > SWIPE && Math.abs(dy) > Math.abs(dx) * 0.8f) swipe(dy < 0 ? -1 : 1, x, y);
            else if (Math.abs(dx) > SWIPE * 1.6f) {
                fired = 2;
                world.attack();
            }
            return;
        }
        if (fired == 2) return;
        // 同一根手指不抬起也能接反方向：先上后下 = 跳起来马上下劈
        if (fired < 0) {
            edge = Math.min(edge, y);
            if (y - edge > TURN) swipe(1, x, y);
        } else {
            edge = Math.max(edge, y);
            if (edge - y > TURN) swipe(-1, x, y);
        }
    }

    private void swipe(int dir, float x, float y) {
        fired = dir;
        edge = y;
        if (dir < 0) world.jump();
        else world.down();
    }

    public void up(int id, float x, float y) {
        if (pressed != B_NONE) {
            int hit = pressed;
            pressed = B_NONE;
            for (int i = 0; i < btnCount; i++) {
                float[] b = btn[i];
                if ((int) b[4] == hit && x >= b[0] - 30 && x <= b[2] + 30 && y >= b[1] - 30 && y <= b[3] + 30) {
                    press(hit);
                    return;
                }
            }
            return;
        }
        if (screen == PLAY && id == finger) {
            move(id, x, y); // 甩得太快时系统可能一个移动事件都没送，抬手的位置也要算进去
            if (fired == 0) world.attack();
            finger = -1;
        }
    }

    public void cancel() {
        pressed = B_NONE;
        finger = -1;
    }

    private void press(int id) {
        host.sfx(S_CLICK, 0.7f, 1);
        if (id >= B_SOUL) {
            int n = id - B_SOUL;
            if (SOUL_LEVEL[n] <= world.missions.level()) {
                soul = n;
                scene.soul = SOUL[n];
                store.put("soul", n);
            }
            wake();
            return;
        }
        switch (id) {
            case B_PAUSE:
                pause();
                break;
            case B_RESUME:
                resume();
                break;
            case B_START:
                startRun();
                break;
            case B_RESTART:
                if (screen == PAUSE) finishRun();
                startRun();
                break;
            case B_HOME:
                if (screen == PAUSE) finishRun();
                toTitle();
                break;
            case B_TASKS:
                cameFrom = screen;
                go(TASKS);
                break;
            case B_BACK:
                go(cameFrom);
                break;
            case B_MUSIC:
                musicOn = !musicOn;
                store.put("music", musicOn ? 1 : 0);
                host.music(1);
                wake();
                break;
            case B_SFX:
                sfxOn = !sfxOn;
                store.put("sfx", sfxOn ? 1 : 0);
                wake();
                break;
            case B_VIB:
                vibOn = !vibOn;
                store.put("vib", vibOn ? 1 : 0);
                if (vibOn) host.haptic(1);
                wake();
                break;
            case B_FPS:
                showFps = !showFps;
                store.put("fps", showFps ? 1 : 0);
                wake();
                break;
            default:
                break;
        }
    }

    private void wake() {
        screenT = Math.min(screenT, 0.5f);
    }

    // ---------------------------------------------------------------- 更新

    private void clearTimeFx() {
        hitStop = slowTime = slowLength = 0;
        slowScale = 1;
        comboPop = heartPop = missionT = 9;
        hurtFlash = 0;
        shownCombo = 0;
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
        return slowScale + (1 - slowScale) * (1 - Noise.smooth(0, 0.6f, left)); // 后半段平滑地回到正常速度
    }

    public void update(float dt) {
        if (dt > 0.05f) dt = 0.05f;
        uiT += dt;
        screenT += dt;
        comboPop += dt;
        heartPop += dt;
        missionT += dt;
        hurtFlash = Math.max(0, hurtFlash - dt * 2.6f);
        for (int i = 0; i < spring.length; i++) {
            float to = pressed == i ? 0.9f : 1;
            for (int k = 0; k < 3; k++) {
                springV[i] += (-(spring[i] - to) * 900 - springV[i] * 26) * dt / 3;
                spring[i] += springV[i] * dt / 3;
            }
        }
        if (screen == PAUSE || screen == TASKS || screen == OVER && screenT > 0.2f) return;
        float scaled = dt * timeScale(dt);
        // 按帧长均分成不超过 9.5ms 的小步：120Hz 正好一帧一步，60Hz 一帧两步
        if (scaled > 0) {
            int n = (int) Math.ceil(scaled / 0.0095f);
            for (int i = 0; i < n; i++) world.step(scaled / n);
        }
        scene.update(scaled, dt, width, screen == TITLE);
        if (screen == PLAY) {
            Player p = world.p;
            boolean hiss = !world.over && (p.grounded && (p.slideT > 0 || p.mount == Player.WOK) || p.line != null);
            host.loop(hiss ? 1 : 0);
            if (!world.over && p.grounded && p.mount == Player.NONE && p.slideT <= 0) {
                int step = (int) Math.floor(scene.rig.runPhase() * 2 + 0.1f);
                if (step != lastStep) host.sfx(S_STEP, 0.16f, 0.92f + 0.16f * Noise.hash(step, 1, 3));
                lastStep = step;
            }
            if (world.combo == 0 && shownCombo > 0 && comboPop > 0.4f) shownCombo = 0;
            if (world.over && world.overT > 1.35f) {
                finishRun();
                go(OVER);
                host.loop(0);
                host.music(1);
            }
        }
    }

    private void finishRun() {
        int m = world.meters();
        newBest = m > best && best > 0;
        if (m > best) {
            best = m;
            store.put("best2", m);
        }
        overMeters = m;
        overKills = world.kills;
        overCombo = world.bestCombo;
        overScore = world.score();
        for (int i = 0; i < 3; i++) {
            overType[i] = world.missions.type(i);
            overDone[i] = world.missions.done[i];
            overProg[i] = world.missions.progress[i];
            overGoal[i] = world.missions.target(i);
        }
        world.missions.endRun();
    }

    private int overMeters, overScore, overKills, overCombo;
    private final int[] overType = new int[3], overProg = new int[3], overGoal = new int[3];
    private final boolean[] overDone = new boolean[3];

    private void hit(float stop, float shake) {
        hitStop = Math.max(hitStop, stop);
        scene.cam.punch(shake);
    }

    @Override
    public void event(int e, int arg) {
        Player p = world.p;
        switch (e) {
            case World.E_JUMP:
                scene.rig.kick(-70);
                host.sfx(S_JUMP, 0.55f, 1);
                break;
            case World.E_AIRJUMP:
                scene.burst(260, 0.35f);
                host.sfx(S_AIRJUMP, 0.6f, 1.05f);
                host.haptic(0);
                break;
            case World.E_LAND:
                scene.rig.land(arg);
                if (arg > 300) scene.cam.impact(Math.min(260, (arg - 300) * 0.24f));
                host.sfx(S_LAND, Math.min(0.9f, 0.2f + arg / 1600f), 1);
                break;
            case World.E_DIVE:
                scene.burst(420, 0.5f);
                host.sfx(S_SLASH, 0.5f, 0.75f);
                break;
            case World.E_SLIDE:
                scene.rig.kick(60);
                host.sfx(S_SLIDE, 0.6f, 1);
                break;
            case World.E_SWING:
                scene.swing(arg);
                host.sfx(S_SLASH, 0.6f, arg == 0 ? 1 : arg == 1 ? 1.12f : 0.9f);
                break;
            case World.E_KILL:
                shownCombo = world.combo;
                comboPop = 0;
                hit(world.boost > 0 ? 0.018f : 0.042f, 0.7f);
                scene.splash(world.hitX, world.hitY, 0.85f, arg == Entity.PLANE || arg == Entity.SNOWMAN ? 0xFFDFF2FF : 0xFFFFE27A);
                host.sfx(S_KILL, 0.85f, Math.min(1.7f, 0.95f + 0.045f * world.combo));
                host.haptic(1);
                break;
            case World.E_STOMP:
                scene.rig.land(700);
                host.sfx(S_STOMP, 0.7f, 1);
                break;
            case World.E_CLANG:
                hit(0.05f, 0.5f);
                host.sfx(S_CLANG, 0.7f, arg == 0 ? 0.85f : 1.1f);
                host.haptic(1);
                break;
            case World.E_REFLECT:
                hit(0.05f, 0.8f);
                scene.splash(world.hitX, world.hitY, 0.7f, 0xFFFFFFFF);
                host.sfx(S_REFLECT, 0.8f, 1);
                host.haptic(1);
                break;
            case World.E_SMASH:
                hit(arg == Entity.CABIN ? 0.05f : 0.02f, arg == Entity.CABIN ? 1 : 0.5f);
                scene.splash(world.hitX, world.hitY, arg == Entity.CABIN ? 1.5f : 0.75f, 0xFFFFD08A);
                host.sfx(S_SMASH, 0.8f, arg == Entity.CABIN ? 0.75f : 1.1f);
                host.haptic(1);
                break;
            case World.E_DODGE:
                host.sfx(S_DODGE, 0.35f, 1);
                break;
            case World.E_WARN:
                host.sfx(S_WARN, 0.55f, 1);
                break;
            case World.E_HURT:
                heartPop = 0;
                lostHeart = arg;
                hurtFlash = 1;
                hitStop = 0.09f;
                slow(0.45f, 0.45f);
                scene.cam.punch(1.6f);
                scene.burst(700, 0.9f);
                scene.splash(p.x + 20, p.y - 60, 1.0f, 0xFFFF8A6A);
                host.sfx(S_HURT, 1, 1);
                host.haptic(2);
                break;
            case World.E_FALL:
                heartPop = 0;
                lostHeart = arg;
                hurtFlash = 0.7f;
                scene.warp(world.hitX, world.hitY, p.x, p.y);
                host.sfx(S_HURT, 0.7f, 0.8f);
                host.haptic(2);
                break;
            case World.E_MOUNT:
                scene.rig.kick(120);
                scene.cam.punch(1.0f);
                scene.splash(p.x, p.y - 60, 1.1f, 0xFFFFE665);
                host.sfx(S_MOUNT, 0.9f, 1);
                host.haptic(1);
                break;
            case World.E_DISMOUNT:
                scene.burst(420, 0.5f);
                host.sfx(S_DISMOUNT, 0.8f, 1);
                host.haptic(1);
                break;
            case World.E_BOOST:
                slow(0.4f, 0.4f);
                scene.cam.punch(-1.4f);
                scene.burst(1300, 1.8f);
                scene.splash(p.x, p.y - 56, 1.6f, scene.soul);
                host.sfx(S_BOOST, 1, 1);
                host.haptic(2);
                break;
            case World.E_QUAKE:
                hit(0.06f, 0.9f);
                scene.cam.impact(420);
                scene.splash(p.x, p.y - 8, 1.7f, 0xFFFFFFFF);
                host.sfx(S_QUAKE, 1, 1);
                host.haptic(2);
                break;
            case World.E_OVER:
                heartPop = 0;
                lostHeart = 0;
                hurtFlash = 1;
                hitStop = 0.12f;
                slow(0.9f, 0.32f);
                scene.cam.punch(1.8f);
                scene.burst(1100, 2.2f);
                host.sfx(S_OVER, 1, 1);
                host.haptic(2);
                host.music(0);
                break;
            case World.E_SHIELD:
                scene.splash(p.x, p.y - 56, 1.2f, 0xFF8FE3FF);
                host.sfx(S_SHIELD, 0.9f, 1);
                host.haptic(2);
                break;
            case World.E_POWER:
                scene.splash(p.x, p.y - 56, 0.8f, arg == Entity.HEART ? 0xFFFF9DB0 : 0xFFFFF09A);
                host.sfx(S_POWER, 0.9f, 1);
                host.haptic(0);
                break;
            case World.E_MISSION:
                missionSlot = arg;
                missionT = 0;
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

    public void render(Gfx g) {
        btnCount = 0;
        if (screen == OVER) {
            overMenu(g);
        } else if (screen == TASKS) {
            tasks(g);
        } else {
            scene.draw(g);
            if (screen == TITLE) title(g);
            else {
                hud(g);
                if (screen == PAUSE) pauseMenu(g);
            }
        }
        if (showFps) {
            g.text(Math.round(fps) + " fps   " + Math.round(worstMs) + " ms", width / 2, 708, 20, SOFT, Gfx.CENTER, true);
        }
    }

    private void hot(float l, float t, float r, float b, int id) {
        if (btnCount >= btn.length) return;
        float[] a = btn[btnCount++];
        a[0] = l;
        a[1] = t;
        a[2] = r;
        a[3] = b;
        a[4] = id;
    }

    private static float back(float p) {
        float q = Math.max(0, Math.min(1, p)) - 1;
        return 1 + 2.3f * q * q * q + 1.3f * q * q;
    }

    /** 弹出动画：第 index 个控件 */
    private float pop(int index) {
        return back((screenT - index * 0.045f) / 0.34f);
    }

    /** 绿色圆角按钮，和涂鸦蹦蹦一个样子 */
    private void button(Gfx g, String label, int icon, float cx, float cy, float w, float h, int id, int index) {
        float k = pop(index) * spring[id];
        if (screenT < index * 0.045f) return;
        g.save();
        g.translate(cx, cy);
        g.scale(k, k);
        boolean on = pressed == id;
        Foes.box(s, -w / 2, -h / 2, w / 2, h / 2, 18);
        g.fillGrad(s, -h / 2, h / 2, on ? 0xFF8FCB4A : 0xFFB4EA66, on ? 0xFF4F9A26 : 0xFF5FB331);
        g.stroke(s, 5, 0xFF2F6B17);
        g.line(-w / 2 + 22, -h / 2 + 11, w / 2 - 22, -h / 2 + 11, 4, 0x73FFFFFF);
        if (label != null) {
            float size = h * 0.44f, tw = g.textWidth(label, size, true);
            float x = icon >= 0 ? size * 0.62f : 0;
            if (icon >= 0) Icons.draw(g, icon, -tw / 2 - size * 0.2f, 1, size * 0.46f, INK);
            g.text(label, x, size * 0.36f, size, INK, Gfx.CENTER, true);
        } else {
            Icons.draw(g, icon, 0, 1, h * 0.27f, INK);
        }
        g.restore();
        hot(cx - w / 2 - 8, cy - h / 2 - 8, cx + w / 2 + 8, cy + h / 2 + 8, id);
    }

    /** 开关图标：关掉时变灰并划一道 */
    private void toggle(Gfx g, int icon, float cx, float cy, boolean on, int id, int index) {
        float k = pop(index) * spring[id], r = 38;
        if (screenT < index * 0.045f) return;
        g.save();
        g.translate(cx, cy);
        g.scale(k, k);
        g.circle(0, 0, r, on ? 0xFF2F6B17 : 0xFF9A9A8C);
        g.circle(0, 0, r - 4.5f, on ? 0xFFC9F08A : 0xFFE9E6D3);
        int c = on ? INK : 0xFF9A9A8C;
        if (icon < 0) g.text("帧", 0, 11, 30, c, Gfx.CENTER, true);
        else Icons.draw(g, icon, 0, 0, r * 0.52f, c);
        if (!on) g.line(-r * 0.6f, r * 0.6f, r * 0.6f, -r * 0.6f, 5, RED);
        g.restore();
        hot(cx - r - 6, cy - r - 6, cx + r + 6, cy + r + 6, id);
    }

    private void card(Gfx g, float l, float t, float r, float b) {
        Foes.box(s, l, t, r, b, 20);
        g.fill(s, 0xFFFFFDF2);
        g.stroke(s, 4.5f, INK);
    }

    /** 任务图标：大多是线条图标，坐骑类直接用坐骑的样子 */
    private void missionIcon(Gfx g, int type, float x, float y, float r, int c) {
        Assets a = assets;
        int[] map = {Icons.FLAG, Icons.CLAW, Icons.COMBO, Icons.SLIDE, Icons.STOMP, Icons.BALL, Icons.ROPE, -1, Icons.GAP, Icons.ROOF,
                -2, -3, -4, -5, Icons.STAR, Icons.CLAW};
        int k = map[type];
        g.save();
        g.translate(x, y);
        float z = r / 30f;
        if (k == -1) Scene.bolt(g, s2, 0, 0, r, 0xFFFFC93D, INK, 3);
        else if (k == -2) a.yakHead.at(g, -20 * z, 6 * z, 0, z, z, 0xFFFFFFFF);
        else if (k == -3) a.hareHead.at(g, -12 * z, 6 * z, 0, z, z, 0xFFFFFFFF);
        else if (k == -4) {
            a.wokBack.at(g, 0, 16 * z, 0, z * 0.52f, z * 0.52f, 0xFFFFFFFF);
            a.wokFront.at(g, 0, 16 * z, 0, z * 0.52f, z * 0.52f, 0xFFFFFFFF);
        } else if (k == -5) a.kite.at(g, 0, 0, 0, z * 0.36f, z * 0.36f, 0xFFFFFFFF);
        else Icons.draw(g, k, 0, 0, r * 0.8f, c);
        g.restore();
    }

    private void bar(Gfx g, float l, float t, float w, float h, float f, int color, int edge) {
        Foes.box(s, l, t, l + w, t + h, h / 2);
        g.fill(s, 0xFFFFFDF2);
        if (f > 0.02f) {
            Foes.box(s2, l, t, l + Math.max(h, w * Math.min(1, f)), t + h, h / 2);
            g.fill(s2, color);
            float x1 = l + Math.max(h, w * Math.min(1, f)) - h * 0.5f;
            if (x1 > l + h) g.line(l + h * 0.5f, t + h * 0.3f, x1, t + h * 0.3f, h * 0.16f, 0x80FFFFFF);
        }
        g.stroke(s, 3.4f, edge);
    }

    // ---------------------------------------------------------------- 标题

    private static final String NAME = "雪地顺风车";

    private void title(Gfx g) {
        float cx = width * 0.695f;
        float size = 112, step = size * 1.01f;
        for (int i = 0; i < NAME.length(); i++) {
            float k = pop(i);
            if (screenT < i * 0.045f) continue;
            g.save();
            g.translate(cx + (i - 2) * step, 196 + (float) Math.sin(uiT * 2.2f + i * 1.3f) * 4);
            g.rotate((i % 2 == 0 ? -4 : 4) + (float) Math.sin(uiT * 1.6f + i) * 1.2f);
            g.scale(k, k);
            g.logo(NAME.substring(i, i + 1), 0, size * 0.36f, size, 0xFFD9F3FF, 0xFF3C9DDB, INK, 18, Gfx.CENTER);
            g.restore();
        }
        button(g, "开始", -1, cx, 352, 330, 104, B_START, 3);
        button(g, null, Icons.LIST, cx - 123, 476, 84, 80, B_TASKS, 4);
        toggle(g, Icons.MUSIC, cx - 30, 476, musicOn, B_MUSIC, 5);
        toggle(g, Icons.SOUND, cx + 56, 476, sfxOn, B_SFX, 6);
        toggle(g, Icons.VIBRATE, cx + 142, 476, vibOn, B_VIB, 7);
        if (best > 0) {
            String b = best + " 米";
            float tw = g.textWidth(b, 34, true);
            Icons.draw(g, Icons.FLAG, cx - tw / 2 - 22, 566, 17, RED);
            g.text(b, cx + 10, 578, 34, INK, Gfx.CENTER, true);
        }
    }

    // ---------------------------------------------------------------- 局内

    private void hud(Gfx g) {
        Player p = world.p;
        float l = insetL + 30, r = width - insetR - 30, bh = 66;
        if (hurtFlash > 0) g.rect(0, 0, width, 720, Col.a(RED, hurtFlash * 0.16f));
        g.rect(0, 0, width, bh, Col.mix(0xD9CFE6E4, 0xD98F9BD0, scene.night));
        g.rect(0, bh, width, bh + 3, Col.mix(0xFF7FB0B8, 0xFF39427A, scene.night));

        g.text("" + world.meters(), l, 50, 48, INK, Gfx.LEFT, true);

        // 三颗心
        for (int i = 0; i < Player.HP; i++) {
            float x = l + 186 + i * 46, y = 33, k = 1;
            boolean full = i < p.hp;
            if (i == lostHeart && heartPop < 0.5f && !full) {
                float q = heartPop / 0.5f;
                Scene.heart(g, s2, x, y + 30 * q * q, 17 * (1 + q * 0.7f), Col.a(RED, 1 - q), Col.a(INK, 1 - q), 3.4f);
            }
            if (full && p.hp == 1) k = 1 + 0.12f * (float) Math.sin(uiT * 9);
            Scene.heart(g, s2, x, y, 16 * k, full ? RED : 0xFFE9E6D3, INK, 3.4f);
        }

        // 无敌槽
        float cx = width / 2, bw = 300;
        boolean on = world.boost > 0;
        float f = on ? world.boost / World.BOOST_TIME : world.meter;
        int c = on ? Col.mix(scene.soul, 0xFFFFE27A, 0.5f + 0.5f * (float) Math.sin(uiT * 18)) : 0xFFFFC93D;
        bar(g, cx - bw / 2, 21, bw, 25, f, c, INK);
        Scene.bolt(g, s2, cx - bw / 2 - 2, 33, 24, on ? c : 0xFFFFC93D, INK, 3.4f);
        if (p.mount != Player.NONE) { // 坐骑还能骑多久
            float q = Math.max(0, p.mountT / Player.MOUNT_TIME[p.mount]);
            missionIcon(g, Missions.RIDE + p.mount - 1, cx + bw / 2 + 60, 33, 21, INK);
            bar(g, cx + bw / 2 + 92, 25, 110, 17, q, q < 0.25f ? RED : 0xFF7CC944, INK);
        }

        float px = r - 14;
        Icons.draw(g, Icons.PAUSE, px, 33, 24, INK);
        hot(px - 66, 0, width, 124, B_PAUSE);

        // 连击：唯一会跳出来的字
        if (shownCombo >= 2) {
            float q = Math.min(1, comboPop / 0.16f), k = 1 + 0.5f * (1 - q) * (1 - q);
            float al = world.combo > 0 ? 1 : Math.max(0, 1 - comboPop * 2.5f);
            float size = 56 + Math.min(34, shownCombo * 1.6f);
            if (al > 0) {
                g.save();
                g.translate(r - 86, 158);
                g.rotate(-6);
                g.scale(k, k);
                g.logo("×" + shownCombo, 0, size * 0.36f, size, 0xFFFFF0A0, shownCombo >= 10 ? 0xFFFF7A3C : 0xFFFFB52E, INK, 13, Gfx.CENTER);
                g.restore();
                float left = Math.max(0, Math.min(1, world.comboT / 4.2f));
                g.line(r - 86 - 44 * left, 204, r - 86 + 44 * left, 204, 6, INK);
            }
        }
        // 任务完成：图标牌子从上面掉下来，停一下再收回去
        if (missionT < 2.2f) {
            float in = back(missionT / 0.3f), out = Noise.smooth(1.85f, 2.2f, missionT);
            float y = 122 - 130 * (1 - in) - 150 * out;
            card(g, cx - 74, y - 34, cx + 74, y + 34);
            missionIcon(g, world.missions.type(missionSlot), cx - 32, y, 23, INK);
            tick(g, cx + 32, y, 19);
        }
        if (runs <= 2 && !world.over && screen == PLAY) hint(g);
    }

    private void tick(Gfx g, float x, float y, float r) {
        s2.reset();
        s2.move(x - r * 0.8f, y).line(x - r * 0.15f, y + r * 0.62f).line(x + r * 0.85f, y - r * 0.6f);
        g.stroke(s2, r * 0.62f, 0xFF2F6B17);
        g.stroke(s2, r * 0.3f, 0xFF9BE05A);
    }

    /** 前两局用手势图示教：该跳时画一根往上划的手指，该铲时往下，该打时点一下 */
    private void hint(Gfx g) {
        Player p = world.p;
        if (p.mount == Player.YAK || p.mount == Player.WOK || world.boost > 0) return;
        int want = 0;
        double near = Math.max(330, p.speed * 1.05);
        for (Entity e : world.ents) {
            double dx = e.x - p.x;
            if (e.dead || dx < 40 || dx > near || e.passed) continue;
            near = dx;
            want = e.type == Entity.ROCK || e.type == Entity.STUMP || e.type == Entity.CABIN || e.type == Entity.PENCIL && e.home < 40 ? 1
                    : e.type == Entity.SHEET || e.type == Entity.PENCIL ? 2 : e.foe() && e.type != Entity.BALL ? 3 : want;
        }
        for (double x = p.x + 20; x < p.x + near; x += 20) {
            if (world.ter.gap(x)) {
                want = 1;
                break;
            }
        }
        if (want == 0 || !p.grounded) return;
        float x = width * 0.5f, y = 590, q = (uiT * 1.5f) % 1, e = Noise.smooth(0.1f, 0.7f, q);
        float al = Noise.smooth(0, 0.12f, q) * (1 - Noise.smooth(0.82f, 1, q));
        if (want == 3) {
            float k = 1 - 0.22f * (float) Math.sin(Math.min(1, q * 2) * Math.PI);
            g.stroke(ring(x, y, 34 + 46 * e), 6, Col.a(INK, 0.6f * (1 - e)));
            dot(g, x, y, 34 * k, 1);
        } else {
            float dir = want == 1 ? -1 : 1, yy = y - dir * 60 + dir * 110 * e;
            g.line(x, y - dir * 60, x, yy, 26, Col.a(INK, 0.22f * al));
            s2.reset();
            s2.move(x - 28, y + dir * 98).line(x, y + dir * 126).line(x + 28, y + dir * 98);
            g.stroke(s2, 11, Col.a(INK, al));
            dot(g, x, yy, 32, al);
        }
    }

    private void dot(Gfx g, float x, float y, float r, float al) {
        g.circle(x, y, r, Col.a(INK, al));
        g.circle(x, y, r - 5, Col.a(0xFFB4EA66, al));
    }

    private Shape ring(float x, float y, float r) {
        float k = r * 0.5523f;
        s2.reset();
        s2.move(x - r, y).cubic(x - r, y - k, x - k, y - r, x, y - r).cubic(x + k, y - r, x + r, y - k, x + r, y)
                .cubic(x + r, y + k, x + k, y + r, x, y + r).cubic(x - k, y + r, x - r, y + k, x - r, y).close();
        return s2;
    }

    // ---------------------------------------------------------------- 菜单

    private void toggles(Gfx g, float cx, float cy, int index) {
        toggle(g, Icons.MUSIC, cx - 150, cy, musicOn, B_MUSIC, index);
        toggle(g, Icons.SOUND, cx - 50, cy, sfxOn, B_SFX, index + 1);
        toggle(g, Icons.VIBRATE, cx + 50, cy, vibOn, B_VIB, index + 2);
        toggle(g, -1, cx + 150, cy, showFps, B_FPS, index + 3);
    }

    private void pauseMenu(Gfx g) {
        btnCount = 0;
        g.rect(0, 0, width, 720, Col.a(0xFFF7F4E1, 0.78f * Math.min(1, screenT / 0.2f)));
        float cx = width / 2;
        g.text("暂停", cx, 172, 74, INK, Gfx.CENTER, true);
        button(g, "继续", Icons.PLAY, cx, 290, 330, 100, B_RESUME, 0);
        button(g, null, Icons.AGAIN, cx - 113, 414, 104, 92, B_RESTART, 1);
        button(g, null, Icons.LIST, cx, 414, 104, 92, B_TASKS, 2);
        button(g, null, Icons.HOME, cx + 113, 414, 104, 92, B_HOME, 3);
        toggles(g, cx, 548, 4);
    }

    private void overMenu(Gfx g) {
        Scene.gridSheet(g, width, 0xFFF7F4E1, 0xFFCFE3E1, 0, 0);
        float lx = width * 0.33f, rx = width * 0.71f;
        float q = 1 - (float) Math.pow(1 - Math.min(1, Math.max(0, screenT - 0.1f) / 0.8f), 3);
        String m = "" + Math.round(overMeters * q);
        g.text(m, lx, 300, 170, INK, Gfx.CENTER, true);
        g.text("米", lx + g.textWidth(m, 170, true) / 2 + 12, 300, 48, SOFT, Gfx.LEFT, true);
        if (newBest) {
            float k = back((screenT - 0.9f) / 0.4f);
            if (screenT > 0.9f) {
                g.save();
                g.translate(lx, 118);
                g.rotate(-4 + 1.4f * (float) Math.sin(uiT * 5));
                g.scale(k, k);
                g.text("新纪录！", 0, 0, 54, RED, Gfx.CENTER, true);
                g.restore();
            }
        } else {
            String b = best + "";
            float tw = g.textWidth(b, 38, true);
            Icons.draw(g, Icons.FLAG, lx - tw / 2 - 14, 118, 19, RED);
            g.text(b, lx + 16, 132, 38, SOFT, Gfx.CENTER, true);
        }
        stat(g, lx - 130, 384, Icons.CLAW, "" + overKills);
        stat(g, lx + 34, 384, Icons.COMBO, "" + overCombo);
        stat(g, lx + 198, 384, Icons.STAR, "" + overScore);

        for (int i = 0; i < 3; i++) {
            float y = 168 + i * 104, k = pop(i + 2);
            if (screenT < (i + 2) * 0.045f) continue;
            g.save();
            g.translate(rx, y);
            g.scale(k, k);
            card(g, -225, -42, 225, 42);
            missionIcon(g, overType[i], -176, 0, 27, INK);
            if (overDone[i]) {
                bar(g, -122, -12, 250, 25, 1, 0xFF7CC944, INK);
                tick(g, 178, 0, 22);
            } else {
                bar(g, -126, -12, 212, 25, overProg[i] / (float) overGoal[i], 0xFFFFC93D, INK);
                g.text(overProg[i] + "/" + overGoal[i], 156, 9, 24, SOFT, Gfx.CENTER, true);
            }
            g.restore();
        }
        button(g, "再来", Icons.AGAIN, width / 2 + 62, 584, 340, 108, B_RESTART, 5);
        button(g, null, Icons.HOME, width / 2 - 194, 584, 124, 108, B_HOME, 6);
    }

    private void stat(Gfx g, float x, float y, int icon, String v) {
        Icons.draw(g, icon, x - 26, y, 20, icon == Icons.STAR ? 0xFFF5B82E : INK);
        g.text(v, x + 6, y + 14, 40, INK, Gfx.LEFT, true);
    }

    private void tasks(Gfx g) {
        Scene.gridSheet(g, width, 0xFFF7F4E1, 0xFFCFE3E1, 0, 0);
        float cx = width / 2;
        button(g, null, Icons.BACK, insetL + 88, 74, 96, 84, B_BACK, 0);
        int lv = world.missions.level();
        g.text("等级 " + (lv + 1), cx, 92, 52, INK, Gfx.CENTER, true);
        float half = g.textWidth("等级 " + (lv + 1), 52, true) / 2;
        Icons.draw(g, Icons.STAR, cx - half - 40, 74, 26, 0xFFF5B82E);
        g.text("得分 ×" + world.missions.multiplier(), cx + half + 24, 90, 28, SOFT, Gfx.LEFT, true);
        for (int i = 0; i < 3; i++) {
            float y = 196 + i * 116, k = pop(i + 1);
            if (screenT < (i + 1) * 0.045f) continue;
            boolean done = world.missions.done[i];
            g.save();
            g.translate(cx, y);
            g.scale(k, k);
            card(g, -400, -48, 400, 48);
            missionIcon(g, world.missions.type(i), -342, 0, 30, INK);
            g.text(world.missions.text(i), -284, 13, 36, INK, Gfx.LEFT, true);
            int now = world.missions.progress[i], goal = world.missions.target(i);
            if (done) tick(g, 340, 0, 26);
            else {
                bar(g, 84, -13, 200, 26, now / (float) goal, 0xFFFFC93D, INK);
                g.text(now + "/" + goal, 340, 9, 25, SOFT, Gfx.CENTER, true);
            }
            g.restore();
        }
        // 魂火颜色：等级解锁
        float step = 92, x0 = cx - step * (SOUL.length - 1) / 2;
        for (int i = 0; i < SOUL.length; i++) {
            float x = x0 + i * step, y = 598, k = pop(i / 2 + 3) * spring[B_SOUL + i];
            boolean open = SOUL_LEVEL[i] <= lv;
            g.save();
            g.translate(x, y);
            g.scale(k, k);
            if (i == soul) g.circle(0, 0, 41, INK);
            if (i == soul) g.circle(0, 0, 36, 0xFFFFFDF2);
            g.circle(0, 0, 30, INK);
            g.circle(0, 0, 26, open ? SOUL[i] : 0xFFD8D5C2);
            if (open) g.circle(-8, -9, 6, 0x80FFFFFF);
            else {
                Icons.draw(g, Icons.LOCK, 0, -1, 15, 0xFF8E8B7A);
                g.text("" + (SOUL_LEVEL[i] + 1), 0, 62, 24, SOFT, Gfx.CENTER, true);
            }
            g.restore();
            hot(x - 44, y - 44, x + 44, y + 44, B_SOUL + i);
        }
    }
}
