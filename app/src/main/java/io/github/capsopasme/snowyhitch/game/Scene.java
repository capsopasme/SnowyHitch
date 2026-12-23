package io.github.capsopasme.snowyhitch.game;

/**
 * 世界画面：方格纸、粗墨线、平涂亮色。背景只有几笔铅笔淡彩（太阳、云、两层小山），
 * 把视线留给前景的雪地、敌人和主角。设计高度固定 720。
 */
final class Scene {
    static final float H = 720;

    private static final int PAPER = 0, GRID = 1, FAR = 2, NEAR = 3, LINE = 4, SUN = 5, CLOUD = 6, TINT = 7, SNOW = 8, NC = 9;

    // 一天四张纸：米黄、浅蓝、暖橙、夜蓝
    private static final int[][] PAL = {
            {0xFFF7F4E1, 0xFFCFE3E1, 0xFFE3EEE2, 0xFFCDE4D6, 0xFF9DB8AE, 0xFFFFD257, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFDDF0FA},
            {0xFFE6F4FB, 0xFFC0DDEC, 0xFFD0E8F4, 0xFFB4DAEC, 0xFF86B3CC, 0xFFFFD257, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFD6ECF9},
            {0xFFFFEBCF, 0xFFF3D3B0, 0xFFFFD9B0, 0xFFF9C39A, 0xFFCF9B78, 0xFFFF9A4F, 0xFFFFF6E8, 0xFFFFF4E6, 0xFFE9E6F2},
            {0xFF46508A, 0xFF56619C, 0xFF525D98, 0xFF606CA8, 0xFF8791C6, 0xFFFFF3C4, 0xFF6974AE, 0xFFC9D2F4, 0xFFBFCDF0},
    };
    private static final float PHASE_METERS = 600, BLEND_METERS = 120;
    static final float HERO = 1.2f, SEATED = 1.02f;

    private final World w;
    private final Assets a;
    final Camera cam = new Camera();
    final HeroRig rig = new HeroRig();
    final Aura aura = new Aura();
    private final float[] vents = new float[500];

    final int[] col = new int[NC];
    float night;

    private float viewW = 1600, t, scroll, lastShake;
    private double lastPx;
    double camX, camY;
    float zoom = 1.2f;

    private final Shape s = new Shape(4096), s2 = new Shape(4096);
    private boolean title;
    int soul = 0xFF8E4BFF;
    private float lastBreath, power = 1, fade = 1, stateT;
    private int state = -1;
    private static final int STRIP = 960;
    private final float[] xy = new float[STRIP * 2];
    private final int[] sc = new int[STRIP];
    // 地表折线
    private static final int OUT = 460;
    private final double[] ox = new double[OUT], oy = new double[OUT];
    private static final int INKC = Foes.INK;

    // 漫画爆炸框
    private static final int BLOTS = 18;
    private final double[] bx = new double[BLOTS], by = new double[BLOTS];
    private final float[] bsize = new float[BLOTS], brot = new float[BLOTS], bage = new float[BLOTS];
    private final int[] bcol = new int[BLOTS], bkind = new int[BLOTS];
    private int nextBlot;

    // 冲刺、下劈时身后的光带
    private static final int TRAIL = 26;
    private final double[] tx = new double[TRAIL], ty = new double[TRAIL];
    private int trailN;
    private float trailAcc;
    // 掉下去之后化烟穿到对岸的那一道
    private double warpX0, warpY0, warpX1, warpY1;
    private float warpT = 9;

    Scene(World w, Assets a) {
        this.w = w;
        this.a = a;
        rig.bind(a);
        palette(0);
    }

    void reset(float width) {
        viewW = width;
        palette(0);
        rig.reset();
        aura.reset();
        cam.reset(w, width);
        lastPx = w.p.x;
        trailN = 0;
        lastShake = 0;
        state = -1;
        fade = power = 1;
        warpT = 9;
        java.util.Arrays.fill(bage, 99);
        sync();
    }

    private void sync() {
        zoom = cam.viewZoom();
        camX = cam.viewX(w);
        camY = cam.viewY(w);
    }

    private void palette(float meters) {
        float f = meters / PHASE_METERS;
        int i = (int) f;
        float within = (f - i) * PHASE_METERS;
        float k = within > PHASE_METERS - BLEND_METERS ? (within - (PHASE_METERS - BLEND_METERS)) / BLEND_METERS : 0;
        int[] p = PAL[i % 4], q = PAL[(i + 1) % 4];
        for (int c = 0; c < NC; c++) col[c] = Col.mix(p[c], q[c], k);
        float n0 = i % 4 == 3 ? 1 : 0, n1 = (i + 1) % 4 == 3 ? 1 : 0;
        night = n0 + (n1 - n0) * k;
    }

    int paper() {
        return col[PAPER];
    }

    int grid() {
        return col[GRID];
    }

    // ================================================================ 更新

    void update(float dt, float real, float width, boolean title) {
        this.title = title;
        viewW = width;
        t += dt;
        Player p = w.p;
        palette(w.running ? w.meters() : 0);
        if (w.shake > lastShake) cam.shake((w.shake - lastShake) * 0.85f);
        lastShake = w.shake;
        hero(dt);
        cam.update(dt, real, w, width, title);
        sync();
        double moved = p.x - lastPx;
        lastPx = p.x;
        if (moved > 0 && moved < 200) scroll += (float) moved;
        for (int i = 0; i < BLOTS; i++) bage[i] += dt;
        warpT += dt;
        trail(dt);
    }

    private void hero(float dt) {
        if (dt <= 0) return;
        Player p = w.p;
        HeroRig.Cue c = rig.cue;
        int next;
        if (w.over) next = w.fell ? HeroRig.AIR : HeroRig.HURT;
        else if (!w.running) next = HeroRig.IDLE;
        else if (p.mount == Player.KITE) next = HeroRig.HANG;
        else if (p.mount != Player.NONE) next = HeroRig.RIDE;
        else if (p.line != null) next = HeroRig.GRIND;
        else if (p.grounded) next = p.hurtT < 0.5f ? HeroRig.HURT : p.slideT > 0 ? HeroRig.SLIDE : HeroRig.RUN;
        else if (p.hurtT < 0.35f) next = HeroRig.HURT;
        else next = p.diving ? HeroRig.DIVE : p.flipT < 0.42f ? HeroRig.FLIP : HeroRig.AIR;
        stateT = next == state ? stateT + dt : 0;
        state = next;
        float k = p.mount == Player.NONE ? HERO : SEATED;
        c.state = next;
        c.stateT = next == HeroRig.FLIP ? p.flipT : next == HeroRig.HURT ? (w.over ? Math.min(0.2f, w.overT) : p.hurtT) : stateT;
        c.speed = w.running && !w.over ? (float) p.speed : 0;
        c.vx = w.running && !w.over ? (float) p.vx : 0;
        c.vy = w.running && !p.grounded && p.line == null ? (float) p.vy : 0;
        c.slope = p.grounded && p.mount == Player.NONE ? (float) p.ang : 0;
        c.floor = p.mount != Player.NONE ? 46 : p.grounded ? 0 : p.line != null ? 100
                : (float) Math.max(0, Math.min(200, (w.ter.gap(p.x) ? 200 : w.ter.y(p.x) - p.y))) / k;
        c.swing = w.over ? -1 : p.swing;
        c.swingT = p.swingT;
        c.charged = w.boost > 0;
        rig.update(dt);

        // 死气
        int n = rig.vents(vents);
        for (int i = 0; i < n; i += 5) {
            vents[i] *= k;
            vents[i + 1] *= k;
        }
        float b = rig.breath(), rate = (b - lastBreath) / dt / 6;
        lastBreath = b;
        float want = w.over ? 0 : w.boost > 0 ? 2.1f : title ? 1.15f : p.diving ? 1.5f : 1;
        power += (want - power) * (1 - (float) Math.exp(-(w.over ? 5 : 7) * dt));
        if (w.over) fade = Math.max(0, 1 - Math.max(0, w.overT - 0.18f) / 0.5f);
        aura.update(dt, vents, n, -30 - c.vx * (w.boost > 0 ? 0.24f : 0.30f), -c.vy * 0.42f, rate, power, 0, -58 * k);
    }

    /** 斩击把死气甩出去 */
    void swing(int kind) {
        float f = 620;
        if (kind == 0) aura.push(46, -70, f, 260, 46, 0.5f);
        else if (kind == 1) aura.push(46, -40, f * 0.8f, -f * 0.7f, 46, 0.5f);
        else aura.blast(0, -60, 760, 70, 0.6f);
    }

