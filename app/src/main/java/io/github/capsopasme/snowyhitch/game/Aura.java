package io.github.capsopasme.snowyhitch.game;

/**
 * 护身死气：一小块跟着主角走的二维流体（速度场 + 浓度场，压力投影保证会打旋）。
 * 从披风边缘、肩、手脚渗出来；吸气时被胸口往回拽，呼气时涌出去，跑起来被风拖到身后。
 * 这里只算粗格子，细丝由着色器 {@link Shaders#AURA} 顺着流速补上，所以每步只有几千个格子。
 */
final class Aura {
    static final int W = 104, H = 76;
    static final float CELL = 5.0f;
    /** 主角脚底在网格里的位置（格） */
    static final float OX = 68, OY = 56;
    private static final float STEP = 1f / 60, VEL = 700;

    private final int n = W * H;
    private float[] u = new float[n], v = new float[n], d = new float[n];
    private float[] u1 = new float[n], v1 = new float[n], d1 = new float[n];
    private final float[] p = new float[n], div = new float[n], curl = new float[n];
    final Tex tex = new Tex(W, H, new int[n]);
    private float acc, t;
    float time;

    void reset() {
        java.util.Arrays.fill(u, 0);
        java.util.Arrays.fill(v, 0);
        java.util.Arrays.fill(d, 0);
        java.util.Arrays.fill(p, 0);
        acc = 0;
        pack();
    }

    /**
     * @param vents  出气口：x,y,vx,vy,强度（主角坐标，已乘画面缩放）
     * @param wx,wy  相对主角的风
     * @param breath -1 吸满 … 1 呼尽，rate 为它的变化率
     * @param power  整体强度
     */
    void update(float dt, float[] vents, int count, float wx, float wy, float rate, float power, float cx, float cy) {
        time += dt;
        acc += dt;
        int k = 0;
        while (acc >= STEP && k++ < 3) {
            acc -= STEP;
            step(STEP, vents, count, wx, wy, rate, power, cx, cy);
        }
        if (k >= 3) acc = 0;
        if (k > 0) pack();
    }

    /** 一记推力：斩击、落地、爆发时搅动烟气 */
    void push(float x, float y, float fx, float fy, float radius, float smoke) {
        float gx = OX + x / CELL, gy = OY + y / CELL, r = radius / CELL;
        int x0 = Math.max(1, (int) (gx - r * 2)), x1 = Math.min(W - 2, (int) (gx + r * 2));
        int y0 = Math.max(1, (int) (gy - r * 2)), y1 = Math.min(H - 2, (int) (gy + r * 2));
        for (int j = y0; j <= y1; j++) {
            for (int i = x0; i <= x1; i++) {
                float dx = i - gx, dy = j - gy;
                float k = (float) Math.exp(-(dx * dx + dy * dy) / (r * r));
                int c = j * W + i;
                u[c] += fx * k;
                v[c] += fy * k;
                d[c] += smoke * k;
            }
        }
    }

    /** 从一点向四周炸开（爆发、消散） */
    void blast(float x, float y, float force, float radius, float smoke) {
        float gx = OX + x / CELL, gy = OY + y / CELL, r = radius / CELL;
        for (int j = 1; j < H - 1; j++) {
            for (int i = 1; i < W - 1; i++) {
                float dx = i - gx, dy = j - gy, q = (dx * dx + dy * dy) / (r * r);
                if (q > 6) continue;
                float k = (float) Math.exp(-q);
                float l = (float) Math.sqrt(dx * dx + dy * dy) + 0.5f;
                int c = j * W + i;
                u[c] += force * dx / l * k;
                v[c] += force * dy / l * k;
                d[c] += smoke * k;
            }
        }
    }

    private void step(float dt, float[] vents, int count, float wx, float wy, float rate, float power, float cx, float cy) {
        t += dt;
        float relax = 1 - (float) Math.exp(-2.6f * dt);
        float bx = OX + cx / CELL, by = OY + cy / CELL;
        if (bx != kernelX || by != kernelY) kernel(bx, by);
        float pull = rate * 520 * dt, up = 95 * dt;
        float[] u = this.u, v = this.v, d = this.d;
        for (int j = 1; j < H - 1; j++) {
            for (int c = j * W + 1, e = j * W + W - 1; c < e; c++) {
                float k = d[c];
                u[c] += (wx - u[c]) * relax + breatheX[c] * pull;
                v[c] += (wy - v[c]) * relax + breatheY[c] * pull - up * (k > 1 ? 1 : k);
            }
        }
        float exhale = 0.6f + 0.55f * Math.max(0, rate);
        for (int i = 0; i < count; i += 5) {
            vent(vents[i], vents[i + 1], vents[i + 2], vents[i + 3], vents[i + 4] * power * exhale, i, dt);
        }
        confine(dt);
        project();
        advect(dt);
    }

