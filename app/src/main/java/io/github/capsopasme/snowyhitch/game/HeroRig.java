package io.github.capsopasme.snowyhitch.game;

/**
 * 暗影领主。没有逐帧图：每个动作是一组关节目标，腿用两段反解踩在地上，
 * 换动作时把“上一刻的差值和速度”按临界阻尼慢慢消掉，所以任何两个动作之间都是连续的。
 * 披风、飘带、下摆是布料，护身死气见 {@link Aura}。
 *
 * <p>坐标：原点在脚底，x 朝前、y 朝下，单位是设计单位。角度用度，四肢 0 = 自然下垂、正 = 朝前。
 */
final class HeroRig {
    static final int RUN = 0, AIR = 1, FLIP = 2, SLIDE = 3, DIVE = 4, HURT = 5, GRIND = 6, RIDE = 7, HANG = 8,
            IDLE = 9, OVER = 10;

    /** 每帧由外面填好的处境 */
    static final class Cue {
        int state = IDLE;
        float stateT;          // 进入该状态多久
        float speed, vx, vy;   // 沿地速度与空中速度
        float slope;           // 脚下坡度（弧度）
        float floor;           // 地面在角色坐标里的 y（贴地为 0）
        int swing = -1;        // 斩击招式 0/1/2，-1 没在挥
        float swingT;          // 挥出多久
        boolean charged;       // 无敌冲刺中
    }

    static final float SWING = 0.34f;

    private static final int HX = 0, HY = 1, LEAN = 2, NECK = 3, HEAD = 4, AN1 = 5, AN2 = 6, AN3 = 7, AF1 = 8, AF2 = 9,
            AF3 = 10, NX = 11, NY = 12, NP = 13, FX = 14, FY = 15, FP = 16, N = 17;

    private static final float L1 = 24, L2 = 25, TORSO = 31;
    private static final float ART_LEAN = 33; // 躯干原画本身的前倾
    static final float CORE = -46;

    final Cue cue = new Cue();
    private final float[] want = new float[N], cur = new float[N], prev = new float[N], off = new float[N],
            offV = new float[N], tmp = new float[N];
    private int state = -1;
    private float t, run, breath, breathV;
    private float blend = 1;
    private float dip, dipV;         // 落地屈膝
    private float headLag, headLagV;
    private float rot;               // 整体翻转（度）
    private float turn;              // 绕竖轴转身（弧度，挥第三刀）
    private float swingW;
    private float lastVx, lastVy;
    private boolean fresh = true;
    private float blinkT = 2;

    // 解算出来的关节
    final float[] neck = new float[2], hipN = new float[2], hipF = new float[2], kneeN = new float[2],
            kneeF = new float[2], footN = new float[2], footF = new float[2], shoulderN = new float[2],
            shoulderF = new float[2], handN = new float[2], handF = new float[2], head = new float[2];
    private float thighN, shinN, thighF, shinF, torsoA;

    private Cloth cape, capeF, robe;
    private Skin armN, armF;
    private final float[] ax = new float[3], ay = new float[3], aa = new float[3];
    private Assets a;

    private static final float U = 0.25f;

    private static float[] chain(float px, float py, float unit, float... art) {
        float[] o = new float[art.length];
        for (int i = 0; i < art.length; i += 2) {
            o[i] = (art[i] - px) * unit;
            o[i + 1] = (art[i + 1] - py) * unit;
        }
        return o;
    }

    private Sprite pFoot, pFootE, pThigh, pThighE, pShin, pShinE, pTorso, pTorsoE, pCollar, pCollarE, pHelm, pHelmE;