    void burst(float force, float smoke) {
        aura.blast(0, -56, force, 80, smoke);
    }

    void warp(double x0, double y0, double x1, double y1) {
        warpX0 = x0;
        warpY0 = y0;
        warpX1 = x1;
        warpY1 = y1;
        warpT = 0;
        cam.slip((float) (x1 - x0), (float) (y1 - y0));
        aura.reset();
        aura.blast(0, -56, 500, 90, 1.4f);
    }

    /** 在世界坐标弹出一个漫画爆炸框 */
    void splash(double x, double y, float size, int color) {
        int i = nextBlot;
        nextBlot = (i + 1) % BLOTS;
        bx[i] = x;
        by[i] = y;
        bsize[i] = size;
        bcol[i] = color;
        brot[i] = Rng.hash(i * 31L + (long) x) * 360;
        bkind[i] = (int) (Rng.hash(i * 7L + (long) y) * a.splats.length) % a.splats.length;
        bage[i] = 0;
    }

    private void trail(float dt) {
        if (dt <= 0) return;
        Player p = w.p;
        boolean on = w.running && !w.over && (w.boost > 0 || p.diving);
        trailAcc += dt;
        while (trailAcc > 0.011f) {
            trailAcc -= 0.011f;
            if (on) {
                System.arraycopy(tx, 0, tx, 1, TRAIL - 1);
                System.arraycopy(ty, 0, ty, 1, TRAIL - 1);
                tx[0] = p.x - 6;
                ty[0] = p.y - 58 - (p.mount != Player.NONE ? 30 : 0);
                if (trailN < TRAIL) trailN++;
            } else if (trailN > 0) {
                trailN--;
            }
        }
    }

    private float X(double wx) {
        return (float) (wx - camX);
    }

    private float Y(double wy) {
        return (float) (wy - camY);
    }

    /** 前景色随昼夜变化 */
    private int fg(int color) {
        return Col.mul(color, col[TINT]);
    }

    // ================================================================ 绘制

    void draw(Gfx g) {
        Foes.light(col[TINT]);
        backdrop(g);
        g.save();
        g.translate(cam.shakeX, cam.shakeY);
        if (cam.shakeDeg != 0) {
            g.translate(viewW / 2, H / 2);
            g.rotate(cam.shakeDeg);
            g.translate(-viewW / 2, -H / 2);
        }
        g.scale(zoom, zoom);
        backTrees(g);
        terrain(g);
        objects(g);
        departing(g);
        blots(g);
        corpses(g);
        particles(g);
        player(g);
        slash(g);
        g.restore();
        if (w.boost > 0) speedLines(g);
        warnings(g);
    }

    // ---------------------------------------------------------------- 背景

    /** 方格纸：横竖线都随镜头慢慢移动 */
    static void gridSheet(Gfx g, float width, int paper, int line, float dx, float dy) {
        g.rect(0, 0, width, H, paper);
        float cell = 45;
        for (float x = -(dx % cell); x < width; x += cell) g.rect(x, 0, x + 1.7f, H, line);
        float oy = dy % cell;
        if (oy < 0) oy += cell;
        for (float y = -oy; y < H; y += cell) g.rect(0, y, width, y + 1.7f, line);
    }

    private void backdrop(Gfx g) {
        gridSheet(g, viewW, col[PAPER], col[GRID], scroll * 0.05f, 0);
        sun(g, viewW * (title ? 0.44f : 0.72f), title ? 118 : 160);
        if (night > 0.02f) stars(g);
        clouds(g);
        hills(g, 0.07f, 452, 78, 210, col[FAR], 0.7f, 11);
        hills(g, 0.16f, 560, 62, 150, col[NEAR], 1, 57);
    }

    private void sun(Gfx g, float x, float y) {
        int line = Col.mix(col[SUN], col[LINE], 0.55f);
        if (night > 0.5f) {
            g.circle(x, y, 44, Col.a(col[SUN], 0.16f));
            g.circle(x, y, 33, line);
            g.circle(x, y, 30, col[SUN]);
            g.circle(x + 12, y - 8, 5, Col.a(line, 0.35f));
            g.circle(x - 9, y + 9, 7, Col.a(line, 0.3f));
            return;
        }
        for (int i = 0; i < 12; i++) {
            float an = i * 0.5236f + t * 0.12f, r0 = 47, r1 = i % 2 == 0 ? 64 : 57;
            float c = (float) Math.cos(an), n = (float) Math.sin(an);
            g.line(x + c * r0, y + n * r0, x + c * r1, y + n * r1, 5, col[SUN]);
        }
        g.circle(x, y, 38, line);
        g.circle(x, y, 34.5f, col[SUN]);
        g.circle(x - 11, y - 12, 7, Col.a(0xFFFFFFFF, 0.5f));
    }

    private void stars(Gfx g) {
        for (int i = 0; i < 26; i++) {
            float x = Rng.hash(i * 17L + 3) * viewW, y = 90 + Rng.hash(i * 29L + 5) * 300;
            float k = 0.55f + 0.45f * (float) Math.sin(t * 1.6f + i * 1.9f), r = 2.4f + 3 * Rng.hash(i * 7L);
            int c = Col.a(0xFFFFF3C4, night * k * 0.9f);
            g.line(x - r, y, x + r, y, 2, c);
            g.line(x, y - r, x, y + r, 2, c);
        }
    }

    private void clouds(Gfx g) {
        float span = viewW + 420;
        for (int i = 0; i < 5; i++) {
            float x = (Rng.hash(i * 41L + 9) * span + i * span / 5 - scroll * 0.035f - t * 5) % span;
            if (x < 0) x += span;
            x -= 210;
            float y = 96 + Rng.hash(i * 13L + 1) * 170, k = 0.7f + 0.5f * Rng.hash(i * 23L);
            g.save();
            g.translate(x, y);
            g.scale(k, k);
            s2.reset();
            s2.move(-70, 20).cubic(-96, 18, -92, -16, -62, -14).cubic(-58, -44, -14, -52, 0, -28).cubic(16, -46, 54, -38, 52, -12)
                    .cubic(84, -16, 90, 18, 62, 20).close();
            g.fill(s2, col[CLOUD]);
            g.stroke(s2, 3.4f, col[LINE]);
            s2.reset();
            s2.move(-34, -6).quad(-24, -18, -10, -8);
            g.stroke(s2, 3, Col.a(col[LINE], 0.6f));
            g.restore();
        }
    }

    /** 一层圆墩墩的小山：平涂、铅笔描边、山顶一撮雪，山脚几棵小树 */
    private void hills(Gfx g, float par, float base, float amp, float wide, int fill, float line, int seed) {
        float off = scroll * par;
        int first = (int) Math.floor(off / wide) - 1, n = (int) (viewW / wide) + 4;
        s2.reset();
        s2.move(-20, H + 10);
        for (int i = 0; i <= n; i++) {
            int k = first + i;
            float x = k * wide - off;
            float h = amp * (0.35f + 0.95f * Noise.hash(k, seed, 5));
            float x1 = x + wide, low = base + 16 * Noise.hash(k, seed, 9);
            float low2 = base + 16 * Noise.hash(k + 1, seed, 9);
            if (i == 0) s2.line(x, low);
            s2.cubic(x + wide * 0.22f, low - h * 0.4f, x + wide * 0.30f, low - h * 1.6f, x + wide * 0.5f, low - h * 1.6f);
            s2.cubic(x + wide * 0.70f, low - h * 1.6f, x + wide * 0.78f, low2 - h * 0.4f, x1, low2);
        }
        s2.line(viewW + wide * 2, H + 10).close();
        g.fill(s2, fill);
        g.stroke(s2, 3.6f * line, Col.mix(fill, col[LINE], 0.75f));
        int snow = Col.mix(col[CLOUD], fill, 0.1f), edge = Col.mix(fill, col[LINE], 0.75f);
        for (int i = 0; i <= n; i++) {
            int k = first + i;
            float r = Noise.hash(k, seed, 5);
            float x = k * wide - off + wide * 0.5f, h = amp * (0.35f + 0.95f * r), low = base + 16 * Noise.hash(k, seed, 9);
            float y = low - h * 1.57f;
            if (r > 0.45f) {
                float q = wide * 0.15f;
                s.reset();
                s.move(x - q, y + h * 0.16f).cubic(x - q * 0.6f, y - 1, x + q * 0.6f, y - 1, x + q, y + h * 0.16f);
                s.line(x + q * 0.45f, y + h * 0.13f).line(x + q * 0.15f, y + h * 0.34f).line(x - q * 0.2f, y + h * 0.14f)
                        .line(x - q * 0.55f, y + h * 0.30f).close();
                g.fill(s, snow);
                g.stroke(s, 2.6f * line, edge);
            }
            if (line == 1) {
                for (int j = 0; j < 2; j++) {
                    if (Noise.hash(k * 3 + j, seed, 21) < 0.45f) continue;
                    float px = k * wide - off + wide * (0.05f + 0.16f * j + 0.6f * Noise.hash(k, j, 4));
                    float ph = 22 + 14 * Noise.hash(k, j, 6), py = base + 16 + 20 * Noise.hash(k, j, 8);
                    s.reset();
                    s.move(px, py - ph).line(px + ph * 0.36f, py).line(px - ph * 0.36f, py).close();
                    g.fill(s, Col.mix(fill, 0xFF5DB08A, 0.30f));
                    g.stroke(s, 2.6f, edge);
                    g.line(px, py, px, py + 6, 3, edge);
                }
            }
        }
    }

