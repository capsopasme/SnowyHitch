package io.github.capsopasme.snowyhitch.game;

/** 世界画面：天空、远山、树林、雪坡、物件、角色、雪崩，以及镜头。设计高度固定 720。 */
final class Scene {
    static final float H = 720;

    // 昼夜四段：清晨、晴昼、暮色、极夜
    private static final int[][] PAL = {
            // skyTop, skyBottom, sun, farMtn, farSnow, midMtn, midSnow, forest, snowTop, snowDeep, night
            {0xFF6D7CCB, 0xFFFFCBA8, 0xFFFFE2B8, 0xFFA9A3D4, 0xFFF9E4E6, 0xFF7E7EB5, 0xFFF1DCE8, 0xFF495889, 0xFFFFF8F5, 0xFFC3CCEE, 0},
            {0xFF3F97E6, 0xFFCDECFD, 0xFFFFF6D8, 0xFF96BCE9, 0xFFFFFFFF, 0xFF6C92C6, 0xFFEEF6FF, 0xFF2E5C7D, 0xFFFFFFFF, 0xFFBAD6F5, 0},
            {0xFF3D2D6C, 0xFFFF9C74, 0xFFFFC27A, 0xFF8D619F, 0xFFFFD2BF, 0xFF61467F, 0xFFE9B3C0, 0xFF352C59, 0xFFFFEAE4, 0xFFB4A0D4, 0},
            {0xFF0A0F2C, 0xFF243A6E, 0xFFEAF2FF, 0xFF2A3C6E, 0xFF7D93C8, 0xFF1D2B56, 0xFF566BA6, 0xFF111B3A, 0xFFC4D2F4, 0xFF46589A, 1},
    };
    private static final float PHASE_METERS = 700, BLEND_METERS = 160;
    private static final float[] AURORA_DEPTH = {1f, 0.66f, 0.38f, 0.17f}, AURORA_ALPHA = {0.045f, 0.06f, 0.08f, 0.11f};

    private final World w;
    private final Art art = new Art();
    private final Shape s = new Shape(1024), s2 = new Shape(1024), s3 = new Shape(512);

    // 当前调色
    int skyTop, skyBot, sunCol, farCol, farSnow, midCol, midSnow, forest, snowTop, snowDeep;
    float night;

    // 镜头
    double camX, camY;
    float zoom = 1;
    private float anchorX = 0.3f;
    private float viewW = 1600;
    private float scroll; // 视差滚动（屏幕单位）
    private double lastPx;
    private float scarfDirX = 0, scarfDirY = 1;
    int scarfColor = 0xFFE3433B;
    private float t;

    Scene(World w) {
        this.w = w;
        palette(0);
    }

    void reset(float width) {
        viewW = width;
        zoom = 1.5f;
        anchorX = 0.28f;
        Player p = w.p;
        camX = p.x - width * anchorX / zoom;
        camY = p.y - H * 0.66f / zoom;
        lastPx = p.x;
        scarfDirX = -0.2f;
        scarfDirY = 1;
        palette(0);
    }

    private void palette(float meters) {
        float f = meters / PHASE_METERS;
        int i = (int) f;
        float within = (f - i) * PHASE_METERS;
        float k = within > PHASE_METERS - BLEND_METERS ? (within - (PHASE_METERS - BLEND_METERS)) / BLEND_METERS : 0;
        int[] a = PAL[i % 4], b = PAL[(i + 1) % 4];
        skyTop = Col.mix(a[0], b[0], k);
        skyBot = Col.mix(a[1], b[1], k);
        sunCol = Col.mix(a[2], b[2], k);
        farCol = Col.mix(a[3], b[3], k);
        farSnow = Col.mix(a[4], b[4], k);
        midCol = Col.mix(a[5], b[5], k);
        midSnow = Col.mix(a[6], b[6], k);
        forest = Col.mix(a[7], b[7], k);
        snowTop = Col.mix(a[8], b[8], k);
        snowDeep = Col.mix(a[9], b[9], k);
        night = a[10] + (b[10] - a[10]) * k;
    }

