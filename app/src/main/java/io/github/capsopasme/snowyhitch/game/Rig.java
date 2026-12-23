package io.github.capsopasme.snowyhitch.game;

/**
 * 邮差与坐骑的动画：姿势是一组弹簧驱动的关节参数（四肢用两段反向运动学解出肘膝），
 * 再叠加挤压拉伸、摔倒翻滚、掉落的斗笠和信、物理飘带。物理判定仍在 World 里，这里只管“看起来”。
 */
final class Rig {
    private static final int HIPX = 0, HIPY = 1, TORSO = 2, HFX = 3, HFY = 4, HBX = 5, HBY = 6,
            FFX = 7, FFY = 8, FBX = 9, FBY = 10, N = 11;
    private final float[] v = new float[N], vel = new float[N], to = new float[N];
    private float squash, squashVel;
    private float tilt, tiltVel;      // 风筝摆动、前后俯仰
    private float bob;

    static final float CRASH_TIME = 1.15f;
    private float crashT = 9, spinT = 9, hopT = 9;
    private boolean bounced1, bounced2;

    // 摔出去的斗笠、雪板和信（世界坐标）
    private double hatX, hatY, skiX, skiY;
    private float hatVX, hatVY, hatR, hatVR, skiVX, skiVY, skiR, skiVR;
    private static final int LETTERS = 7;
    private final double[] lx = new double[LETTERS], ly = new double[LETTERS];
    private final float[] lvx = new float[LETTERS], lvy = new float[LETTERS], lr = new float[LETTERS];
    private float letterT = 9;

    // 飘带
    private static final int SN = 12;
    private final float[] sx = new float[SN], sy = new float[SN], px = new float[SN], py = new float[SN];
    private final float[] strip = new float[SN * 4];
    private final int[] stripCol = new int[SN * 2];
    int scarfColor = 0xFFC63A2B;

    private final Rng rng = new Rng(5);
    private float t;

    Rig() {
        reset();
    }

    void reset() {
        pose(-4, -27, 12, 15, 9, 6, 12, 6, -3, -7, -3);
        System.arraycopy(to, 0, v, 0, N);
        java.util.Arrays.fill(vel, 0);
        squash = squashVel = tilt = tiltVel = bob = 0;
        crashT = spinT = hopT = letterT = 9;
        for (int i = 0; i < SN; i++) {
            sx[i] = px[i] = -i * 3f;
            sy[i] = py[i] = i * 4f;
        }
    }

    private void pose(float hipX, float hipY, float torso, float hfx, float hfy, float hbx, float hby, float ffx,
                      float ffy, float fbx, float fby) {
        to[HIPX] = hipX;
        to[HIPY] = hipY;
        to[TORSO] = torso;
        to[HFX] = hfx;
        to[HFY] = hfy;
        to[HBX] = hbx;
        to[HBY] = hby;
        to[FFX] = ffx;
        to[FFY] = ffy;
        to[FBX] = fbx;
        to[FBY] = fby;
    }

    // ---------------------------------------------------------------- 事件

    void jump(boolean air) {
        squashVel += air ? 3 : 4.2f;
        vel[HIPY] -= 60;
    }

    void land(float hit) {
        float k = Math.min(1, hit / 1300f);
        squashVel -= 1.5f + 5.5f * k;
        vel[HIPY] += 80 + 260 * k;
        vel[TORSO] += 90 + 260 * k;
        vel[HFY] += 120 * k;
        vel[HBY] += 120 * k;
    }

    void mount() {
        hopT = 0;
        squashVel += 3;
    }

    void dismount() {
        spinT = 0;
        squashVel += 4;
    }