    private void backTrees(Gfx g) {
        double step = 520;
        long first = (long) Math.floor((camX - 260) / step);
        long last = (long) Math.ceil((camX + viewW / zoom + 260) / step);
        for (long k = first; k <= last; k++) {
            if (Rng.hash(k * 977) < 0.42f) continue;
            double x = k * step + Rng.hash(k * 31) * 220;
            if (x < 1150 && x > 420 || w.ter.gap(x) || w.ter.gap(x - 90) || w.ter.gap(x + 90) || w.ter.ledge(x - 60, x + 60) > 0) continue;
            float scale = 0.62f + 0.36f * Rng.hash(k * 71);
            Sprite pine = a.pines[(int) (Rng.hash(k * 29) * 4) % 4];
            pine.at(g, X(x), Y(w.ter.y(x)) + 16, (float) Math.sin(t * 1.1f + k) * 0.8f, scale, scale, Col.a(fg(0xFFFFFFFF), 0.5f)); // 半透明，退到背景里，不和障碍混淆
        }
    }

    // ---------------------------------------------------------------- 雪地

    private void terrain(Gfx g) {
        double left = camX - 90, right = camX + viewW / zoom + 90;
        float bottom = H / zoom + 160;
        double step = Terrain.DX; // 与采样对齐，裂缝边缘才不漏缝
        double x = Math.floor(left / step) * step;
        crevasses(g, left, right, step, bottom);
        while (x < right) {
            while (x < right && w.ter.gap(x)) x += step;
            if (x >= right) break;
            double from = x, to = from;
            while (to < right && !w.ter.gap(to + step)) to += step;
            if (to == from) to = from + 1;
            solid(g, from, to, bottom);
            x = to + step;
        }
    }

    private void solid(Gfx g, double from, double to, float bottom) {
        int n = w.ter.outline(from, to, ox, oy);
        s.reset();
        s.move(X(from), bottom);
        for (int i = 0; i < n; i++) s.line(X(ox[i]), Y(oy[i]));
        s.line(X(to), bottom).close();
        g.fill(s, fg(col[SNOW]));
        gridPaper(g, from, to, n, bottom);
        doodles(g, from, to, n);
        snowCap(g, n);
        for (int i = 1; i < n; i++) {
            if (ox[i] == ox[i - 1] && oy[i] - oy[i - 1] > 20) cliff(g, ox[i], oy[i - 1], oy[i], from, n, bottom);
        }
        outline(g, n);
        tufts(g, from, to, n);
    }

    private int vert(int v, float x, float y, int c) {
        xy[v * 2] = x;
        xy[v * 2 + 1] = y;
        sc[v] = c;
        return v + 1;
    }

    /** 在折线上按横坐标插值（断崖处取左侧） */
    private float surf(double x, int n) {
        int lo = 0, hi = n - 1;
        while (hi - lo > 1) {
            int mid = (lo + hi) >> 1;
            if (ox[mid] < x) lo = mid;
            else hi = mid;
        }
        double d = ox[hi] - ox[lo];
        double q = d < 1e-6 ? 0 : Math.max(0, Math.min(1, (x - ox[lo]) / d));
        return Y(oy[lo] + (oy[hi] - oy[lo]) * q);
    }

    /** 方格纸：横线竖线都只画在雪里，随地面一起移动 */
    private void gridPaper(Gfx g, double from, double to, int n, float bottom) {
        double cell = 46;
        int c = Col.a(fg(0xFF8DBFD6), 0.42f);
        for (double wx = Math.ceil(from / cell) * cell; wx < to; wx += cell) {
            float x = X(wx), y = surf(wx, n) + 34;
            if (y < bottom) g.line(x, y, x, bottom, 1.5f, c);
        }
        double top = camY, low = camY + bottom;
        for (double wy = Math.ceil(top / cell) * cell; wy < low; wy += cell) {
            float y = Y(wy);
            float start = Float.NaN;
            for (double wx = from; ; wx += 20) {
                double q = Math.min(wx, to);
                boolean in = surf(q, n) + 34 < y;
                if (in && Float.isNaN(start)) start = X(q);
                if (!in && !Float.isNaN(start)) {
                    g.line(start, y, X(q), y, 1.5f, c);
                    start = Float.NaN;
                }
                if (q >= to) break;
            }
            if (!Float.isNaN(start)) g.line(start, y, X(to), y, 1.5f, c);
        }
    }

    /** 雪里随手画的小涂鸦：雪花、星星、石子、小鱼骨、螺旋 */
    private void doodles(Gfx g, double from, double to, int n) {
        double cell = 330;
        int c = Col.a(fg(0xFF7FA9CC), 0.55f);
        for (long k = (long) Math.floor(from / cell); k * cell < to; k++) {
            double wx = k * cell + 20 + Rng.hash(k * 19) * 90;
            if (wx < from + 24 || wx > to - 24) continue;
            float depth = 62 + Rng.hash(k * 29) * 150;
            float x = X(wx), y = surf(wx, n) + depth;
            float r = 7 + Rng.hash(k * 31) * 7;
            float rot = Rng.hash(k * 37) * 6.28f;
            int kind = (int) (Rng.hash(k * 41) * 5);
            switch (kind) {
                case 0: // 雪花
                    for (int i = 0; i < 3; i++) {
                        float a0 = rot + i * 1.0472f;
                        float dx = (float) Math.cos(a0) * r, dy = (float) Math.sin(a0) * r;
                        g.line(x - dx, y - dy, x + dx, y + dy, 2.2f, c);
                    }
                    break;
                case 1: // 星星
                    s2.reset();
                    for (int i = 0; i < 10; i++) {
                        float a0 = rot + i * 0.62832f;
                        float rr = i % 2 == 0 ? r + 2 : r * 0.45f;
                        float px = x + (float) Math.cos(a0) * rr, py = y + (float) Math.sin(a0) * rr;
                        if (i == 0) s2.move(px, py);
                        else s2.line(px, py);
                    }
                    s2.close();
                    g.stroke(s2, 2, c);
                    break;
                case 2: // 两颗石子
                    g.circle(x, y, r * 0.75f, c);
                    g.circle(x, y, r * 0.75f - 2.2f, fg(0xFFDDEFFC));
                    g.circle(x + r * 1.3f, y + r * 0.35f, r * 0.34f, c);
                    break;
                case 3: // 螺旋
                    s2.reset();
                    for (int i = 0; i <= 22; i++) {
                        float a0 = rot + i * 0.52f;
                        float rr = 1.5f + r * i / 22f;
                        float px = x + (float) Math.cos(a0) * rr, py = y + (float) Math.sin(a0) * rr;
                        if (i == 0) s2.move(px, py);
                        else s2.line(px, py);
                    }
                    g.stroke(s2, 2, c);
                    break;
                default: // 鱼骨头
                    g.line(x - r, y, x + r, y, 2, c);
                    for (int i = -1; i <= 1; i++) {
                        g.line(x + i * r * 0.55f, y - r * 0.5f, x + i * r * 0.55f - 3, y + r * 0.5f, 2, c);
                    }
                    g.circle(x + r + 3, y, 3.2f, c);
                    break;
            }
        }
    }

    /** 地表一层厚雪，下沿是一排圆鼓鼓的弧。在断崖处分段 */
    private void snowCap(Gfx g, int n) {
        int i0 = 0;
        for (int i = 1; i <= n; i++) {
            if (i == n || (ox[i] == ox[i - 1] && oy[i] - oy[i - 1] > 20)) {
                if (i - i0 > 1) capPiece(g, i0, i - 1, n);
                i0 = i;
            }
        }
    }