    void bind(Assets assets) {
        a = assets;
        pFoot = a.part("hp_foot");
        pFootE = a.part("hp_foot_e");
        pThigh = a.part("hp_thigh");
        pThighE = a.part("hp_thigh_e");
        pShin = a.part("hp_shin");
        pShinE = a.part("hp_shin_e");
        pTorso = a.part("hp_torso");
        pTorsoE = a.part("hp_torso_e");
        pCollar = a.part("hp_collar");
        pCollarE = a.part("hp_collar_e");
        pHelm = a.part("hp_helm");
        pHelmE = a.part("hp_helm_e");
        float[][] c = {
                chain(468, 124, U, 468, 118, 412, 158, 345, 184, 270, 170, 195, 146, 120, 128, 40, 132),
                chain(468, 124, U, 470, 128, 410, 200, 335, 230, 255, 238, 180, 222, 110, 208, 30, 238),
                chain(468, 124, U, 470, 138, 400, 232, 330, 272, 258, 292, 190, 292, 135, 300, 90, 380),
                chain(468, 124, U, 474, 146, 420, 226, 366, 274, 322, 312, 296, 344, 285, 378),
        };
        cape = new Cloth(new Skin(a.part("hp_cape"), a.part("hp_cape_e"), 18, 11, c, 2.6f), c, 460, 4.2f, 0.17f, 3.0f);
        // 远侧再来一层小一号的，前后错开才有厚度
        float[][] f = new float[4][];
        for (int i = 0; i < 4; i++) {
            f[i] = c[i].clone();
            for (int k = 0; k < f[i].length; k++) f[i][k] *= 0.84f;
        }
        Sprite cp = a.part("hp_cape");
        Sprite small = new Sprite(cp.tex, cp.l * 0.84f, cp.t * 0.84f, cp.w * 0.84f, cp.h * 0.84f);
        capeF = new Cloth(new Skin(small, small, 14, 9, f, 2.6f), f, 420, 3.6f, 0.14f, 3.4f);
        float[][] r = {
                chain(505, 322, U, 500, 316, 440, 330, 390, 352, 340, 372, 306, 400),
                chain(505, 322, U, 508, 320, 460, 372, 420, 420, 440, 470, 455, 500),
                chain(505, 322, U, 530, 322, 520, 372, 500, 420, 480, 460),
        };
        robe = new Cloth(new Skin(a.part("hp_robe"), a.part("hp_robe_e"), 11, 9, r, 2.4f), r, 520, 4.4f, 0.13f, 4.2f);
        float[][] arm = {chain(313, 146, 0.35f, 313, 146, 337, 186, 350, 214, 360, 250)};
        armN = new Skin(a.part("hp_arm"), a.part("hp_arm_e"), 5, 10, arm, 3.2f);
        armF = new Skin(a.part("hp_arm"), a.part("hp_arm_e"), 5, 10, arm, 3.2f);
    }

    void reset() {
        fresh = fresh2 = true;
        state = -1;
        java.util.Arrays.fill(off, 0);
        java.util.Arrays.fill(offV, 0);
        dip = dipV = rot = turn = swingW = 0;
        if (cape != null) {
            cape.reset();
            capeF.reset();
            robe.reset();
        }
    }

    /** 落地：按冲击力度往下一蹲再弹回来 */
    void land(float hit) {
        dipV += 60 + Math.min(1, hit / 1200f) * 260;
    }

    void kick(float v) {
        dipV += v;
    }

    float breath() {
        return breath;
    }

    float runPhase() {
        return run;
    }

    // ---------------------------------------------------------------- 动作

    // 冲刺跑的摆腿：时刻、脚踝 x、离地高度、脚尖朝下的角度（支撑相由速度决定，不在表里）
    private static final float[][] SWING_LEG = {
            {0.00f, -1.00f, 7, 52}, {0.14f, -1.12f, 19, 84}, {0.32f, -0.84f, 32, 96}, {0.50f, -0.10f, 31, 62},
            {0.66f, 0.72f, 25, 16}, {0.82f, 1.12f, 13, -14}, {0.94f, 0.92f, 3.5f, -13}, {1.00f, 0.66f, 0, -8},
    };

    private static float hermite(float[][] k, int c, float u) {
        int i = 0;
        while (i < k.length - 2 && u > k[i + 1][0]) i++;
        float h = k[i + 1][0] - k[i][0], q = (u - k[i][0]) / h;
        float m0 = i == 0 ? (k[1][c] - k[0][c]) / h : (k[i + 1][c] - k[i - 1][c]) / (k[i + 1][0] - k[i - 1][0]);
        float m1 = i + 2 >= k.length ? (k[i + 1][c] - k[i][c]) / h : (k[i + 2][c] - k[i][c]) / (k[i + 2][0] - k[i][0]);
        float q2 = q * q, q3 = q2 * q;
        return (2 * q3 - 3 * q2 + 1) * k[i][c] + (q3 - 2 * q2 + q) * h * m0 + (-2 * q3 + 3 * q2) * k[i + 1][c]
                + (q3 - q2) * h * m1;
    }

