package io.github.capsopasme.snowyhitch.game;

import static io.github.capsopasme.snowyhitch.game.Assets.APEX;
import static io.github.capsopasme.snowyhitch.game.Assets.CRAWL;
import static io.github.capsopasme.snowyhitch.game.Assets.DOWN;
import static io.github.capsopasme.snowyhitch.game.Assets.FALL;
import static io.github.capsopasme.snowyhitch.game.Assets.GLIDE;
import static io.github.capsopasme.snowyhitch.game.Assets.IDLE;
import static io.github.capsopasme.snowyhitch.game.Assets.JUMP;
import static io.github.capsopasme.snowyhitch.game.Assets.LAND;
import static io.github.capsopasme.snowyhitch.game.Assets.LEAP;
import static io.github.capsopasme.snowyhitch.game.Assets.RISE;
import static io.github.capsopasme.snowyhitch.game.Assets.TITLE;
import static io.github.capsopasme.snowyhitch.game.Assets.TUCK;

/**
 * 暗影领主与坐骑的动画：按状态挑姿势帧并交叉淡入，披风尾部用网格变形随速度和升降飘动，
 * 再叠加挤压拉伸、俯仰和摔倒翻滚。物理判定仍在 World 里，这里只管“看起来”。
 */
final class Rig {
    private static final int NX = 12, NY = 8;
    private static final float FADE = 0.11f;
    static final float CRASH_TIME = 1.15f;
    /** 空中姿势的躯干中心高度（与 tools/art/make_art.py 的 AIR_Y 一致） */
    private static final float CORE = -46;
    private static final float HERO_SCALE = 1.16f;

    private int pose = IDLE, last = IDLE;
    private float fade = 1;
    private float squash, squashVel;
    private float tilt, tiltVel;      // 风筝摆动
    private float lean;               // 俯仰
    private float phase, amp = 3, drag;
    private float crashT = 9, spinT = 9, hopT = 9, landT = 9;
    private float wispAcc;
    private final float[] mesh = new float[(NX + 1) * (NY + 1) * 2];
    int soulColor = 0xFF8E4BFF;
    float night;

    private float t;

    Rig() {
        reset();
    }

    void reset() {
        pose = last = IDLE;
        fade = 1;
        squash = squashVel = tilt = tiltVel = lean = drag = 0;
        amp = 3;
        crashT = spinT = hopT = landT = 9;
    }

    // ---------------------------------------------------------------- 事件

    void jump(boolean air) {
        squashVel += air ? 3 : 4.2f;
        landT = 9;
    }

    void land(float hit) {
        float k = Math.min(1, hit / 1300f);
        squashVel -= 1.0f + 4.0f * k;
        if (k > 0.2f) landT = 0.2f - 0.2f * Math.min(1, 0.4f + k);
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
        squashVel -= 4;
        float vx = (float) Math.max(300, p.vx) * 0.6f;
        w.fx.burst(Fx.STAR, p.x, p.y - 50, 6, 340, 180, 0.6f, 5.5f, soulColor, vx);
    }

    boolean crashing() {
        return crashT < CRASH_TIME;
    }

    int pose() {
        return pose;
    }

    // ---------------------------------------------------------------- 更新

