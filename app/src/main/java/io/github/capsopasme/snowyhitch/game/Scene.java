package io.github.capsopasme.snowyhitch.game;

/**
 * 世界画面：宣纸天空、三层水墨远山和云气、淡墨松林、留白雪坡、物件、角色、泼墨雪崩。
 * 设计高度固定 720。静态笔墨在开局烘焙好（{@link Assets}），流动的部分用 AGSL（{@link Shaders}）。
 */
final class Scene {
    static final float H = 720;

    private static final int PAPER = 0, WASH = 1, SUN = 2, FAR = 3, MID = 4, NEAR = 5, TINT = 6, SNOW = 7,
            SHADE = 8, INK = 9, FLAKE = 10, NC = 11;

    // 昼夜四段：清晨、晴昼、暮色、月夜
    private static final int[][] PAL = {
            {0xFFF3ECDF, 0xFFE7B49C, 0xFFD64B34, 0xFF98A0BC, 0xFF67708F, 0xFF3E4862, 0xFFFFF6EF, 0xFFFBF8F2, 0xFFBFC4D6, 0xFF22242E, 0xFFFFFFFF},
            {0xFFEDF0EC, 0xFFA2C2D4, 0xFFE6713A, 0xFF93AABD, 0xFF5A7891, 0xFF30506A, 0xFFFFFFFF, 0xFFFCFCF9, 0xFFB7CAD8, 0xFF1F252C, 0xFFFFFFFF},
            {0xFFF2DFC8, 0xFFD98B5C, 0xFFC23A26, 0xFFB58E8C, 0xFF82607A, 0xFF503A54, 0xFFFFE5D6, 0xFFFDF0E2, 0xFFCEADB2, 0xFF2B1F2A, 0xFFFFF6EC},
            {0xFF2B344A, 0xFF121829, 0xFFF3EEDC, 0xFF566689, 0xFF374565, 0xFF1A243D, 0xFFAAB8DA, 0xFFC7D1E4, 0xFF7685A8, 0xFF0D101A, 0xFFE8EEF8},
    };
    private static final float PHASE_METERS = 700, BLEND_METERS = 160;

    private final World w;
    private final Assets a;
    final Camera cam = new Camera();
    final Rig rig = new Rig();

    final int[] col = new int[NC];
    float night;

    private float viewW = 1600, t, scroll, lastShake;
    private double lastPx;
    double camX, camY;
    float zoom = 1.2f;
    private float high; // 离地高度（背景纵向视差用）

    private final Shape s = new Shape(2048), s2 = new Shape(512);
    private final float[] u = new float[Shaders.U];
    private static final int STRIP = 760;
    private final float[] xy = new float[STRIP * 2];
    private final int[] sc = new int[STRIP];

    // 泼墨点
    private static final int BLOTS = 18;
    private final double[] bx = new double[BLOTS], by = new double[BLOTS];
    private final float[] bsize = new float[BLOTS], brot = new float[BLOTS], bage = new float[BLOTS];
    private final int[] bcol = new int[BLOTS], bkind = new int[BLOTS];
    private int nextBlot;

    // 运笔轨迹
    private static final int TRAIL = 22;
    private final double[] tx = new double[TRAIL], ty = new double[TRAIL];
    private int trailN, trailCol;
    private float trailAcc;

    Scene(World w, Assets a) {
        this.w = w;
        this.a = a;
        palette(0);
    }