    private void capPiece(Gfx g, int i0, int i1, int n) {
        double from = ox[i0], to = ox[i1], cell = 34;
        s.reset();
        s2.reset();
        s.move(X(from), Y(oy[i0]));
        for (int i = i0 + 1; i <= i1; i++) s.line(X(ox[i]), Y(oy[i]));
        // 下沿从右往左
        double right = to;
        float ry = Y(oy[i1]) + 22;
        s.line(X(to), ry);
        s2.move(X(to), ry);
        for (double wx = Math.floor((to - 1) / cell) * cell; ; wx -= cell) {
            double lx = Math.max(wx, from);
            float ly = (lx <= from ? Y(oy[i0]) : surf(lx, n)) + 22;
            float bulge = 9 + 13 * Rng.hash((long) Math.floor(lx / cell) * 7);
            float mx = X((lx + right) / 2);
            float my = (ly + ry) / 2 + bulge;
            s.quad(mx, my, X(lx), ly);
            s2.quad(mx, my, X(lx), ly);
            right = lx;
            ry = ly;
            if (lx <= from) break;
        }
        s.close();
        g.fill(s, fg(0xFFFFFFFF));
        g.stroke(s2, 3, fg(0xFF86BFE2));
    }

    /** 断崖：露出来的岩壁（一块块石头）和挂在崖沿的雪帽 */
    private void cliff(Gfx g, double wx, double top, double low, double from, int n, float bottom) {
        float x = X(wx), y0 = Y(top), y1 = Y(low);
        long seed = (long) wx;
        float limit = (float) Math.max(2, wx - from);
        float deep = Math.min(y1 + 34, bottom);
        float tall = deep - y0;
        int parts = Math.max(2, Math.round(tall / 44));
        // 整面岩壁：直线折出来的棱角，一看就是石头
        s2.reset();
        s2.move(x, y0 + 4);
        s2.line(x - Math.min(34, limit), y0 + 10);
        for (int i = 1; i <= parts; i++) {
            float yy = y0 + tall * i / parts;
            float mid = Math.min(limit, 16 + Rng.hash(seed + i * 11) * 24);
            float in = Math.min(limit, 30 + Rng.hash(seed + i * 13) * 30);
            s2.line(x - mid, yy - tall / parts * 0.55f);
            s2.line(x - in, yy - (i == parts ? 6 : 4));
        }
        s2.line(x - Math.min(18, limit), deep + 10).line(x - Math.min(8, limit), deep - 2).line(x, deep + 4).close();
        g.fill(s2, fg(0xFFA3AFCB));
        g.stroke(s2, 3, fg(INKC));
        // 背光的一条
        float shade = Math.min(13, limit);
        g.line(x - shade * 0.6f, y0 + 26, x - shade * 0.6f, deep - 8, shade, Col.a(fg(0xFF5F6B8C), 0.7f));
        // 石缝与受光面
        for (int i = 1; i < parts; i++) {
            float yy = y0 + tall * i / parts;
            float in = Math.min(limit, 30 + Rng.hash(seed + i * 13) * 30);
            if (in < 14) continue;
            float bend = x - in * 0.55f, drop = (Rng.hash(seed + i * 17) - 0.5f) * 14;
            g.line(x - in + 2, yy - 4, bend, yy - 4 + drop, 2.6f, fg(0xFF4E5874));
            g.line(bend, yy - 4 + drop, x - 6, yy - 6, 2.6f, fg(0xFF4E5874));
            float len = Math.min(in - 12, 7 + Rng.hash(seed + i * 37) * 13);
            if (len > 3) g.line(x - in + 9, yy + 9, x - in + 9 + len, yy + 7, 3.6f, fg(0xFFDCE3F2));
        }
        // 立面的墨线
        g.line(x, y0, x, Math.min(y1 + 2, bottom), 4.5f, fg(INKC));
        // 崖沿雪帽
        if (wx - from > 60) {
            s2.reset();
            s2.move(x - 56, surf(wx - 56, n) - 1);
            s2.quad(x - 18, y0 - 7, x + 4, y0 - 2);
            s2.quad(x + 20, y0 + 4, x + 12, y0 + 18);
            s2.quad(x + 9, y0 + 27, x + 2, y0 + 18);
            s2.quad(x - 4, y0 + 40, x - 14, y0 + 23);
            s2.quad(x - 24, y0 + 32, x - 32, y0 + 20);
            s2.quad(x - 46, y0 + 24, x - 56, surf(wx - 56, n) + 16);
            s2.close();
            g.fill(s2, fg(0xFFFFFFFF));
            // 只勾下沿和翘出去的雪檐，左端要和整片雪面接得上
            s2.reset();
            s2.move(x - 18, y0 - 3);
            s2.quad(x + 2, y0 - 4, x + 4, y0 - 2);
            s2.quad(x + 20, y0 + 4, x + 12, y0 + 18);
            s2.quad(x + 9, y0 + 27, x + 2, y0 + 18);
            s2.quad(x - 4, y0 + 40, x - 14, y0 + 23);
            s2.quad(x - 24, y0 + 32, x - 32, y0 + 20);
            s2.quad(x - 46, y0 + 24, x - 56, surf(wx - 56, n) + 16);
            g.stroke(s2, 2.6f, fg(INKC));
        }
        // 崖口簌簌掉下的雪
        for (int i = 0; i < 3; i++) {
            float q = (t * (0.35f + i * 0.09f) + Rng.hash(seed + i)) % 1f;
            float px = x + 8 + i * 7;
            float py = y0 + 8 + q * Math.max(0, y1 - y0 - 8);
            g.circle(px, py, 3.6f - q * 2, Col.a(fg(0xFFFFFFFF), 1 - q));
        }
    }

    /** 粗墨线勾地表（含断崖立面）和一道高光 */
    private void outline(Gfx g, int n) {
        s2.reset();
        s2.move(X(ox[0]), Y(oy[0]));
        for (int i = 1; i < n; i++) s2.line(X(ox[i]), Y(oy[i]));
        g.stroke(s2, 4.5f, fg(INKC));
    }

    /** 雪里冒出来的草叶和小花 */
    private void tufts(Gfx g, double from, double to, int n) {
        double cell = 420;
        int ink = fg(INKC);
        for (long k = (long) Math.floor(from / cell); k * cell < to; k++) {
            double wx = k * cell + 30 + Rng.hash(k * 43) * 160;
            if (wx < from + 20 || wx > to - 20 || Rng.hash(k * 47) < 0.3f) continue;
            float x = X(wx), y = surf(wx, n) + 1;
            float sway = (float) Math.sin(t * 2.2f + k) * 3;
            if (Rng.hash(k * 53) < 0.65f) {
                for (int i = -2; i <= 2; i++) {
                    float len = 17 - Math.abs(i) * 3.5f + Rng.hash(k * 59 + i) * 5;
                    float ex = x + i * 6 + sway, ey = y - len;
                    g.line(x + i * 2.5f, y, ex, ey, 5.4f, ink);
                    g.line(x + i * 2.5f, y, ex, ey, 2.6f, fg(0xFF7CC94E));
                }
            } else {
                float fx = x + sway, fy = y - 17;
                g.line(x, y, fx, fy, 4.6f, ink);
                g.line(x, y, fx, fy, 2, fg(0xFF5DB02E));
                int petal = Rng.hash(k * 61) < 0.5f ? 0xFFFF8FA8 : 0xFFFFD34D;
                for (int i = 0; i < 5; i++) {
                    float a0 = i * 1.2566f + sway * 0.04f;
                    float px = fx + (float) Math.cos(a0) * 6, py = fy + (float) Math.sin(a0) * 6;
                    g.circle(px, py, 5.4f, ink);
                    g.circle(px, py, 3.6f, fg(petal));
                }
                g.circle(fx, fy, 3.4f, ink);
                g.circle(fx, fy, 2.2f, fg(0xFFFFF3C4));
            }
        }
    }