    private final float[] breatheX = new float[W * H], breatheY = new float[W * H];
    private float kernelX = -1, kernelY = -1;

    /** 呼吸的推力场：以胸口为心，往外一圈最强。位置不变就不用重算 */
    private void kernel(float bx, float by) {
        kernelX = bx;
        kernelY = by;
        for (int j = 0; j < H; j++) {
            for (int i = 0; i < W; i++) {
                float dx = i - bx, dy = j - by, q = (dx * dx + dy * dy) * 0.0042f;
                float k = q * (float) Math.exp(1 - q) / ((float) Math.sqrt(dx * dx + dy * dy) + 1);
                breatheX[j * W + i] = dx * k;
                breatheY[j * W + i] = dy * k;
            }
        }
    }

    private final float[] ex = new float[8], ey = new float[8];

    private void vent(float x, float y, float vx, float vy, float k, int id, float dt) {
        float gx = OX + x / CELL, gy = OY + y / CELL;
        int x0 = Math.max(1, (int) gx - 2), x1 = Math.min(W - 2, (int) gx + 3);
        int y0 = Math.max(1, (int) gy - 2), y1 = Math.min(H - 2, (int) gy + 3);
        // 每个口子一阵浓一阵淡，方向也慢慢摆，不会像均匀的光晕
        float puff = Noise.value(t * 1.6f + id * 0.37f, id * 1.3f, 21);
        puff = Noise.smooth(0.3f, 0.85f, puff) * 1.7f + 0.12f;
        float an = (Noise.value(t * 0.8f, id * 0.7f + 40, 22) - 0.5f) * 7;
        float fx = (float) Math.cos(an) * 46, fy = (float) Math.sin(an) * 46 - 18;
        float add = k * puff * 11f * dt;
        for (int i = x0; i <= x1; i++) ex[i - x0] = (float) Math.exp(-(i - gx) * (i - gx) * 0.62f);
        for (int j = y0; j <= y1; j++) ey[j - y0] = (float) Math.exp(-(j - gy) * (j - gy) * 0.62f);
        for (int j = y0; j <= y1; j++) {
            for (int i = x0; i <= x1; i++) {
                float w = ex[i - x0] * ey[j - y0];
                int c = j * W + i;
                d[c] = Math.min(2.2f, d[c] + add * w);
                float m = 0.30f * w;
                u[c] += (vx * 0.55f + fx - u[c]) * m;
                v[c] += (vy * 0.55f + fy - v[c]) * m;
            }
        }
    }

    /** 涡量约束：把粗格子磨掉的小漩涡补回来 */
    private void confine(float dt) {
        float[] u = this.u, v = this.v, d = this.d, curl = this.curl;
        for (int j = 1; j < H - 1; j++) {
            for (int c = j * W + 1, e = j * W + W - 1; c < e; c++) curl[c] = (v[c + 1] - v[c - 1] - u[c + W] + u[c - W]) * 0.5f;
        }
        float eps = 9.5f * dt * 60 * 0.0165f;
        for (int j = 2; j < H - 2; j++) {
            for (int c = j * W + 2, e = j * W + W - 2; c < e; c++) {
                if (d[c] < 0.01f) continue;
                float gx = Math.abs(curl[c + 1]) - Math.abs(curl[c - 1]), gy = Math.abs(curl[c + W]) - Math.abs(curl[c - W]);
                float l = (float) Math.sqrt(gx * gx + gy * gy) + 1e-3f;
                u[c] += gy / l * curl[c] * eps;
                v[c] -= gx / l * curl[c] * eps;
            }
        }
    }

