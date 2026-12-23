package io.github.capsopasme.snowyhitch.game;

/**
 * 世界画面：背景是水墨（宣纸天空、三层远山、云气，着色器见 {@link Shaders}），
 * 前景是 2D 涂鸦（粗墨线雪坡、岩壁、物件、角色、云朵雪崩）。设计高度固定 720。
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

    private final Shape s = new Shape(4096), s2 = new Shape(4096);
    private boolean title;
    private final float[] u = new float[Shaders.U];
    private static final int STRIP = 960;
    private final float[] xy = new float[STRIP * 2];
    private final int[] sc = new int[STRIP];
    // 地表折线
    private static final int OUT = 460;
    private final double[] ox = new double[OUT], oy = new double[OUT];
    private static final int INKC = 0xFF2D2D26;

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
        this.title = title;
        viewW = width;
        t += dt;
        Player p = w.p;
        palette(w.running ? w.meters() : 0);
        if (w.shake > lastShake) cam.shake((w.shake - lastShake) * 0.85f);
        lastShake = w.shake;
        rig.night = night;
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
                trailCol = w.boost > 0 ? 0xFFFFB521 : p.stomping ? 0xFF5B93F0 : rig.soulColor;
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
        particles(g); // 扬起的雪沫垫在主角身后，别盖住轮廓
        player(g);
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
        int tint = Col.a(col[NEAR], 0.46f);
        for (int i = 0; i < n; i++) {
            int k = first + i;
            // 成簇：大部分格子空着
            if (Rng.hash((k >> 2) * 911L + 5) < 0.42f) continue;
            if (Rng.hash(k * 101L + 7) < 0.3f) continue;
            float x = k * step - off + Rng.hash(k * 7L + 3) * step * 0.7f;
            float y = ridge(k, base) + 5 + Rng.hash(k * 13L) * 10;
            float scale = 0.26f + 0.24f * Rng.hash(k * 53L + 9);
            inkPine(g, x, y, 92 * scale + 10, k, tint);
        }
    }

    /** 远处的小松树剪影 */
    private void inkPine(Gfx g, float x, float y, float h, int k, int color) {
        s2.reset();
        s2.move(x, y - h);
        int tiers = 4;
        for (int i = 1; i <= tiers; i++) {
            float q = i / (float) tiers;
            float half = h * (0.07f + 0.2f * q) * (0.85f + 0.3f * Rng.hash(k * 31L + i));
            s2.line(x + half, y - h * (1 - q) * 0.9f - h * 0.08f);
            if (i < tiers) s2.line(x + half * 0.36f, y - h * (1 - q) * 0.9f - h * 0.1f);
        }
        s2.line(x + h * 0.04f, y - h * 0.08f).line(x + h * 0.04f, y + 3).line(x - h * 0.04f, y + 3)
                .line(x - h * 0.04f, y - h * 0.08f);
        for (int i = tiers; i >= 1; i--) {
            float q = i / (float) tiers;
            float half = h * (0.07f + 0.2f * q) * (0.85f + 0.3f * Rng.hash(k * 37L + i));
            if (i < tiers) s2.line(x - half * 0.36f, y - h * (1 - q) * 0.9f - h * 0.1f);
            s2.line(x - half, y - h * (1 - q) * 0.9f - h * 0.08f);
        }
        s2.close();
        g.fill(s2, color);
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
                        Col.a(fg(0xFFDCEBF2), j == 0 ? 0.95f : 0.8f));
            }
        }
    }

    // ---------------------------------------------------------------- 雪坡

    /** 前景色随昼夜变化 */
    private int fg(int color) {
        return Col.mul(color, col[TINT]);
    }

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

    private final double[] cliffX = new double[12];
    private final float[] cliffH = new float[12], lifts = new float[OUT];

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

    private void solid(Gfx g, double from, double to, float bottom) {
        int n = w.ter.outline(from, to, ox, oy);
        // 底色：贴着地表的浅蓝，往下渐深
        s.reset();
        s.move(X(from), bottom);
        for (int i = 0; i < n; i++) s.line(X(ox[i]), Y(oy[i]));
        s.line(X(to), bottom).close();
        g.fill(s, fg(0xFFCBE5F6));
        // 断崖两侧的地表高度差很多，深浅直接跟着地表走会在崖下切出一条直边：
        // lift 是“刚掉下来还没缓过来”的高度，让明暗从崖上那一侧慢慢过渡下去
        int cliffs = 0;
        for (double at = from - 800, l; cliffs < cliffX.length && (l = w.ter.ledge(at, to)) >= 0; at = l + Terrain.DX) {
            cliffX[cliffs] = l;
            cliffH[cliffs++] = (float) (w.ter.y(l) - w.ter.y(l - 0.01));
        }
        for (int i = 0; i < n; i++) {
            float lift = 0;
            boolean upper = i + 1 < n && ox[i + 1] == ox[i];
            for (int c = 0; c < cliffs; c++) {
                double past = ox[i] - cliffX[c];
                if (past > -0.001 && !(upper && past < 0.001)) lift += Math.max(0, cliffH[c] - (float) past * 0.5f);
            }
            lifts[i] = lift;
        }
        int v = 0;
        for (int i = 0; i < n; i++) {
            float x = X(ox[i]), y = Y(oy[i]);
            v = vert(v, x, y, Col.mix(fg(0xFFEFF8FF), fg(0xFFCBE5F6), Math.min(1, lifts[i] / 150)));
            v = vert(v, x, y + 150, fg(0xFFCBE5F6));
        }
        g.strip(xy, sc, v);
        v = 0;
        for (int i = 0; i < n; i++) {
            float x = X(ox[i]), y = Y(oy[i]);
            float start = y - lifts[i] + 190, top = Math.max(y, start);
            float deep = Math.min(1, (top - start) / 230);
            v = vert(v, x, top, Col.a(fg(0xFF8FB6DC), deep));
            v = vert(v, x, Math.max(top + 1, start + 230), fg(0xFF8FB6DC));
        }
        g.strip(xy, sc, v);
        gridPaper(g, from, to, n, bottom);
        doodles(g, from, to, n);
        snowCap(g, n);
        for (int i = 1; i < n; i++) {
            if (ox[i] == ox[i - 1] && oy[i] - oy[i - 1] > 20) cliff(g, ox[i], oy[i - 1], oy[i], from, n, bottom);
        }
        outline(g, n);
        tufts(g, from, to, n);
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
        double cell = 150;
        int c = Col.a(fg(0xFF5E86AE), 0.62f);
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
        double cell = 230;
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
            if (e.type == Entity.ROCK || e.type == Entity.STUMP) shadow(g, x, y, e.r * 1.4f);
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
                    a.glow.at(g, x, y, 0, 0.7f, 0.7f, Col.a(0xFFFFD34D, 0.7f));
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
        a.glow.at(g, x, y + 4, 0, rad / 22f, rad / 90f, Col.a(fg(0xFF35507A), 0.5f));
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
        a.glow.at(g, x, y - 46, 0, 3.6f, 2.9f, Col.a(0xFFFFD34D, 0.45f + 0.25f * pulse));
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
                g.line(0, 0, 0, -44, 9, fg(INKC));
                g.line(0, 0, 0, -44, 5, fg(0xFFB57F4C));
                g.translate(0, -78);
                g.rotate((float) Math.sin(t * 3) * 8);
                g.scale(0.66f, 0.66f);
                Rig.kite(g, a, t, tint);
                break;
        }
        g.restore();
        // 指示箭头
        float ay = y - 140 - pulse * 10 - (e.kind == Player.KITE ? 14 : 0);
        s2.reset();
        s2.move(x - 7, ay - 14).line(x + 7, ay - 14).line(x + 7, ay).line(x + 16, ay).line(x, ay + 18)
                .line(x - 16, ay).line(x - 7, ay).close();
        g.fill(s2, 0xFFFF6A55);
        g.stroke(s2, 3, INKC);
        g.line(x - 3, ay - 10, x - 3, ay - 2, 2.6f, 0xFFFFFFFF);
    }

    private void power(Gfx g, Entity e, float x, float y) {
        float ph = t * 2.6f + e.seed * 6;
        y += (float) Math.sin(ph) * 6;
        a.glow.at(g, x, y, 0, 1.7f, 1.7f, Col.a(0xFFFFD34D, 0.55f));
        g.circle(x, y, 27, INKC);
        g.circle(x, y, 24, 0xFFFFFFFF);
        a.ring.at(g, x, y, t * 46, 0.5f, 0.5f, 0xFF5CC0EC);
        Sprite item = e.kind == Entity.MAGNET ? a.magnet : e.kind == Entity.SHIELD ? a.amulet : a.bowl;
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
            shadow(g, px, py, p.mount == Player.NONE ? 40 : 60);
        } else if (!w.ter.gap(p.x) && !w.over) {
            float gy = Y(w.ter.y(p.x));
            float near = 1 - Math.min(1, (gy - py) / 360);
            shadow(g, px, gy, 18 + 26 * near);
        }
        if (w.boost > 0) {
            float k = 4.2f + (float) Math.sin(t * 20) * 0.25f;
            a.glow.at(g, px, py - 46, 0, k, k * 0.85f, Col.a(0xFFFFC93D, 0.65f));
        }
        if (w.magnet > 0) {
            float q = (t * 1.5f) % 1f;
            float k = (110 * (1 - q) + 30) / 60f;
            a.ring.at(g, px, py - 46, t * 90, k, k, Col.a(0xFFFF6A55, q * 0.75f));
        }
        boolean blink = p.invuln > 0 && p.tumble <= 0 && w.boost <= 0 && ((int) (t * 13) & 1) == 0;
        rig.draw(g, a, w, px, py, col[TINT], blink, title);
        if (w.shield && !w.over) {
            float k = (p.mount == Player.YAK ? 108 : 72) / 60f;
            float cy = py - 46;
            a.glow.at(g, px, cy, 0, k * 2.1f, k * 2.1f, Col.a(0xFF5CC0EC, 0.3f));
            a.ring.at(g, px, cy, t * 70, k, k, Col.a(0xFF5CC0EC, 0.8f + 0.2f * (float) Math.sin(t * 4)));
        }
        if (p.tumble > 0 && !rig.crashing() || p.tumble > 0 && p.tumble < 0.5f) {
            for (int i = 0; i < 3; i++) {
                float an = t * 6 + i * 2.0944f;
                a.stars[i % 2].at(g, px + (float) Math.cos(an) * 30, py - 112 + (float) Math.sin(an) * 9,
                        (float) Math.sin(an * 2) * 20, 0.24f, 0.24f, 0xFFFFFFFF);
            }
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

    // ---------------------------------------------------------------- 雪崩

    private static float waveHeight(float d, float h) {
        return h * (1 - (float) Math.exp(-Math.max(0, d + 40) / 120f));
    }

    private float groundAt(float x) {
        return Y(w.ter.y(camX + x));
    }

    private static final int PUFFS = 34;
    private final float[] ax = new float[PUFFS], ay = new float[PUFFS], ar = new float[PUFFS];

    /** 云朵一样翻滚的涂鸦雪崩：先整团描墨边，再填白，最后画脸 */
    private void avalanche(Gfx g) {
        if (!w.running) return;
        float front = X(w.ax);
        if (front < -190) return;
        front = Math.min(front, viewW / zoom + 520);
        float bottom = H / zoom + 160;
        float height = 350;
        float left = -140;
        int ink = fg(INKC), white = fg(0xFFFFFFFF), shade = fg(0xFFC4E0F6);
        int n = 0;
        // 浪脊上的云团
        for (int i = 0; i < 22 && n < PUFFS; i++) {
            float d = 34 + i * 52;
            float x = front - d;
            if (x < left - 80) break;
            float roll = t * 3.2f + i * 1.9f;
            ax[n] = x + (float) Math.cos(roll) * 9;
            ay[n] = groundAt(x) - waveHeight(d, height) + (float) Math.sin(roll) * 11 + 26;
            ar[n++] = 40 + 24 * Rng.hash(i * 7L + 1);
        }
        // 浪头从高到低
        for (int i = 0; i < 6 && n < PUFFS; i++) {
            float q = i / 5f;
            float roll = t * 5 + i * 2.3f;
            float x = front - 62 + q * 44;
            ax[n] = x + (float) Math.cos(roll) * 8;
            ay[n] = groundAt(front - 30) - (1 - q) * 112 - 4 + (float) Math.sin(roll) * 7;
            ar[n++] = 30 + 16 * q;
        }
        s.reset();
        s.move(left, bottom);
        s.line(left, groundAt(left) - waveHeight(front - left, height) + 30);
        for (float x = left + 40; x < front - 36; x += 40) {
            s.line(x, groundAt(x) - waveHeight(front - x, height) + 30);
        }
        s.line(front - 36, groundAt(front - 36) - 40);
        for (float x = front - 36; x > left; x -= 60) s.line(x, groundAt(x) + 50);
        s.close();
        for (int i = 0; i < n; i++) g.circle(ax[i], ay[i], ar[i] + 5, ink);
        g.stroke(s, 9, ink);
        g.fill(s, white);
        for (int i = 0; i < n; i++) g.circle(ax[i], ay[i], ar[i], white);
        // 云团内侧的浅蓝卷纹
        for (int i = 0; i < n; i += 2) {
            s2.reset();
            float spin = t * 2.4f + i;
            for (int k = 0; k <= 16; k++) {
                float an = spin + k * 0.36f;
                float rr = ar[i] * (0.22f + 0.45f * k / 16f);
                float x = ax[i] + (float) Math.cos(an) * rr, y = ay[i] + 6 + (float) Math.sin(an) * rr;
                if (k == 0) s2.move(x, y);
                else s2.line(x, y);
            }
            g.stroke(s2, 6, shade);
        }
        // 卷进来的石头和木桩
        for (int i = 0; i < 4; i++) {
            float q = (t * (0.45f + 0.12f * i) + i * 0.29f) % 1f;
            float x = front - 250 + q * 190;
            if (x < left) continue;
            float y = groundAt(x) - 18 - (float) Math.sin(q * Math.PI) * (40 + i * 16);
            g.save();
            g.translate(x, y);
            g.rotate(q * 620 + i * 80);
            g.translate(0, 14);
            if (i % 2 == 0) a.rocks[i % 3].draw(g, col[TINT]);
            else a.stump.draw(g, col[TINT]);
            g.restore();
        }
        face(g, front - 96, groundAt(front - 96) - 160 + (float) Math.sin(t * 6) * 6, ink);
        // 溅出的雪团
        for (int i = 0; i < 14; i++) {
            float q = (t * (0.9f + 0.6f * Rng.hash(i * 9L)) + Rng.hash(i * 41L)) % 1f;
            float x = front - 30 + q * (110 + 160 * Rng.hash(i * 43L));
            float y = groundAt(x) - (float) Math.sin(q * Math.PI) * (20 + 130 * Rng.hash(i * 47L)) - 8;
            float rr = (4 + 8 * Rng.hash(i * 53L)) * (1 - q * 0.5f);
            g.circle(x, y, rr + 2.4f, Col.a(ink, 1 - q * q));
            g.circle(x, y, rr, Col.a(white, 1 - q * q));
        }
    }

    /** 气鼓鼓的表情；主角越近嘴张得越大 */
    private void face(Gfx g, float x, float y, int ink) {
        float near = 1 - Math.min(1, Math.max(0, (float) (w.p.x - w.ax) - 80) / 620);
        for (int side = -1; side <= 1; side += 2) {
            float ex = x + side * 40 + 6;
            g.circle(ex, y, 23, ink);
            g.circle(ex, y, 19, fg(0xFFFFFFFF));
            g.circle(ex + 7, y + 3, 9.5f, ink);
            g.circle(ex + 10, y - 1, 3.4f, fg(0xFFFFFFFF));
            g.line(ex - side * 24, y - 16, ex + side * 21, y - 35, 9, ink);
        }
        float mw = 34 + 14 * near, mh = 18 + 34 * near;
        float mx = x + 14, my = y + 34;
        s2.reset();
        s2.move(mx - mw, my + 6);
        s2.quad(mx, my - 10, mx + mw, my + 2);
        s2.quad(mx + mw * 0.6f, my + mh, mx, my + mh);
        s2.quad(mx - mw * 0.7f, my + mh, mx - mw, my + 6);
        s2.close();
        g.fill(s2, fg(0xFF4A3668));
        g.stroke(s2, 5, ink);
        for (int i = -1; i <= 1; i++) {
            float tx = mx + i * mw * 0.42f;
            s2.reset();
            s2.move(tx - 8, my - 1).line(tx + 8, my - 2).line(tx, my + 9 + 4 * near).close();
            g.fill(s2, fg(0xFFFFFFFF));
            g.stroke(s2, 2.4f, ink);
        }
    }

    private void speedLines(Gfx g) {
        for (int i = 0; i < 12; i++) {
            float q = (t * (1.9f + Rng.hash(i * 3L)) + Rng.hash(i * 7L)) % 1f;
            float x = viewW * (1.2f - q * 1.45f);
            float y = H * Rng.hash(i * 11L);
            float len = 90 + 150 * Rng.hash(i * 13L);
            float al = (float) Math.sin(q * Math.PI);
            g.line(x, y, x + len, y + len * 0.27f, 5, Col.a(INKC, 0.3f * al));
            g.line(x, y, x + len, y + len * 0.27f, 2.4f, Col.a(0xFFFFFFFF, 0.9f * al));
        }
    }
}