    void update(float dt, World w, boolean title) {
        if (dt <= 0) return;
        t += dt;
        Player p = w.p;
        float speed = w.running ? (float) Math.max(0, p.speed) : 0;
        float vy = w.running && !p.grounded && p.line == null ? (float) p.vy : 0;

        float before = crashT;
        crashT += dt;
        spinT += dt;
        hopT += dt;
        landT += dt;

        int next = choose(w, title);
        if (next != pose) {
            last = pose;
            pose = next;
            // 摔倒、进出标题这类大切换不淡入，免得重影
            fade = title || last == TITLE ? 1 : 0;
        }
        fade = Math.min(1, fade + dt / FADE);

        int n = (int) Math.ceil(dt / 0.006f);
        float h = dt / n;
        for (int s = 0; s < n; s++) {
            squashVel += (-260 * squash - 2 * 0.42f * 16.1f * squashVel) * h;
            squash += squashVel * h * 0.16f;
            float aim = 0;
            if (p.mount == Player.KITE) aim = (float) Math.max(-22, Math.min(22, p.vy * -0.05));
            tiltVel += (60 * (aim - tilt) - 2 * 0.3f * 7.75f * tiltVel) * h;
            tilt += tiltVel * h;
        }
        squash = Math.max(-0.3f, Math.min(0.26f, squash));

        float want = 0;
        if (!p.grounded && p.line == null && w.running && !w.over && !w.isHolding() && p.mount != Player.KITE) {
            want = (float) Math.max(-13, Math.min(17, Math.toDegrees(Math.atan2(p.vy, Math.max(200, p.vx))) * 0.34));
        }
        lean += (want - lean) * (1 - (float) Math.exp(-9 * dt));
        // 披风：越快抖得越急，下坠时尾巴上扬、起跳时下垂
        phase += dt * (title ? 2.6f : 5.5f + speed * 0.0075f);
        amp += ((title ? 4 : 3 + speed * 0.0045f) - amp) * (1 - (float) Math.exp(-5 * dt));
        float aim = Math.max(-20, Math.min(15, -vy * 0.022f));
        drag += (aim - drag) * (1 - (float) Math.exp(-6 * dt));

        // 贴地滑行时脚下拖出的暗影
        if (w.running && !w.over && p.grounded && p.mount == Player.NONE && speed > 300 && crashT >= CRASH_TIME) {
            wispAcc += dt;
            while (wispAcc > 0.07f) {
                wispAcc -= 0.07f;
                w.fx.burst(Fx.SPARK, p.x - 34, p.y - 8, 1, 70, 50, 0.32f, 4.5f, soulColor, speed * 0.25f);
            }
        }
        if (before < 0.42f && crashT >= 0.42f) {
            squashVel -= 4f;
            w.fx.burst(Fx.PUFF, p.x, p.y - 4, 8, 170, 60, 0.55f, 12, 0xFFFFFFFF, (float) p.vx * 0.6f);
            w.fx.burst(Fx.SNOW, p.x, p.y - 4, 12, 260, 160, 0.5f, 4, 0xFFFFFFFF, (float) p.vx * 0.6f);
        }
    }

    private int choose(World w, boolean title) {
        Player p = w.p;
        if (title) return TITLE;
        if (w.over) return w.fellInCrevasse ? FALL : TUCK;
        if (crashT < 0.42f) return TUCK;
        if (crashT < 0.8f) return DOWN;
        if (crashT < 0.98f) return CRAWL;
        if (crashT < CRASH_TIME) return RISE;
        if (p.mount == Player.KITE) return IDLE;
        if (p.mount != Player.NONE) return !p.grounded && p.vy < -200 ? JUMP : IDLE;
        if (p.line != null) return GLIDE;
        if (p.grounded) {
            if (landT < 0.17f) return LAND;
            return !w.running || p.speed < 380 ? IDLE : GLIDE;
        }
        if (w.isHolding() && p.airTime > 0.07) return TUCK;
        if (p.stomping) return FALL;
        float vy = (float) p.vy;
        double ground = w.ter.gap(p.x) ? p.y + 500 : w.ter.y(p.x);
        if (vy > 150 && ground - p.y < 100) return LEAP;
        if (vy < -200) return JUMP;
        if (vy < 260) return APEX;
        return FALL;
    }

    // ---------------------------------------------------------------- 绘制

    /** 一帧姿势：网格把身后的部分按波形错开 */
    private void frame(Gfx g, Sprite s, int color) {
        float tail = Math.max(1, -s.l - 10);
        int v = 0;
        for (int j = 0; j <= NY; j++) {
            float y = s.t + s.h * j / NY;
            for (int i = 0; i <= NX; i++) {
                float x = s.l + s.w * i / NX;
                float k = Math.max(0, Math.min(1, (-x - 10) / tail));
                float k2 = k * (0.35f + 0.65f * k);
                mesh[v++] = x + (float) Math.cos(phase * 0.8f - k * 4 + j * 0.5f) * amp * 0.4f * k2;
                mesh[v++] = y + (float) Math.sin(phase - k * 5.2f + j * 0.42f) * amp * k2 + drag * k2;
            }
        }
        g.mesh(s.tex, NX, NY, mesh, color);
    }

    /** 领主本人，脚底在原点 */
    private void hero(Gfx g, Assets a, int color) {
        float alpha = (color >>> 24) / 255f;
        a.heroGlow[pose].draw(g, Col.a(soulColor, alpha * (0.22f + 0.5f * night)));
        if (fade < 1) frame(g, a.hero[last], Col.a(color, alpha * (1 - fade)));
        frame(g, a.hero[pose], Col.a(color, alpha * Math.min(1, fade * 2)));
    }

