package io.github.capsopasme.snowyhitch.game;

/** 四种坐骑的画法。原点在脚底（风筝在中心）。 */
final class Mounts {
    private Mounts() {}

    static float seatX(int mount) {
        return mount == Player.YAK ? -8 : mount == Player.HARE ? -8 : 2;
    }

    static float seatY(int mount) {
        return mount == Player.YAK ? -76 : mount == Player.HARE ? -54 : mount == Player.WOK ? -20 : 0;
    }

    /** 骑手跟着坐骑背部起伏 */
    static float bob(int mount, float stride, boolean grounded) {
        if (!grounded) return 0;
        if (mount == Player.YAK) return -(float) Math.abs(Math.sin(stride * 1.6f)) * 2.6f;
        if (mount == Player.HARE) return -(float) Math.abs(Math.sin(stride * 0.55f)) * 4;
        return 0;
    }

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

    static void wokBack(Gfx g, Assets a, int col) {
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