    void update(float dt, float width, boolean title) {
        viewW = width;
        t += dt;
        Player p = w.p;
        palette(w.running ? w.meters() : 0);

        double g0 = w.ter.y(p.x - 120), g1 = w.ter.y(p.x + 160), g2 = w.ter.y(p.x + 420);
        double ground = (g0 + g1 * 2 + g2) / 4;
        float speed = (float) Math.max(0, p.speed);
        float high = (float) Math.max(0, ground - p.y);
        float tz = 1.2f - clamp((speed - 750) / 900f) * 0.14f - clamp((high - 90) / 460f) * 0.32f;
        if (w.boost > 0) tz -= 0.07f;
        if (title) tz = 1.5f;
        tz = Math.max(0.72f, tz);
        zoom += (tz - zoom) * (1 - (float) Math.exp(-2.6f * dt));

        double gap = p.x - w.ax;
        float ta = title ? 0.28f : 0.27f + 0.15f * clamp((float) ((950 - gap) / 600));
        if (!w.over) anchorX += (ta - anchorX) * (1 - (float) Math.exp(-1.6f * dt));

        double follow = p.y < ground ? ground + (p.y - ground) * 0.55 : ground + (p.y - ground) * 0.8;
        double tx = p.x - viewW * anchorX / zoom;
        double ty = follow - H * (title ? 0.7f : 0.64f) / zoom;
        if (w.over) {
            // 被吞没后镜头停住
            if (w.overT < 0.3f) {
                camX += p.vx * dt * 0.4;
            }
        } else {
            camX = tx;
            camY += Math.max(0, p.vx) * Level.BASE * dt;
            camY += (ty - camY) * (1 - Math.exp(-6 * dt));
        }

        double moved = p.x - lastPx;
        lastPx = p.x;
        if (moved > 0 && moved < 200) scroll += (float) moved;

        // 围巾方向：跟着速度往后飘
        float vx = w.running ? (float) p.vx : 0, vy = w.running ? (float) p.vy : 0;
        float dx = -vx * 0.0032f + (float) Math.sin(t * 2.1f) * 0.06f - (w.running ? 0 : 1.4f);
        float dy = 0.75f - vy * 0.0022f;
        float len = (float) Math.hypot(dx, dy) + 1e-4f;
        float k = 1 - (float) Math.exp(-12 * dt);
        scarfDirX += (dx / len - scarfDirX) * k;
        scarfDirY += (dy / len - scarfDirY) * k;
    }

    private static float clamp(float v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }

    private float X(double wx) {
        return (float) (wx - camX);
    }

    private float Y(double wy) {
        return (float) (wy - camY);
    }

    void draw(Gfx g) {
        sky(g);
        mountains(g, 0.05f, 470, 520, 250, farCol, farSnow, 11);
        mountains(g, 0.11f, 560, 390, 170, midCol, midSnow, 57);
        forest(g, farBand, 0.24f, 590, Col.mix(forest, skyBot, 0.38f), 0.75f, 5);
        forest(g, nearBand, 0.42f, 668, Col.mix(forest, skyBot, 0.14f), 1f, 23);
        snowfall(g, 0.5f, 60, 1.7f, 3);

        g.save();
        float sh = w.shake;
        if (sh > 0) g.translate((float) Math.sin(t * 71) * sh * 9, (float) Math.cos(t * 57) * sh * 9);
        g.scale(zoom, zoom);
        backTrees(g);
        terrain(g);
        objects(g);
        departing(g);
        player(g);
        particles(g);
        avalanche(g);
        g.restore();

        snowfall(g, 1.1f, 34, 3f, 91);
        if (w.boost > 0) speedLines(g);
    }

    // ---------------------------------------------------------------- 背景

    private void sky(Gfx g) {
        g.vGradient(0, 0, viewW, H, skyTop, skyBot);
        if (night > 0.05f) {
            for (int i = 0; i < 70; i++) {
                float x = Rng.hash(i * 3L) * viewW, y = Rng.hash(i * 3L + 1) * H * 0.55f;
                float tw = 0.6f + 0.4f * (float) Math.sin(t * (1 + Rng.hash(i * 3L + 2) * 3) + i);
                g.circle(x, y, 1.2f + Rng.hash(i * 7L) * 1.6f, Col.a(0xFFFFFFFF, night * tw * 0.9f));
            }
            // 极光：几层叠起来的柔和光带，下沿最亮
            for (int band = 0; band < 2; band++) {
                int col = band == 0 ? 0xFF4CF0B8 : 0xFF8B7CFF;
                float base = 190 + band * 90;
                for (int layer = 0; layer < 4; layer++) {
                    auroraBand(s, base, band, AURORA_DEPTH[layer]);
                    g.fill(s, Col.a(col, night * AURORA_ALPHA[layer]));
                }
                s.reset();
                for (int i = 0; i <= 24; i++) {
                    float x = viewW * i / 24;
                    if (i == 0) s.move(x, auroraY(base, band, i));
                    else s.line(x, auroraY(base, band, i));
                }
                g.stroke(s, 2.5f, Col.a(col, night * 0.35f));
            }
        }
        float sx = viewW * 0.76f, sy = 150;
        g.glow(sx, sy, 170, Col.a(sunCol, 0.7f));
        if (night < 0.5f) {
            g.circle(sx, sy, 46 - night * 24, sunCol);
        } else {
            s.reset();
            s.move(sx - 4, sy - 34).cubic(sx + 40, sy - 30, sx + 40, sy + 30, sx - 4, sy + 34)
                    .cubic(sx + 16, sy + 16, sx + 16, sy - 16, sx - 4, sy - 34).close();
            g.fill(s, sunCol);
        }
    }

    private float auroraY(float base, int band, float i) {
        return base + (float) Math.sin(i * 0.42f + t * 0.35f + band * 2) * 40
                + (float) Math.sin(i * 0.19f - t * 0.2f) * 26;
    }