    /** 画整个角色（含坐骑）。(x, y) 是物理位置在画布上的坐标 */
    void draw(Gfx g, Assets a, World w, float x, float y, int tint, boolean blink, boolean title) {
        Player p = w.p;
        boolean crash = crashT < CRASH_TIME;

        // 额外的视觉位移与旋转
        float lift = 0, rot = 0, alpha = 1;
        if (crash) {
            float u = Math.min(1, crashT / 0.42f);
            rot = 360 * (1 - (1 - u) * (1 - u));
            if (crashT < 0.42f) lift = 34 * (float) Math.sin(Math.PI * u);
            else if (crashT < 0.66f) lift = 9 * (float) Math.sin(Math.PI * (crashT - 0.42f) / 0.24f);
            if (!p.grounded) lift *= 0.35f;
        }
        if (spinT < 0.5f && p.mount == Player.NONE) {
            float u = spinT / 0.5f;
            rot -= 360 * u * u * (3 - 2 * u);
        }
        if (w.over) {
            float u = w.overT;
            if (w.fellInCrevasse) {
                rot += 150 * u;
                alpha = Math.max(0, 1 - Math.max(0, u - 0.7f) * 2);
            } else {
                rot -= 420 * u * (1 - Math.min(0.5f, u * 0.4f));
                lift = 90 * (float) Math.sin(Math.min(1, u / 0.9f) * Math.PI * 0.6);
                alpha = Math.max(0, 1 - Math.max(0, u - 0.45f) * 2.6f);
            }
        }
        if (alpha <= 0.01f) return;
        // 主角只受一半环境色，夜里也看得清
        int col = Col.a(Col.mix(0xFFFFFFFF, tint | 0xFF000000, 0.5f), blink ? 0.45f : alpha);
        int beast = Col.a(tint, blink ? 0.45f : alpha);

        float bodyDeg = (float) Math.toDegrees(p.ang);
        float cy = p.mount == Player.NONE ? CORE + 2 : -40;

        if (p.mount == Player.KITE) {
            g.save();
            g.translate(x, y - 40);
            g.rotate(tilt + bodyDeg * 0.25f);
            g.line(1, -40, 2, -66, 2, Col.mul(0xFF4A3426, tint));
            g.translate(0, -92);
            kite(g, a, t, beast);
            g.restore();
        }

        g.save();
        g.translate(x, y - lift);
        g.translate(0, cy);
        g.rotate((p.mount == Player.KITE ? tilt * 0.8f : bodyDeg) + rot + lean);
        g.translate(0, -cy);
        float sq = squash;
        g.scale(1 - sq * 0.7f, 1 + sq);

        float pop = hopT < 0.3f ? 0.72f + 0.28f * (float) (1 + 2.4 * Math.pow(hopT / 0.3f - 1, 3) + 1.4 * Math.pow(hopT / 0.3f - 1, 2)) : 1;
        if (p.mount == Player.WOK) {
            g.save();
            g.scale(pop, pop);
            wokBack(g, a, p.wokSpin, beast);
            g.restore();
        } else if (p.mount == Player.YAK) {
            g.save();
            g.scale(pop, pop);
            yak(g, a, p.stride * 1.6f, p.grounded, t, beast);
            g.restore();
        } else if (p.mount == Player.HARE) {
            g.save();
            g.scale(pop, pop);
            hare(g, a, p.stride, p.grounded, false, t, beast);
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
        if (p.mount != Player.NONE) g.scale(0.82f, 0.82f);
        float hover = (float) Math.sin(t * (title ? 1.8f : 7)) * (title ? 4 : p.grounded ? 1.8f : 0);
        g.translate(0, p.mount == Player.NONE && !crash ? hover - (title ? 5 : 0) : 0);
        if (!title) g.scale(HERO_SCALE, HERO_SCALE); // 只放大画面，判定不变
        hero(g, a, col);
        g.restore();
        if (p.mount == Player.WOK) {
            g.save();
            g.scale(pop, pop);
            wokFront(g, a, p.wokSpin, t, beast);
            g.restore();
        }
        g.restore();
    }

    static float seatX(int mount) {
        return mount == Player.YAK ? -10 : mount == Player.HARE ? -8 : 0;
    }

    static float seatY(int mount) {
        return mount == Player.YAK ? -66 : mount == Player.HARE ? -44 : mount == Player.WOK ? -10 : 0;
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