    void crash(World w) {
        Player p = w.p;
        crashT = 0;
        bounced1 = bounced2 = false;
        squashVel -= 4;
        double vx = Math.max(300, p.vx);
        hatX = p.x + 2;
        hatY = p.y - 66;
        hatVX = (float) vx * 0.95f + 60;
        hatVY = -430;
        hatR = 0;
        hatVR = 560;
        skiX = p.x - 10;
        skiY = p.y - 4;
        skiVX = (float) vx * 0.55f;
        skiVY = -330;
        skiR = 0;
        skiVR = -420;
        letterT = 0;
        for (int i = 0; i < LETTERS; i++) {
            lx[i] = p.x + rng.range(-10, 10);
            ly[i] = p.y - 40 + rng.range(-10, 10);
            lvx[i] = (float) vx * rng.range(0.55f, 1.25f);
            lvy[i] = -rng.range(120, 560);
            lr[i] = rng.range(0, 360);
        }
    }

    boolean crashing() {
        return crashT < CRASH_TIME;
    }

    // ---------------------------------------------------------------- 更新

    void update(float dt, World w, boolean title) {
        if (dt <= 0) return;
        t += dt;
        Player p = w.p;
        float speed = (float) Math.max(0, p.speed);
        float vx = w.running ? (float) p.vx : 0, vy = w.running && !p.grounded ? (float) p.vy : 0;

        crashT += dt;
        spinT += dt;
        hopT += dt;
        letterT += dt;

        target(w, title, speed);
        // 弹簧积分（小步，避免大帧时发散）
        int n = (int) Math.ceil(dt / 0.006f);
        float h = dt / n;
        for (int s = 0; s < n; s++) {
            for (int i = 0; i < N; i++) {
                float om = i == HFX || i == HFY || i == HBX || i == HBY ? 17 : i == FFX || i == FFY || i == FBX || i == FBY ? 22 : 19;
                float z = i == HFX || i == HFY || i == HBX || i == HBY ? 0.62f : 0.74f;
                vel[i] += (om * om * (to[i] - v[i]) - 2 * z * om * vel[i]) * h;
                v[i] += vel[i] * h;
            }
            squashVel += (-260 * squash - 2 * 0.42f * 16.1f * squashVel) * h;
            squash += squashVel * h * 0.16f;
            float aim = 0;
            if (p.mount == Player.KITE) aim = (float) Math.max(-22, Math.min(22, p.vy * -0.05));
            tiltVel += (60 * (aim - tilt) - 2 * 0.3f * 7.75f * tiltVel) * h;
            tilt += tiltVel * h;
        }
        squash = Math.max(-0.34f, Math.min(0.3f, squash));
        bob = p.grounded && w.running ? (float) Math.sin(p.x * 0.047) * Math.min(1, speed / 900) * 1.1f : 0;

        updateLoose(dt, w);
        updateScarf(dt, vx, vy, speed);
    }

