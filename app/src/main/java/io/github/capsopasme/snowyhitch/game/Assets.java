package io.github.capsopasme.snowyhitch.game;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 开局准备素材：主角零件、坐骑和涂鸦摆件是 assets/art/ 里的图片（坐标框见 {@link ArtTable}），
 * 由平台端按名字解码；噪声和光晕在这里现算。
 */
public final class Assets {
    /** 读取 assets/art/name.webp。电脑上的逻辑测试可以只返回占位贴图 */
    public interface Loader {
        Tex load(String name);
    }

    Tex noise;

    // 坐骑
    Sprite yakBody, yakHead, yakLeg, yakTail;
    Sprite hareBody, hareHead, hareEar, hareFore, hareHind, hareTail;
    Sprite wokBack, wokFront, tassel;
    Sprite kite;
    // 景物与道具
    final Sprite[] pines = new Sprite[4], rocks = new Sprite[3], snowmen = new Sprite[3];
    Sprite stump, cabin, door, window, lantern;
    // 特效
    final Sprite[] splats = new Sprite[4], stars = new Sprite[2];
    Sprite puff, fleck, ring, glow;

    private Assets() {}

    private final java.util.HashMap<String, Sprite> parts = new java.util.HashMap<>();
    private static final String[] PARTS = {"hp_helm", "hp_collar", "hp_torso", "hp_arm", "hp_cape", "hp_robe",
            "hp_thigh", "hp_shin", "hp_foot"};

    Sprite part(String name) {
        return parts.get(name);
    }

    private static Sprite art(Loader loader, String name) {
        for (int i = 0; i < ArtTable.NAMES.length; i++) {
            if (ArtTable.NAMES[i].equals(name)) {
                float[] b = ArtTable.BOX;
                return new Sprite(loader.load(name), b[i * 4], b[i * 4 + 1], b[i * 4 + 2], b[i * 4 + 3]);
            }
        }
        throw new IllegalArgumentException("素材表里没有 " + name);
    }

    private static void sprites(Assets a, Loader l) {
        for (String n : PARTS) {
            a.parts.put(n, art(l, n));
            a.parts.put(n + "_e", art(l, n + "_e"));
        }
        for (int i = 0; i < 4; i++) {
            a.pines[i] = art(l, "pine" + i);
            a.splats[i] = art(l, "splat" + i);
        }
        for (int i = 0; i < 3; i++) {
            a.rocks[i] = art(l, "rock" + i);
            a.snowmen[i] = art(l, "snowman" + i);
        }
        for (int i = 0; i < 2; i++) a.stars[i] = art(l, "star" + i);
        a.stump = art(l, "stump");
        a.cabin = art(l, "cabin");
        a.door = art(l, "door");
        a.window = art(l, "window");
        a.lantern = art(l, "lantern");
        a.yakBody = art(l, "yakBody");
        a.yakHead = art(l, "yakHead");
        a.yakLeg = art(l, "yakLeg");
        a.yakTail = art(l, "yakTail");
        a.hareBody = art(l, "hareBody");
        a.hareHead = art(l, "hareHead");
        a.hareEar = art(l, "hareEar");
        a.hareFore = art(l, "hareFore");
        a.hareHind = art(l, "hareHind");
        a.hareTail = art(l, "hareTail");
        a.wokBack = art(l, "wokBack");
        a.wokFront = art(l, "wokFront");
        a.tassel = art(l, "tassel");
        a.kite = art(l, "kite");
        a.puff = art(l, "puff");
        a.fleck = art(l, "fleck");
        a.ring = art(l, "ring");
    }

    public static Assets bake(Loader loader) {
        Assets a = new Assets();
        List<Callable<Object>> jobs = new ArrayList<>();
        add(jobs, () -> a.noise = noiseTex());
        add(jobs, () -> a.glow = glow());
        add(jobs, () -> sprites(a, loader));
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

    /** 柔边圆光（单通道，绘制时着色） */
    private static Sprite glow() {
        int n = 64;
        byte[] d = new byte[n * n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float dx = (x + 0.5f) / 32 - 1, dy = (y + 0.5f) / 32 - 1;
                float k = Math.max(0, 1 - (float) Math.sqrt(dx * dx + dy * dy));
                d[y * n + x] = (byte) (255 * k * k * (3 - 2 * k) + 0.5f);
            }
        }
        return new Sprite(new Tex(n, n, d), -32, -32, 64, 64);
    }
}