    /** 一条腿在相位 u 的位置：前一段踩实不滑步，后一段收腿前摆 */
    private void leg(float[] o, int at, float u, float reach, float duty, float lift) {
        u -= (float) Math.floor(u);
        float x, y, p;
        if (u < duty) {
            float q = u / duty;
            x = reach * (0.66f - 1.66f * q);
            float peel = Math.max(0, (q - 0.55f) / 0.45f);
            y = -7 * peel * peel;
            p = -8 + 8 * Math.min(1, q * 5) + 52 * peel * peel;
        } else {
            float q = (u - duty) / (1 - duty);
            x = reach * hermite(SWING_LEG, 1, q);
            y = -hermite(SWING_LEG, 2, q) * lift;
            p = hermite(SWING_LEG, 3, q);
        }
        o[at] = x;
        o[at + 1] = y;
        o[at + 2] = p;
    }

    /** 一个完整循环（两步）跨多远，骨骼单位。画面放大了 {@link Scene#HERO} 倍，推进相位时要除掉，脚才不打滑 */
    static float stride(float speed) {
        return Math.max(146 + speed * 0.112f, speed / Scene.HERO / 2.9f); // 步频封顶，再快就靠步幅
    }

    private void runPose(float[] o, float speed) {
        float k = Math.max(0.25f, Math.min(1.25f, speed / 620));
        float duty = Math.min(0.235f, 50 / stride(speed));
        float reach = stride(speed) * duty / 1.66f;
        leg(o, NX, run, reach, duty, 0.72f + 0.28f * k);
        leg(o, FX, run + 0.5f, reach, duty, 0.72f + 0.28f * k);
        float w = run * 6.2832f, w2 = w * 2;
        o[HX] = 2 + 1.2f * (float) Math.cos(w2 - 0.6f);
        o[HY] = -45 + 2.6f * (float) Math.cos(w2 - duty * 6.9f);
        o[LEAN] = 25 + 7 * k + 2.2f * (float) Math.sin(w2 + 0.5f);
        o[NECK] = 8 + 3 * k + 1.6f * (float) Math.sin(w2 - 0.4f);
        o[HEAD] = 7 + 2 * k + 2.0f * (float) Math.sin(w2 - 1.0f);
        // 手臂和腿反相；前摆时肘收紧，后摆时放开，爪尖慢半拍
        float sN = (float) Math.sin(w + 0.35f), sF = -sN;
        float lag = (float) Math.sin(w - 0.35f);
        o[AN1] = -20 + 46 * sN * k;
        o[AN2] = 52 + 26 * lag;
        o[AN3] = 6 + 14 * (float) Math.sin(w - 1.1f);
        o[AF1] = -4 + 48 * sF * k;
        o[AF2] = 56 - 26 * lag;
        o[AF3] = 6 - 14 * (float) Math.sin(w - 1.1f);
    }

    private static void set(float[] o, float... v) {
        System.arraycopy(v, 0, o, 0, N);
    }

    private static void mix(float[] o, float[] b, float k) {
        for (int i = 0; i < N; i++) o[i] += (b[i] - o[i]) * k;
    }

    private static float ss(float a, float b, float x) {
        return Noise.smooth(a, b, x);
    }

