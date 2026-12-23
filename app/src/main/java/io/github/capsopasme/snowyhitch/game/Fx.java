package io.github.capsopasme.snowyhitch.game;

/** 粒子与被打飞的敌人。固定大小的池子，不产生垃圾。 */
public final class Fx {
    public static final int SNOW = 0, SPARK = 1, GOLD = 2, DEBRIS = 3, PUFF = 4, STAR = 5, RING = 6;
    public static final int MAX = 420;

    public final double[] x = new double[MAX], y = new double[MAX];
    public final float[] vx = new float[MAX], vy = new float[MAX];
    public final float[] life = new float[MAX], max = new float[MAX], size = new float[MAX];
    public final int[] type = new int[MAX], color = new int[MAX];
    private int next;
    private final Rng rng = new Rng(7);

    /** 被打飞的敌人：转着圈飞出屏幕 */
    static final class Corpse {
        int type, kind;
        double x, y;
        float vx, vy, rot, spin, t = 9, seed;
    }

    final Corpse[] corpses = new Corpse[8];
    private int nextCorpse;

    public Fx() {
        for (int i = 0; i < corpses.length; i++) corpses[i] = new Corpse();
    }

    void corpse(Entity e, double x, double y, float vx, float vy, float spin) {
        Corpse c = corpses[nextCorpse];
        nextCorpse = (nextCorpse + 1) % corpses.length;
        c.type = e.type;
        c.kind = e.kind;
        c.x = x;
        c.y = y;
        c.vx = vx;
        c.vy = vy;
        c.rot = 0;
        c.spin = spin;
        c.t = 0;
        c.seed = e.seed;
    }

    void reset() {
        java.util.Arrays.fill(life, 0);
        for (Corpse c : corpses) c.t = 9;
    }

    void add(int t, double px, double py, float pvx, float pvy, float dur, float sz, int col) {
        int i = next;
        next = (next + 1) % MAX;
        type[i] = t;
        x[i] = px;
        y[i] = py;
        vx[i] = pvx;
        vy[i] = pvy;
        life[i] = max[i] = dur;
        size[i] = sz;
        color[i] = col;
    }

    void burst(int t, double px, double py, int n, float spread, float up, float dur, float sz, int col, float baseVx) {
        for (int i = 0; i < n; i++) {
            double a = rng.f() * Math.PI * 2;
            float v = spread * (0.3f + 0.7f * rng.f());
            add(t, px + rng.range(-6, 6), py + rng.range(-6, 6),
                    baseVx + (float) Math.cos(a) * v, (float) Math.sin(a) * v - up * rng.f(),
                    dur * (0.6f + 0.6f * rng.f()), sz * (0.6f + 0.8f * rng.f()), col);
        }
    }

    void update(float dt) {
        for (Corpse c : corpses) {
            c.t += dt;
            if (c.t > 1.5f) continue;
            c.vy += (c.spin < 100 ? 0 : 1500) * dt;
            if (c.spin >= 100) c.y += c.vy * dt;
            c.x += c.vx * dt;
            c.rot += c.spin * dt;
        }
        for (int i = 0; i < MAX; i++) {
            if (life[i] <= 0) continue;
            life[i] -= dt;
            x[i] += vx[i] * dt;
            y[i] += vy[i] * dt;
            switch (type[i]) {
                case SNOW:
                    vy[i] += 620 * dt;
                    break;
                case SPARK:
                    vy[i] += 900 * dt;
                    break;
                case DEBRIS:
                    vy[i] += 1300 * dt;
                    break;
                case PUFF:
                    vx[i] *= 1 - 2.2f * dt;
                    vy[i] *= 1 - 2.2f * dt;
                    size[i] += 26 * dt;
                    break;
                case RING:
                    size[i] += 900 * dt;
                    break;
                default:
                    vx[i] *= 1 - 1.5f * dt;
                    vy[i] *= 1 - 1.5f * dt;
                    break;
            }
        }
    }
}