    private void crevasses(Gfx g, double left, double right, double step, float bottom) {
        double x = Math.floor(left / step) * step;
        int ink = fg(INKC);
        while (x < right) {
            while (x < right && !w.ter.gap(x)) x += step;
            if (x >= right) break;
            double from = x - step; // 唇口是最后一个实心采样点
            while (x < right + 500 && w.ter.gap(x)) x += step;
            double to = x;
            float ax = X(from), bx = X(to), ay = Y(w.ter.y(from - 3)), by = Y(w.ter.y(to + 3));
            float top = Math.min(ay, by);
            // 深渊：上蓝下紫
            int v = 0;
            for (int i = 0; i <= 4; i++) {
                float q = i / 4f;
                float cx = ax + (bx - ax) * q;
                float lip = ay + (by - ay) * q + 26 + (float) Math.sin(q * Math.PI) * 16;
                v = vert(v, cx, lip, Col.a(fg(0xFF6FA6E0), 0.55f));
                v = vert(v, cx, lip + 120, fg(0xFF3A3568));
            }
            g.strip(xy, sc, v);
            v = 0;
            for (int i = 0; i <= 4; i++) {
                float q = i / 4f;
                float cx = ax + (bx - ax) * q;
                float lip = ay + (by - ay) * q + 146 + (float) Math.sin(q * Math.PI) * 16;
                v = vert(v, cx, lip, fg(0xFF3A3568));
                v = vert(v, cx, bottom, fg(0xFF1D1A33));
            }
            g.strip(xy, sc, v);
            // 两侧冰壁
            for (int side = -1; side <= 1; side += 2) {
                float wx = side < 0 ? ax : bx, wy = side < 0 ? ay : by;
                s.reset();
                s.move(wx, wy);
                float deep = Math.min(wy + 260, bottom);
                for (int i = 1; i <= 8; i++) {
                    float yy = wy + (deep - wy) * i / 8;
                    float in = (i % 2 == 0 ? 7 : 24) + Rng.hash((long) from + i * side * 5) * 9;
                    s.line(wx - side * in, yy);
                }
                s.line(wx, deep).close();
                g.fill(s, fg(0xFFA9DCF7));
                g.stroke(s, 3, ink);
                g.line(wx - side * 8, wy + 26, wx - side * 11, wy + 62, 3, fg(0xFFFFFFFF));
                // 崖沿冰凌
                for (int i = 0; i < 3; i++) {
                    float px = wx - side * (6 + i * 9), len = 16 - i * 4;
                    s.reset();
                    s.move(px - 4, wy + 14).line(px + 4, wy + 14).line(px, wy + 14 + len + 6).close();
                    g.fill(s, fg(0xFFDFF4FF));
                    g.stroke(s, 2, ink);
                }
                g.line(wx, wy, wx, deep, 3.5f, ink);
            }
            // 寒气
            for (int i = 0; i < 4; i++) {
                float ph = (t * 0.25f + i * 0.25f) % 1f;
                float cx = ax + (bx - ax) * (0.2f + 0.2f * i);
                g.circle(cx, top + 150 - ph * 90, 4 + 5 * ph, Col.a(fg(0xFFDFF4FF), 0.5f * (float) Math.sin(ph * Math.PI)));
            }
        }
    }

    // ---------------------------------------------------------------- 物件与敌人

    private void objects(Gfx g) {
        double left = camX - 520, right = camX + viewW / zoom + 220;
        for (int i = 0; i < w.ents.size(); i++) {
            Entity e = w.ents.get(i);
            if (e.right() < left || e.x > right) continue;
            if (e.type == Entity.PLAT) {
                g.save();
                g.translate(X(e.x), Y(e.y));
                if (e.dead) g.rotate(Math.min(18, e.t * 14));
                Foes.plat(g, (float) (e.x2 - e.x), e.kind, t, e.awake && !e.dead ? e.t : 0, e.seed);
                g.restore();
            }
            if (e.dead) continue;
            if (e.type == Entity.CABIN) cabin(g, e);
            else if (e.type == Entity.FLAGS) flags(g, e);
        }
        for (int i = 0; i < w.ents.size(); i++) {
            Entity e = w.ents.get(i);
            if (e.dead || e.wide() || e.x < left || e.x > right) continue;
            float x = X(e.x), y = Y(e.y), gy = Y(w.ter.y(e.x));
            float slope = (float) Math.toDegrees(w.ter.angle(e.x));
            switch (e.type) {
                case Entity.ROCK: {
                    shadow(g, x, y, e.r * 1.4f);
                    float k = e.r / 29f * (1 + e.flash * 0.12f);
                    a.rocks[(int) (e.seed * 3) % 3].at(g, x, y, slope, k, k, col[TINT]);
                    break;
                }
                case Entity.STUMP: {
                    shadow(g, x, y, e.r * 1.4f);
                    float k = e.r / 23f;
                    a.stump.at(g, x, y, slope, k, k, col[TINT]);
                    break;
                }
                case Entity.MOUNT:
                    wildMount(g, e, x, y, slope);
                    break;
                case Entity.POWER:
                    power(g, e, x, y);
                    break;
                case Entity.PENCIL:
                    if (!e.awake) break;
                    foe(g, e.type, e, x, y, e.t, e.seed, e.flash, false);
                    break;
                default:
                    if (e.type != Entity.SHEET && e.type != Entity.BALL && !w.ter.gap(e.x)) {
                        shadow(g, x, gy, 26 * (1 - Math.min(0.6f, (gy - y) / 260)));
                    }
                    foe(g, e.type, e, x, y, e.type == Entity.SHEET ? t : e.t, e.seed, e.flash, false);
                    break;
            }
        }
    }

    private void foe(Gfx g, int type, Entity e, float x, float y, float time, float seed, float flash, boolean ko) {
        g.save();
        g.translate(x, y);
        // 画面比判定框大一圈：看得清，擦边也不冤
        if (type != Entity.SHEET && type != Entity.SNOWMAN) g.scale(1.2f, 1.2f);
        switch (type) {
            case Entity.ERASER:
                Foes.eraser(g, t, ko ? 0 : (float) (w.ter.y(e.x) - e.y), seed, ko);
                break;
            case Entity.PLANE:
                Foes.plane(g, t, seed, ko);
                break;
            case Entity.PIN:
                Foes.pin(g, ko ? 0 : time, ko);
                break;
            case Entity.PENCIL:
                Foes.pencil(g, t, ko);
                break;
            case Entity.CRAB: {
                boolean open = !ko && World.jaws(e);
                float snap = ko ? 0 : Math.max(0, 1 - (e.t % 0.75f) * 7);
                if (flash > 0) g.rotate(flash * 9);
                Foes.crab(g, t, open, snap, ko);
                break;
            }
            case Entity.SNOWMAN: {
                float u = ko ? 0 : e.t / World.THROW; // 后仰蓄力，再往前一甩
                float lean = ko ? 0 : u > 0.7f ? 13 * Noise.smooth(0.7f, 0.95f, u) : u < 0.14f ? -15 * (1 - u / 0.14f) : 0;
                a.snowmen[(int) (seed * 3) % 3].at(g, 0, 2, lean, -0.94f, 0.94f, col[TINT]);
                if (!ko && u > 0.35f) {
                    g.save();
                    g.translate(-30 + lean * 0.9f, -62 - lean);
                    Foes.snowball(g, 0, false, soul);
                    g.restore();
                }
                break;
            }
            case Entity.BALL:
                Foes.snowball(g, time, e.mine, soul);
                break;
            case Entity.SHEET:
                Foes.sheet(g, t, seed);
                break;
            default:
                break;
        }
        g.restore();
    }

    private void corpses(Gfx g) {
        for (Fx.Corpse c : w.fx.corpses) {
            if (c.t > 1.4f) continue;
            float squash = c.spin < 100 ? Noise.smooth(0, 0.08f, c.t) * 0.72f : 0; // 踩扁
            if (squash > 0 && c.t > 0.5f) continue;
            g.save();
            g.translate(X(c.x), Y(c.y));
            g.rotate(squash > 0 ? 0 : c.rot);
            g.scale(1 + squash * 0.7f, 1 - squash);
            if (squash == 0 && c.type != Entity.PLANE && c.type != Entity.PENCIL) g.translate(0, 28);
            foe(g, c.type, null, 0, 0, c.t, c.seed, 0, true);
            g.restore();
        }
    }

    /** 屏幕右缘的预警：一道虚线和一个感叹号，画在铅笔将要飞过的高度 */
    private void warnings(Gfx g) {
        for (int i = 0; i < w.ents.size(); i++) {
            Entity e = w.ents.get(i);
            if (e.dead || e.type != Entity.PENCIL || e.awake || e.t <= 0) continue;
            float u = e.t / 0.62f;
            float y = (float) (w.ter.y(w.p.x + 260) - e.home - camY) * zoom;
            int red = 0xFFE8473C;
            float px = (float) (w.p.x + 60 - camX) * zoom;
            for (float x = viewW - 90; x > px; x -= 44) {
                float al = Noise.smooth(0, 1, u * 2.2f - (viewW - x) / viewW) * (1 - Noise.smooth(0.85f, 1, u));
                if (al > 0.02f) g.line(x, y, x - 22, y, 5, Col.a(red, al * 0.75f));
            }
            float k = 1 + 0.16f * (float) Math.sin(e.t * 34);
            g.save();
            g.translate(viewW - 58, y);
            g.scale(k, k);
            g.circle(0, 0, 31, INKC);
            g.circle(0, 0, 27, red);
            g.line(0, -13, 0, 3, 7, 0xFFFFFFFF);
            g.circle(0, 14, 4.2f, 0xFFFFFFFF);
            g.restore();
        }
    }

