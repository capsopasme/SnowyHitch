package io.github.capsopasme.snowyhitch.game;

/** 烘焙贴图用的值噪声 */
final class Noise {
    private Noise() {}

    static float hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1274126177;
        h = (h ^ (h >>> 13)) * 1103515245;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) * (1f / 0xFFFFFF);
    }

    static float value(float x, float y, int seed) {
        return periodic(x, y, 1 << 20, 1 << 20, seed);
    }

    /** 在 x、y 方向分别以 px、py 个格子为周期，用来做可无缝平铺的图 */
    static float periodic(float x, float y, int px, int py, int seed) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        float fx = x - ix, fy = y - iy;
        int x0 = Math.floorMod(ix, px), x1 = Math.floorMod(ix + 1, px);
        int y0 = Math.floorMod(iy, py), y1 = Math.floorMod(iy + 1, py);
        float u = fx * fx * (3 - 2 * fx), v = fy * fy * (3 - 2 * fy);
        float a = hash(x0, y0, seed), b = hash(x1, y0, seed), c = hash(x0, y1, seed), d = hash(x1, y1, seed);
        return a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v;
    }

    static float fbm(float x, float y, int octaves, int seed) {
        float sum = 0, amp = 0.5f, norm = 0;
        for (int i = 0; i < octaves; i++) {
            sum += value(x, y, seed + i * 17) * amp;
            norm += amp;
            amp *= 0.5f;
            x = x * 2.03f + 11.7f;
            y = y * 2.03f + 5.3f;
        }
        return sum / norm;
    }

    /** 可平铺的分形噪声，x 周期为 period 个格子 */
    static float fbmX(float x, float y, int period, int octaves, int seed) {
        float sum = 0, amp = 0.5f, norm = 0;
        for (int i = 0; i < octaves; i++) {
            sum += periodic(x, y, period, 1 << 20, seed + i * 31) * amp;
            norm += amp;
            amp *= 0.5f;
            x *= 2;
            y = y * 2 + 3.1f;
            period *= 2;
        }
        return sum / norm;
    }

    static float smooth(float a, float b, float x) {
        float t = (x - a) / (b - a);
        t = t < 0 ? 0 : t > 1 ? 1 : t;
        return t * t * (3 - 2 * t);
    }
}