    private void target(float[] o) {
        Cue c = cue;
        float sin = (float) Math.sin(t * 2.1f);
        float br = breath;
        switch (c.state) {
            case RUN:
                runPose(o, c.speed);
                break;
            case AIR: {
                // 上升 → 顶点 → 下落，三个姿势按竖直速度连续混合
                float up = ss(-60, -420, c.vy), down = ss(60, 520, c.vy);
                float fl = (float) Math.sin(t * 9) * 3;
                set(o, 3, -49, 17, 4, 2, -52, 34, 12, 74, 40, 10, 15, -26, 26, -13, -15, 58);          // 顶点：收腿滑翔
                if (up > 0) {
                    set(tmp, 2, -50, 22, 0, -4, -66, 22, 14, 112, 26, -12, 13, -31, 18, -21, -1, 74);   // 蹬地上窜
                    mix(o, tmp, up);
                }
                if (down > 0) {
                    set(tmp, 0, -47, 9, 15, 14, -98, 30, 18, 86, 26, 22, 17, -8, -10, -11, -15, 30);    // 张开双臂找落点
                    mix(o, tmp, down);
                }
                o[AN1] += fl;
                o[AF1] -= fl * 0.8f;
                o[NX] += (float) Math.sin(t * 7) * 1.2f;
                o[FX] += (float) Math.sin(t * 7 + 2) * 1.6f;
                break;
            }
            case FLIP: {
                float q = Math.min(1, c.stateT / 0.42f);
                set(o, 2, -50, 34, 26, 20, 62, 72, 24, 70, 78, 24, 11, -33, 40, 4, -31, 52);           // 抱膝成团
                set(tmp, 1, -48, 13, 8, 6, -72, 28, 14, 94, 26, 16, 16, -10, -4, -13, -14, 34);
                mix(o, tmp, ss(0.66f, 1, q));
                break;
            }
            case SLIDE: {
                float j = (float) Math.sin(t * 34) * 0.7f;
                set(o, -7, -17 + j, -47, -30, -13, -58, 16, 26, 52, 46, 10, 31, -5.5f, -18, 9, -4, 34);
                break;
            }
            case DIVE:
                set(o, 0, -48, 4, 12, 18, -148, 14, 10, -128, 22, 10, 3, 2, 74, -5, -13, 62);
                break;
            case HURT: {
                float q = Math.min(1, c.stateT / 0.5f);
                set(o, -7, -41, -27, -30, -26, 66, 30, 34, 92, 24, 30, 17, -12, -24, 3, -2, 8);
                runPose(tmp, c.speed);
                tmp[LEAN] += 12;
                tmp[HY] += 5;
                mix(o, tmp, ss(0.45f, 1, q));
                break;
            }
            case GRIND:
                set(o, 0, -40 + sin, 16 + sin * 2, 5, 3, -76 + (float) Math.sin(t * 5.3f) * 11, 22, 10,
                        78 + (float) Math.sin(t * 4.7f + 1) * 10, 20, -10, -15, -4, 4, 14, -4, -4);
                break;
            case RIDE: {
                float j = (float) Math.sin(t * 11) * Math.min(1, c.speed / 600);
                set(o, -4, -13 + j * 1.2f, 15 + j * 2, 6, 3 + j * 1.5f, 48 + j * 3, 34, 6, 58, 30, 6, 10, 9, 10, 14, 8, 6);
                break;
            }
            case HANG: {
                float j = (float) Math.sin(t * 3.4f) * 5;
                set(o, -4, -46, 20, 5, 2, 158, 14, 0, 150, 18, 0, -17 + j, -15, 60, -25 + j * 1.4f, -20, 72);
                break;
            }
            default:
                set(o, 0, -50.5f + br * 0.7f, 7 + br * 1.8f, 1 + br, -1 + sin * 1.6f, 4 + br * 4, 22 + br * 5, 10 + br * 6, -16 - br * 3,
                        30, 12, 10, 0, 0, -12, 0, 0);
                break;
        }
        if (c.state == RUN || c.state == HURT || c.state == GRIND || c.state == IDLE || c.state == SLIDE) {
            // 斜坡：脚跟着坡面走，身子只跟一小半
            float k = (float) Math.tan(c.slope);
            o[NY] += o[NX] * k;
            o[FY] += o[FX] * k;
            float d = (float) Math.toDegrees(c.slope);
            o[NP] += d;
            o[FP] += d;
            o[LEAN] += d * (c.state == SLIDE ? 0.7f : 0.3f);
            o[HY] += Math.abs(k) * 4;
        }
    }