    void reset(float width) {
        viewW = width;
        palette(0);
        rig.reset();
        cam.reset(w, width);
        lastPx = w.p.x;
        trailN = 0;
        lastShake = 0;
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

    int ink() {
        return col[INK];
    }

    int paper() {
        return col[PAPER];
    }

    void update(float dt, float real, float width, boolean title) {
        viewW = width;
        t += dt;
        Player p = w.p;
        palette(w.running ? w.meters() : 0);
        if (w.shake > lastShake) cam.shake((w.shake - lastShake) * 0.85f);
        lastShake = w.shake;
        rig.update(dt, w, title);
        cam.update(dt, real, w, width, title);
        sync();
        float h = (float) Math.max(0, (w.ter.gap(p.x) ? p.y : w.ter.y(p.x)) - p.y);
        high += (h - high) * (1 - (float) Math.exp(-4 * dt));
        double moved = p.x - lastPx;
        lastPx = p.x;
        if (moved > 0 && moved < 200) scroll += (float) moved;
        for (int i = 0; i < BLOTS; i++) bage[i] += dt;
        trail(dt);
    }

    /** 在世界坐标泼一团墨 */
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
        boolean spinning = !p.grounded && p.mount != Player.KITE && Math.abs(p.angVel) > 3.5 && p.tumble <= 0;
        boolean on = w.running && !w.over && (w.boost > 0 || spinning || p.stomping);
        trailAcc += dt;
        while (trailAcc > 0.012f) {
            trailAcc -= 0.012f;
            if (on) {
                trailCol = w.boost > 0 ? 0xFFD99A2B : p.stomping ? col[INK] : rig.scarfColor;
                System.arraycopy(tx, 0, tx, 1, TRAIL - 1);
                System.arraycopy(ty, 0, ty, 1, TRAIL - 1);
                double an = p.ang + Math.PI * 0.5;
                // 翻转时笔尖绕着身体走
                double r = spinning ? 26 : 0;
                tx[0] = p.x + Math.cos(an) * r;
                ty[0] = p.y - 32 + Math.sin(an) * r;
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

    private static float r(int c) {
        return ((c >> 16) & 255) / 255f;
    }

    private static float gr(int c) {
        return ((c >> 8) & 255) / 255f;
    }

    private static float b(int c) {
        return (c & 255) / 255f;
    }

    private void rgb(int at, int c) {
        u[at] = r(c);
        u[at + 1] = gr(c);
        u[at + 2] = b(c);
    }

    // ================================================================ 绘制

    void draw(Gfx g) {
        sky(g);
        background(g);
        snowfall(g, 0.45f, 46, 2.1f, 3);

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
        trailStroke(g);
        player(g);
        particles(g);
        avalanche(g);
        g.restore();

        snowfall(g, 1.15f, 26, 3.6f, 91);
        if (w.boost > 0) speedLines(g);
        g.grain(a.paper, viewW, H);
    }

    // ---------------------------------------------------------------- 天与山

    private void sky(Gfx g) {
        rgb(0, col[PAPER]);
        rgb(3, col[WASH]);
        u[6] = 430;
        u[7] = viewW * 0.63f;
        u[8] = 176 + high * 0.04f;
        u[9] = 42 - night * 10;
        rgb(10, col[SUN]);
        u[13] = night;
        u[14] = (scroll * 0.0035f) % 256;
        g.effect(Shaders.SKY, null, 0, 0, viewW, H, u, a.noise);
    }

    private void layer(Gfx g, Tex tex, float par, float top, float sy, int color) {
        float wdt = tex.w * 1.0f, hgt = tex.h * sy;
        float off = (scroll * par) % wdt;
        for (float x = -off - (off < 0 ? wdt : 0); x < viewW; x += wdt) {
            if (x + wdt > 0) g.tex(tex, x, top, x + wdt, top + hgt, color);
        }
    }

    private void mist(Gfx g, float cy, float half, float alpha, float par) {
        u[0] = cy;
        u[1] = half;
        rgb(2, Col.mix(col[PAPER], 0xFFFFFFFF, night > 0.5f ? 0.06f : 0.35f));
        u[5] = alpha;
        u[6] = (scroll * par * 0.16f + t * 1.4f) % 256;
        g.effect(Shaders.MIST, null, 0, cy - half, viewW, cy + half, u, a.noise);
    }

    private void background(Gfx g) {
        float lift = Math.min(36, high * 0.07f);
        float k = 1 + (zoom - 1.1f) * 0.09f;
        g.save();
        g.translate(viewW / 2, 420);
        g.scale(k, k);
        g.translate(-viewW / 2, -420);
        layer(g, a.mtnFar, 0.035f, 118 + lift * 0.4f, 1.18f, Col.a(col[FAR], 0.92f));
        mist(g, 420 + lift * 0.5f, 90, 0.82f, 0.05f);
        layer(g, a.mtnMid, 0.085f, 248 + lift * 0.65f, 1.05f, col[MID]);
        mist(g, 520 + lift * 0.8f, 86, 0.8f, 0.11f);
        layer(g, a.mtnNear, 0.17f, 392 + lift, 1.0f, col[NEAR]);
        mist(g, 610 + lift, 74, 0.86f, 0.2f);
        pineBand(g, 0.34f, 628 + lift);
        g.restore();
    }

    /** 中景：一道淡雪坡和几丛小松 */
    private void pineBand(Gfx g, float par, float base) {
        float off = scroll * par;
        float step = 54;
        int first = (int) Math.floor(off / step) - 3;
        int n = (int) ((viewW + 260) / step) + 6;
        int snow = Col.mix(col[SNOW], col[PAPER], 0.5f);
        int v = 0;
        for (int i = 0; i < n; i++) {
            int k = first + i;
            float x = k * step - off;
            float y = ridge(k, base);
            xy[v * 2] = x;
            xy[v * 2 + 1] = y;
            sc[v++] = Col.a(snow, 0.96f);
            xy[v * 2] = x;
            xy[v * 2 + 1] = H + 90;
            sc[v++] = Col.a(Col.mix(snow, col[SHADE], 0.45f), 0.96f);
        }
        g.strip(xy, sc, v);
        v = 0;
        for (int i = 0; i < n; i++) {
            int k = first + i;
            float x = k * step - off;
            float y = ridge(k, base);
            float wd = 0.6f + 2.2f * Rng.hash(k * 5L + 2);
            xy[v * 2] = x;
            xy[v * 2 + 1] = y - wd * 0.4f;
            sc[v++] = Col.a(col[NEAR], 0.42f);
            xy[v * 2] = x;
            xy[v * 2 + 1] = y + wd;
            sc[v++] = Col.a(col[NEAR], 0.2f);
        }
        g.strip(xy, sc, v);
        int tint = Col.a(Col.mul(col[TINT], 0xFFE6EEF4), 0.62f);
        for (int i = 0; i < n; i++) {
            int k = first + i;
            // 成簇：大部分格子空着
            if (Rng.hash((k >> 2) * 911L + 5) < 0.42f) continue;
            if (Rng.hash(k * 101L + 7) < 0.3f) continue;
            float x = k * step - off + Rng.hash(k * 7L + 3) * step * 0.7f;
            float y = ridge(k, base) + 5 + Rng.hash(k * 13L) * 10;
            float scale = 0.26f + 0.24f * Rng.hash(k * 53L + 9);
            a.pines[(int) (Rng.hash(k * 29L) * 4) % 4].at(g, x, y, 0, scale, scale, tint);
        }
    }

    private static float ridge(int k, float base) {
        return base + (float) Math.sin(k * 0.23f + 2) * 17 + (float) Math.sin(k * 0.081f) * 13;
    }

    private void snowfall(Gfx g, float par, int n, float size, int seed) {
        int shade = col[SHADE];
        for (int i = 0; i < n; i++) {
            float sp = 34 + 46 * Rng.hash(seed + i * 5L);
            float x = Rng.hash(seed + i * 3L) * viewW - scroll * par * 0.5f - t * 16
                    + (float) Math.sin(t * 1.2f + i) * 16;
            float y = Rng.hash(seed + i * 3L + 1) * H + t * sp;
            x %= viewW;
            if (x < 0) x += viewW;
            y %= H;
            float rr = size * (0.55f + 0.7f * Rng.hash(seed + i * 11L));
            g.circle(x + rr * 0.25f, y + rr * 0.3f, rr, Col.a(shade, 0.34f));
            g.circle(x, y, rr * 0.86f, Col.a(col[FLAKE], 0.92f));
        }
    }

    private void backTrees(Gfx g) {
        double step = 340;
        long first = (long) Math.floor((camX - 260) / step);
        long last = (long) Math.ceil((camX + viewW / zoom + 260) / step);
        for (long k = first; k <= last; k++) {
            if (Rng.hash(k * 977) < 0.45f) continue;
            double wx = k * step + Rng.hash(k * 31) * 180;
            if (w.ter.gap(wx) || w.ter.gap(wx - 90) || w.ter.gap(wx + 90)) continue;
            int count = Rng.hash(k * 41) < 0.35f ? 2 : 1;
            for (int j = count - 1; j >= 0; j--) {
                double x = wx + j * 62;
                float scale = (0.62f + 0.42f * Rng.hash(k * 71 + j)) * (j == 0 ? 1 : 0.7f);
                Sprite pine = a.pines[(int) (Rng.hash(k * 29 + j) * 4) % 4];
                pine.at(g, X(x), Y(w.ter.y(x)) + 20, (Rng.hash(k * 13 + j) - 0.5f) * 5, scale, scale,
                        Col.a(col[TINT], j == 0 ? 0.96f : 0.78f));
            }
        }
    }

    // ---------------------------------------------------------------- 雪坡

    private void terrain(Gfx g) {
        double left = camX - 80, right = camX + viewW / zoom + 80;
        float bottom = H / zoom + 120;
        double step = Terrain.DX; // 与采样对齐，裂缝边缘才不漏缝
        double x = Math.floor(left / step) * step;
        crevasses(g, left, right, step, bottom);
        while (x < right) {
            while (x < right && w.ter.gap(x)) x += step;
            if (x >= right) break;
            double from = x, to = from;
            while (to < right && !w.ter.gap(to + step)) to += step;
            if (to == from) to = from + 1;
            solid(g, from, to, step, bottom);
            x = to + step;
        }
    }

    private int vert(int v, float x, float y, int c) {
        xy[v * 2] = x;
        xy[v * 2 + 1] = y;
        sc[v] = c;
        return v + 1;
    }

    private void solid(Gfx g, double from, double to, double step, float bottom) {
        int n = (int) Math.ceil((to - from) / step) + 1;
        if (n > 370) n = 370;
        s.reset();
        s.move(X(from), bottom);
        float minY = bottom;
        for (int i = 0; i < n; i++) {
            double x = Math.min(to, from + i * step);
            float y = Y(w.ter.y(x));
            minY = Math.min(minY, y);
            s.line(X(x), y);
        }
        s.line(X(to), bottom).close();
        rgb(0, col[SNOW]);
        rgb(3, col[SHADE]);
        u[6] = (float) (camX % 102400);
        u[7] = (float) (camY - Level.BASE * camX);
        g.effect(Shaders.SNOW, s, X(from), minY, X(to), bottom, u, a.noise);

        int shade = col[SHADE], ink = col[INK];
        int deep = Col.mix(shade, col[NEAR], 0.55f);
        // 雪沿下的一抹淡影
        int v = 0;
        for (int i = 0; i < n; i++) {
            double x = Math.min(to, from + i * step);
            float y = Y(w.ter.y(x));
            v = vert(v, X(x), y + 2, Col.a(shade, 0.72f));
            v = vert(v, X(x), y + 34 + 30 * Noise.value((float) (x / 170), 3.5f, 2), Col.a(shade, 0));
        }
        g.strip(xy, sc, v);
        // 深处渐浓
        v = 0;
        for (int i = 0; i < n; i++) {
            double x = Math.min(to, from + i * step);
            float y = Y(w.ter.y(x)) + 96 + 110 * Noise.value((float) (x / 310), 8.5f, 4)
                    + 34 * Noise.value((float) (x / 70), 1.5f, 5);
            v = vert(v, X(x), y, Col.a(deep, 0));
            v = vert(v, X(x), y + 70, Col.a(deep, 0.42f));
        }
        g.strip(xy, sc, v);
        v = 0;
        for (int i = 0; i < n; i++) {
            double x = Math.min(to, from + i * step);
            float y = Y(w.ter.y(x)) + 96 + 110 * Noise.value((float) (x / 310), 8.5f, 4)
                    + 34 * Noise.value((float) (x / 70), 1.5f, 5);
            v = vert(v, X(x), y + 70, Col.a(deep, 0.42f));
            v = vert(v, X(x), Math.max(y + 71, bottom), Col.a(col[NEAR], 0.62f));
        }
        g.strip(xy, sc, v);

        strokes(g, from, to);

        // 雪面的墨线：粗细浓淡随笔势变化，提笔处飞白
        int line = Col.mix(ink, col[NEAR], 0.55f);
        v = 0;
        s2.reset();
        for (int i = 0; i < n; i++) {
            double x = Math.min(to, from + i * step);
            float y = Y(w.ter.y(x));
            float press = Noise.value((float) (x / 170), 0.5f, 7);
            float fine = Noise.value((float) (x / 27), 0.5f, 9);
            float end = (float) Math.min(1, Math.min(x - from, to - x) / 40);
            float wd = (1.6f + 6.2f * press * press + 1.2f * fine) * (0.45f + 0.55f * end);
            float al = 0.5f + 0.42f * Noise.smooth(0.25f, 0.75f, press * 0.7f + fine * 0.3f);
            v = vert(v, X(x), y - wd * 0.25f, Col.a(line, al));
            v = vert(v, X(x), y + wd * 0.75f, Col.a(line, al * 0.45f));
            if (i == 0) s2.move(X(x), y);
            else s2.line(X(x), y);
        }
        g.strip(xy, sc, v);
        g.stroke(s2, 1.3f, Col.a(line, 0.78f)); // 抗锯齿的细边
        // 复笔
        v = 0;
        for (int i = 0; i < n; i++) {
            double x = Math.min(to, from + i * step);
            float y = Y(w.ter.y(x)) + 9 + 8 * Noise.value((float) (x / 90), 4.5f, 11);
            float on = Noise.smooth(0.46f, 0.72f, Noise.value((float) (x / 130), 2.5f, 13));
            v = vert(v, X(x), y - 1.1f * on, Col.a(ink, 0.3f * on));
            v = vert(v, X(x), y + 1.6f * on, Col.a(ink, 0));
        }
        g.strip(xy, sc, v);
    }

    /** 皴笔、枯草、苔点 */
    private void strokes(Gfx g, double from, double to) {
        double cell = 76;
        int ink = col[INK];
        for (long k = (long) Math.floor(from / cell); k * cell < to; k++) {
            double px = k * cell + Rng.hash(k * 19) * 50;
            if (px < from + 8 || px > to - 60) continue;
            float h = Rng.hash(k * 23);
            if (h < 0.7f) {
                float depth = 16 + Rng.hash(k * 29) * 130;
                float len = 18 + Rng.hash(k * 31) * 54;
                float x0 = X(px), y0 = Y(w.ter.y(px)) + depth;
                float x1 = X(px + len), y1 = Y(w.ter.y(px + len)) + depth + 3;
                float mx = (x0 + x1) / 2, my = (y0 + y1) / 2;
                float wd = 1.4f + Rng.hash(k * 37) * 2.8f;
                float al = 0.3f * (1 - depth / 200);
                int c = Col.a(ink, al);
                int v = vert(0, x0, y0, c);
                v = vert(v, mx, my - wd * 0.5f, c);
                v = vert(v, mx, my + wd * 0.5f, Col.a(ink, al * 0.3f));
                v = vert(v, x1, y1, Col.a(ink, 0));
                g.strip(xy, sc, v);
            }
            if (Rng.hash(k * 41) < 0.16f) {
                float x0 = X(px), y0 = Y(w.ter.y(px)) + 3;
                int c = Col.a(Col.mix(ink, 0xFF8A6A3E, 0.6f), 0.85f);
                float sway = (float) Math.sin(t * 2.2f + k) * 2.5f;
                for (int i = 0; i < 6; i++) {
                    float dx = (Rng.hash(k * 43 + i) - 0.5f) * 26;
                    float len = 9 + Rng.hash(k * 47 + i) * 15;
                    g.line(x0 + dx * 0.2f, y0, x0 + dx + sway, y0 - len, 1.3f, c);
                }
            }
            if (Rng.hash(k * 53) < 0.22f) {
                float x0 = X(px + 20), y0 = Y(w.ter.y(px + 20)) + 8 + Rng.hash(k * 59) * 24;
                for (int i = 0; i < 3; i++) {
                    g.circle(x0 + Rng.hash(k * 61 + i) * 22, y0 + Rng.hash(k * 67 + i) * 9,
                            1.2f + Rng.hash(k * 71 + i) * 2, Col.a(ink, 0.55f));
                }
            }
        }
    }

    private void crevasses(Gfx g, double left, double right, double step, float bottom) {
        double x = Math.floor(left / step) * step;
        int ink = col[INK];
        while (x < right) {
            while (x < right && !w.ter.gap(x)) x += step;
            if (x >= right) break;
            double from = x - step; // 唇口是最后一个实心采样点
            while (x < right + 500 && w.ter.gap(x)) x += step;
            double to = x;
            float ax = X(from), bx = X(to), ay = Y(w.ter.y(from - 3)), by = Y(w.ter.y(to + 3));
            float top = Math.min(ay, by);
            // 渊：上青下墨
            int ice = Col.mix(col[MID], 0xFF5C8FA8, 0.55f);
            int v = 0;
            for (int i = 0; i <= 4; i++) {
                float q = i / 4f;
                float cx = ax + (bx - ax) * q;
                float lip = ay + (by - ay) * q + 22 + (float) Math.sin(q * Math.PI) * 20;
                v = vert(v, cx, lip, Col.a(ice, 0.45f));
                v = vert(v, cx, lip + 130, Col.a(Col.mix(ice, ink, 0.6f), 0.92f));
            }
            g.strip(xy, sc, v);
            v = 0;
            for (int i = 0; i <= 4; i++) {
                float q = i / 4f;
                float cx = ax + (bx - ax) * q;
                float lip = ay + (by - ay) * q + 152 + (float) Math.sin(q * Math.PI) * 20;
                v = vert(v, cx, lip, Col.a(Col.mix(ice, ink, 0.6f), 0.92f));
                v = vert(v, cx, bottom, Col.a(ink, 0.96f));
            }
            g.strip(xy, sc, v);
            // 两侧冰壁：枯笔直下
            for (int side = -1; side <= 1; side += 2) {
                float wx = side < 0 ? ax : bx, wy = side < 0 ? ay : by;
                v = 0;
                for (int i = 0; i <= 12; i++) {
                    float y = wy + i * 22;
                    float jag = (Noise.value(i * 0.8f, (float) (from % 997) + side, 3) - 0.5f) * 20;
                    float in = -side * (6 + i * 1.4f + jag);
                    if (i == 0) in = 0;
                    v = vert(v, wx + side * 2, y, Col.a(col[SNOW], 1 - i / 13f));
                    v = vert(v, wx + in, y, Col.a(Col.mix(col[SNOW], col[SHADE], 0.7f), 1 - i / 13f));
                }
                g.strip(xy, sc, v);
                v = 0;
                for (int i = 0; i <= 12; i++) {
                    float y = wy + i * 22;
                    float jag = (Noise.value(i * 0.8f, (float) (from % 997) + side, 3) - 0.5f) * 20;
                    float in = -side * (6 + i * 1.4f + jag);
                    if (i == 0) in = 0;
                    float wd = 1.2f + 3.4f * Noise.value(i * 1.7f, side * 5f, 6) * (1 - i / 16f);
                    v = vert(v, wx + in - wd * 0.5f, y, Col.a(ink, 0.85f - i * 0.05f));
                    v = vert(v, wx + in + wd * 0.5f, y, Col.a(ink, 0.6f - i * 0.04f));
                }
                g.strip(xy, sc, v);
            }
            // 寒气
            for (int i = 0; i < 4; i++) {
                float ph = (t * 0.25f + i * 0.25f) % 1f;
                float cx = ax + (bx - ax) * (0.2f + 0.2f * i);
                a.puff.at(g, cx, top + 120 - ph * 80, 0, 1.1f, 0.8f, Col.a(col[SNOW], 0.28f * (float) Math.sin(ph * Math.PI)));
            }
        }
    }

    // ---------------------------------------------------------------- 物件

    private void objects(Gfx g) {
        double left = camX - 520, right = camX + viewW / zoom + 220;
        for (int i = 0; i < w.ents.size(); i++) {
            Entity e = w.ents.get(i);
            if (e.dead || e.right() < left || e.x > right) continue;
            if (e.type == Entity.CABIN) cabin(g, e);
            else if (e.type == Entity.FLAGS) flags(g, e);
        }
        for (int i = 0; i < w.ents.size(); i++) {
            Entity e = w.ents.get(i);
            if (e.dead || e.x < left || e.x > right) continue;
            if (e.type == Entity.CABIN || e.type == Entity.FLAGS) continue;
            float x = X(e.x), y = Y(e.y);
            float slope = (float) Math.toDegrees(w.ter.angle(e.x));
            int tint = col[TINT];
            switch (e.type) {
                case Entity.ROCK: {
                    float k = e.r / 29f;
                    a.rocks[(int) (e.seed * 3) % 3].at(g, x, y, slope, k, k, tint);
                    break;
                }
                case Entity.STUMP: {
                    float k = e.r / 23f;
                    a.stump.at(g, x, y, slope, k, k, tint);
                    break;
                }
                case Entity.SNOWMAN:
                    shadow(g, x, y, 30);
                    a.snowmen[(int) (e.seed * 3) % 3].at(g, x, y + 2, (float) Math.sin(t * 1.7f + e.seed * 9) * 2.2f,
                            0.9f, 0.9f, tint);
                    break;
                case Entity.BELL: {
                    float ph = t * 4.2f + e.seed * 3;
                    a.glow.at(g, x, y, 0, 0.62f, 0.62f, Col.a(0xFFF2B33D, 0.55f));
                    float swing = (float) Math.sin(ph) * 16;
                    g.save();
                    g.translate(x, y - 15 + (float) Math.sin(ph * 0.5f) * 2);
                    g.rotate(swing);
                    g.translate(0, 15);
                    a.bell.draw(g, tint);
                    g.restore();
                    break;
                }
                case Entity.MOUNT:
                    wildMount(g, e, x, y, slope);
                    break;
                case Entity.POWER:
                    power(g, e, x, y);
                    break;
                default:
                    break;
            }
        }
    }

    private void shadow(Gfx g, float x, float y, float rad) {
        a.glow.at(g, x, y + 3, 0, rad / 22f, rad / 90f, Col.a(col[NEAR], 0.55f));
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
            a.puff.at(g, cx, cy, ph * 90, k, k, Col.a(col[MID], 0.34f * (1 - ph) * Math.min(1, ph * 6)));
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

    private static final int[] FLAG_COLORS = {0xFF2F6E8E, 0xFFF6F1E4, 0xFFC63A2B, 0xFF3E8265, 0xFFD9A036};

    private void flags(Gfx g, Entity f) {
        float x0 = X(f.x), x1 = X(f.x2);
        float y0 = Y(f.y), y1 = Y(f.y2);
        int ink = col[INK];
        for (int side = 0; side < 2; side++) {
            float x = side == 0 ? x0 : x1, y = side == 0 ? y0 : y1;
            float gy = Y(w.ter.y(side == 0 ? f.x : f.x2));
            int v = vert(0, x - 5.5f, gy + 8, Col.a(0xFF4A3022, 1));
            v = vert(v, x + 5.5f, gy + 8, ink);
            v = vert(v, x - 3, y - 20, Col.a(0xFF6A4830, 1));
            v = vert(v, x + 3, y - 20, ink);
            g.strip(xy, sc, v);
            a.puff.at(g, x, y - 22, 0, 0.3f, 0.22f, col[SNOW]);
            g.line(x, y - 16, x + 2 + (float) Math.sin(t * 6 + side) * 3, y + 6, 3, 0xFFC63A2B);
        }
        int n = (int) ((f.x2 - f.x) / 42);
        for (int i = 0; i < n; i++) {
            double px = f.x + (f.x2 - f.x) * (i + 0.5) / n;
            float x = X(px), y = Y(f.lineY(px));
            float flut = (float) Math.sin(t * 8 + i * 1.7f) * 5;
            int c = Col.mul(FLAG_COLORS[i % FLAG_COLORS.length], col[TINT]);
            int v = vert(0, x - 12, y + 2, c);
            v = vert(v, x + 12, y + 3, c);
            v = vert(v, x - 9 + flut * 0.5f, y + 20, c);
            v = vert(v, x + 8 + flut * 0.5f, y + 21, Col.mix(c, ink, 0.22f));
            v = vert(v, x - 5 + flut, y + 33, c);
            g.strip(xy, sc, v);
            g.line(x - 12, y + 2, x - 6 + flut, y + 32, 1, Col.a(ink, 0.5f));
        }
        int v = 0;
        for (int i = 0; i <= 28; i++) {
            double px = f.x + (f.x2 - f.x) * i / 28;
            float x = X(px), y = Y(f.lineY(px));
            float wd = 3.4f + 2.6f * Noise.value(i * 0.7f, 1.5f, 8);
            v = vert(v, x, y - wd * 0.5f, ink);
            v = vert(v, x, y + wd * 0.5f, Col.a(ink, 0.8f));
        }
        g.strip(xy, sc, v);
    }

    private void wildMount(Gfx g, Entity e, float x, float y, float slope) {
        float ph = t * 9 + e.seed * 7;
        float pulse = 0.5f + 0.5f * (float) Math.sin(t * 5);
        a.glow.at(g, x, y - 46, 0, 3.6f, 2.9f, Col.a(0xFFE8552F, 0.3f + 0.2f * pulse));
        shadow(g, x, y, 52);
        g.save();
        g.translate(x, y);
        g.rotate(slope);
        int tint = col[TINT];
        switch (e.kind) {
            case Player.YAK:
                Rig.yak(g, a, ph, true, t, tint);
                break;
            case Player.HARE:
                Rig.hare(g, a, ph, true, true, t, tint);
                break;
            case Player.WOK:
                Rig.wokBack(g, a, 0, tint);
                Rig.wokFront(g, a, 0, t, tint);
                break;
            default:
                g.line(0, 0, 0, -44, 6, 0xFF54382A);
                g.translate(0, -78);
                g.rotate((float) Math.sin(t * 3) * 8);
                g.scale(0.66f, 0.66f);
                Rig.kite(g, a, t, tint);
                break;
        }
        g.restore();
        // 朱砂指示
        float ay = y - 138 - pulse * 10 - (e.kind == Player.KITE ? 14 : 0);
        int v = vert(0, x - 11, ay, 0xFFC63A2B);
        v = vert(v, x, ay + 15, 0xFFC63A2B);
        v = vert(v, x, ay + 4, 0xFFC63A2B);
        v = vert(v, x + 11, ay, 0xFFC63A2B);
        g.strip(xy, sc, v);
    }

    private void power(Gfx g, Entity e, float x, float y) {
        float ph = t * 2.6f + e.seed * 6;
        y += (float) Math.sin(ph) * 6;
        a.glow.at(g, x, y, 0, 1.6f, 1.6f, Col.a(0xFFE8552F, 0.35f));
        g.circle(x, y, 23, Col.a(0xFFFBF8F1, 0.94f));
        a.enso.at(g, x, y, t * 46, 0.42f, 0.42f, col[INK]);
        Sprite item = e.kind == Entity.MAGNET ? a.magnet : e.kind == Entity.SHIELD ? a.jade : a.bowl;
        float dy = e.kind == Entity.SOUP ? -2 : e.kind == Entity.SHIELD ? -3 : 0;
        item.at(g, x, y + dy, (float) Math.sin(ph * 0.7f) * 7, 0.92f, 0.92f, 0xFFFFFFFF);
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
            Rig.kite(g, a, t, tint);
        } else {
            g.translate(X(x), Y(w.ter.y(x)) - (w.departKind == Player.WOK ? w.departT * 90 : 0));
            g.rotate((float) Math.toDegrees(w.ter.angle(x)));
            if (w.departKind == Player.YAK) Rig.yak(g, a, t * 14, true, t, tint);
            else if (w.departKind == Player.HARE) Rig.hare(g, a, t * 16, true, true, t, tint);
            else {
                g.translate(0, -18);
                g.rotate(w.departT * 420);
                g.translate(0, 18);
                Rig.wokBack(g, a, w.departT * 9, tint);
                Rig.wokFront(g, a, w.departT * 9, t, tint);
            }
        }
        g.restore();
    }

    // ---------------------------------------------------------------- 主角与特效

    private void blots(Gfx g) {
        for (int i = 0; i < BLOTS; i++) {
            float age = bage[i];
            if (age > 1.5f) continue;
            float grow = 1 - (float) Math.pow(1 - Math.min(1, age / 0.22f), 3);
            float al = 1 - Noise.smooth(0.35f, 1.5f, age);
            float k = bsize[i] * (0.45f + 0.55f * grow) * (1 + age * 0.1f);
            a.splats[bkind[i]].at(g, X(bx[i]), Y(by[i]), brot[i], k, k, Col.a(bcol[i], al * 0.8f));
        }
    }

    private void trailStroke(Gfx g) {
        if (trailN < 3) return;
        int v = 0;
        for (int i = 0; i < trailN; i++) {
            int j = Math.max(0, i - 1), k = Math.min(trailN - 1, i + 1);
            float dx = (float) (tx[k] - tx[j]), dy = (float) (ty[k] - ty[j]);
            float d = (float) Math.sqrt(dx * dx + dy * dy) + 1e-3f;
            float q = i / (float) (TRAIL - 1);
            float wd = (w.boost > 0 ? 17 : 9) * (float) Math.sin(Math.PI * Math.min(1, q * 0.85f + 0.12f));
            float fray = 0.8f + 0.4f * Noise.value(i * 1.3f, t * 9, 2);
            float x = X(tx[i]), y = Y(ty[i]);
            v = vert(v, x - dy / d * wd * fray, y + dx / d * wd * fray, Col.a(trailCol, 0.72f * (1 - q)));
            v = vert(v, x + dy / d * wd * 0.55f, y - dx / d * wd * 0.55f, Col.a(trailCol, 0.2f * (1 - q)));
        }
        g.strip(xy, sc, v);
    }

    private void player(Gfx g) {
        Player p = w.p;
        float px = X(p.x), py = Y(p.y);
        if (p.grounded && !w.over && p.mount != Player.KITE) {
            shadow(g, px, py, p.mount == Player.NONE ? 30 : 56);
        } else if (!w.ter.gap(p.x) && !w.over) {
            float gy = Y(w.ter.y(p.x));
            float near = 1 - Math.min(1, (gy - py) / 360);
            shadow(g, px, gy, 14 + 22 * near);
        }
        if (w.boost > 0) {
            float k = 3.6f + (float) Math.sin(t * 20) * 0.25f;
            a.glow.at(g, px, py - 36, 0, k, k * 0.8f, Col.a(0xFFF2B33D, 0.6f));
        }
        if (w.magnet > 0) {
            float q = (t * 1.5f) % 1f;
            float k = (100 * (1 - q) + 30) / 60f;
            a.enso.at(g, px, py - 34, t * 90, k, k, Col.a(0xFFC63A2B, q * 0.6f));
        }
        boolean blink = p.invuln > 0 && p.tumble <= 0 && w.boost <= 0 && ((int) (t * 13) & 1) == 0;
        rig.draw(g, a, w, px, py, camX, camY, col[TINT], blink);
        if (w.shield && !w.over) {
            float k = (p.mount == Player.YAK ? 96 : 60) / 60f;
            float cy = py - 36;
            a.glow.at(g, px, cy, 0, k * 2.1f, k * 2.1f, Col.a(0xFF3E8CA8, 0.28f));
            a.enso.at(g, px, cy, t * 70, k, k, Col.a(0xFF2F6E8E, 0.75f + 0.2f * (float) Math.sin(t * 4)));
        }
        if (p.tumble > 0 && !rig.crashing() || p.tumble > 0 && p.tumble < 0.5f) {
            for (int i = 0; i < 2; i++) {
                float an = t * 6 + i * 3.14159f;
                a.curls[i].at(g, px + (float) Math.cos(an) * 24, py - 92 + (float) Math.sin(an) * 7, t * 300, 0.15f, 0.15f,
                        col[INK]);
            }
        }
    }

    private void particles(Gfx g) {
        Fx f = w.fx;
        int shade = col[SHADE];
        for (int i = 0; i < Fx.MAX; i++) {
            if (f.life[i] <= 0) continue;
            float al = f.life[i] / f.max[i];
            float x = X(f.x[i]), y = Y(f.y[i]);
            int c = f.color[i];
            switch (f.type[i]) {
                case Fx.SNOW: {
                    float rr = f.size[i] * (0.45f + 0.55f * al);
                    float fade = Math.min(1, al * 1.7f);
                    g.circle(x + 1.2f, y + 1.6f, rr, Col.a(shade, fade * 0.75f));
                    g.circle(x, y, rr * 0.82f, Col.a(col[FLAKE], fade));
                    break;
                }
                case Fx.SPARK:
                    g.line(x, y, x - f.vx[i] * 0.02f, y - f.vy[i] * 0.02f, f.size[i] * 0.8f, Col.a(c, al));
                    break;
                case Fx.GOLD:
                case Fx.STAR: {
                    float k = f.size[i] * (0.6f + al) / 7f;
                    a.fleck.at(g, x, y, i * 47, k, k * 0.8f, Col.a(c == 0xFFFFFFFF ? col[SHADE] : c, Math.min(1, al * 1.5f)));
                    break;
                }
                case Fx.DEBRIS: {
                    float k = f.size[i] / 6f;
                    a.fleck.at(g, x, y, f.life[i] * 640 + i * 31, k * 1.4f, k * 0.8f,
                            Col.a(c == 0xFFFFFFFF ? col[SHADE] : Col.mix(c, col[INK], 0.35f), Math.min(1, al * 2)));
                    break;
                }
                case Fx.PUFF: {
                    float k = f.size[i] / 22f;
                    a.puff.at(g, x + 3, y + 4, i * 61, k, k, Col.a(shade, al * 0.55f));
                    a.puff.at(g, x, y, i * 61 + 40, k * 0.92f, k * 0.92f, Col.a(col[FLAKE], al * 0.92f));
                    break;
                }
                case Fx.RING: {
                    float k = f.size[i] / 60f;
                    a.enso.at(g, x, y, i * 40 + al * 90, k, k * 0.78f, Col.a(c == 0xFFFFFFFF ? col[INK] : c, al * 0.9f));
                    break;
                }
                default:
                    break;
            }
        }
    }

    // ---------------------------------------------------------------- 雪崩

    private static float waveHeight(float d, float h) {
        return h * (1 - (float) Math.exp(-Math.max(0, d + 30) / 150f));
    }

    private float groundAt(float x) {
        return Y(w.ter.y(camX + x));
    }

    private void avalanche(Gfx g) {
        if (!w.running) return;
        float front = X(w.ax);
        if (front < -190) return;
        front = Math.min(front, viewW / zoom + 520);
        float bottom = H / zoom + 120;
        float gy = groundAt(front);
        float slope = (float) ((w.ter.y(camX + front) - w.ter.y(camX + front - 420)) / 420);
        float height = 370;
        float left = -120;
        u[0] = front;
        u[1] = gy;
        u[2] = slope;
        u[3] = t % 512;
        rgb(4, Col.mix(col[SNOW], col[PAPER], 0.25f));
        rgb(7, Col.mix(col[NEAR], col[INK], 0.45f));
        u[10] = height;
        float top = Math.min(gy - slope * (front - left), gy) - height - 120;
        g.effect(Shaders.AVALANCHE, null, left, Math.max(-80, top), front + 130, bottom, u, a.noise);

        // 浪头上翻卷的云纹
        int ink = Col.mix(col[NEAR], col[INK], 0.45f);
        for (int i = 0; i < 11; i++) {
            float d = 6 + i * 31 + Rng.hash(i * 3L) * 26;
            float x = front - d + (float) Math.sin(t * 3.1f + i * 2) * 12;
            if (x < left) continue;
            float y = groundAt(x) - waveHeight(d, height) * (i % 3 == 2 ? 0.45f : 0.9f) + (float) Math.sin(t * 4 + i) * 12 + 14;
            float k = 0.55f + 0.75f * Rng.hash(i * 7L);
            float dir = i % 2 == 0 ? 1 : -1;
            a.curls[i % 2].at(g, x, y, t * 130 * dir + i * 50, k, k, Col.a(ink, 0.55f - i * 0.025f));
        }
        // 溅出的雪沫与墨点
        for (int i = 0; i < 16; i++) {
            float q = (t * (0.9f + 0.6f * Rng.hash(i * 9L)) + Rng.hash(i * 41L)) % 1f;
            float x = front - 40 + q * (110 + 160 * Rng.hash(i * 43L));
            float y = groundAt(x) - (float) Math.sin(q * Math.PI) * (20 + 150 * Rng.hash(i * 47L)) - 8;
            float rr = (3 + 8 * Rng.hash(i * 53L)) * (1 - q * 0.5f);
            if (i % 3 == 0) {
                a.fleck.at(g, x, y, q * 500, rr / 8, rr / 8, Col.a(ink, 0.75f * (1 - q)));
            } else {
                g.circle(x + 1.5f, y + 2, rr, Col.a(col[SHADE], 0.8f * (1 - q)));
                g.circle(x, y, rr * 0.82f, Col.a(col[FLAKE], 1 - q * 0.7f));
            }
        }
    }

    private void speedLines(Gfx g) {
        for (int i = 0; i < 12; i++) {
            float q = (t * (1.9f + Rng.hash(i * 3L)) + Rng.hash(i * 7L)) % 1f;
            float x = viewW * (1.2f - q * 1.45f);
            float y = H * Rng.hash(i * 11L);
            float k = 1.2f + 2.2f * Rng.hash(i * 13L);
            a.swoosh.at(g, x, y, 22, k, 0.45f, Col.a(col[INK], 0.34f * (float) Math.sin(q * Math.PI)));
        }
    }
}