    private void target(World w, boolean title, float speed) {
        Player p = w.p;
        float k = Noise.smooth(520, 1350, speed);
        float breathe = (float) Math.sin(t * 2.4f);
        if (w.over) {
            float f = (float) Math.sin(t * 17), c = (float) Math.cos(t * 13);
            pose(-3, -26, 18, 14 + 6 * f, -16 + 8 * c, -13 - 5 * c, -12 + 9 * f, 11 + 4 * c, -10, -11, -6 + 5 * f);
        } else if (crashT < 0.8f) {
            float f = (float) Math.sin(crashT * 24), c = (float) Math.cos(crashT * 19);
            pose(-5, -23, 34, 13 + 7 * f, -13 + 10 * c, -13 + 7 * c, -9 + 10 * f, 13 + 4 * f, -13 + 7 * c,
                    -13 + 4 * c, -9 - 6 * f);
        } else if (crashT < CRASH_TIME) {
            pose(-7, -18, 34, 17, 12, -12, 12, 9, -3, -9, -3); // 撑地爬起
        } else if (title) {
            pose(-4, -27 + breathe * 0.5f, 8, 13, 11 + breathe * 0.6f, 3, 13, 6, -3, -7, -3);
        } else if (p.mount == Player.KITE) {
            float sw = (float) Math.sin(t * 3.1f) * 3;
            pose(-2, -24, -2, 2, -23, -4, -23, 5 + sw, 1, -3 + sw, 2);
        } else if (p.mount != Player.NONE) {
            float ride = (float) Math.sin(p.stride * (p.mount == Player.HARE ? 1.1f : 3.2f)) * (p.grounded ? 1.2f : 0);
            float lean = p.grounded ? 4 : (float) Math.max(-14, Math.min(20, p.vy * 0.025));
            pose(-10, -12 + ride, 6 + lean, 16, 6 + ride, 11, 8, 18, -3, 7, -3);
        } else if (p.line != null) {
            float wob = (float) Math.sin(t * 9) * 4;
            pose(-4, -25, 14, 17, -3 + wob, -17, -3 - wob, 7, -3, -8, -3);
        } else if (p.grounded) {
            pose(-4 - 5 * k, -27 + 7 * k + breathe * 0.3f, 15 + 33 * k, 15 - 3 * k, 9 - 4 * k + (float) Math.sin(t * 6) * (1 - k),
                    4 + 4 * k, 12 - 6 * k, 7, -3, -7, -3);
        } else if (w.isHolding() && p.airTime > 0.07) {
            pose(-6, -19, 50, 9, 13, 7, 14, 10, -10, -1, -11); // 团身翻
        } else {
            float vy = (float) p.vy;
            double ground = w.ter.gap(p.x) ? p.y + 500 : w.ter.y(p.x);
            if (vy > 120 && ground - p.y < 70) {
                pose(-4, -29, 10, 16, 0, -10, 3, 8, -2, -8, -2); // 伸腿准备落地
            } else if (vy < -180) {
                pose(-3, -29, 4, 12, -12, -13, -9, 10, -9, -3, -6); // 起跳舒展
            } else if (vy < 260) {
                pose(-4, -27, 12, 18, -4, -18, -2, 11, -12, -4, -10); // 最高点张臂
            } else {
                float fl = (float) Math.sin(t * 15) * Math.min(5, (vy - 260) / 120f);
                pose(-3, -30, -2, 9 + fl, -18, -10, -15 + fl, 7, -1, -8, -4); // 下坠
            }
        }
    }

    private void updateLoose(float dt, World w) {
        if (crashT < CRASH_TIME + 0.4f) {
            hatVY += 1250 * dt;
            hatVX *= 1 - 0.7f * dt;
            hatX += hatVX * dt;
            hatY += hatVY * dt;
            hatR += hatVR * dt;
            double g = w.ter.y(hatX) - 3;
            if (hatY > g && !w.ter.gap(hatX)) {
                hatY = g;
                hatVY = -Math.abs(hatVY) * 0.34f;
                hatVR *= 0.6f;
            }
            skiVY += 1400 * dt;
            skiX += skiVX * dt;
            skiY += skiVY * dt;
            skiR += skiVR * dt;
            double gs = w.ter.y(skiX) - 2;
            if (skiY > gs && !w.ter.gap(skiX)) {
                skiY = gs;
                skiVY = -Math.abs(skiVY) * 0.3f;
                skiVR *= 0.4f;
            }
            if (crashT > 0.42f && !bounced1) {
                bounced1 = true;
                squashVel -= 3.5f;
                w.fx.burst(Fx.PUFF, w.p.x, w.p.y - 4, 7, 150, 60, 0.55f, 11, 0xFFFFFFFF, (float) w.p.vx * 0.6f);
                w.fx.burst(Fx.SNOW, w.p.x, w.p.y - 4, 12, 260, 160, 0.5f, 4, 0xFFFFFFFF, (float) w.p.vx * 0.6f);
            }
            if (crashT > 0.66f && !bounced2) {
                bounced2 = true;
                squashVel -= 2.2f;
                w.fx.burst(Fx.SNOW, w.p.x, w.p.y - 2, 9, 190, 110, 0.45f, 3.5f, 0xFFFFFFFF, (float) w.p.vx * 0.6f);
            }
        }
        if (letterT < 2.2f) {
            for (int i = 0; i < LETTERS; i++) {
                lvy[i] += 620 * dt;
                lvx[i] *= 1 - 1.7f * dt;
                lvy[i] *= 1 - 1.9f * dt;
                lx[i] += (lvx[i] + Math.sin(t * 7 + i * 2) * 60) * dt;
                ly[i] += lvy[i] * dt;
                lr[i] += (float) Math.sin(t * 5 + i) * 260 * dt;
                double g = w.ter.y(lx[i]) - 3;
                if (ly[i] > g) {
                    ly[i] = g;
                    lvx[i] = 0;
                }
            }
        }
    }

