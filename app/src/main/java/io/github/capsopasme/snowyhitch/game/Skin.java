package io.github.capsopasme.snowyhitch.game;

/**
 * 一张贴图蒙在若干根骨头上：网格顶点按到各段骨头的距离分权重，骨头怎么弯贴图就怎么弯。
 * 披风、飘带、手臂都用它，所以关节处没有硬接缝。坐标以贴图的锚点为原点。
 */
final class Skin {
    private static final int K = 4;

    final Sprite art, glow;
    final int nx, ny, bones;
    private final float[] rest;            // 顶点静止位置
    private final float[] rx, ry, ra;      // 骨头起点与朝向（静止）
    private final int[] idx;
    private final float[] wt;
    final float[] mesh;

    /**
     * @param chains 每条折线是一串关节 {x0,y0,x1,y1,…}；相邻两点构成一根骨头，按顺序编号
     * @param soft   权重衰减：越大弯得越硬
     */
    Skin(Sprite art, Sprite glow, int nx, int ny, float[][] chains, float soft) {
        this.art = art;
        this.glow = glow;
        this.nx = nx;
        this.ny = ny;
        int n = 0;
        for (float[] c : chains) n += c.length / 2 - 1;
        bones = n;
        rx = new float[n];
        ry = new float[n];
        ra = new float[n];
        float[] ex = new float[n], ey = new float[n];
        int b = 0;
        for (float[] c : chains) {
            for (int i = 0; i + 3 < c.length; i += 2, b++) {
                rx[b] = c[i];
                ry[b] = c[i + 1];
                ex[b] = c[i + 2];
                ey[b] = c[i + 3];
                ra[b] = (float) Math.atan2(ey[b] - ry[b], ex[b] - rx[b]);
            }
        }
        int verts = (nx + 1) * (ny + 1);
        rest = new float[verts * 2];
        mesh = new float[verts * 2];
        idx = new int[verts * K];
        wt = new float[verts * K];
        float[] d = new float[n];
        for (int v = 0; v < verts; v++) {
            float x = art.l + art.w * (v % (nx + 1)) / nx, y = art.t + art.h * (v / (nx + 1)) / ny;
            rest[v * 2] = x;
            rest[v * 2 + 1] = y;
            for (int i = 0; i < n; i++) {
                float dx = ex[i] - rx[i], dy = ey[i] - ry[i];
                float q = ((x - rx[i]) * dx + (y - ry[i]) * dy) / (dx * dx + dy * dy);
                q = Math.max(0, Math.min(1, q));
                float px = x - rx[i] - dx * q, py = y - ry[i] - dy * q;
                d[i] = (float) Math.sqrt(px * px + py * py);
            }
            float sum = 0;
            for (int k = 0; k < K; k++) {
                int best = -1;
                for (int i = 0; i < n; i++) {
                    boolean used = false;
                    for (int j = 0; j < k; j++) used |= idx[v * K + j] == i;
                    if (!used && (best < 0 || d[i] < d[best])) best = i;
                }
                if (best < 0) best = 0;
                idx[v * K + k] = best;
                float w = (float) Math.pow(1 / (d[best] + 3), soft);
                if (n <= k) w = 0;
                wt[v * K + k] = w;
                sum += w;
            }
            for (int k = 0; k < K; k++) wt[v * K + k] /= sum;
        }
    }

    /** 骨头 i 当前起点 (x[i], y[i])、朝向 a[i]（弧度），算出网格 */
    void pose(float[] x, float[] y, float[] a) {
        float[] c = COS, s = SIN;
        for (int i = 0; i < bones; i++) {
            float d = a[i] - ra[i];
            c[i] = (float) Math.cos(d);
            s[i] = (float) Math.sin(d);
        }
        for (int v = 0, n = mesh.length / 2; v < n; v++) {
            float px = rest[v * 2], py = rest[v * 2 + 1], ox = 0, oy = 0;
            for (int k = v * K, e = k + K; k < e; k++) {
                float w = wt[k];
                if (w == 0) continue;
                int b = idx[k];
                float lx = px - rx[b], ly = py - ry[b];
                ox += w * (x[b] + lx * c[b] - ly * s[b]);
                oy += w * (y[b] + lx * s[b] + ly * c[b]);
            }
            mesh[v * 2] = ox;
            mesh[v * 2 + 1] = oy;
        }
    }

    private static final float[] COS = new float[64], SIN = new float[64];

    void draw(Gfx g, int color) {
        g.mesh(art.tex, nx, ny, mesh, color);
    }

    void drawGlow(Gfx g, int color) {
        g.mesh(glow.tex, nx, ny, mesh, color);
    }
}