    private void auroraBand(Shape out, float base, int band, float depth) {
        out.reset();
        int n = 24;
        for (int i = 0; i <= n; i++) {
            float x = viewW * i / n;
            float h = (110 + 60 * (float) Math.sin(i * 0.9f + t * 0.8f + band * 4)) * depth;
            if (i == 0) out.move(x, auroraY(base, band, i) - h);
            else out.line(x, auroraY(base, band, i) - h);
        }
        for (int i = n; i >= 0; i--) out.line(viewW * i / n, auroraY(base, band, i));
        out.close();
    }

    private void mountains(Gfx g, float par, float base, float spacing, float height, int col, int snow, int seed) {
        float off = scroll * par;
        int first = (int) Math.floor(off / spacing) - 1;
        int last = (int) Math.floor((off + viewW) / spacing) + 2;
        for (int k = first; k <= last; k++) {
            float cx = k * spacing - off + Rng.hash(k * 31L + seed) * spacing * 0.4f;
            float h = height * (0.65f + 0.5f * Rng.hash(k * 17L + seed));
            float half = spacing * (0.72f + 0.25f * Rng.hash(k * 13L + seed));
            float top = base - h;
            s.reset();
            s.move(cx - half, H).line(cx - half, base).line(cx - half * 0.55f, base - h * 0.55f)
                    .line(cx - half * 0.4f, base - h * 0.52f).line(cx, top).line(cx + half * 0.3f, base - h * 0.66f)
                    .line(cx + half * 0.45f, base - h * 0.62f).line(cx + half, base).line(cx + half, H).close();
            g.fill(s, col);
            // 背光面
            s.reset();
            s.move(cx, top).line(cx + half * 0.3f, base - h * 0.66f).line(cx + half * 0.45f, base - h * 0.62f)
                    .line(cx + half, base).line(cx + half * 0.34f, base).line(cx + half * 0.06f, base - h * 0.5f).close();
            g.fill(s, Col.mix(col, 0xFF101838, 0.14f));
            // 雪顶
            s.reset();
            s.move(cx, top).line(cx + half * 0.3f, base - h * 0.66f).line(cx + half * 0.2f, base - h * 0.62f)
                    .line(cx + half * 0.12f, base - h * 0.7f).line(cx + half * 0.02f, base - h * 0.6f)
                    .line(cx - half * 0.1f, base - h * 0.69f).line(cx - half * 0.2f, base - h * 0.63f)
                    .line(cx - half * 0.25f, base - h * 0.7f).close();
            g.fill(s, snow);
        }
    }

    /** 树林层：路径按一段窗口生成一次，滚动时只平移画布，走出窗口才重建 */
    private static final class Band {
        final Shape ground = new Shape(512), tips = new Shape(1024), trees = new Shape(4096);
        int start = Integer.MIN_VALUE, end;
    }

    private final Band farBand = new Band(), nearBand = new Band();

    private void forest(Gfx g, Band b, float par, float base, int col, float size, int seed) {
        float off = scroll * par;
        float step = 46 * size;
        int first = (int) Math.floor(off / step) - 2;
        int last = (int) Math.floor((off + viewW) / step) + 2;
        if (first < b.start || last > b.end) build(b, first, last + 16, step, base, size, seed);
        g.save();
        g.translate(b.start * step - off, 0);
        g.fill(b.ground, col);
        g.fill(b.trees, col);
        g.fill(b.tips, Col.a(snowTop, night > 0.5f ? 0.22f : 0.45f));
        g.restore();
    }

    private static float ridge(int k, float base, int seed) {
        return base + (float) Math.sin(k * 0.21f + seed) * 22 + (float) Math.sin(k * 0.077f) * 16;
    }

    private void build(Band b, int first, int last, float step, float base, float size, int seed) {
        b.start = first;
        b.end = last;
        b.ground.reset();
        b.ground.move(0, H + 10);
        for (int k = first; k <= last; k++) b.ground.line((k - first) * step, ridge(k, base, seed));
        b.ground.line((last - first) * step, H + 10).close();
        b.trees.reset();
        b.tips.reset();
        for (int k = first; k <= last; k++) {
            float r = Rng.hash(k * 101L + seed);
            if (r < 0.22f) continue;
            float x = (k - first) * step + Rng.hash(k * 7L + seed) * step * 0.5f;
            float y = ridge(k, base, seed) + 8;
            float h = (50 + 60 * Rng.hash(k * 53L + seed)) * size;
            float hw = h * 0.27f;
            b.trees.move(x - hw, y).line(x - hw * 0.45f, y - h * 0.38f).line(x - hw * 0.72f, y - h * 0.38f)
                    .line(x - hw * 0.25f, y - h * 0.7f).line(x - hw * 0.46f, y - h * 0.7f).line(x, y - h)
                    .line(x + hw * 0.46f, y - h * 0.7f).line(x + hw * 0.25f, y - h * 0.7f).line(x + hw * 0.72f, y - h * 0.38f)
                    .line(x + hw * 0.45f, y - h * 0.38f).line(x + hw, y).close();
            b.tips.move(x - hw * 0.25f, y - h * 0.72f).line(x, y - h).line(x + hw * 0.25f, y - h * 0.72f)
                    .quad(x, y - h * 0.76f, x - hw * 0.25f, y - h * 0.72f).close();
        }
    }