    private void shadow(Gfx g, float x, float y, float rad) {
        a.glow.at(g, x, y + 4, 0, rad / 22f, rad / 90f, Col.a(fg(0xFF35507A), 0.45f));
    }

    private void cabin(Gfx g, Entity e) {
        float cw = (float) (e.x2 - e.x);
        double gy = w.ter.y(e.x);
        float sag = (float) (w.ter.y(e.x2) - gy);
        float sx = cw / 300f, sy = e.r / 130f;
        g.save();
        g.translate(X(e.x), Y(gy));
        g.skew(sag / cw);
        g.scale(sx, sy);
        a.cabin.draw(g, col[TINT]);
        g.restore();
        // 门窗和灯笼不跟着错切，保持横平竖直
        float x0 = X(e.x), y0 = Y(gy);
        float u = Math.min(sx, sy);
        float warm = 0.2f + 0.65f * night;
        upright(g, a.window, 87, -25, x0, y0, sx, sy, sag, u);
        a.glow.at(g, x0 + 87 * sx, y0 - 25 * sy + sag * 0.29f, 0, 2.0f * u, 1.6f * u, Col.a(0xFFFFB04A, warm * 0.6f));
        upright(g, a.door, 205, -18, x0, y0, sx, sy, sag, u);
        float flick = 0.9f + 0.1f * (float) Math.sin(t * 7 + e.seed * 20);
        for (int i = 0; i < 2; i++) {
            float lx = i == 0 ? 38 : 262;
            float px = x0 + lx * sx, py = y0 - 66 * sy + sag * lx / 300f;
            g.save();
            g.translate(px, py);
            g.rotate((float) Math.sin(t * 2.1f + e.seed * 9 + i * 2) * 6);
            g.scale(u, u);
            a.glow.at(g, 0, 24, 0, 1.2f, 1.2f, Col.a(0xFFFF6A3A, warm * flick));
            g.translate(-38, 66);
            a.lantern.draw(g, col[TINT]);
            g.restore();
        }
        // 炊烟
        for (int i = 0; i < 5; i++) {
            float ph = (t * 0.22f + i * 0.2f + e.seed) % 1f;
            float cx = X(e.x) + 232 * sx - ph * ph * 90;
            float cy = Y(gy) + sag * 232 / 300 - 158 * sy - ph * 118;
            float k = 0.3f + ph * 0.85f;
            a.puff.at(g, cx, cy, ph * 60, k, k, Col.a(fg(0xFFF4F1FA), 0.85f * (1 - ph) * Math.min(1, ph * 6)));
        }
    }

    /** 画一个原图坐标在 (cx, cy) 的部件，位置随坡度走，本身不倾斜 */
    private void upright(Gfx g, Sprite part, float cx, float cy, float x0, float y0, float sx, float sy, float sag,
                         float k) {
        g.save();
        g.translate(x0 + cx * sx, y0 + cy * sy + sag * cx / 300f);
        g.scale(k, k);
        g.translate(-cx, -cy);
        part.draw(g, col[TINT]);
        g.restore();
    }

    private static final int[] FLAG_COLORS = {0xFF4FB3F0, 0xFFFFF3D6, 0xFFFF6A55, 0xFF7CC94E, 0xFFFFC93D};

    private void flags(Gfx g, Entity f) {
        float x0 = X(f.x), x1 = X(f.x2);
        float y0 = Y(f.y), y1 = Y(f.y2);
        int ink = fg(INKC);
        for (int side = 0; side < 2; side++) {
            float x = side == 0 ? x0 : x1, y = side == 0 ? y0 : y1;
            float gy = Y(w.ter.y(side == 0 ? f.x : f.x2));
            g.line(x, gy + 8, x, y - 20, 13, ink);
            g.line(x, gy + 8, x, y - 20, 8, fg(0xFFB57F4C));
            g.line(x - 1.5f, gy, x - 1.5f, y - 14, 2, fg(0xFFE0AE78));
            a.puff.at(g, x, y - 22, 0, 0.36f, 0.28f, fg(0xFFFFFFFF));
        }
        int n = (int) ((f.x2 - f.x) / 42);
        for (int i = 0; i < n; i++) {
            double px = f.x + (f.x2 - f.x) * (i + 0.5) / n;
            float x = X(px), y = Y(f.lineY(px));
            float flut = (float) Math.sin(t * 8 + i * 1.7f) * 5;
            s2.reset();
            s2.move(x - 13, y + 1).line(x + 13, y + 3).line(x + flut, y + 34).close();
            g.fill(s2, fg(FLAG_COLORS[i % FLAG_COLORS.length]));
            g.stroke(s2, 2.6f, ink);
            g.line(x - 6, y + 7, x - 2 + flut * 0.4f, y + 19, 2.4f, Col.a(0xFFFFFFFF, 0.75f));
        }
        s2.reset();
        for (int i = 0; i <= 28; i++) {
            double px = f.x + (f.x2 - f.x) * i / 28;
            float x = X(px), y = Y(f.lineY(px));
            if (i == 0) s2.move(x, y);
            else s2.line(x, y);
        }
        g.stroke(s2, 4.5f, ink);
    }

    private void wildMount(Gfx g, Entity e, float x, float y, float slope) {
        float ph = t * 9 + e.seed * 7;
        float pulse = 0.5f + 0.5f * (float) Math.sin(t * 5);
        shadow(g, x, y, 52);
        g.save();
        g.translate(x, y);
        g.rotate(slope);
        mount(g, e.kind, ph, true, t, 0, col[TINT], true);
        g.restore();
        // 指示箭头
        float ay = y - 150 - pulse * 12 - (e.kind == Player.KITE ? 14 : 0);
        s2.reset();
        s2.move(x - 8, ay - 18).line(x + 8, ay - 18).line(x + 8, ay).line(x + 20, ay).line(x, ay + 22)
                .line(x - 20, ay).line(x - 8, ay).close();
        g.fill(s2, 0xFF7CC944);
        g.stroke(s2, 3.6f, INKC);
    }

    /** 画一只坐骑（不含主角），脚底在原点 */
    private void mount(Gfx g, int kind, float phase, boolean grounded, float time, double spin, int tint, boolean wild) {
        switch (kind) {
            case Player.YAK:
                Mounts.yak(g, a, phase, grounded, time, tint);
                break;
            case Player.HARE:
                Mounts.hare(g, a, phase, grounded, wild, time, tint);
                break;
            case Player.WOK:
                Mounts.wokBack(g, a, tint);
                Mounts.wokFront(g, a, spin, time, tint);
                break;
            default:
                g.line(0, 0, 0, -44, 9, fg(INKC));
                g.line(0, 0, 0, -44, 5, fg(0xFFB57F4C));
                g.translate(0, -78);
                g.rotate((float) Math.sin(time * 3) * 8);
                g.scale(0.66f, 0.66f);
                Mounts.kite(g, a, time, tint);
                break;
        }
    }

    private void power(Gfx g, Entity e, float x, float y) {
        float ph = t * 2.6f + e.seed * 6;
        y += (float) Math.sin(ph) * 7;
        float k = 1 + 0.05f * (float) Math.sin(t * 6);
        g.save();
        g.translate(x, y);
        g.scale(k, k);
        for (int i = 0; i < 8; i++) {
            float an = i * 0.7854f + t * 0.7f;
            g.line((float) Math.cos(an) * 41, (float) Math.sin(an) * 41, (float) Math.cos(an) * 50, (float) Math.sin(an) * 50, 4, 0xFFFFC93D);
        }
        g.circle(0, 0, 34, INKC);
        g.circle(0, 0, 30.5f, e.kind == Entity.HEART ? 0xFFFFE3E6 : e.kind == Entity.SHIELD ? 0xFFDDF2FF : 0xFFFFF0CC);
        if (e.kind == Entity.HEART) heart(g, s2, 0, 1, 17, 0xFFE8473C, INKC, 3.2f);
        else if (e.kind == Entity.SHIELD) shieldIcon(g, s2, 0, 0, 17, 0xFF4FA6E8, INKC, 3.2f);
        else bolt(g, s2, 0, 0, 18, 0xFFFFC93D, INKC, 3.2f);
        g.restore();
    }