    private void updateScarf(float dt, float vx, float vy, float speed) {
        int n = (int) Math.ceil(dt / 0.0085f);
        float h = Math.min(0.0085f, dt / n);
        for (int s = 0; s < n; s++) {
            float wx = -vx * 2.6f - 90, wy = -vy * 1.6f + 620;
            for (int i = 1; i < SN; i++) {
                float nx = sx[i] + (sx[i] - px[i]) * 0.9f;
                float ny = sy[i] + (sy[i] - py[i]) * 0.9f;
                float flutter = (float) Math.sin(t * (13 + speed * 0.006f) - i * 0.95f) * (260 + speed * 1.7f) * Math.min(1, i / 4f);
                px[i] = sx[i];
                py[i] = sy[i];
                sx[i] = nx + wx * h * h;
                sy[i] = ny + (wy + flutter) * h * h;
            }
            sx[0] = sy[0] = 0;
            for (int it = 0; it < 2; it++) {
                for (int i = 1; i < SN; i++) {
                    float dx = sx[i] - sx[i - 1], dy = sy[i] - sy[i - 1];
                    float d = (float) Math.sqrt(dx * dx + dy * dy) + 1e-4f;
                    sx[i] = sx[i - 1] + dx / d * 5.4f;
                    sy[i] = sy[i - 1] + dy / d * 5.4f;
                }
            }
        }
    }

    // ---------------------------------------------------------------- 绘制

    /** 把世界方向的飘带画在 (x, y)；rot 是当前画布已经旋转的角度 */
    private void scarf(Gfx g, float x, float y, float rot, int tint) {
        float c = (float) Math.cos(-rot), s = (float) Math.sin(-rot);
        for (int i = 0; i < SN; i++) {
            int j = Math.min(SN - 1, i + 1), k = Math.max(0, i - 1);
            float dx = sx[j] - sx[k], dy = sy[j] - sy[k];
            float d = (float) Math.sqrt(dx * dx + dy * dy) + 1e-4f;
            float u = i / (float) (SN - 1);
            float w = 4.4f - 2.6f * u + (float) Math.sin(u * 7 + t * 9) * 0.6f;
            float ax = sx[i] - dy / d * w, ay = sy[i] + dx / d * w;
            float bx = sx[i] + dy / d * w, by = sy[i] - dx / d * w;
            strip[i * 4] = x + ax * c - ay * s;
            strip[i * 4 + 1] = y + ax * s + ay * c;
            strip[i * 4 + 2] = x + bx * c - by * s;
            strip[i * 4 + 3] = y + bx * s + by * c;
            int col = Col.mul(scarfColor, tint);
            stripCol[i * 2] = Col.a(col, 1 - u * u * 0.45f);
            stripCol[i * 2 + 1] = Col.a(Col.mix(col, 0xFF2A0A08, 0.3f), 1 - u * u * 0.45f);
        }
        g.strip(strip, stripCol, SN * 2);
    }

    private final float[] joint = new float[2];