    private void snowfall(Gfx g, float par, int n, float size, int seed) {
        for (int i = 0; i < n; i++) {
            float sp = 36 + 50 * Rng.hash(seed + i * 5L);
            float x = Rng.hash(seed + i * 3L) * viewW - scroll * par * 0.5f - t * 18
                    + (float) Math.sin(t * 1.3f + i) * 14;
            float y = Rng.hash(seed + i * 3L + 1) * H + t * sp;
            x %= viewW;
            if (x < 0) x += viewW;
            y %= H;
            g.circle(x, y, size * (0.6f + 0.6f * Rng.hash(seed + i * 11L)), Col.a(0xFFFFFFFF, 0.55f));
        }
    }

    private void backTrees(Gfx g) {
        double step = 330;
        long first = (long) Math.floor((camX - 200) / step);
        long last = (long) Math.ceil((camX + viewW / zoom + 200) / step);
        int col = Col.mix(forest, skyBot, 0.05f);
        for (long k = first; k <= last; k++) {
            if (Rng.hash(k * 977) < 0.45f) continue;
            double wx = k * step + Rng.hash(k * 31) * 180;
            if (w.ter.gap(wx) || w.ter.gap(wx - 80) || w.ter.gap(wx + 80)) continue;
            float x = X(wx), y = Y(w.ter.y(wx)) + 16;
            float h = 90 + 110 * Rng.hash(k * 71);
            float hw = h * 0.28f;
            g.rect(x - 4, y - 20, x + 4, y + 10, 0xFF5E4436);
            s.reset();
            s2.reset();
            for (int i = 0; i < 3; i++) {
                float ty = y - 14 - i * h * 0.24f;
                float th = h * 0.46f;
                float tw = hw * (1 - i * 0.22f);
                s.move(x - tw, ty).quad(x - tw * 0.3f, ty - th * 0.35f, x, ty - th)
                        .quad(x + tw * 0.3f, ty - th * 0.35f, x + tw, ty).quad(x, ty - th * 0.14f, x - tw, ty).close();
                s2.move(x - tw * 0.55f, ty - th * 0.34f).quad(x - tw * 0.18f, ty - th * 0.62f, x, ty - th)
                        .quad(x + tw * 0.18f, ty - th * 0.62f, x + tw * 0.55f, ty - th * 0.34f)
                        .quad(x + tw * 0.18f, ty - th * 0.5f, x, ty - th * 0.36f)
                        .quad(x - tw * 0.25f, ty - th * 0.48f, x - tw * 0.55f, ty - th * 0.34f).close();
            }
            g.fill(s, col);
            g.fill(s2, snowTop);
        }
    }

    // ---------------------------------------------------------------- 雪坡

    private void terrain(Gfx g) {
        double left = camX - 60, right = camX + viewW / zoom + 60;
        float bottom = H / zoom + 80;
        double step = Terrain.DX; // 与采样对齐，裂缝边缘才不漏缝
        double x = Math.floor(left / step) * step;
        while (x < right) {
            // 跳过裂缝
            while (x < right && w.ter.gap(x)) x += step;
            if (x >= right) break;
            double a = x;
            double b = a;
            while (b < right && !w.ter.gap(b + step)) b += step;
            if (b == a) b = a + 1;
            solid(g, a, b, step, bottom);
            x = b + step;
        }
        crevasses(g, left, right, step, bottom);
    }

    private void solid(Gfx g, double a, double b, double step, float bottom) {
        s.reset();
        s2.reset();
        s3.reset();
        s.move(X(a), bottom);
        s2.move(X(a), bottom);
        double x = a;
        boolean first = true;
        while (true) {
            float sx = X(x), sy = Y(w.ter.y(x));
            s.line(sx, sy);
            s2.line(sx, sy + 74 + (float) Math.sin(x * 0.0061) * 20 + (float) Math.sin(x * 0.017) * 8);
            if (first) s3.move(sx, sy + 2);
            else s3.line(sx, sy + 2);
            first = false;
            if (x >= b) break;
            x = Math.min(b, x + step);
        }
        s.line(X(b), bottom).close();
        s2.line(X(b), bottom).close();
        float gy = Y(w.ter.y(camX + viewW * 0.5 / zoom));
        g.fillGradient(s, gy - 220, gy + 430, snowTop, snowDeep);
        g.fillGradient(s2, gy + 40, gy + 420, Col.a(snowDeep, 0.35f), Col.a(Col.mix(snowDeep, 0xFF27407A, 0.35f), 0.9f));
        g.stroke(s3, 5, Col.mix(snowTop, 0xFFFFFFFF, night > 0.5f ? 0.25f : 1f));
        // 雪面下的反光点
        double cell = 90;
        for (long k = (long) Math.floor(a / cell); k * cell < b; k++) {
            double px = k * cell + Rng.hash(k * 19) * 60;
            if (px < a || px > b) continue;
            float depth = 18 + Rng.hash(k * 23) * 150;
            float tw = 0.5f + 0.5f * (float) Math.sin(t * 2 + k);
            g.circle(X(px), Y(w.ter.y(px)) + depth, 2.2f, Col.a(0xFFFFFFFF, 0.35f + 0.5f * tw));
        }
    }