    /** 挥爪只盖住上半身，腿照跑 */
    private void swing(float[] o) {
        float u = cue.swingT / SWING;
        float wind = 1 - ss(0.02f, 0.2f, u), hit = ss(0.06f, 0.34f, u), end = ss(0.55f, 1, u);
        float over = (float) Math.sin(Math.min(1, u * 1.6f) * Math.PI);
        turn = 0;
        switch (cue.swing) {
            case 0: // 近侧的手从头顶劈到身前
                o[AN1] = -168 * wind + (1 - wind) * (-168 + 232 * hit) + over * 8;
                o[AN2] = 62 * (1 - hit) + 14;
                o[AN3] = -30 * (1 - hit) + 26 * hit;
                o[AF1] = o[AF1] * 0.3f - 46;
                o[AF2] = 40;
                o[LEAN] += -14 * wind + 17 * hit * (1 - end * 0.7f);
                o[HEAD] += -8 * wind + 6 * hit;
                o[HX] += 7 * hit * (1 - end);
                break;
            case 1: // 远侧的手自下往上撩
                o[AF1] = -78 + 236 * hit;
                o[AF2] = 44 * (1 - hit) + 10;
                o[AF3] = -20 + 40 * hit;
                o[AN1] = -34 - 26 * hit;
                o[AN2] = 36;
                o[LEAN] += 12 * wind - 13 * hit * (1 - end * 0.7f);
                o[HEAD] += -10 * hit;
                o[HY] -= 4 * hit * (1 - end);
                break;
            default: // 拧身横扫
                turn = 6.2832f * ss(0.04f, 0.72f, u);
                o[AN1] = 86;
                o[AN2] = 6;
                o[AN3] = 10;
                o[AF1] = -84;
                o[AF2] = 8;
                o[LEAN] = 14;
                o[HEAD] += 3;
                o[HY] -= 3 * over;
                break;
        }
    }

    // ---------------------------------------------------------------- 更新

    void update(float dt) {
        if (dt <= 0) return;
        Cue c = cue;
        t += dt;
        // 呼吸：站着慢而深，跑起来快一些；吸气比呼气短
        float rate = c.state == IDLE ? 0.36f : 0.52f + Math.min(0.35f, c.speed / 2600);
        breathV += dt * rate;
        float bp = breathV - (float) Math.floor(breathV);
        breath = bp < 0.4f ? -(float) Math.cos(bp / 0.4f * Math.PI) : (float) Math.cos((bp - 0.4f) / 0.6f * Math.PI);
        if (c.state == RUN || c.state == HURT) run += dt * c.speed / Scene.HERO / stride(c.speed);
        if (run > 1000) run -= 1000;

        target(want);
        boolean changed = c.state != state;
        if (fresh) {
            System.arraycopy(want, 0, cur, 0, N);
            System.arraycopy(want, 0, prev, 0, N);
            java.util.Arrays.fill(off, 0);
            java.util.Arrays.fill(offV, 0);
        } else if (changed) {
            // 记下当前姿势与新目标的差（含速度），之后让差值平滑归零
            for (int i = 0; i < N; i++) {
                float v = (cur[i] - prev[i]) / Math.max(dt, 0.004f);
                off[i] = cur[i] - want[i];
                offV[i] = Math.max(-1600, Math.min(1600, v * 0.6f));
            }
        }
        state = c.state;
        float om = state == HURT ? 30 : state == RUN ? 15 : state == IDLE ? 9 : 21;
        System.arraycopy(cur, 0, prev, 0, N);
        float e = (float) Math.exp(-om * dt);
        for (int i = 0; i < N; i++) {
            float b = offV[i] + om * off[i];
            float x = (off[i] + b * dt) * e;
            offV[i] = (offV[i] - om * b * dt) * e;
            off[i] = x;
            cur[i] = want[i] + x;
        }
        // 挥击权重：进得快、收得慢
        float tw = c.swing >= 0 && c.swingT < SWING ? 1 : 0;
        swingW += (tw - swingW) * (1 - (float) Math.exp(-(tw > 0 ? 60 : 11) * dt));
        if (c.swing >= 0 && c.swingT < SWING) {
            System.arraycopy(cur, 0, tmp, 0, N);
            swing(tmp);
            System.arraycopy(tmp, 0, held, 0, N);
        } else {
            turn = 0;
        }
        System.arraycopy(cur, 0, show, 0, N);
        if (swingW > 0.004f) for (int i = 0; i < NX; i++) show[i] += (held[i] - show[i]) * swingW;

        // 落地下蹲弹簧
        int n = (int) Math.ceil(dt / 0.004f);
        float h = dt / n;
        for (int i = 0; i < n; i++) {
            dipV += (-420 * dip - 2 * 0.52f * 20.5f * dipV) * h;
            dip += dipV * h;
        }
        dip = Math.max(-7, Math.min(20, dip));
        // 头慢半拍
        float hv = (c.vy) * 0.012f + (dipV * 0.05f);
        headLagV += (-260 * (headLag - hv) - 2 * 0.5f * 16 * headLagV) * dt;
        headLag += headLagV * dt;
        headLag = Math.max(-16, Math.min(16, headLag));

        rot = c.state == FLIP ? 360 * flipCurve(Math.min(1, c.stateT / 0.42f)) : 0;
        blinkT -= dt;
        if (blinkT < -0.16f) blinkT = 2.4f + 2.6f * Noise.hash((int) (t * 10), 3, 5);
        solve();

        float jx = fresh ? 0 : clamp(c.vx - lastVx, 160), jy = fresh ? 0 : clamp(c.vy - lastVy, 900);
        lastVx = c.vx;
        lastVy = c.vy;
        fresh = false;
        float spin = (float) Math.toRadians(rot);
        float whirl = turn > 0 && turn < 6.28f ? 1 : 0;
        float wx = -Math.max(c.state == IDLE ? 250 + 60 * (float) Math.sin(t * 0.7f) : 90, Math.min(c.vx, 1000) * 0.86f) - whirl * 500;
        float wy = -c.vy * 0.62f + (c.state == IDLE ? -34 : 0);
        float slope = (float) Math.tan(c.slope);
        float ca = (torsoA - (float) Math.toRadians(10)) * 0.42f + spin;
        boolean tidy = c.state != FLIP;
        float bxs = neck[0] - 4, bys = neck[1] + 6;
        rotate(bxs, bys, spin);
        // 跑步的上下颠簸只传一小半给披风，否则步频会把布抽得乱抖
        float ex = fresh2 ? 0 : hangX - rx, ey = fresh2 ? 0 : hangY - ry;
        float el = (float) Math.sqrt(ex * ex + ey * ey), keep = (float) Math.exp(-9 * dt) * (el > 5 ? 5 / el : 1);
        fresh2 = false;
        hangX = rx + ex * keep;
        hangY = ry + ey * keep;
        float sx = hangX - rx, sy = hangY - ry;
        rx = hangX;
        ry = hangY;
        cape.update(dt, rx, ry, ca, wx, wy, jx * 0.28f, jy * 0.4f, c.floor, slope, breath, t, tidy);
        rotate(neck[0] - 1, neck[1] + 5, spin);
        rx += sx;
        ry += sy;
        capeF.update(dt, rx, ry, ca + 0.12f, wx * 0.92f, wy - 40, jx * 0.32f, jy * 0.45f, c.floor, slope, breath, t + 5, tidy);
        rotate(show[HX] + 4, show[HY] + dip * 0.8f - 5, spin);
        robe.update(dt, rx, ry, (float) Math.toRadians(16) + spin, wx * 0.8f, wy, jx * 0.5f, jy * 0.4f, c.floor, slope, breath * 0.6f, t + 9, false);
    }

