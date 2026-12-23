package io.github.capsopasme.snowyhitch.game;

/**
 * 披风这类布：几条并排的质点链，风、重力、惯性推着走，再按原画的弯曲慢慢找回形状。
 * 坐标系固定在角色脚底（只平移、不旋转），所以“跑起来往后飘”就是一股迎面风。
 */
final class Cloth {
    final Skin skin;
    final int strands;
    final int[] from, len;          // 每条链的首个质点与质点数
    final int nodes;
    private final float[] restX, restY, restLen, bend;
    final float[] x, y;
    private final float[] ox, oy, vx, vy;
    private final float[] bx, by, ba;
    private final float gravity, drag, stiff, flutter;
    private float phase;
    private boolean fresh = true;

    Cloth(Skin skin, float[][] chains, float gravity, float drag, float stiff, float flutter) {
        this.skin = skin;
        this.gravity = gravity;
        this.drag = drag;
        this.stiff = stiff;
        this.flutter = flutter;
        strands = chains.length;
        from = new int[strands];
        len = new int[strands];
        int n = 0;
        for (int s = 0; s < strands; s++) {
            from[s] = n;
            len[s] = chains[s].length / 2;
            n += len[s];
        }
        nodes = n;
        restX = new float[n];
        restY = new float[n];
        restLen = new float[n];
        bend = new float[n];
        x = new float[n];
        y = new float[n];
        ox = new float[n];
        oy = new float[n];
        vx = new float[n];
        vy = new float[n];
        bx = new float[skin.bones];
        by = new float[skin.bones];
        ba = new float[skin.bones];
        for (int s = 0; s < strands; s++) {
            for (int i = 0; i < len[s]; i++) {
                int k = from[s] + i;
                restX[k] = chains[s][i * 2];
                restY[k] = chains[s][i * 2 + 1];
                if (i > 0) restLen[k] = (float) Math.hypot(restX[k] - restX[k - 1], restY[k] - restY[k - 1]);
                if (i > 1) {
                    bend[k] = wrap((float) (Math.atan2(restY[k] - restY[k - 1], restX[k] - restX[k - 1])
                            - Math.atan2(restY[k - 1] - restY[k - 2], restX[k - 1] - restX[k - 2])));
                }
            }
        }
    }

    private static float wrap(float a) {
        while (a > Math.PI) a -= (float) (Math.PI * 2);
        while (a < -Math.PI) a += (float) (Math.PI * 2);
        return a;
    }

    void reset() {
        fresh = true;
    }