    private void crevasses(Gfx g, double left, double right, double step, float bottom) {
        double x = Math.floor(left / step) * step;
        while (x < right) {
            while (x < right && !w.ter.gap(x)) x += step;
            if (x >= right) break;
            double a = x - step; // 唇口是最后一个实心采样点
            while (x < right + 400 && w.ter.gap(x)) x += step;
            double b = x;
            float ax = X(a), bx = X(b), ay = Y(w.ter.y(a - 3)), by = Y(w.ter.y(b + 3));
            s.reset();
            float sag = Math.max(ay, by) + 26;
            s.move(ax - 3, ay).quad((ax + bx) * 0.5f, sag, bx + 3, by).line(bx + 3, bottom).line(ax - 3, bottom).close();
            g.fillGradient(s, Math.min(ay, by), Math.min(ay, by) + 260, 0xFF5C9BD6, 0xFF0E1C40);
            g.line(ax - 2, ay + 2, ax + 14, ay + 40, 7, 0xFFCDEBFF);
            g.line(ax + 14, ay + 40, ax + 8, ay + 100, 5, 0xFF9FD0F5);
            g.line(bx + 2, by + 2, bx - 18, by + 50, 7, 0xFFCDEBFF);
            g.line(bx - 18, by + 50, bx - 10, by + 110, 5, 0xFF9FD0F5);
        }
    }

    // ---------------------------------------------------------------- 物件

    private void objects(Gfx g) {
        double left = camX - 500, right = camX + viewW / zoom + 200;
        // 先画大件，再画小件
        for (int i = 0; i < w.ents.size(); i++) {
            Entity e = w.ents.get(i);
            if (e.dead || e.right() < left || e.x > right) continue;
            if (e.type == Entity.CABIN) {
                float cw = (float) (e.x2 - e.x);
                double gy = w.ter.y(e.x);
                float sag = (float) (w.ter.y(e.x2) - gy);
                g.save();
                g.translate(X(e.x), Y(gy));
                art.cabin(g, cw, (float) Entity.CABIN_EAVE, e.r, sag, e.seed, snowTop, night, t);
                g.restore();
            } else if (e.type == Entity.FLAGS) {
                flags(g, e);
            }
        }
        for (int i = 0; i < w.ents.size(); i++) {
            Entity e = w.ents.get(i);
            if (e.dead || e.x < left || e.x > right) continue;
            if (e.type == Entity.CABIN || e.type == Entity.FLAGS) continue;
            g.save();
            g.translate(X(e.x), Y(e.y));
            switch (e.type) {
                case Entity.ROCK:
                    g.rotate((float) Math.toDegrees(w.ter.angle(e.x)));
                    art.rock(g, e.r * 1.12f, e.seed, Col.mix(0xFF7F8BA8, forest, night * 0.5f), snowTop);
                    break;
                case Entity.STUMP:
                    g.rotate((float) Math.toDegrees(w.ter.angle(e.x)));
                    art.stump(g, e.r * 1.12f, snowTop);
                    break;
                case Entity.SNOWMAN:
                    art.snowman(g, e.seed, snowTop);
                    break;
                case Entity.BELL:
                    art.bell(g, t + e.seed);
                    break;
                case Entity.MOUNT:
                    wildMount(g, e);
                    break;
                case Entity.POWER:
                    art.power(g, e.kind, t + e.seed * 6);
                    break;
                default:
                    break;
            }
            g.restore();
        }
    }

    private void wildMount(Gfx g, Entity e) {
        float ph = t * 9 + e.seed * 7;
        float pulse = 0.5f + 0.5f * (float) Math.sin(t * 5);
        g.glow(0, -40, 92, Col.a(0xFFFFE27A, 0.3f + 0.25f * pulse));
        float slope = (float) Math.toDegrees(w.ter.angle(e.x));
        g.save();
        g.rotate(slope);
        switch (e.kind) {
            case Player.YAK:
                art.yak(g, ph, true);
                break;
            case Player.HARE:
                art.hare(g, ph, true, true);
                break;
            case Player.WOK:
                art.wok(g, 0, false);
                art.wok(g, 0, true);
                break;
            default:
                g.line(0, 0, 0, -36, 6, 0xFF6B4636);
                g.translate(0, -74);
                g.rotate((float) Math.sin(t * 3) * 7);
                g.scale(0.72f, 0.72f);
                art.kite(g, t);
                break;
        }
        g.restore();
        // 上方的指示箭头
        float ay = -132 - pulse * 10 - (e.kind == Player.KITE ? 10 : 0);
        s.reset();
        s.move(-12, ay).line(12, ay).line(0, ay + 14).close();
        g.fill(s, 0xFFFFD257);
        g.stroke(s, 3, 0xFF7A4A12);
    }