    private final float[] held = new float[N], show = new float[N];
    private float rx, ry, hangX, hangY;
    private boolean fresh2 = true;

    /** 绕身体中心转 spin 弧度后的位置，结果放在 rx、ry */
    private void rotate(float x, float y, float spin) {
        float c = (float) Math.cos(spin), s = (float) Math.sin(spin);
        rx = x * c - (y - CORE) * s;
        ry = CORE + x * s + (y - CORE) * c;
    }

    private static float clamp(float v, float m) {
        return v > m ? m : v < -m ? -m : v;
    }

    private static float flipCurve(float q) {
        return q < 0.5f ? 2 * q * q * 0.9f + q * 0.1f : 1 - 2 * (1 - q) * (1 - q) * 0.9f - (1 - q) * 0.1f;
    }

    /** 从姿势算出每个关节 */
    private void solve() {
        float[] p = show;
        float hx = p[HX], hy = p[HY] + dip;
        torsoA = (float) Math.toRadians(p[LEAN]);
        float chest = 1 + breath * 0.012f;
        neck[0] = hx + (float) Math.sin(torsoA) * TORSO * chest;
        neck[1] = hy - (float) Math.cos(torsoA) * TORSO * chest;
        float ux = (float) Math.cos(torsoA), uy = (float) Math.sin(torsoA);
        shoulderN[0] = neck[0] - 3.5f * ux - 4.5f * uy;
        shoulderN[1] = neck[1] - 3.5f * uy + 4.5f * ux;
        shoulderF[0] = neck[0] + 4.5f * ux - 5 * uy;
        shoulderF[1] = neck[1] + 4.5f * uy + 5 * ux;
        hipN[0] = hx - 1.5f;
        hipN[1] = hy;
        hipF[0] = hx + 3;
        hipF[1] = hy - 0.8f;
        thighN = ik(hipN, p[NX], p[NY] - 5.4f, footN, kneeN);
        shinN = shin;
        thighF = ik(hipF, p[FX] + 3, p[FY] - 5.4f, footF, kneeF);
        shinF = shin;
        arm(armN, shoulderN, p[AN1], p[AN2], p[AN3], handN);
        arm(armF, shoulderF, p[AF1], p[AF2], p[AF3], handF);
        head[0] = neck[0];
        head[1] = neck[1];
    }