    /** 两段骨骼反向运动学，返回中间关节；bend 为弯曲方向 */
    private void ik(float rx, float ry, float tx, float ty, float a, float b, float bend) {
        float dx = tx - rx, dy = ty - ry;
        float d = (float) Math.sqrt(dx * dx + dy * dy);
        d = Math.max(Math.abs(a - b) + 0.01f, Math.min(a + b - 0.01f, d));
        double base = Math.atan2(dy, dx);
        double off = Math.acos(Math.max(-1, Math.min(1, (a * a + d * d - b * b) / (2 * a * d))));
        double an = base + bend * off;
        joint[0] = rx + (float) Math.cos(an) * a;
        joint[1] = ry + (float) Math.sin(an) * a;
    }

    private static float deg(float dx, float dy) {
        return (float) Math.toDegrees(Math.atan2(dy, dx));
    }

    private void leg(Gfx g, Assets a, float hx, float hy, float fx, float fy, int tint) {
        ik(hx, hy, fx, fy, 14.5f, 14.5f, -1);
        float kx = joint[0], ky = joint[1];
        a.thigh.at(g, hx, hy, deg(kx - hx, ky - hy), 1, 1, tint);
        a.shin.at(g, kx, ky, deg(fx - kx, fy - ky), 1, 1, tint);
    }

    private void arm(Gfx g, Assets a, float shx, float shy, float hx, float hy, int tint) {
        ik(shx, shy, hx, hy, 11.6f, 12.4f, 1);
        float ex = joint[0], ey = joint[1];
        a.upperArm.at(g, shx, shy, deg(ex - shx, ey - shy), 1, 1, tint);
        a.foreArm.at(g, ex, ey, deg(hx - ex, hy - ey), 1, 1, tint);
    }

    /** 邮差本人，脚底在原点。skis 为假时不画雪板（骑乘时） */
    private void hero(Gfx g, Assets a, boolean skis, boolean hatOn, float bodyRot, int tint) {
        int back = Col.mul(tint, 0xFFC4CAD6);
        float hx = v[HIPX], hy = v[HIPY] + bob;
        float torso = v[TORSO];
        float tr = (float) Math.toRadians(torso);
        float shx = hx + (float) Math.sin(tr) * 19, shy = hy - (float) Math.cos(tr) * 19;
        boolean showSki = skis && crashT >= 0.85f;
        float skiAng = Math.max(-13, Math.min(13, (v[FBY] - v[FFY]) * 1.4f));
        if (showSki) a.ski.at(g, -2, -5 + Math.min(0, v[FBY] + 3), skiAng, 0.96f, 1, back);
        leg(g, a, hx - 1, hy, v[FBX], v[FBY] + bob * 0.3f, back);
        float neckX = shx + (float) Math.sin(tr) * 2, neckY = shy - (float) Math.cos(tr) * 2;
        arm(g, a, shx - 1, shy + 2.5f, shx + v[HBX], shy + v[HBY] + 3, back);
        scarf(g, neckX - 2, neckY + 1, bodyRot, tint);
        float mx = (hx + shx) * 0.5f - (float) Math.cos(tr) * 11.5f, my = (hy + shy) * 0.5f - (float) Math.sin(tr) * 11.5f;
        a.satchel.at(g, mx, my + (float) Math.sin(t * 7) * 0.6f, torso * 0.6f - 6, 1, 1, tint);
        g.line(mx + 3, my - 5, shx + 3, shy + 2, 2.2f, Col.mul(0xFF6E4A2A, tint));
        a.torso.at(g, hx, hy, torso, 1, 1, tint);
        leg(g, a, hx + 2, hy, v[FFX], v[FFY] + bob * 0.3f, tint);
        float headTilt = torso * 0.32f - (crashT < 0.8f ? (float) Math.sin(crashT * 17) * 14 : 0);
        a.head.at(g, neckX, neckY, headTilt, 1, 1, tint);
        if (hatOn) {
            float hr = (float) Math.toRadians(headTilt);
            float ox = 1.5f, oy = -15.2f;
            float htx = neckX + ox * (float) Math.cos(hr) - oy * (float) Math.sin(hr);
            float hty = neckY + ox * (float) Math.sin(hr) + oy * (float) Math.cos(hr);
            a.hat.at(g, htx, hty, headTilt - 6 - squashVel * 0.6f, 1, 1, tint);
        }
        // 领口一圈飘带
        g.line(neckX - 4.5f, neckY + 0.8f, neckX + 5.5f, neckY - 0.2f, 5.2f, Col.mul(scarfColor, tint));
        arm(g, a, shx + 2, shy + 3, shx + v[HFX] + 2, shy + v[HFY] + 3, tint);
        if (showSki) a.ski.at(g, 1, -1 + Math.min(0, v[FFY] + 3), skiAng, 1, 1, tint);
    }