    private void flags(Gfx g, Entity f) {
        float x0 = X(f.x), x1 = X(f.x2);
        float y0 = Y(f.y), y1 = Y(f.y2);
        float g0 = Y(w.ter.y(f.x)), g1 = Y(w.ter.y(f.x2));
        g.line(x0, g0 + 8, x0, y0 - 16, 9, 0xFF7A5236);
        g.line(x1, g1 + 8, x1, y1 - 16, 9, 0xFF7A5236);
        g.circle(x0, y0 - 18, 7, 0xFFFFC83D);
        g.circle(x1, y1 - 18, 7, 0xFFFFC83D);
        int[] cols = {0xFF3AA3D9, 0xFFF4F7FF, 0xFFE3433B, 0xFF3AA36B, 0xFFFFC83D};
        int n = (int) ((f.x2 - f.x) / 46);
        for (int i = 0; i < n; i++) {
            double px = f.x + (f.x2 - f.x) * (i + 0.5) / n;
            float x = X(px), y = Y(f.lineY(px));
            float flut = (float) Math.sin(t * 8 + i * 1.7f) * 4;
            s.reset();
            s.move(x - 13, y + 2).line(x + 13, y + 3).line(x - 6 + flut, y + 30).close();
            g.fill(s, cols[i % cols.length]);
        }
        s.reset();
        for (int i = 0; i <= 20; i++) {
            double px = f.x + (f.x2 - f.x) * i / 20;
            if (i == 0) s.move(X(px), Y(f.lineY(px)));
            else s.line(X(px), Y(f.lineY(px)));
        }
        g.stroke(s, 5, 0xFF4A3426);
    }

    private void departing(Gfx g) {
        if (w.departT > 1.6f || w.departKind == 0) return;
        double x = w.departX + w.departT * 120;
        g.save();
        float a = 1 - clamp((w.departT - 1.1f) / 0.5f);
        if (w.departKind == Player.KITE) {
            g.translate(X(w.departX + w.departT * 420), Y(w.departY - 120 - w.departT * 340));
            g.rotate(w.departT * 40);
            art.kite(g, t);
        } else if (a > 0.05f) {
            g.translate(X(x), Y(w.ter.y(x)) - (w.departKind == Player.WOK ? w.departT * 90 : 0));
            if (w.departKind == Player.YAK) art.yak(g, t * 14, true);
            else if (w.departKind == Player.HARE) art.hare(g, t * 16, true, true);
            else {
                g.rotate(w.departT * 420);
                art.wok(g, w.departT * 9, false);
                art.wok(g, w.departT * 9, true);
            }
        }
        g.restore();
    }

    // ---------------------------------------------------------------- 主角

    private void player(Gfx g) {
        Player p = w.p;
        if (w.over && (w.overT > 0.22f || w.fellInCrevasse && w.overT > 0.5f)) return;
        boolean blink = p.invuln > 0 && p.tumble <= 0 && w.boost <= 0 && ((int) (t * 14) & 1) == 0;
        float deg = (float) Math.toDegrees(p.ang);
        float px = X(p.x), py = Y(p.y);

        if (w.boost > 0) {
            g.glow(px, py - 36, 96 + (float) Math.sin(t * 20) * 8, 0x99FFD257);
        }
        if (w.magnet > 0) {
            float u = (t * 1.6f) % 1f;
            s.reset();
            float r = 100 * (1 - u) + 24;
            s.move(px - r, py - 34).cubic(px - r, py - 34 - r * 1.33f, px + r, py - 34 - r * 1.33f, px + r, py - 34)
                    .cubic(px + r, py - 34 + r * 1.33f, px - r, py - 34 + r * 1.33f, px - r, py - 34).close();
            g.stroke(s, 3, Col.a(0xFFFF8E8E, u * 0.7f));
        }

        int pose;
        if (p.tumble > 0) pose = Art.FALL;
        else if (p.mount == Player.KITE) pose = Art.HANG;
        else if (p.mount != Player.NONE) pose = Art.SIT;
        else if (!p.grounded && w.isHolding() && p.line == null) pose = Art.TUCK;
        else if (p.grounded && p.speed > 1150) pose = Art.TUCK;
        else pose = Art.SKI;

        // 风筝画在人后面
        if (p.mount == Player.KITE) {
            g.save();
            g.translate(px, py);
            g.rotate(deg * 0.6f);
            g.line(0, -86, 2, -100, 2.6f, 0xFF4A3426);
            g.translate(0, -132);
            art.kite(g, t);
            g.restore();
        }

        g.save();
        g.translate(px, py);
        float cx = 0, cy = p.mount == Player.NONE ? -32 : -40;
        g.translate(cx, cy);
        g.rotate(deg);
        g.translate(-cx, -cy);
        float squash = p.squash * 0.14f;
        g.scale(1 + squash, 1 - squash);

        if (p.mount == Player.WOK) {
            art.wok(g, p.wokSpin, false);
        } else if (p.mount == Player.YAK) {
            art.yak(g, p.stride * 1.6f, p.grounded);
        } else if (p.mount == Player.HARE) {
            art.hare(g, p.stride, p.grounded, false);
        }

        float seatX = Art.seatX(p.mount), seatY = Art.seatY(p.mount);
        g.save();
        g.translate(seatX, seatY);
        if (!blink) {
            scarf(g, Art.neckX(pose), Art.neckY(pose), (float) p.ang);
            art.hero(g, pose, p.squash, t);
        }
        g.restore();

        if (p.mount == Player.WOK) art.wok(g, p.wokSpin, true);
        g.restore();

        if (w.shield) {
            float r = p.mount == Player.YAK ? 90 : 56;
            float pulse = 0.5f + 0.5f * (float) Math.sin(t * 4);
            s.reset();
            float x = px, y = py - 36;
            s.move(x - r, y).cubic(x - r, y - r * 1.33f, x + r, y - r * 1.33f, x + r, y)
                    .cubic(x + r, y + r * 1.33f, x - r, y + r * 1.33f, x - r, y).close();
            g.fill(s, Col.a(0xFF9BE8FF, 0.1f + 0.08f * pulse));
            g.stroke(s, 3, Col.a(0xFFDDF8FF, 0.6f + 0.3f * pulse));
        }
        if (p.tumble > 0) {
            for (int i = 0; i < 3; i++) {
                float a = t * 7 + i * 2.094f;
                star(g, px + (float) Math.cos(a) * 26, py - 84 + (float) Math.sin(a) * 9, 7, 0xFFFFE27A);
            }
        }
    }