    static void heart(Gfx g, Shape p, float x, float y, float r, int color, int line, float lw) {
        p.reset();
        p.move(x, y + r * 0.92f).cubic(x - r * 1.5f, y - r * 0.1f, x - r * 0.9f, y - r * 1.15f, x, y - r * 0.38f)
                .cubic(x + r * 0.9f, y - r * 1.15f, x + r * 1.5f, y - r * 0.1f, x, y + r * 0.92f).close();
        g.fill(p, color);
        g.stroke(p, lw, line);
    }

    static void shieldIcon(Gfx g, Shape p, float x, float y, float r, int color, int line, float lw) {
        p.reset();
        p.move(x, y - r).quad(x + r * 0.5f, y - r * 0.62f, x + r * 0.9f, y - r * 0.66f)
                .cubic(x + r * 0.95f, y + r * 0.25f, x + r * 0.5f, y + r * 0.75f, x, y + r)
                .cubic(x - r * 0.5f, y + r * 0.75f, x - r * 0.95f, y + r * 0.25f, x - r * 0.9f, y - r * 0.66f)
                .quad(x - r * 0.5f, y - r * 0.62f, x, y - r).close();
        g.fill(p, color);
        g.stroke(p, lw, line);
        g.line(x - r * 0.42f, y - r * 0.26f, x - r * 0.36f, y + r * 0.2f, lw, 0x99FFFFFF);
    }

    static void bolt(Gfx g, Shape p, float x, float y, float r, int color, int line, float lw) {
        p.reset();
        p.move(x + r * 0.22f, y - r).line(x - r * 0.62f, y + r * 0.16f).line(x - r * 0.06f, y + r * 0.16f)
                .line(x - r * 0.24f, y + r).line(x + r * 0.62f, y - r * 0.22f).line(x + r * 0.06f, y - r * 0.22f).close();
        g.fill(p, color);
        g.stroke(p, lw, line);
    }

    private void departing(Gfx g) {
        if (w.departT > 1.6f || w.departKind == 0) return;
        float al = 1 - Noise.smooth(1.0f, 1.6f, w.departT);
        if (al <= 0.01f) return;
        double x = w.departX + w.departT * 130;
        int tint = Col.a(col[TINT], al);
        g.save();
        if (w.departKind == Player.KITE) {
            g.translate(X(w.departX + w.departT * 420), Y(w.departY - 130 - w.departT * 340));
            g.rotate(w.departT * 40);
            Mounts.kite(g, a, t, tint);
        } else {
            g.translate(X(x), Y(w.ter.y(x)) - (w.departKind == Player.WOK ? w.departT * 90 : 0));
            g.rotate((float) Math.toDegrees(w.ter.angle(x)));
            if (w.departKind == Player.WOK) {
                g.translate(0, -18);
                g.rotate(w.departT * 420);
                g.translate(0, 18);
            }
            mount(g, w.departKind, t * 15, true, t, w.departT * 9, tint, true);
        }
        g.restore();
    }

    // ---------------------------------------------------------------- 主角与特效

    private void trailRibbon(Gfx g) {
        if (trailN < 3) return;
        float wide = w.boost > 0 ? 44 : 24;
        for (int pass = 0; pass < 2; pass++) {
            int v = 0;
            int c = pass == 0 ? soul : Col.mix(soul, 0xFFFFFFFF, 0.65f);
            float k = pass == 0 ? 1 : 0.42f;
            for (int i = 0; i < trailN; i++) {
                int j = Math.max(0, i - 1), m = Math.min(trailN - 1, i + 1);
                float dx = (float) (tx[m] - tx[j]), dy = (float) (ty[m] - ty[j]);
                float d = (float) Math.sqrt(dx * dx + dy * dy) + 1e-3f;
                float q = i / (float) (TRAIL - 1);
                float wd = wide * k * (float) Math.pow(1 - q, 0.8) * (0.86f + 0.28f * Noise.value(i * 0.8f - t * 16, pass, 2));
                float x = X(tx[i]), y = Y(ty[i]) + (float) Math.sin(i * 0.5f - t * 18) * 5 * q;
                v = vert(v, x - dy / d * wd, y + dx / d * wd, Col.a(c, (pass == 0 ? 0.42f : 0.55f) * (1 - q)));
                v = vert(v, x + dy / d * wd, y - dx / d * wd, Col.a(c, (pass == 0 ? 0.42f : 0.55f) * (1 - q)));
            }
            g.strip(xy, sc, v);
        }
    }

    /** 化烟穿到对岸 */
    private void warpRibbon(Gfx g) {
        if (warpT > 0.55f) return;
        float head = Noise.smooth(0, 0.22f, warpT), tail = Noise.smooth(0.12f, 0.55f, warpT);
        int v = 0;
        for (int i = 0; i <= 24; i++) {
            float q = tail + (head - tail) * i / 24f;
            float x = X(warpX0 + (warpX1 - warpX0) * q), y = Y(warpY0 + (warpY1 - warpY0) * q) - 60
                    - (float) Math.sin(q * Math.PI) * 170;
            float wd = 26 * (float) Math.sin(Math.PI * Math.min(1, i / 24f * 0.9f + 0.05f)) * (0.7f + 0.6f * Noise.value(i * 0.7f, t * 12, 4));
            v = vert(v, x, y - wd, Col.a(soul, 0.7f));
            v = vert(v, x, y + wd, Col.a(Col.mix(soul, 0xFF140E22, 0.6f), 0.75f));
        }
        g.strip(xy, sc, v);
    }

    private void player(Gfx g) {
        Player p = w.p;
        float px = X(p.x), py = Y(p.y);
        warpRibbon(g);
        if (p.grounded && !w.over && p.mount != Player.KITE) {
            shadow(g, px, py, p.mount == Player.NONE ? 42 : 60);
        } else if (!w.ter.gap(p.x) && !w.over) {
            float gy = Y(w.ter.y(p.x));
            float near = 1 - Math.min(1, (gy - py) / 360);
            shadow(g, px, gy, 18 + 26 * near);
        }
        if (w.boost > 0) {
            float k = 5.4f + (float) Math.sin(t * 20) * 0.3f;
            a.glow.at(g, px, py - 60, 0, k, k * 0.85f, Col.a(soul, 0.42f));
        }
        if (night > 0.02f && w.boost <= 0 && !w.over) { // 夜里垫一层柔光，把深色的人衬出来
            a.glow.at(g, px, py - 58 - (p.mount == Player.NONE ? 0 : 40), 0, 4.6f, 4.2f, Col.a(Col.mix(soul, 0xFFFFFFFF, 0.5f), 0.34f * night * fade));
        }
        trailRibbon(g);
        float al = fade;
        if (p.invuln > 0 && w.boost <= 0 && p.hurtT > 0.12f && !w.over) al *= 0.62f + 0.38f * (float) Math.sin(t * 24);
        if (al <= 0.01f && power < 0.02f) return;

        float hx = px, hy = py, k = HERO, deg = 0;
        int beast = Col.a(col[TINT], Math.min(1, al + 0.15f));
        if (p.mount != Player.NONE) {
            k = SEATED;
            deg = (float) Math.toDegrees(p.ang);
            if (p.mount == Player.KITE) {
                g.save();
                g.translate(px, py - 150);
                g.rotate(deg * 0.6f);
                g.line(8, 50, 0, 20, 2.4f, fg(INKC));
                Mounts.kite(g, a, t, beast);
                g.restore();
            } else {
                g.save();
                g.translate(px, py);
                g.rotate(deg);
                if (p.mount == Player.WOK) Mounts.wokBack(g, a, beast);
                else mount(g, p.mount, p.mount == Player.YAK ? p.stride * 1.6f : p.stride, p.grounded, t, 0, beast, false);
                g.restore();
                float r = (float) p.ang, sx = Mounts.seatX(p.mount), sy = Mounts.seatY(p.mount) + Mounts.bob(p.mount, p.stride, p.grounded);
                hx = px + sx * (float) Math.cos(r) - sy * (float) Math.sin(r);
                hy = py + sx * (float) Math.sin(r) + sy * (float) Math.cos(r);
            }
        }
        g.save();
        g.translate(hx, hy);
        float smoke = p.mount == Player.NONE ? 1 : 0.8f;
        aura.draw(g, soul, smoke, rig.breath(), a.noise, false, night);
        if (al > 0.01f) {
            g.save();
            g.scale(k, k);
            // 主角只受一小半环境色，夜里靠死气的亮边衬出来
            rig.draw(g, Col.a(Col.mix(0xFFFFFFFF, col[TINT], 0.25f), al), soul);
            g.restore();
        }
        aura.draw(g, soul, smoke, rig.breath(), a.noise, true, night);
        g.restore();
        if (p.mount == Player.WOK) {
            g.save();
            g.translate(px, py);
            g.rotate(deg);
            Mounts.wokFront(g, a, p.wokSpin, t, beast);
            g.restore();
        }
        if (w.shield && !w.over) {
            float r = (p.mount == Player.YAK ? 118 : 82) + 2.5f * (float) Math.sin(t * 4), cy = py - 58;
            g.circle(px, cy, r, 0x264FC3F7);
            for (int i = 0; i < 3; i++) arc(g, px, cy, r, t * 1.4f + i * 2.094f, 1.5f, 5, 0xFF4FA6E8);
        }
        if (p.hurtT < 1.1f && !w.over && p.hurtT > 0.1f) {
            float q = Math.min(1, (1.1f - p.hurtT) * 4);
            for (int i = 0; i < 3; i++) {
                float an = t * 7 + i * 2.0944f;
                a.stars[i % 2].at(g, px + 10 + (float) Math.cos(an) * 34, py - 140 + (float) Math.sin(an) * 10,
                        (float) Math.sin(an * 2) * 20, 0.26f * q, 0.26f * q, 0xFFFFFFFF);
            }
        }
    }