    /** 画整个角色（含坐骑、摔倒的零件）。(x, y) 是物理位置在画布上的坐标 */
    void draw(Gfx g, Assets a, World w, float x, float y, double camX, double camY, int tint, boolean blink) {
        Player p = w.p;
        boolean crash = crashT < CRASH_TIME;

        // 额外的视觉位移与旋转
        float lift = 0, rot = 0, alpha = 1;
        if (crash) {
            float u = Math.min(1, crashT / 0.86f);
            rot = 360 * (1 - (float) Math.pow(1 - u, 2.1));
            if (crashT < 0.42f) lift = 34 * (float) Math.sin(Math.PI * crashT / 0.42f);
            else if (crashT < 0.66f) lift = 11 * (float) Math.sin(Math.PI * (crashT - 0.42f) / 0.24f);
            if (!p.grounded) lift *= 0.35f;
        }
        if (spinT < 0.5f && p.mount == Player.NONE) {
            float u = spinT / 0.5f;
            rot -= 360 * u * u * (3 - 2 * u);
        }
        if (w.over) {
            float u = w.overT;
            if (w.fellInCrevasse) {
                rot -= 190 * u;
                alpha = Math.max(0, 1 - Math.max(0, u - 0.7f) * 2);
            } else {
                rot -= 420 * u * (1 - Math.min(0.5f, u * 0.4f));
                lift = 90 * (float) Math.sin(Math.min(1, u / 0.9f) * Math.PI * 0.6);
                alpha = Math.max(0, 1 - Math.max(0, u - 0.45f) * 2.6f);
            }
        }
        if (alpha <= 0.01f) return;
        int col = Col.a(tint, blink ? 0.45f : alpha);

        float bodyDeg = (float) Math.toDegrees(p.ang);
        float cy = p.mount == Player.NONE ? -32 : -40;

        if (p.mount == Player.KITE) {
            g.save();
            g.translate(x, y - 40);
            g.rotate(tilt + bodyDeg * 0.25f);
            g.line(1, -26, 2, -66, 2, Col.mul(0xFF4A3426, tint));
            g.translate(0, -92);
            kite(g, a, t, tint);
            g.restore();
        }

        g.save();
        g.translate(x, y - lift);
        g.translate(0, cy);
        g.rotate((p.mount == Player.KITE ? tilt * 0.8f : bodyDeg) + rot);
        g.translate(0, -cy);
        float sq = squash;
        g.scale(1 - sq * 0.7f, 1 + sq);
        float totalRot = (float) Math.toRadians((p.mount == Player.KITE ? tilt * 0.8f : bodyDeg) + rot);

        float pop = hopT < 0.3f ? 0.72f + 0.28f * (float) (1 + 2.4 * Math.pow(hopT / 0.3f - 1, 3) + 1.4 * Math.pow(hopT / 0.3f - 1, 2)) : 1;
        if (p.mount == Player.WOK) {
            g.save();
            g.scale(pop, pop);
            wokBack(g, a, p.wokSpin, col);
            g.restore();
        } else if (p.mount == Player.YAK) {
            g.save();
            g.scale(pop, pop);
            yak(g, a, p.stride * 1.6f, p.grounded, t, col);
            g.restore();
        } else if (p.mount == Player.HARE) {
            g.save();
            g.scale(pop, pop);
            hare(g, a, p.stride, p.grounded, false, t, col);
            g.restore();
        }

        // 坐上去的一小跳
        float seatX = seatX(p.mount), seatY = seatY(p.mount);
        if (hopT < 0.3f && p.mount != Player.KITE) {
            float u = hopT / 0.3f, e = u * u * (3 - 2 * u);
            seatX *= e;
            seatY = seatY * e - 30 * (float) Math.sin(Math.PI * u);
        }
        g.save();
        g.translate(seatX, seatY);
        boolean hatOn = !crash || crashT > 1.02f;
        hero(g, a, p.mount == Player.NONE && !(w.over && w.overT > 0.15f), hatOn, totalRot, col);
        g.restore();
        if (p.mount == Player.WOK) {
            g.save();
            g.scale(pop, pop);
            wokFront(g, a, p.wokSpin, t, col);
            g.restore();
        }
        g.restore();

        // 飞出去的斗笠、雪板、信
        if (crash) {
            float back = crashT < 0.8f ? 0 : Math.min(1, (crashT - 0.8f) / 0.22f);
            float e = back * back * (3 - 2 * back);
            float hxw = (float) (hatX - camX), hyw = (float) (hatY - camY);
            if (crashT <= 1.02f) {
                float tx = x + 4, ty = y - lift - 63;
                float spin = hatR % 360;
                if (spin > 180) spin -= 360;
                a.hat.at(g, hxw + (tx - hxw) * e, hyw + (ty - hyw) * e - 30 * (float) Math.sin(Math.PI * e),
                        spin * (1 - e), 1, 1, tint);
            }
            if (crashT < 0.85f) a.ski.at(g, (float) (skiX - camX), (float) (skiY - camY), skiR, 1, 1, tint);
        }
        if (letterT < 2.2f) {
            float fade = Math.min(1, (2.2f - letterT) / 0.5f);
            for (int i = 0; i < LETTERS; i++) {
                float flip = (float) Math.cos(t * 9 + i * 1.7f);
                a.letter.at(g, (float) (lx[i] - camX), (float) (ly[i] - camY), lr[i], 1, 0.35f + 0.65f * Math.abs(flip),
                        Col.a(tint, fade));
            }
        }
    }

