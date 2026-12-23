package io.github.capsopasme.snowyhitch.game;

/** 镜头：全部用临界阻尼弹簧跟随，外加冲击下沉、推近回弹和按“创伤值”衰减的抖动。 */
final class Camera {
    static final float H = 720;

    double x, y;
    float zoom = 1.2f;
    private float anchor = 0.3f, lead;
    private final float[] zv = new float[1], av = new float[1], lv = new float[1];
    private double yv, ground;
    private float trauma, dip, dipV, punch, punchV, accel, lastSpeed, t;
    float shakeX, shakeY, shakeDeg;

    void reset(World w, float viewW) {
        zoom = 2.3f;
        anchor = 0.27f;
        lead = 0;
        zv[0] = av[0] = lv[0] = 0;
        yv = 0;
        trauma = dip = dipV = punch = punchV = accel = lastSpeed = 0;
        Player p = w.p;
        ground = w.ter.y(p.x + 120);
        x = p.x - viewW * anchor / zoom;
        y = ground - H * 0.78f / zoom;
        shakeX = shakeY = shakeDeg = slipX = 0;
    }

    void shake(float amount) {
        trauma = Math.min(1, trauma + amount);
    }

    private float slipX;

    /** 主角瞬移后镜头从原处追过去，不跳切 */
    void slip(float dx, float dy) {
        slipX = dx;
    }

    /** 落地下沉 */
    void impact(float v) {
        dipV += v;
    }

    /** 推近（正）或拉远（负）一下再回弹 */
    void punch(float v) {
        punchV += v;
    }

    static float smoothDamp(float cur, float target, float[] vel, float time, float dt) {
        float omega = 2 / time, k = omega * dt;
        float e = 1 / (1 + k + 0.48f * k * k + 0.235f * k * k * k);
        float change = cur - target;
        float temp = (vel[0] + omega * change) * dt;
        vel[0] = (vel[0] - omega * temp) * e;
        return target + (change + temp) * e;
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : v > hi ? hi : v;
    }

    /** dt 是游戏时间（慢动作时变小），real 是真实时间（抖动用） */
    void update(float dt, float real, World w, float viewW, boolean title) {
        t += real;
        Player p = w.p;
        float speed = (float) Math.max(0, p.speed);
        if (dt > 0) {
            double g = (w.ter.y(p.x - 120) + 2 * w.ter.y(p.x + 160) + w.ter.y(p.x + 440)) / 4;
            // 地面参考点先平滑一遍，裂缝和台阶不会让镜头一抖一抖
            ground += Level.BASE * Math.max(0, p.vx) * dt;
            ground += (g - ground) * (1 - Math.exp(-5 * dt));
            float high = (float) Math.max(0, ground - p.y);
            float tz = 1.32f - clamp((speed - 560) / 700f, 0, 1) * 0.2f - clamp((high - 110) / 440f, 0, 1) * 0.36f;
            if (w.boost > 0) tz -= 0.05f;
            if (title) tz = 2.3f;
            zoom = smoothDamp(zoom, Math.max(0.74f, tz), zv, title ? 0.5f : 0.42f, dt);

            // 主角偏左，前方留足反应距离
            float ta = title ? 0.27f : 0.225f;
            if (!w.over) anchor = smoothDamp(anchor, ta, av, 0.55f, dt);
            float a = (speed - lastSpeed) / dt;
            lastSpeed = speed;
            accel += (clamp(a, -3000, 3000) - accel) * (1 - (float) Math.exp(-7 * dt));
            lead = smoothDamp(lead, clamp(accel * 0.045f, -55, 75), lv, 0.22f, dt);

            double follow = p.y < ground ? ground + (p.y - ground) * 0.42 : ground + (p.y - ground) * 0.8;
            if (!p.grounded && p.line == null && !w.over) {
                // 预判落点：把将要着陆的地方也框进画面
                double fx = p.x, fy = p.y, vy = p.vy;
                for (int i = 0; i < 24; i++) {
                    vy += World.G * 0.05;
                    fx += p.vx * 0.05;
                    fy += vy * 0.05;
                    if (!w.ter.gap(fx) && fy >= w.ter.y(fx)) break;
                }
                double landing = w.ter.gap(fx) ? follow : w.ter.y(fx) - p.vx * 0.3 * Level.BASE;
                follow += (Math.min(landing, follow + 240) - follow) * 0.3;
            }
            double ty = follow - H * (title ? 0.78f : 0.72f) / zoom;
            if (w.over) {
                double k = Math.exp(-4 * dt);
                x += p.vx * 0.55 * Math.exp(-4 * w.overT) * dt;
                if (w.fell) y += (p.y - H * 0.55f / zoom - y) * (1 - k) * 0.5;
            } else {
                slipX *= (float) Math.exp(-5.5 * dt);
                x = p.x - slipX - viewW * anchor / zoom - lead;
                // 半隐式临界阻尼跟随 y
                y += Math.max(0, p.vx) * Level.BASE * dt;
                double om = 2 / 0.24, kk = om * dt;
                double e = 1 / (1 + kk + 0.48 * kk * kk + 0.235 * kk * kk * kk);
                double change = y - ty, temp = (yv + om * change) * dt;
                yv = (yv - om * temp) * e;
                y = ty + (change + temp) * e;
                double sy = (p.y - y) * zoom;
                if (sy < 300) y += ((p.y - 300 / zoom) - y) * (1 - Math.exp(-7 * dt));
                else if (sy > H - 80) y += ((p.y - (H - 80) / zoom) - y) * (1 - Math.exp(-12 * dt));
            }
        }
        // 弹簧类效果
        float left = Math.min(0.05f, dt);
        while (left > 0) {
            float h = Math.min(0.006f, left);
            left -= h;
            dipV += (-340 * dip - 2 * 0.5f * 18.4f * dipV) * h;
            dip += dipV * h;
            punchV += (-200 * punch - 2 * 0.55f * 14.1f * punchV) * h;
            punch += punchV * h;
        }
        trauma = Math.max(0, trauma - real * 1.5f);
        float s = trauma * trauma;
        shakeX = (Noise.value(t * 23, 0.5f, 3) - 0.5f) * 2 * s * 22;
        shakeY = (Noise.value(t * 23, 7.5f, 4) - 0.5f) * 2 * s * 18;
        shakeDeg = (Noise.value(t * 17, 3.5f, 5) - 0.5f) * 2 * s * 1.8f;
    }

    float viewZoom() {
        return zoom * (1 + punch);
    }

    /** 实际用于绘制的左上角：推近时围绕主角，下沉时整体下移 */
    double viewX(World w) {
        double sx = (w.p.x - x) * zoom;
        return w.p.x - sx / viewZoom();
    }

    double viewY(World w) {
        double sy = (w.p.y - y) * zoom;
        return w.p.y - sy / viewZoom() + dip;
    }
}