    private void project() {
        float[] u = this.u, v = this.v, p = this.p, div = this.div;
        for (int j = 1; j < H - 1; j++) {
            for (int c = j * W + 1, e = j * W + W - 1; c < e; c++) {
                div[c] = (u[c + 1] - u[c - 1] + v[c + W] - v[c - W]) * 0.5f;
                p[c] *= 0.7f;
            }
        }
        // 红黑交替松弛：同色格子互不依赖，处理器能并着算
        for (int it = 0; it < 12; it++) {
            for (int j = 1; j < H - 1; j++) {
                for (int c = j * W + 1 + ((j + it) & 1), e = j * W + W - 1; c < e; c += 2) {
                    p[c] += ((p[c - 1] + p[c + 1] + p[c - W] + p[c + W] - div[c]) * 0.25f - p[c]) * 1.5f;
                }
            }
        }
        for (int j = 1; j < H - 1; j++) {
            for (int c = j * W + 1, e = j * W + W - 1; c < e; c++) {
                u[c] -= (p[c + 1] - p[c - 1]) * 0.5f;
                v[c] -= (p[c + W] - p[c - W]) * 0.5f;
            }
        }
    }

    private void advect(float dt) {
        float[] u = this.u, v = this.v, d = this.d, u1 = this.u1, v1 = this.v1, d1 = this.d1;
        float k = dt / CELL;
        float keep = (float) Math.exp(-0.95f * dt), thin = 0.22f * dt;
        for (int j = 1; j < H - 1; j++) {
            for (int i = 1; i < W - 1; i++) {
                int c = j * W + i;
                float x = i - u[c] * k, y = j - v[c] * k;
                x = x < 0.01f ? 0.01f : x > W - 1.02f ? W - 1.02f : x;
                y = y < 0.01f ? 0.01f : y > H - 1.02f ? H - 1.02f : y;
                int ix = (int) x, iy = (int) y, q = iy * W + ix;
                float fx = x - ix, fy = y - iy;
                float a = (1 - fx) * (1 - fy), b = fx * (1 - fy), e = (1 - fx) * fy, f = fx * fy;
                u1[c] = u[q] * a + u[q + 1] * b + u[q + W] * e + u[q + W + 1] * f;
                v1[c] = v[q] * a + v[q + 1] * b + v[q + W] * e + v[q + W + 1] * f;
                float s = (d[q] * a + d[q + 1] * b + d[q + W] * e + d[q + W + 1] * f) * keep - thin;
                d1[c] = s > 0 ? s : 0;
            }
        }
        this.u = u1;
        this.u1 = u;
        this.v = v1;
        this.v1 = v;
        this.d = d1;
        this.d1 = d;
    }

    /** r 浓度，g/b 流速 */
    private void pack() {
        int[] o = tex.argb;
        for (int j = 0; j < H; j++) {
            float ey = Math.min(1, Math.min(j, H - 1 - j) / 7f);
            for (int i = 0; i < W; i++) {
                int c = j * W + i;
                float edge = Math.min(ey, Math.min(1, Math.min(i, W - 1 - i) / 7f));
                int r = (int) (255 * Math.min(1, d[c] * 0.62f * edge));
                int g = (int) (127.5f + 127.5f * Math.max(-1, Math.min(1, u[c] / VEL)));
                int b = (int) (127.5f + 127.5f * Math.max(-1, Math.min(1, v[c] / VEL)));
                o[c] = 0xFF000000 | r << 16 | g << 8 | b;
            }
        }
        tex.version++;
    }

    private final float[] uni = new float[Shaders.U];

    /** 画在主角坐标系里（脚底为原点） */
    void draw(Gfx g, int soul, float alpha, float breath, Tex noise, boolean front, float dark) {
        float[] s = uni;
        s[0] = 1 / CELL;
        s[1] = OX + 0.5f;
        s[2] = OY + 0.5f;
        s[3] = time;
        s[4] = ((soul >> 16) & 255) / 255f;
        s[5] = ((soul >> 8) & 255) / 255f;
        s[6] = (soul & 255) / 255f;
        s[7] = alpha;
        s[8] = breath;
        s[9] = front ? 1 : 0;
        s[10] = dark;
        // 前景那一遍只盖住腰部以下，矩形也只画到那里
        g.effect(Shaders.AURA, null, -OX * CELL, front ? -70 : -OY * CELL, (W - OX) * CELL, (H - OY) * CELL, s, noise, tex);
    }
}