    private float shin;

    /** 两段反解，膝盖朝前。返回大腿角（弧度，0 = 朝下） */
    private float ik(float[] hip, float tx, float ty, float[] foot, float[] knee) {
        float dx = tx - hip[0], dy = ty - hip[1];
        float d = (float) Math.sqrt(dx * dx + dy * dy);
        float m = (L1 + L2) * 0.992f;
        if (d > m) {
            dx *= m / d;
            dy *= m / d;
            d = m;
        }
        if (d < 9) d = 9;
        float base = (float) Math.atan2(dx, dy);
        float ca = (L1 * L1 + d * d - L2 * L2) / (2 * L1 * d);
        float th = base + (float) Math.acos(Math.max(-1, Math.min(1, ca)));
        knee[0] = hip[0] + (float) Math.sin(th) * L1;
        knee[1] = hip[1] + (float) Math.cos(th) * L1;
        foot[0] = hip[0] + dx;
        foot[1] = hip[1] + dy;
        shin = (float) Math.atan2(foot[0] - knee[0], foot[1] - knee[1]);
        return th;
    }

    private static final float[] ARM = {16.3f, 10.8f, 13.1f};

    private void arm(Skin s, float[] from, float a1, float a2, float a3, float[] hand) {
        float x = from[0], y = from[1];
        float[] deg = {a1, a1 + a2, a1 + a2 + a3};
        for (int i = 0; i < 3; i++) {
            float r = (float) Math.toRadians(90 - deg[i]);
            ax[i] = x;
            ay[i] = y;
            aa[i] = r;
            x += (float) Math.cos(r) * ARM[i];
            y += (float) Math.sin(r) * ARM[i];
        }
        hand[0] = x;
        hand[1] = y;
        s.pose(ax, ay, aa);
    }

    // ---------------------------------------------------------------- 绘制

    private void part(Gfx g, Sprite s, Sprite glow, float x, float y, float rad, int color, int glowColor) {
        g.save();
        g.translate(x, y);
        g.rotate((float) Math.toDegrees(rad));
        s.draw(g, color);
        if (glowColor != 0) glow.draw(g, glowColor);
        g.restore();
    }

    private void legOf(Gfx g, float[] hip, float th, float[] knee, float sh, float[] foot, float pitch, int color, int glow) {
        part(g, pFoot, pFootE, foot[0], foot[1], (float) Math.toRadians(pitch), color, glow);
        part(g, pThigh, pThighE, hip[0], hip[1], -th, color, glow);
        part(g, pShin, pShinE, knee[0], knee[1], -sh, color, glow);
    }