    /** 围巾画在身体局部坐标里，但飘的方向按世界方向算 */
    private void scarf(Gfx g, float nx, float ny, float bodyAngle) {
        float c = (float) Math.cos(-bodyAngle), sn = (float) Math.sin(-bodyAngle);
        float dx = scarfDirX * c - scarfDirY * sn;
        float dy = scarfDirX * sn + scarfDirY * c;
        float len = (float) Math.hypot(dx, dy) + 1e-4f;
        dx /= len;
        dy /= len;
        int n = 9;
        float speed = (float) Math.min(1, Math.abs(w.p.speed) / 900);
        float seg = 6.2f + speed * 2.2f;
        s3.reset();
        float[] xs = scarfX, ys = scarfY, hw = scarfW;
        for (int i = 0; i < n; i++) {
            float wave = (float) Math.sin(t * (9 + speed * 9) - i * 0.85f) * i * (0.5f + speed * 0.55f);
            xs[i] = nx + dx * seg * i - dy * wave;
            ys[i] = ny + dy * seg * i + dx * wave;
            hw[i] = 5.2f - i * 0.28f;
        }
        for (int i = 0; i < n; i++) {
            if (i == 0) s3.move(xs[i] + dy * hw[i], ys[i] - dx * hw[i]);
            else s3.line(xs[i] + dy * hw[i], ys[i] - dx * hw[i]);
        }
        for (int i = n - 1; i >= 0; i--) s3.line(xs[i] - dy * hw[i], ys[i] + dx * hw[i]);
        s3.close();
        g.fill(s3, scarfColor);
        g.line(xs[6], ys[6], xs[7], ys[7], 4, Col.mix(scarfColor, 0xFFFFFFFF, 0.55f));
        g.line(nx - 5, ny + 1, nx + 7, ny - 1, 8, scarfColor);
    }

    private final float[] scarfX = new float[9], scarfY = new float[9], scarfW = new float[9];

    private void star(Gfx g, float x, float y, float r, int col) {
        s3.reset();
        for (int i = 0; i < 8; i++) {
            float a = (float) (i * Math.PI / 4);
            float rr = (i & 1) == 0 ? r : r * 0.36f;
            float px = x + (float) Math.cos(a) * rr, py = y + (float) Math.sin(a) * rr;
            if (i == 0) s3.move(px, py);
            else s3.line(px, py);
        }
        s3.close();
        g.fill(s3, col);
    }

    // ---------------------------------------------------------------- 粒子与雪崩