    /**
     * @param ax,ay  布的根部（锚点）当前位置
     * @param rot    根部相对原画转过的角度（弧度）
     * @param wx,wy  相对角色的风速
     * @param jx,jy  角色速度突变带来的惯性（单位/秒，瞬时）
     * @param floor  地面在角色坐标里的 y，slope 为斜率
     * @param swell  呼吸带来的鼓起（-1~1）
     * @param behind 只许飘在身后，不许翻到身前（翻跟头时除外）
     */
    void update(float dt, float ax, float ay, float rot, float wx, float wy, float jx, float jy, float floor,
                float slope, float swell, float time, boolean behind) {
        float c = (float) Math.cos(rot), s = (float) Math.sin(rot);
        if (fresh) {
            fresh = false;
            for (int k = 0; k < nodes; k++) {
                x[k] = ax + restX[k] * c - restY[k] * s;
                y[k] = ay + restX[k] * s + restY[k] * c;
                vx[k] = vy[k] = 0;
            }
        }
        float wind = (float) Math.sqrt(wx * wx + wy * wy);
        phase += dt * (3.2f + Math.min(wind, 900) * 0.027f);
        int sub = Math.max(1, Math.min(12, (int) Math.ceil(dt / 0.0045f)));
        float h = dt / sub;
        float kd = 1 - (float) Math.exp(-drag * h);
        for (int q = 0; q < sub; q++) {
            for (int st = 0; st < strands; st++) {
                int f = from[st], n = len[st];
                // 根部两点跟着身体走
                for (int i = 0; i < 2; i++) {
                    int k = f + i;
                    ox[k] = x[k];
                    oy[k] = y[k];
                    float tx = ax + restX[k] * c - restY[k] * s, ty = ay + restX[k] * s + restY[k] * c;
                    float pull = i == 0 ? 1 : 0.30f;
                    x[k] += (tx - x[k]) * pull;
                    y[k] += (ty - y[k]) * pull;
                }
                for (int i = 1; i < n; i++) {
                    int k = f + i;
                    float u = i / (float) (n - 1);
                    if (q == 0) {
                        vx[k] -= jx * (0.35f + 0.45f * u);
                        vy[k] -= jy * (0.35f + 0.45f * u);
                    }
                    // 顺着布往梢上走的波
                    float dx = x[k] - x[k - 1], dy = y[k] - y[k - 1];
                    float d = (float) Math.sqrt(dx * dx + dy * dy) + 1e-3f;
                    float gust = (Noise.value(time * 1.7f + u * 1.3f, st * 0.8f + 3, 91) - 0.5f) * 2;
                    float wave = (float) Math.sin(phase - i * 0.92f + st * 0.75f) * 0.7f + gust * 0.8f;
                    float f0 = flutter * (0.5f + 0.45f * u) * (100 + Math.min(wind, 420) * 0.85f) * wave;
                    vx[k] += (-dy / d * f0) * h;
                    vy[k] += (dx / d * f0 + gravity) * h;
                    // 呼气时布往外鼓
                    vy[k] += swell * 26 * u * (st - (strands - 1) * 0.5f) * h * 6;
                    vx[k] += (wx - vx[k]) * kd;
                    vy[k] += (wy - vy[k]) * kd;
                    ox[k] = x[k];
                    oy[k] = y[k];
                    x[k] += vx[k] * h;
                    y[k] += vy[k] * h;
                }
                // 找回原画的弯曲：越靠根越硬
                for (int i = 2; i < n; i++) {
                    int k = f + i;
                    float a = (float) Math.atan2(y[k - 1] - y[k - 2], x[k - 1] - x[k - 2]) + bend[k];
                    float tx = x[k - 1] + (float) Math.cos(a) * restLen[k], ty = y[k - 1] + (float) Math.sin(a) * restLen[k];
                    float ks = stiff * (1.25f - 0.8f * i / (n - 1f));
                    // 折得太过就硬掰回来，免得布叠成一根刺
                    float now = (float) Math.atan2(y[k] - y[k - 1], x[k] - x[k - 1]), over = Math.abs(wrap(now - a)) - 0.62f;
                    if (over > 0) ks = Math.min(1, ks + over * 1.6f);
                    x[k] += (tx - x[k]) * ks;
                    y[k] += (ty - y[k]) * ks;
                }
            }
            for (int it = 0; it < 3; it++) {
                for (int st = 0; st < strands; st++) {
                    int f = from[st], n = len[st];
                    for (int i = 1; i < n; i++) {
                        int k = f + i;
                        float dx = x[k] - x[k - 1], dy = y[k] - y[k - 1];
                        float d = (float) Math.sqrt(dx * dx + dy * dy) + 1e-3f;
                        float e = (d - restLen[k]) / d;
                        float w0 = i == 1 ? 0 : 0.35f;
                        x[k - 1] += dx * e * w0;
                        y[k - 1] += dy * e * w0;
                        x[k] -= dx * e * (1 - w0);
                        y[k] -= dy * e * (1 - w0);
                        if (st > 0 && i < len[st - 1]) { // 相邻两条之间：不散开也不叠死
                            int o = from[st - 1] + i;
                            float rx = restX[k] - restX[o], ry = restY[k] - restY[o];
                            float r = (float) Math.sqrt(rx * rx + ry * ry);
                            dx = x[k] - x[o];
                            dy = y[k] - y[o];
                            d = (float) Math.sqrt(dx * dx + dy * dy) + 1e-3f;
                            float want = d > r * 1.1f ? r * 1.1f : d < r * 0.84f ? r * 0.84f : d;
                            e = (d - want) / d * 0.42f;
                            x[k] -= dx * e;
                            y[k] -= dy * e;
                            x[o] += dx * e;
                            y[o] += dy * e;
                        }
                    }
                }
            }
            for (int st = 0; st < strands; st++) {
                for (int i = 1; i < len[st]; i++) {
                    int k = from[st] + i;
                    float g = floor + slope * x[k] - 2;
                    if (y[k] > g) y[k] += (g - y[k]) * 0.7f;
                    if (behind) {
                        float lim = ax - 6 * (i - 1);
                        if (x[k] > lim) x[k] += (lim - x[k]) * 0.35f;
                    }
                    vx[k] = clamp((x[k] - ox[k]) / h, 2600);
                    vy[k] = clamp((y[k] - oy[k]) / h, 2600);
                }
            }
        }
        int b = 0;
        for (int st = 0; st < strands; st++) {
            for (int i = 0; i + 1 < len[st]; i++, b++) {
                int k = from[st] + i;
                bx[b] = x[k];
                by[b] = y[k];
                ba[b] = (float) Math.atan2(y[k + 1] - y[k], x[k + 1] - x[k]);
            }
        }
        skin.pose(bx, by, ba);
    }

    private static float clamp(float v, float m) {
        return v > m ? m : v < -m ? -m : v;
    }

    /** 第 st 条链的梢 */
    int tip(int st) {
        return from[st] + len[st] - 1;
    }

    float velX(int k) {
        return vx[k];
    }

    float velY(int k) {
        return vy[k];
    }
}