    /**
     * 画出整个人，脚底在原点。
     *
     * @param color 环境色（含透明度）
     * @param soul  魂火颜色
     */
    void draw(Gfx g, int color, int soul) {
        float al = (color >>> 24) / 255f;
        float pulse = 0.34f + 0.26f * (breath * 0.5f + 0.5f) + (cue.charged ? 0.3f : 0);
        int glow = Col.a(soul, al * pulse), dimGlow = Col.a(soul, al * pulse * 0.45f);
        int far = Col.mul(color, 0xFF8E88A6);
        float[] p = show;
        // 布已经在世界方向里了，不再跟着翻转
        g.save();
        flipTurn(g);
        capeF.skin.draw(g, Col.mul(color, 0xFF9A90B8));
        g.restore();
        g.save();
        flipTurn(g);
        g.translate(0, CORE);
        g.rotate(rot);
        g.translate(0, -CORE);
        armF.draw(g, far);
        armF.drawGlow(g, dimGlow);
        legOf(g, hipF, thighF, kneeF, shinF, footF, p[FP], far, dimGlow);
        g.restore();
        g.save();
        flipTurn(g);
        cape.skin.draw(g, color);
        cape.skin.drawGlow(g, Col.a(soul, al * pulse * 0.55f));
        robe.skin.draw(g, color);
        robe.skin.drawGlow(g, dimGlow);
        g.restore();
        g.save();
        flipTurn(g);
        g.translate(0, CORE);
        g.rotate(rot);
        g.translate(0, -CORE);
        legOf(g, hipN, thighN, kneeN, shinN, footN, p[NP], color, glow);
        Sprite ts = pTorso;
        g.save();
        g.translate(p[HX], p[HY] + dip + 2);
        g.rotate(p[LEAN] - ART_LEAN);
        g.scale(1 + breath * 0.018f, 1 + breath * 0.01f);
        ts.draw(g, color);
        pTorsoE.draw(g, glow);
        g.restore();
        g.save();
        g.translate(neck[0], neck[1]);
        g.save();
        g.rotate(p[NECK] + headLag * 0.4f);
        pCollar.draw(g, color);
        pCollarE.draw(g, glow);
        g.restore();
        g.rotate(p[HEAD] + headLag);
        g.translate(0.4f, -9.6f);
        pHelm.draw(g, color);
        pHelmE.draw(g, Col.a(soul, al * Math.min(1, pulse + 0.15f)));
        eye(g, al, soul);
        g.restore();
        armN.draw(g, color);
        armN.drawGlow(g, glow);
        g.restore();
    }

    /** 绕竖轴转身：左右压扁再翻过来 */
    private void flipTurn(Gfx g) {
        if (turn <= 0) return;
        float c = (float) Math.cos(turn);
        if (Math.abs(c) < 0.42f) c = c < 0 ? -0.42f : 0.42f;
        g.scale(c, 1);
    }

    private void eye(Gfx g, float al, int soul) {
        float open = blinkT < 0 ? Math.max(0.12f, Math.abs(blinkT + 0.08f) / 0.08f) : 1;
        float f = 0.86f + 0.14f * (float) Math.sin(t * 13) * (float) Math.sin(t * 7.3f);
        float x = 4.6f, y = -4.4f;
        float k = (cue.charged ? 0.62f : 0.42f) * f;
        a.glow.at(g, x, y, 0, k * 0.8f, k * 0.5f * open, Col.a(soul, al * 0.6f));
        a.glow.at(g, x + 0.8f, y - 0.2f, 30, 0.16f, 0.055f * open, Col.a(0xFFFFFFFF, al * 0.9f));
    }

    /** 供死气取用：布料的梢、肩、角尖、手脚。每项 x,y,vx,vy,强度 */
    int vents(float[] out) {
        int n = 0;
        n = strand(out, n, cape, 1.0f);
        n = strand(out, n, capeF, 0.5f);
        n = strand(out, n, robe, 0.8f);
        n = joint(out, n, shoulderN, 0.55f);
        n = joint(out, n, neck, 0.5f);
        n = joint(out, n, handN, 0.4f);
        n = joint(out, n, handF, 0.3f);
        n = joint(out, n, footN, 0.42f);
        n = joint(out, n, footF, 0.34f);
        n = joint(out, n, kneeN, 0.22f);
        return n;
    }

    private int strand(float[] out, int n, Cloth c, float k) {
        for (int s = 0; s < c.strands; s++) {
            for (int i = 2; i < c.len[s]; i++) {
                int b = c.from[s] + i;
                float u = i / (float) (c.len[s] - 1);
                out[n++] = c.x[b];
                out[n++] = c.y[b];
                out[n++] = c.velX(b);
                out[n++] = c.velY(b);
                out[n++] = k * (0.25f + 0.75f * u * u);
            }
        }
        return n;
    }

    private int joint(float[] out, int n, float[] j, float k) {
        rotate(j[0], j[1], (float) Math.toRadians(rot));
        out[n++] = rx;
        out[n++] = ry;
        out[n++] = 0;
        out[n++] = 0;
        out[n++] = k;
        return n;
    }
}