    static float seatX(int mount) {
        return mount == Player.YAK ? -13 : mount == Player.HARE ? -8 : 0;
    }

    static float seatY(int mount) {
        return mount == Player.YAK ? -60 : mount == Player.HARE ? -40 : mount == Player.WOK ? -8 : 0;
    }

    // ---------------------------------------------------------------- 坐骑

    static void yak(Gfx g, Assets a, float phase, boolean running, float t, int col) {
        float amp = running ? 30 : 6;
        float ph = running ? phase : t * 1.4f;
        float bounce = running ? -(float) Math.abs(Math.sin(ph)) * 2.6f : (float) Math.sin(t * 2) * 0.6f;
        int far = Col.mul(col, 0xFF9C9CA8);
        a.yakLeg.at(g, -24, -24, (float) Math.sin(ph + 2.4f) * amp, 1, 1, far);
        a.yakLeg.at(g, 30, -24, (float) Math.sin(ph + 0.9f) * amp, 1, 1, far);
        g.save();
        g.translate(0, bounce);
        a.yakTail.at(g, -46, -52, (float) Math.sin(ph * 1.3f) * 14 + (running ? 18 : 0), 1, 1, col);
        g.restore();
        a.yakLeg.at(g, -34, -23, (float) Math.sin(ph) * amp, 1.05f, 1, col);
        a.yakLeg.at(g, 20, -23, (float) Math.sin(ph + 3.6f) * amp, 1.05f, 1, col);
        g.save();
        g.translate(0, bounce);
        a.yakBody.at(g, 0, 0, (float) Math.sin(ph + 1) * (running ? 1.6f : 0), 1, 1, col);
        a.yakHead.at(g, 40, -56, (float) Math.sin(ph * 2 + 2) * (running ? 4.5f : 1.5f), 1, 1, col);
        g.restore();
    }

