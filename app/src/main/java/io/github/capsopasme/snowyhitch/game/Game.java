package io.github.capsopasme.snowyhitch.game;

/** 界面状态机、输入、HUD 与菜单。声音和震动通过 Platform 交给宿主。 */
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
            B_SFX = 6, B_VIB = 7, B_SCARF = 8;

    private static final int[] SCARF = {0xFFE3433B, 0xFF21B5A6, 0xFFFFB92E, 0xFF8F62E0, 0xFF3C8DF0, 0xFFF4F6FF,
            0xFF2B2F45, 0xFFFF6FA5};
    private static final int[] SCARF_LEVEL = {0, 1, 2, 3, 4, 5, 7, 9};

    private static final int PANEL = 0xD91B2547, PANEL_LINE = 0x55FFFFFF, WHITE = 0xFFFFFFFF, SOFT = 0xFFC7D2F2,
            GOLD = 0xFFFFD257;

    public final World world;
    private final Store store;
    private final Platform host;
    private final Scene scene;

    public int screen = TITLE;
    public float width = 1600;
    private float insetL, insetR;
    private float uiT, screenT;
    private long seed;
    private boolean newBest;
    private int best, bestScore, totalBells;
    public boolean musicOn, sfxOn, vibOn;
    private int scarf;

    private final float[][] btn = new float[12][5]; // l,t,r,b,id
    private int btnCount;
    private final Shape s = new Shape(64);

    public Game(Store store, Platform host, long seed) {
        this.store = store;
        this.host = host;
        this.seed = seed;
        world = new World(store, this);
        scene = new Scene(world);
        best = store.get("best", 0);
        bestScore = store.get("best_score", 0);
        totalBells = store.get("bells", 0);
        musicOn = store.get("music", 1) == 1;
        sfxOn = store.get("sfx", 1) == 1;
        vibOn = store.get("vib", 1) == 1;
        scarf = store.get("scarf", 0) % SCARF.length;
        scene.scarfColor = SCARF[scarf];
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
        return screen == PAUSE && screenT > 0.5f || screen == OVER && screenT > 8f;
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
            if (screenT > 0.25f) {
                startRun();
            }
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
            case B_SCARF: {
                int lv = world.missions.level();
                int n = scarf;
                do {
                    n = (n + 1) % SCARF.length;
                } while (SCARF_LEVEL[n] > lv);
                scarf = n;
                scene.scarfColor = SCARF[n];
                store.put("scarf", n);
                break;
            }
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 更新

    public void update(float dt) {
        if (dt > 0.05f) dt = 0.05f;
        uiT += dt;
        screenT += dt;
        if (screen == PAUSE) return;
        // 按帧长均分成不超过 9.5ms 的小步：120Hz 正好一帧一步，60Hz 一帧两步
        if (dt > 0) {
            int n = (int) Math.ceil(dt / 0.0095f);
            for (int i = 0; i < n; i++) world.step(dt / n);
        }
        scene.update(dt, width, screen == TITLE);
        if (screen == PLAY) {
            Player p = world.p;
            float ski = !world.over && p.grounded && p.mount != Player.KITE ? (float) Math.min(1, p.speed / 1400) : 0;
            double gap = p.x - world.ax;
            float rumble = world.over ? Math.max(0, 1 - world.overT * 0.6f)
                    : (float) Math.max(0.06, Math.min(1, (1200 - gap) / 900));
            host.loops(ski, rumble);
            if (world.over && world.overT > 1.5f) {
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
        switch (e) {
            case World.E_JUMP:
                host.sfx(S_JUMP, 0.55f, 1);
                break;
            case World.E_AIRJUMP:
                host.sfx(S_AIRJUMP, 0.6f, arg == 0 ? 1.25f : 1.05f);
                host.haptic(0);
                break;
            case World.E_LAND:
                host.sfx(S_LAND, Math.min(1, 0.25f + arg / 1400f), 1);
                break;
            case World.E_PERFECT:
                host.sfx(S_PERFECT, 0.6f, 1);
                host.haptic(0);
                break;
            case World.E_FLIP:
                host.sfx(S_FLIP, 0.8f, 1 + 0.12f * Math.min(4, arg - 1));
                host.haptic(1);
                break;
            case World.E_BELL:
                // 连续吃铃铛时音调沿五声音阶上行
                int[] penta = {0, 2, 4, 7, 9, 12, 14, 16};
                host.sfx(S_BELL, 0.5f, (float) Math.pow(2, penta[Math.min(arg - 1, penta.length - 1)] / 12.0));
                break;
            case World.E_CRASH:
                host.sfx(S_CRASH, 1, 1);
                host.haptic(2);
                break;
            case World.E_SMASH:
                host.sfx(S_SMASH, 0.8f, arg == Entity.SNOWMAN ? 1.4f : arg == Entity.CABIN ? 0.75f : 1);
                host.haptic(arg == Entity.CABIN ? 2 : 1);
                break;
            case World.E_MOUNT:
                host.sfx(S_MOUNT, 0.9f, 1);
                host.haptic(1);
                break;
            case World.E_DISMOUNT:
                host.sfx(S_DISMOUNT, 0.8f, 1);
                host.haptic(1);
                break;
            case World.E_BOOST:
                host.sfx(S_BOOST, 1, 1);
                host.haptic(2);
                break;
            case World.E_STOMP:
                host.sfx(S_STOMP, 1, 1);
                host.haptic(2);
                break;
            case World.E_OVER:
                host.sfx(S_OVER, 1, 1);
                host.haptic(2);
                host.music(0);
                break;
            case World.E_SHIELD:
                host.sfx(S_SHIELD, 0.9f, 1);
                host.haptic(2);
                break;
            case World.E_POWER:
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

    public void render(Gfx g) {
        scene.draw(g);
        btnCount = 0;
        if (screen == TITLE) title(g);
        else if (screen == PLAY) hud(g);
        else if (screen == PAUSE) {
            hud(g);
            btnCount = 0;
            pauseMenu(g);
        } else overMenu(g);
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

    private void shadowText(Gfx g, String str, float x, float y, float size, int color, int align) {
        g.text(str, x + size * 0.04f, y + size * 0.07f, size, Col.a(0xFF16203F, 0.45f * (color >>> 24) / 255f), align, true);
        g.text(str, x, y, size, color, align, true);
    }

    private void panel(Gfx g, float l, float t, float r, float b) {
        g.roundRect(l - 2, t - 2, r + 2, b + 2, 30, PANEL_LINE);
        g.roundRect(l, t, r, b, 28, PANEL);
    }

    private void bigButton(Gfx g, String label, float cx, float cy, float w, boolean primary, int id) {
        float h = 74;
        g.roundRect(cx - w / 2, cy - h / 2 + 5, cx + w / 2, cy + h / 2 + 5, h / 2, 0x55000820);
        g.roundRect(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2, h / 2, primary ? 0xFFFFC53D : 0xFF45568F);
        g.text(label, cx, cy + 11, 32, primary ? 0xFF4A2E05 : WHITE, Gfx.CENTER, true);
        button(cx - w / 2 - 8, cy - h / 2 - 8, cx + w / 2 + 8, cy + h / 2 + 12, id);
    }

    private void toggles(Gfx g, float cx, float cy) {
        toggle(g, cx - 92, cy, 0, musicOn, B_MUSIC);
        toggle(g, cx, cy, 1, sfxOn, B_SFX);
        toggle(g, cx + 92, cy, 2, vibOn, B_VIB);
    }

    private void toggle(Gfx g, float x, float y, int icon, boolean on, int id) {
        g.circle(x, y, 34, on ? 0xE64C63A8 : 0x99202B50);
        int c = on ? WHITE : 0xFF8390B8;
        if (icon == 0) {
            g.circle(x - 8, y + 10, 7, c);
            g.circle(x + 12, y + 6, 7, c);
            g.line(x - 2, y + 9, x - 2, y - 13, 4, c);
            g.line(x + 18, y + 5, x + 18, y - 17, 4, c);
            g.line(x - 2, y - 13, x + 18, y - 17, 6, c);
        } else if (icon == 1) {
            s.reset();
            s.move(x - 15, y - 6).line(x - 6, y - 6).line(x + 4, y - 15).line(x + 4, y + 15).line(x - 6, y + 6)
                    .line(x - 15, y + 6).close();
            g.fill(s, c);
            s.reset();
            s.move(x + 11, y - 10).quad(x + 20, y, x + 11, y + 10);
            g.stroke(s, 4, c);
        } else {
            g.roundRect(x - 8, y - 16, x + 8, y + 16, 4, c);
            g.line(x - 16, y - 8, x - 16, y + 8, 3.5f, c);
            g.line(x + 16, y - 8, x + 16, y + 8, 3.5f, c);
        }
        if (!on) g.line(x - 18, y + 18, x + 18, y - 18, 4, 0xFFFF7A70);
        button(x - 42, y - 42, x + 42, y + 42, id);
    }

    private void missionList(Gfx g, float l, float t, float w) {
        for (int i = 0; i < 3; i++) {
            float y = t + i * 62;
            boolean done = world.missions.done[i];
            g.text(world.missions.text(i), l, y, 25, done ? 0xFF9DFFB0 : WHITE, Gfx.LEFT, false);
            float prog = world.missions.progress[i] / (float) world.missions.target(i);
            bar(g, l, y + 14, w, 8, done ? 1 : prog, done ? 0xFF6FE38C : GOLD);
        }
    }

    private void bar(Gfx g, float l, float t, float w, float h, float f, int color) {
        g.roundRect(l, t, l + w, t + h, h / 2, 0x44FFFFFF);
        if (f > 0.001f) g.roundRect(l, t, l + Math.max(h, w * Math.min(1, f)), t + h, h / 2, color);
    }

    private void bellIcon(Gfx g, float x, float y, float k) {
        s.reset();
        s.move(x - 11 * k, y + 7 * k).cubic(x - 7 * k, y + 2 * k, x - 10 * k, y - 12 * k, x, y - 12 * k)
                .cubic(x + 10 * k, y - 12 * k, x + 7 * k, y + 2 * k, x + 11 * k, y + 7 * k).close();
        g.fill(s, GOLD);
        g.circle(x, y + 10 * k, 3.4f * k, 0xFFE09A1D);
    }

    private void title(Gfx g) {
        float in = Math.min(1, screenT / 0.5f);
        in = 1 - (1 - in) * (1 - in);
        float cx = insetL + (width - insetL - insetR) * 0.34f;
        g.save();
        g.translate(0, (1 - in) * -40);
        float ty = 172;
        g.text("雪地顺风车", cx + 4, ty + 7, 104, 0x66101C45, Gfx.CENTER, true);
        g.text("雪地顺风车", cx, ty, 104, WHITE, Gfx.CENTER, true);
        g.text("S N O W Y   H I T C H", cx, ty + 46, 24, Col.a(WHITE, 0.85f), Gfx.CENTER, true);
        float pulse = 0.65f + 0.35f * (float) Math.sin(uiT * 3.4f);
        g.roundRect(cx - 140, 612, cx + 140, 674, 31, Col.a(0xFF1B2547, 0.55f + 0.25f * pulse));
        g.text("点一下出发", cx, 655, 34, Col.a(WHITE, 0.6f + 0.4f * pulse), Gfx.CENTER, true);
        g.restore();

        float r = width - insetR - 36, l = r - 460;
        panel(g, l, 30 - (1 - in) * 40, r, 342 - (1 - in) * 40);
        float top = 30 - (1 - in) * 40;
        g.text("任务", l + 32, top + 52, 32, GOLD, Gfx.LEFT, true);
        g.text("等级 " + (world.missions.level() + 1) + "   得分 ×" + world.missions.multiplier(), r - 32, top + 50,
                24, SOFT, Gfx.RIGHT, false);
        missionList(g, l + 32, top + 108, r - l - 64);

        if (best > 0) {
            shadowText(g, "最远 " + best + " 米", insetL + 40, 686, 28, WHITE, Gfx.LEFT);
            bellIcon(g, insetL + 270, 676, 1.1f);
            shadowText(g, "" + totalBells, insetL + 292, 686, 28, WHITE, Gfx.LEFT);
        }
        toggles(g, r - 130, 660);
        // 围巾颜色
        float sx = r - 328, sy = 660;
        g.circle(sx, sy, 34, 0xE64C63A8);
        s.reset();
        s.move(sx - 17, sy - 6).quad(sx, sy - 14, sx + 14, sy - 8).line(sx + 12, sy + 3).quad(sx, sy - 2, sx - 4, sy)
                .line(sx - 6, sy + 18).line(sx - 16, sy + 15).line(sx - 13, sy + 1).close();
        g.fill(s, SCARF[scarf]);
        button(sx - 42, sy - 42, sx + 42, sy + 42, B_SCARF);
    }

    private void hud(Gfx g) {
        Player p = world.p;
        float l = insetL + 36, r = width - insetR - 36;
        String m = world.meters() + "";
        shadowText(g, m, l, 76, 62, WHITE, Gfx.LEFT);
        shadowText(g, "米", l + g.textWidth(m, 62, true) + 8, 76, 28, WHITE, Gfx.LEFT);
        bellIcon(g, l + 14, 108, 1.15f);
        shadowText(g, "" + world.bells, l + 36, 119, 30, WHITE, Gfx.LEFT);
        if (world.missions.multiplier() > 1) {
            shadowText(g, "×" + world.missions.multiplier(), l + 130, 119, 30, GOLD, Gfx.LEFT);
        }

        // 顺风槽
        float cx = width / 2, bw = 320;
        boolean boosting = world.boost > 0;
        float f = boosting ? world.boost / 5f : world.meter;
        g.roundRect(cx - bw / 2 - 5, 31, cx + bw / 2 + 5, 57, 13, 0x66101C45);
        if (f > 0.005f) {
            int col = boosting ? Col.mix(0xFFFF9140, 0xFFFFF0A0, 0.5f + 0.5f * (float) Math.sin(uiT * 18))
                    : Col.mix(0xFF6FD8FF, 0xFFFFD257, f);
            g.roundRect(cx - bw / 2, 36, cx - bw / 2 + Math.max(16, bw * f), 52, 8, col);
        }
        shadowText(g, boosting ? "顺风冲刺" : "顺风", cx - bw / 2 - 18, 53, 24, boosting ? GOLD : WHITE, Gfx.RIGHT);

        // 坐骑与道具状态
        float sx = cx - 60;
        if (p.mount != Player.NONE) {
            float frac = Math.max(0, p.mountT / Player.MOUNT_TIME[p.mount]);
            shadowText(g, Player.MOUNT_NAMES[p.mount], cx, 92, 26, WHITE, Gfx.CENTER);
            bar(g, cx - 70, 102, 140, 8, frac, frac < 0.25f ? 0xFFFF8A70 : 0xFF9DFFB0);
            float shown = Player.MOUNT_TIME[p.mount] - p.mountT;
            if (shown < 3.5f) {
                float a = Math.min(1, (3.5f - shown) / 0.6f);
                shadowText(g, Player.MOUNT_HINTS[p.mount], cx, 138, 24, Col.a(GOLD, a), Gfx.CENTER);
            }
            sx = cx - 120;
        }
        if (world.magnet > 0) {
            g.circle(sx, 88, 19, 0xE6FF8E8E);
            g.text("磁", sx, 97, 24, WHITE, Gfx.CENTER, true);
            bar(g, sx - 18, 112, 36, 6, world.magnet / 10f, WHITE);
            sx -= 48;
        }
        if (world.shield) {
            g.circle(sx, 88, 19, 0xE64DB8E0);
            g.text("护", sx, 97, 24, WHITE, Gfx.CENTER, true);
        }

        // 暂停键
        float px = r - 28;
        g.circle(px, 58, 30, 0x66101C45);
        g.roundRect(px - 11, 45, px - 4, 71, 3, WHITE);
        g.roundRect(px + 4, 45, px + 11, 71, 3, WHITE);
        button(px - 60, 0, px + 60, 120, B_PAUSE);

        // 雪崩逼近提示
        double gap = p.x - world.ax;
        if (world.running && !world.over && gap < 900) {
            float danger = (float) Math.max(0, Math.min(1, (900 - gap) / 600));
            float blink = 0.6f + 0.4f * (float) Math.sin(uiT * (6 + danger * 10));
            g.glow(0, 360, 260 + danger * 120, Col.a(0xFFFF5A4A, danger * blink * 0.55f));
            if (gap < 420) {
                g.roundRect(insetL + 30, 334, insetL + 164, 388, 27, Col.a(0xFFE3433B, 0.7f + 0.3f * blink));
                g.text("快跑！", insetL + 97, 373, 32, WHITE, Gfx.CENTER, true);
            }
        }

        // 开局提示
        int runs = store.get("runs", 0);
        if (world.time < 7 && runs <= 3 && !world.over) {
            float a = (float) Math.min(1, Math.min(world.time, 7 - world.time));
            g.roundRect(width / 2 - 350, 628, width / 2 + 350, 684, 28, Col.a(0xFF1B2547, 0.6f * a));
            g.text("轻点 跳跃        空中按住 翻跟头        落地前松手", width / 2, 666, 28, Col.a(WHITE, a), Gfx.CENTER, true);
        }

        // 飘字：最新的在最上面
        for (Fx.Label lb : world.fx.labels) {
            if (lb.t > lb.dur) continue;
            int rank = 0;
            for (Fx.Label o : world.fx.labels) {
                if (o != lb && o.t <= o.dur && (o.t < lb.t || o.t == lb.t && o.hashCode() < lb.hashCode())) rank++;
            }
            float a = Math.min(1, (lb.dur - lb.t) / 0.3f);
            float pop = lb.t < 0.16f ? 1.35f - lb.t / 0.16f * 0.35f : 1;
            shadowText(g, lb.text, width * 0.5f, 172 + rank * 48, lb.size * pop, Col.a(lb.color, a), Gfx.CENTER);
        }

        if (world.over) {
            float a = Math.min(1, Math.max(0, world.overT - 0.15f) * 1.4f);
            g.rect(0, 0, width, 720, Col.a(world.fellInCrevasse ? 0xFF0E1C40 : 0xFFEAF2FF, a * 0.9f));
        }
    }

    private void pauseMenu(Gfx g) {
        g.rect(0, 0, width, 720, 0x88101830);
        float cx = width / 2;
        panel(g, cx - 450, 90, cx + 450, 630);
        g.text("暂停", cx - 220, 168, 46, WHITE, Gfx.CENTER, true);
        bigButton(g, "继续", cx - 220, 270, 280, true, B_RESUME);
        bigButton(g, "重新开始", cx - 220, 366, 280, false, B_RESTART);
        bigButton(g, "回到山顶", cx - 220, 462, 280, false, B_HOME);
        toggles(g, cx - 220, 562);
        g.text("任务", cx + 20, 168, 32, GOLD, Gfx.LEFT, true);
        missionList(g, cx + 20, 250, 390);
    }

    private void overMenu(Gfx g) {
        float in = Math.min(1, screenT / 0.4f);
        in = 1 - (1 - in) * (1 - in);
        g.rect(0, 0, width, 720, Col.a(world.fellInCrevasse ? 0xFF0E1C40 : 0xFFEAF2FF, 0.9f * (1 - in)));
        g.rect(0, 0, width, 720, Col.a(0xFF101830, 0.5f * in));
        float cx = width / 2;
        g.save();
        g.translate(0, (1 - in) * 60);
        panel(g, cx - 480, 76, cx + 480, 644);
        g.text(world.fellInCrevasse ? "掉进冰裂缝啦" : "被雪崩追上啦", cx - 240, 150, 36, SOFT, Gfx.CENTER, true);
        String m = overMeters + "";
        float mw = g.textWidth(m, 120, true);
        g.text(m, cx - 260, 284, 120, WHITE, Gfx.CENTER, true);
        g.text("米", cx - 260 + mw / 2 + 12, 284, 36, WHITE, Gfx.LEFT, true);
        if (newBest) g.text("新纪录！", cx - 240, 342, 40, GOLD, Gfx.CENTER, true);
        else g.text("最远 " + best + " 米", cx - 240, 342, 28, SOFT, Gfx.CENTER, false);
        g.text("得分 " + overScore + "（×" + overMult + "）", cx - 240, 398, 30, WHITE, Gfx.CENTER, false);
        bellIcon(g, cx - 290, 438, 1.2f);
        g.text("+" + world.bells, cx - 264, 449, 30, GOLD, Gfx.LEFT, true);

        g.text("任务", cx + 30, 150, 32, GOLD, Gfx.LEFT, true);
        for (int i = 0; i < 3; i++) {
            float y = 222 + i * 70;
            float tx = cx + 30;
            if (overDone[i]) {
                g.line(tx + 2, y - 9, tx + 9, y - 2, 4.5f, 0xFF9DFFB0);
                g.line(tx + 9, y - 2, tx + 22, y - 18, 4.5f, 0xFF9DFFB0);
                tx += 32;
            }
            g.text(overText[i], tx, y, 26, overDone[i] ? 0xFF9DFFB0 : WHITE, Gfx.LEFT, false);
            bar(g, cx + 30, y + 15, 400, 9, overDone[i] ? 1 : overProg[i], overDone[i] ? 0xFF6FE38C : GOLD);
        }
        if (screenT > 0.6f) {
            bigButton(g, "再来一次", cx + 150, 556, 340, true, B_RESTART);
            bigButton(g, "回到山顶", cx - 240, 556, 260, false, B_HOME);
        }
        g.restore();
    }
}
