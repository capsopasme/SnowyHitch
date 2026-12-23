package io.github.capsopasme.snowyhitch.game;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 开局把所有水墨素材画好存成贴图，游戏中只做平移、旋转和着色。 */
public final class Assets {
    static final int MTN_W = 2048;

    Tex noise, paper;
    Tex mtnFar, mtnMid, mtnNear;

    // 邮差
    Sprite torso, head, hat, upperArm, foreArm, thigh, shin, satchel, ski, letter;
    // 坐骑
    Sprite yakBody, yakHead, yakLeg, yakTail;
    Sprite hareBody, hareHead, hareEar, hareFore, hareHind, hareTail;
    Sprite wokBack, wokFront, tassel;
    Sprite kite;
    // 景物与道具
    final Sprite[] pines = new Sprite[4], rocks = new Sprite[3], snowmen = new Sprite[3];
    Sprite stump, cabin, door, window, lantern, bell, magnet, jade, bowl;
    // 墨迹特效（单通道，绘制时着色）
    final Sprite[] splats = new Sprite[4], curls = new Sprite[2];
    Sprite puff, fleck, enso, swoosh, glow;

    private Assets() {}

    public static Assets bake() {
        Assets a = new Assets();
        List<Callable<Object>> jobs = new ArrayList<>();
        add(jobs, () -> a.noise = noiseTex());
        add(jobs, () -> a.paper = paperTex());
        add(jobs, () -> a.mtnFar = mountains(300, 30, 170, 5, 0.62f, false, 11));
        add(jobs, () -> a.mtnMid = mountains(330, 40, 190, 7, 0.86f, false, 57));
        add(jobs, () -> a.mtnNear = mountains(260, 70, 120, 6, 0.95f, true, 131));
        add(jobs, () -> effects(a));
        for (Runnable r : ArtBake.jobs(a)) add(jobs, r);
        int threads = Math.max(2, Math.min(8, Runtime.getRuntime().availableProcessors()));
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            for (java.util.concurrent.Future<Object> f : pool.invokeAll(jobs)) f.get();
        } catch (Exception e) {
            throw new IllegalStateException("素材生成失败", e);
        } finally {
            pool.shutdown();
        }
        return a;
    }

    private static void add(List<Callable<Object>> jobs, Runnable r) {
        jobs.add(Executors.callable(r));
    }

    /** 三通道可平铺噪声：r 大块、g 中块、b 细颗粒 */
    private static Tex noiseTex() {
        int n = 256;
        float[][] ch = new float[3][n * n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                int i = y * n + x;
                ch[0][i] = tile(x / 64f, y / 64f, 4, 4, 1);
                ch[1][i] = tile(x / 16f, y / 16f, 16, 3, 2);
                ch[2][i] = Noise.periodic(x / 2f, y / 2f, 128, 128, 3);
            }
        }
        for (float[] c : ch) {
            float lo = 1, hi = 0;
            for (float v : c) {
                lo = Math.min(lo, v);
                hi = Math.max(hi, v);
            }
            for (int i = 0; i < c.length; i++) c[i] = (c[i] - lo) / (hi - lo);
        }
        int[] out = new int[n * n];
        for (int i = 0; i < out.length; i++) {
            out[i] = 0xFF000000 | ((int) (ch[0][i] * 255) << 16) | ((int) (ch[1][i] * 255) << 8) | (int) (ch[2][i] * 255);
        }
        return new Tex(n, n, out);
    }

    private static float tile(float x, float y, int period, int octaves, int seed) {
        float sum = 0, amp = 0.5f;
        for (int i = 0; i < octaves; i++) {
            sum += Noise.periodic(x, y, period, period, seed + i * 13) * amp;
            amp *= 0.55f;
            x *= 2;
            y *= 2;
            period *= 2;
        }
        return sum;
    }

    /** 宣纸：接近白色，带纤维和淡淡的云斑，用正片叠底盖在整个画面上 */
    private static Tex paperTex() {
        int n = 512;
        float[] v = new float[n * n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float m = tile(x / 128f, y / 128f, 4, 4, 41) - 0.5f;
                float g = Noise.periodic(x / 1.5f, y / 1.5f, 341, 341, 43) - 0.5f;
                v[y * n + x] = 0.988f + m * 0.03f + g * 0.022f;
            }
        }
        Rng rng = new Rng(77);
        for (int k = 0; k < 700; k++) {
            float x = rng.range(0, n), y = rng.range(0, n);
            double a = rng.range(0, 6.283f), bend = rng.range(-0.08f, 0.08f);
            int len = 6 + rng.i(22);
            float d = rng.chance(0.75f) ? -rng.range(0.012f, 0.04f) : rng.range(0.008f, 0.02f);
            for (int i = 0; i < len; i++) {
                int px = Math.floorMod((int) x, n), py = Math.floorMod((int) y, n);
                v[py * n + px] += d;
                x += (float) Math.cos(a);
                y += (float) Math.sin(a);
                a += bend;
            }
        }
        int[] out = new int[n * n];
        for (int i = 0; i < out.length; i++) {
            float c = Math.max(0, Math.min(1, v[i]));
            out[i] = 0xFF000000 | ((int) (c * 255) << 16) | ((int) (c * 253.5f) << 8) | (int) (c * 250);
        }
        return new Tex(n, n, out);
    }

    /**
     * 一层水墨远山（单通道、横向无缝）。山脊浓、向山脚化进留白；带皴笔、脊线和层内的次脊。
     * trees 为真时在山脊上点一丛丛小松。
     */
    private static Tex mountains(int height, int top, int amp, int peaks, float strength, boolean trees, int seed) {
        int w = MTN_W;
        float[] ridge = new float[w], ridge2 = new float[w];
        for (int x = 0; x < w; x++) {
            float u = x * peaks / (float) w;
            float p = Noise.fbmX(u, 0.5f, peaks, 3, seed);
            p = Noise.smooth(0.22f, 0.82f, p);
            float detail = Noise.fbmX(u * 6, 3.5f, peaks * 6, 4, seed + 1) - 0.5f;
            ridge[x] = top + amp * (1 - p * p * 0.95f - p * 0.05f) + detail * amp * 0.2f;
            float q = Noise.fbmX(u * 2, 9.5f, peaks * 2, 3, seed + 2);
            ridge2[x] = ridge[x] + amp * (0.18f + 0.42f * q) + detail * amp * 0.12f;
        }
        float[] d = new float[w * height];
        for (int x = 0; x < w; x++) {
            float r1 = ridge[x], r2 = ridge2[x];
            float slope = ridge[(x + 6) % w] - ridge[(x + w - 6) % w];
            float crestW = 0.9f + 2.6f * Noise.fbmX(x * 24f / w, 1.5f, 24, 2, seed + 4);
            float crestOn = Noise.smooth(0.28f, 0.55f, Noise.fbmX(x * 40f / w, 2.5f, 40, 2, seed + 5));
            for (int y = Math.max(0, (int) r1 - 4); y < height; y++) {
                float depth = y - r1;
                float rough = (Noise.periodic(x / 4f, y / 4f, w / 4, 1 << 20, seed + 6) - 0.5f) * 3.2f;
                float cov = Noise.smooth(-1.2f, 1.2f, depth + rough);
                if (cov <= 0) continue;
                float mott = Noise.periodic(x / 64f, y / 38f, w / 64, 1 << 20, seed + 7) * 0.65f
                        + Noise.periodic(x / 16f, y / 11f, w / 16, 1 << 20, seed + 8) * 0.35f;
                float body = (0.16f + 0.56f * (float) Math.exp(-Math.max(0, depth) / (amp * 0.34f))) * (0.45f + 1.1f * mott);
                // 皴：顺着山势拉长的干笔
                float cu = x + (y - r1) * (slope > 0 ? -0.55f : 0.55f);
                float streak = Noise.periodic(cu / 8f, depth / 46f, w / 8, 1 << 20, seed + 9) * 0.7f
                        + Noise.periodic(cu / 3f + 9, depth / 17f, (w / 3), 1 << 20, seed + 10) * 0.3f;
                float cun = Noise.smooth(0.58f, 0.76f, streak) * (float) Math.exp(-Math.max(0, depth) / (amp * 0.45f)) * 0.34f;
                float c1 = (depth - crestW) / crestW;
                float crest = (float) Math.exp(-c1 * c1) * 0.55f * (0.25f + 0.75f * crestOn);
                float c2 = (y - r2) / (crestW * 0.9f);
                float crest2 = (float) Math.exp(-c2 * c2) * 0.22f * crestOn;
                if (y > r2) body += 0.2f * (float) Math.exp(-(y - r2) / (amp * 0.22f)) * (0.4f + mott);
                float v = (body + cun + crest + crest2) * cov;
                float fade = 1 - Noise.smooth(height * 0.62f, height - 4, y + (mott - 0.5f) * 80);
                d[y * w + x] = Math.min(1, v * strength) * fade;
            }
        }
        if (trees) pineDots(d, w, height, ridge, seed);
        byte[] out = new byte[w * height];
        for (int i = 0; i < out.length; i++) out[i] = (byte) (d[i] * 255 + 0.5f);
        return new Tex(w, height, out);
    }

    /** 远处的小松：一竖杆几层横点 */
    private static void pineDots(float[] d, int w, int h, float[] ridge, int seed) {
        Rng rng = new Rng(seed * 7L);
        for (int c = 0; c < 46; c++) {
            int cx = rng.i(w);
            int count = 2 + rng.i(7);
            for (int k = 0; k < count; k++) {
                int x = Math.floorMod(cx + (int) rng.range(-34, 34), w);
                float base = ridge[x] + rng.range(3, 16);
                float th = rng.range(12, 30);
                float dark = rng.range(0.55f, 0.95f);
                for (int y = (int) (base - th); y <= base; y++) {
                    if (y < 0 || y >= h) continue;
                    float u = (y - (base - th)) / th;
                    float half = 0.6f + u * th * 0.22f * (0.55f + 0.45f * ((y / 3) & 1));
                    for (int dx = (int) -half - 1; dx <= half + 1; dx++) {
                        int px = Math.floorMod(x + dx, w);
                        float cov = Math.max(0, Math.min(1, half - Math.abs(dx) + 0.5f));
                        cov *= 0.65f + 0.7f * Noise.value(px * 0.5f, y * 0.5f, seed + 3);
                        int i = y * w + px;
                        d[i] = Math.max(d[i], Math.min(1, dark * cov));
                    }
                }
            }
        }
    }

    private static void effects(Assets a) {
        for (int k = 0; k < a.splats.length; k++) {
            Ink ink = new Ink(-64, -64, 64, 64, 1.6f);
            Rng rng = new Rng(500 + k);
            ink.blob(0, 0, 20, 17, 0, 0.9f, 6, k);
            ink.blob(rng.range(-8, 8), rng.range(-8, 8), 13, 13, 0, 0.6f, 5, k + 40);
            for (int i = 0; i < 22; i++) {
                double an = rng.range(0, 6.283f);
                float r0 = rng.range(12, 22), r1 = r0 + rng.range(8, 36);
                float c = (float) Math.cos(an), s = (float) Math.sin(an);
                if (rng.chance(0.55f)) {
                    ink.stroke(new float[]{c * r0, s * r0, c * r1, s * r1}, rng.range(3, 8), 2.4f, 0.4f, 0, 0.85f, 0.25f, i);
                }
                float dot = rng.range(0.8f, 3.6f);
                ink.blob(c * (r1 + rng.range(0, 9)), s * (r1 + rng.range(0, 9)), dot, dot, 0, rng.range(0.6f, 1), 1.2f, i);
            }
            a.splats[k] = ink.monoSprite();
        }
        Ink puff = new Ink(-40, -40, 40, 40, 1.6f);
        puff.wash(Ink.ellipse(0, 0, 24, 21, 0), 0, 0.62f, 0.62f, 0.55f, 0.5f, 7, 9);
        puff.wash(Ink.ellipse(-9, 7, 17, 14, 0), 0, 0.45f, 0.45f, 0.2f, 0.4f, 6, 10);
        puff.wash(Ink.ellipse(11, -5, 15, 14, 0), 0, 0.45f, 0.45f, 0.2f, 0.4f, 6, 11);
        a.puff = puff.monoSprite();
        Ink fleck = new Ink(-10, -10, 10, 10, 3f);
        fleck.blob(0, 0, 6, 5, 0, 1, 2.6f, 4);
        a.fleck = fleck.monoSprite();
        Ink enso = new Ink(-72, -72, 72, 72, 1.8f);
        float[] ring = new float[90];
        for (int i = 0; i < 45; i++) {
            double an = -1.2 + i / 44.0 * 5.9;
            ring[i * 2] = (float) Math.cos(an) * 60;
            ring[i * 2 + 1] = (float) Math.sin(an) * 60;
        }
        enso.stroke(ring, 12, 8, 2, 0, 0.95f, 0.75f, 21);
        a.enso = enso.monoSprite();
        Ink sw = new Ink(-48, -24, 48, 24, 2.2f);
        sw.stroke(Ink.quad(-40, 10, 0, 16, 40, -12), 1, 10, 1, 0, 0.9f, 0.6f, 5);
        sw.stroke(Ink.quad(-30, 2, 4, 4, 30, -16), 0.5f, 4, 0.5f, 0, 0.6f, 0.6f, 6);
        a.swoosh = sw.monoSprite();
        for (int k = 0; k < 2; k++) {
            Ink curl = new Ink(-48, -48, 48, 48, 1.8f);
            float[] sp = new float[80];
            for (int i = 0; i < 40; i++) {
                double an = (k == 0 ? 1 : -1) * i / 39.0 * 9.2 + 2.2;
                float r = 38 - i * 0.82f;
                sp[i * 2] = (float) Math.cos(an) * r;
                sp[i * 2 + 1] = (float) Math.sin(an) * r * 0.82f;
            }
            curl.stroke(sp, 1, 8, 3.5f, 0, 0.9f, 0.3f, 31 + k);
            a.curls[k] = curl.monoSprite();
        }
        Ink glow = new Ink(-32, -32, 32, 32, 1f);
        for (int i = 0; i < 16; i++) glow.wash(Ink.ellipse(0, 0, 31 - i * 1.8f, 31 - i * 1.8f, 0), 0, 0.085f, 0, 0, 0, i);
        a.glow = glow.monoSprite();
    }
}