    static void hare(Gfx g, Assets a, float phase, boolean grounded, boolean wild, float t, int col) {
        float ph = phase * 0.55f;
        float hop = grounded ? Math.abs((float) Math.sin(ph)) : 0;
        float lift = wild ? -hop * 15 : -hop * 4;
        float stretch = grounded ? hop : 0.9f;
        int far = Col.mul(col, 0xFFC2C8D8);
        g.save();
        g.translate(0, lift);
        a.hareHind.at(g, -16, -22, stretch * 44, 1, 1, far);
        a.hareFore.at(g, 20, -24, -stretch * 46, 1, 1, far);
        a.hareTail.at(g, -34, -36, (float) Math.sin(t * 7) * 8, 1, 1, col);
        a.hareBody.at(g, 0, 0, grounded ? (float) Math.cos(ph) * 5 : -6, 1, 1, col);
        a.hareHind.at(g, -23, -22, stretch * 34, 1, 1, col);
        a.hareFore.at(g, 14, -23, -stretch * 34, 1, 1, col);
        float flap = (float) Math.sin(phase * 1.1f) * 5 + (grounded ? 0 : -12);
        a.hareEar.at(g, 24, -53, -52 + flap * 1.3f, 0.95f, 1, far);
        a.hareHead.at(g, 22, -42, (float) Math.sin(ph * 2) * 3, 1, 1, col);
        a.hareEar.at(g, 30, -55, -30 + flap, 1, 1, col);
        g.restore();
    }

    static void wokBack(Gfx g, Assets a, double spin, int col) {
        a.wokBack.at(g, 0, 0, 0, 1, 1, col);
    }

    /** 铁锅平转：纹样和锅耳横向移动表现旋转 */
    static void wokFront(Gfx g, Assets a, double spin, float t, int col) {
        float c = (float) Math.cos(spin), sn = (float) Math.sin(spin);
        float squeeze = 1 - 0.09f * Math.abs(sn);
        a.wokFront.at(g, 0, 0, 0, squeeze, 1, col);
        a.tassel.at(g, -60 * c * squeeze, -27 - sn * 5, 24 + (float) Math.sin(t * 13) * 12, 1, 1, col);
        if (Math.abs(sn) > 0.15f) {
            g.circle(46 * sn, -12, 4.4f, Col.a(Col.mul(0xFFC63A2B, col), Math.abs(sn)));
        }
    }

    private static final float[] TAIL = new float[40];
    private static final int[] TAIL_COL = new int[20];

    /** 风筝本体加两条飘尾，原点在风筝中心 */
    static void kite(Gfx g, Assets a, float t, int col) {
        for (int k = -1; k <= 1; k += 2) {
            int base = Col.mul(k < 0 ? 0xFFC63A2B : 0xFF2F7A8C, col);
            for (int i = 0; i < 10; i++) {
                float u = i / 9f;
                float x = k * 32 - u * 66 + (float) Math.sin(t * 8 + u * 5 + k) * 6 * u;
                float y = 38 + u * 34 + (float) Math.sin(t * 9.5f + u * 7 + k * 2) * 9 * u;
                float w = 3.8f * (1 - u * 0.75f);
                TAIL[i * 4] = x;
                TAIL[i * 4 + 1] = y - w;
                TAIL[i * 4 + 2] = x;
                TAIL[i * 4 + 3] = y + w;
                TAIL_COL[i * 2] = TAIL_COL[i * 2 + 1] = Col.a(base, 1 - u * 0.5f);
            }
            g.strip(TAIL, TAIL_COL, 20);
        }
        a.kite.at(g, 0, 0, (float) Math.sin(t * 2.3f) * 2.5f, 1, 1 + (float) Math.sin(t * 9) * 0.02f, col);
    }
}