    private void arc(Gfx g, float cx, float cy, float r, float from, float sweep, float width, int color) {
        s2.reset();
        for (int i = 0; i <= 14; i++) {
            float an = from + sweep * i / 14;
            float x = cx + (float) Math.cos(an) * r, y = cy + (float) Math.sin(an) * r;
            if (i == 0) s2.move(x, y);
            else s2.line(x, y);
        }
        g.stroke(s2, width, color);
    }

    // 三式斩击的起止角（度，0 朝前、正朝下）与弧的扁度
    private static final float[][] SLASH = {{-150, 42, 1}, {66, -122, 1}, {200, -170, 0.34f}};

    /** 爪风：底下一片往里淡出去的扫光，上面三道并排的爪痕，两头尖、白热芯 */
    private void slash(Gfx g) {
        Player p = w.p;
        if (p.swing < 0 || p.swingT > 0.36f || w.over) return;
        float u = p.swingT / 0.36f;
        float head = 1 - (1 - Math.min(1, u * 2.3f)) * (1 - Math.min(1, u * 2.3f)), tail = Noise.smooth(0.2f, 0.95f, u);
        if (head - tail < 0.02f) return;
        float[] f = SLASH[p.swing];
        float a0 = (float) Math.toRadians(f[0]), a1 = (float) Math.toRadians(f[1]);
        float lift = p.mount == Player.NONE ? 0 : 44;
        float cx = X(p.x) + (p.swing == 2 ? 8 : 30), cy = Y(p.y) - 62 - lift;
        float big = (p.mount == Player.NONE ? 1 : 1.18f) * (0.94f + 0.12f * u);
        float al = 1 - Noise.smooth(0.7f, 1, u);
        int n = 26, v = 0;
        for (int i = 0; i <= n; i++) {
            float q = i / (float) n, an = a0 + (a1 - a0) * (tail + (head - tail) * q);
            float c = (float) Math.cos(an), k = (float) Math.sin(an) * f[2];
            float r1 = 112 * big, r0 = r1 - 74 * big * (float) Math.sin(Math.PI * Math.min(1, 0.12f + q * 0.8f));
            float glow = al * 0.62f * q * Math.min(1, (1 - q) * 7);
            v = vert(v, cx + c * r1, cy + k * r1, Col.a(soul, glow));
            v = vert(v, cx + c * r0, cy + k * r0, Col.a(soul, 0));
        }
        g.strip(xy, sc, v);
        for (int claw = 0; claw < 3; claw++) {
            float r = (112 - claw * 17) * big, late = claw == 1 ? 0 : 0.10f;
            float from = tail + late * (head - tail), to = head - late * 0.8f * (head - tail);
            for (int pass = 0; pass < 2; pass++) {
                float wide = (claw == 1 ? 13 : 9) * big * (pass == 0 ? 1 : 0.42f);
                s2.reset();
                for (int side = 0; side < 2; side++) {
                    for (int i = 0; i <= n; i++) {
                        float q = side == 0 ? i / (float) n : 1 - i / (float) n;
                        float an = a0 + (a1 - a0) * (from + (to - from) * q);
                        // 越靠前越厚，到尖端猛地收住
                        float thick = wide * (float) (Math.pow(q, 0.75) * Math.pow(1 - q, 0.32) * 1.55);
                        float rr = r + (side == 0 ? thick * 0.5f : -thick * 0.5f);
                        float x = cx + (float) Math.cos(an) * rr, y = cy + (float) Math.sin(an) * rr * f[2];
                        if (side == 0 && i == 0) s2.move(x, y);
                        else s2.line(x, y);
                    }
                }
                s2.close();
                g.fill(s2, Col.a(pass == 0 ? Col.mix(soul, 0xFF1A0D33, 0.18f) : 0xFFFFFFFF, al));
            }
        }
    }

    private void speedLines(Gfx g) {
        int c = Col.mix(col[PAPER], soul, 0.5f);
        for (int i = 0; i < 16; i++) {
            float sp = 1700 + 900 * Rng.hash(i * 5L);
            float x = viewW + 200 - (t * sp + Rng.hash(i * 3L) * 2400) % (viewW + 700);
            float y = 90 + Rng.hash(i * 11L + 2) * 560;
            g.line(x, y, x + 120 + 120 * Rng.hash(i * 13L), y, 3.4f, Col.a(c, 0.5f * Math.min(1, w.boost)));
        }
    }

    /** 漫画式爆炸框：弹出来、很快淡掉 */
    private void blots(Gfx g) {
        for (int i = 0; i < BLOTS; i++) {
            float age = bage[i];
            if (age > 0.55f) continue;
            float u = Math.min(1, age / 0.14f);
            float grow = 1 + 2.2f * (u - 1) * (u - 1) * (u - 1) + 1.2f * (u - 1) * (u - 1);
            float al = 1 - Noise.smooth(0.22f, 0.55f, age);
            float k = bsize[i] * 0.72f * (0.35f + 0.65f * grow) * (1 + age * 0.25f);
            a.splats[bkind[i]].at(g, X(bx[i]), Y(by[i]), brot[i] * 0.2f, k, k, Col.a(bcol[i], al));
        }
    }

    private void particles(Gfx g) {
        Fx f = w.fx;
        int rim = fg(0xFF8AB6D8), white = fg(0xFFFFFFFF);
        for (int i = 0; i < Fx.MAX; i++) {
            if (f.life[i] <= 0) continue;
            float al = f.life[i] / f.max[i];
            float x = X(f.x[i]), y = Y(f.y[i]);
            int c = f.color[i];
            switch (f.type[i]) {
                case Fx.SNOW: {
                    float rr = f.size[i] * (0.45f + 0.55f * al);
                    float fade = Math.min(1, al * 1.7f);
                    g.circle(x, y, rr + 0.9f, Col.a(rim, fade * 0.9f));
                    g.circle(x, y, rr * 0.82f, Col.a(white, fade));
                    break;
                }
                case Fx.SPARK:
                    g.line(x, y, x - f.vx[i] * 0.02f, y - f.vy[i] * 0.02f, f.size[i] * 0.9f, Col.a(c, al));
                    break;
                case Fx.GOLD:
                case Fx.STAR: {
                    float k = f.size[i] * (0.6f + al) / 6.4f;
                    a.fleck.at(g, x, y, i * 47, k, k, Col.a(c == 0xFFFFFFFF ? 0xFFFFE665 : c, Math.min(1, al * 1.5f)));
                    break;
                }
                case Fx.DEBRIS: {
                    float k = f.size[i] / 6f;
                    a.fleck.at(g, x, y, f.life[i] * 640 + i * 31, k * 1.3f, k,
                            Col.a(c == 0xFFFFFFFF ? white : c, Math.min(1, al * 2)));
                    break;
                }
                case Fx.PUFF: {
                    float k = f.size[i] / 20f;
                    a.puff.at(g, x, y, i * 61, k, k, Col.a(white, Math.min(1, al * 1.6f)));
                    break;
                }
                case Fx.RING: {
                    float k = f.size[i] / 60f;
                    a.ring.at(g, x, y, i * 40 + al * 90, k, k * 0.78f, Col.a(c, al));
                    break;
                }
                default:
                    break;
            }
        }
    }
}
