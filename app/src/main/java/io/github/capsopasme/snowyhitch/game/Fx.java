package io.github.capsopasme.snowyhitch.game;

/** 粒子与飘字。固定大小的池子，不产生垃圾。 */
public final class Fx {
    public static final int SNOW = 0, SPARK = 1, GOLD = 2, DEBRIS = 3, PUFF = 4, STAR = 5, RING = 6;
    public static final int MAX = 420;

    public final double[] x = new double[MAX], y = new double[MAX];
    public final float[] vx = new float[MAX], vy = new float[MAX];
    public final float[] life = new float[MAX], max = new float[MAX], size = new float[MAX];
    public final int[] type = new int[MAX], color = new int[MAX];
    private int next;
    private final Rng rng = new Rng(7);

    public static final class Label {
        public String text = "";
        public float t = 9, dur = 1.3f, size = 30;
        public int color;
    }

    public final Label[] labels = new Label[4];
    private int nextLabel;

    public Fx() {
        for (int i = 0; i < labels.length; i++) labels[i] = new Label();
    }

    void reset() {
        java.util.Arrays.fill(life, 0);
        for (Label l : labels) l.t = 9;
        nextLabel = 0;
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

    /** 滑行时身后扬起的雪 */
    void spray(double px, double py, double speed) {
        float k = (float) Math.min(1, speed / 1100);
        add(SNOW, px - rng.range(10, 30), py - rng.range(0, 5),
                (float) speed * rng.range(0.25f, 0.55f), -rng.range(30, 210) * (0.4f + k),
                rng.range(0.2f, 0.48f), rng.range(2.5f, 6.5f), 0xFFFFFFFF);
    }

    void label(String s, int color, float size) {
        Label l = labels[nextLabel];
        nextLabel = (nextLabel + 1) % labels.length;
        l.text = s;
        l.color = color;
        l.size = size;
        l.t = 0;
        l.dur = 1.3f;
    }

    void update(float dt) {
        for (Label l : labels) l.t += dt;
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