    private void particles(Gfx g) {
        Fx f = w.fx;
        for (int i = 0; i < Fx.MAX; i++) {
            if (f.life[i] <= 0) continue;
            float a = f.life[i] / f.max[i];
            float x = X(f.x[i]), y = Y(f.y[i]);
            int col = f.color[i];
            switch (f.type[i]) {
                case Fx.SNOW:
                    g.circle(x, y, f.size[i] * (0.4f + 0.6f * a), Col.a(col, Math.min(1, a * 1.6f) * 0.92f));
                    break;
                case Fx.SPARK:
                    g.line(x, y, x - f.vx[i] * 0.018f, y - f.vy[i] * 0.018f, f.size[i], Col.a(col, a));
                    break;
                case Fx.GOLD:
                case Fx.STAR:
                    star(g, x, y, f.size[i] * (0.7f + a), Col.a(col, Math.min(1, a * 1.5f)));
                    break;
                case Fx.DEBRIS: {
                    float r = f.size[i];
                    float an = f.life[i] * 11 + i;
                    float c = (float) Math.cos(an) * r, sn = (float) Math.sin(an) * r;
                    s3.reset();
                    s3.move(x + c, y + sn).line(x - sn, y + c).line(x - c, y - sn).close();
                    g.fill(s3, Col.a(col, Math.min(1, a * 2)));
                    break;
                }
                case Fx.PUFF:
                    g.circle(x, y, f.size[i], Col.a(col, a * 0.55f));
                    break;
                case Fx.RING: {
                    float r = f.size[i];
                    s3.reset();
                    s3.move(x - r, y).cubic(x - r, y - r * 0.8f, x + r, y - r * 0.8f, x + r, y)
                            .cubic(x + r, y + r * 0.8f, x - r, y + r * 0.8f, x - r, y).close();
                    g.stroke(s3, 14 * a, Col.a(col, a));
                    break;
                }
                default:
                    break;
            }
        }
    }

    /** 雪崩在离浪头 d 处的高度 */
    private static float waveHeight(float d) {
        return d <= 0 ? 0 : 360 * (1 - (float) Math.exp(-d / 120f));
    }

    private float groundAt(float screenX) {
        return Y(w.ter.y(camX + screenX));
    }

    private void wave(Gfx g, Shape out, float front, float back, float scale, float speed, float amp) {
        float step = 66;
        int n = (int) Math.ceil((front - back) / step);
        if (n < 1) n = 1;
        step = (front - back) / n;
        out.reset();
        out.move(back, groundAt(back) + 70);
        float px = back, py = groundAt(back) - waveHeight(front - back) * scale;
        out.line(px, py);
        for (int i = 1; i <= n; i++) {
            float x = back + step * i;
            float y = groundAt(x) - waveHeight(front - x) * scale + (i < n ? (float) Math.sin(t * speed + i * 2.1f) * amp : 0);
            out.quad((px + x) * 0.5f, (py + y) * 0.5f - 44 - (float) Math.cos(t * speed * 1.3f + i) * 10, x, y);
            px = x;
            py = y;
        }
        // 底边贴着雪面退回去
        for (int i = 0; i <= n; i++) {
            float x = front - step * i;
            out.line(x, groundAt(x) + (i == 0 ? 6 : 70));
        }
        out.close();
    }

    private void avalanche(Gfx g) {
        if (!w.running) return;
        float front = X(w.ax);
        if (front < -140) return;
        front = Math.min(front, viewW / zoom + 500);
        float back = Math.min(-120, front - 500);
        int body = Col.mix(snowTop, 0xFF8FA8DC, 0.55f);
        int body2 = Col.mix(snowTop, 0xFF5F77B4, 0.68f);

        wave(g, s, front + 26, back, 1.18f, 5, 16);
        g.fill(s, body2);
        wave(g, s, front - 24, back, 0.92f, 6.5f, 18);
        float base = groundAt(front);
        g.fillGradient(s, base - 420, base + 80, snowTop, body);

        // 翻滚的雪团
        for (int i = 0; i < 30; i++) {
            float u = (t * (0.55f + 0.5f * Rng.hash(i * 9L)) + Rng.hash(i * 5L)) % 1f;
            float d = 4 + Rng.hash(i * 3L) * Rng.hash(i * 3L) * 320;
            float x = front - d - 30 + u * 70;
            float y = groundAt(x) - waveHeight(d) * (0.25f + 0.75f * Rng.hash(i * 17L)) + u * u * 60;
            float r = (18 + 26 * Rng.hash(i * 7L)) * (0.6f + (float) Math.sin(u * Math.PI) * 0.55f);
            g.circle(x + 3, y + 5, r, Col.a(body2, 0.75f));
            g.circle(x, y, r * 0.88f, Col.a(snowTop, 0.95f));
        }
        for (int i = 0; i < 10; i++) {
            float u = (t * 1.4f + Rng.hash(i * 41L)) % 1f;
            float x = front + u * (60 + 130 * Rng.hash(i * 43L));
            float y = groundAt(x) - (float) Math.sin(u * Math.PI) * (30 + 80 * Rng.hash(i * 47L)) - 6;
            g.circle(x, y, 5 + 7 * Rng.hash(i * 53L), Col.a(snowTop, 1 - u * 0.6f));
        }
    }

    private void speedLines(Gfx g) {
        for (int i = 0; i < 16; i++) {
            float u = (t * (2.2f + Rng.hash(i * 3L)) + Rng.hash(i * 7L)) % 1f;
            float x = viewW * (1.15f - u * 1.35f);
            float y = H * Rng.hash(i * 11L);
            float len = 80 + 150 * Rng.hash(i * 13L);
            g.line(x, y, x + len, y - len * 0.26f * 0.3f, 2.4f, Col.a(0xFFFFFFFF, 0.55f * (float) Math.sin(u * Math.PI)));
        }
    }
}
