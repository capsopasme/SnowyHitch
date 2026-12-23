package io.github.capsopasme.snowyhitch.game;

import java.util.ArrayList;
import java.util.List;

/** 人物、坐骑、景物的笔墨画法。坐标是设计单位，面朝右；开局画一次存成贴图。 */
final class ArtBake {
    private ArtBake() {}

    static final int INK = 0x1F2128, INDIGO = 0x314E6E, INDIGO_D = 0x1B2C42, SKIN = 0xF0CBA8,
            VERM = 0xC63A2B, GOLD = 0xD9A441, WHITE = 0xFBF8F1, SHADE = 0x8F96A8, OCHRE = 0xA8733D,
            STRAW = 0xCBA766, STRAW_D = 0x8E6C3A, PANTS = 0x2C303C, WOOD = 0x5A3723;

    static List<Runnable> jobs(Assets a) {
        List<Runnable> j = new ArrayList<>();
        j.add(() -> hero(a));
        j.add(() -> yak(a));
        j.add(() -> hare(a));
        j.add(() -> wok(a));
        j.add(() -> a.kite = kite());
        for (int i = 0; i < a.pines.length; i++) {
            final int k = i;
            j.add(() -> a.pines[k] = pine(k));
        }
        j.add(() -> {
            for (int i = 0; i < a.rocks.length; i++) a.rocks[i] = rock(i);
            a.stump = stump();
            for (int i = 0; i < a.snowmen.length; i++) a.snowmen[i] = snowman(i);
        });
        j.add(() -> {
            a.cabin = cabin();
            a.door = door();
            a.window = window();
            a.lantern = lantern();
        });
        j.add(() -> items(a));
        return j;
    }

    // ---------------------------------------------------------------- 邮差

    private static void hero(Assets a) {
        Ink t = new Ink(-18, -28, 16, 14, 3f);
        float[] robe = {-7, -21, 2, -23, 7, -19, 7, -9, 10, 8, 2, 6, -3, 10, -13, 11, -9, -2, -9, -14};
        t.wash(robe, INDIGO, 0.98f, 0.3f, 0.16f, 0.5f, 3);
        t.inside(true);
        t.wash(new float[]{-10, -16, -4, -18, -5, 12, -14, 12}, INDIGO_D, 0.5f, 0, 0.3f, 1.5f, 4);
        t.stroke(Ink.quad(-4, -17, -7, -3, -9, 10), 1, 3, 0.5f, INDIGO_D, 0.75f, 0.3f, 5);
        t.stroke(Ink.quad(1, -9, 1, 0, 4, 7), 0.5f, 2.2f, 0.4f, INDIGO_D, 0.7f, 0.3f, 6);
        t.stroke(Ink.quad(4, -20, 8, -12, 7, -5), 1, 2.4f, 0.5f, 0x7896B4, 0.6f, 0.4f, 7);
        t.inside(false);
        t.stroke(Ink.quad(-3, -22, 0, -16, 6, -12), 2.6f, 2.2f, 1, WHITE, 0.96f, 0, 8);
        t.stroke(Ink.quad(5, -22, 4, -18, 2, -16), 2, 1.8f, 0.8f, WHITE, 0.96f, 0, 9);
        t.stroke(new float[]{-9, -5.5f, -1, -4.5f, 8, -4.5f}, 3.6f, 3.6f, 3.2f, INK, 1, 0, 10);
        t.blob(6, -4, 2.4f, 2.4f, VERM, 1, 0.3f, 11);
        t.stroke(Ink.quad(6, -3, 9, 0, 8, 6), 2.2f, 1.6f, 0.6f, VERM, 1, 0.2f, 12);
        t.stroke(new float[]{7, -19, 7, -9, 10, 8}, 0.6f, 1.2f, 0.8f, INK, 0.8f, 0.2f, 13);
        t.stroke(new float[]{-9, -14, -9, -2, -13, 11}, 0.6f, 1.6f, 0.8f, INK, 0.85f, 0.25f, 14);
        a.torso = t.sprite();

        Ink h = new Ink(-16, -22, 14, 6, 3.2f);
        h.stroke(Ink.quad(-5, -7, -12, -5, -14, 2), 5, 3.4f, 0.6f, INK, 0.95f, 0.45f, 2);
        h.wash(Ink.ellipse(1.5f, -9, 7.8f, 8.4f, 0), SKIN, 1, 0.12f, 0.04f, 0.25f, 3);
        h.wash(new float[]{-7, -15, 1, -18.5f, 8, -16, 4, -13, -0.5f, -12.5f, -2, -7, -3.5f, -2, -7.5f, -3.5f, -9, -10},
                INK, 0.96f, 0.1f, 0.08f, 0.6f, 4);
        h.stroke(Ink.quad(3.4f, -12.6f, 5.6f, -13.6f, 7.8f, -12.6f), 0.5f, 1, 0.5f, INK, 0.9f, 0, 5);
        h.stroke(new float[]{4.4f, -10.2f, 6.8f, -10}, 1.7f, 1.9f, 1.4f, INK, 1, 0, 6);
        h.blob(4, -6.2f, 2.3f, 1.7f, VERM, 0.32f, 0.4f, 7);
        h.stroke(Ink.quad(8.6f, -14, 11, -6.5f, 4, -1), 0.5f, 1.1f, 0.6f, INK, 0.8f, 0.1f, 8);
        h.stroke(new float[]{5.8f, -3.8f, 7.6f, -4.2f}, 0.8f, 0.9f, 0.6f, 0x8A3B30, 0.85f, 0, 9);
        h.blob(-1.4f, -8, 1.7f, 2.1f, SKIN, 1, 0.2f, 10);
        a.head = h.sprite();

        Ink hat = new Ink(-25, -18, 25, 8, 3.2f);
        float[] cone = {0, -13, 6, -10, 14, -4.5f, 22, 0.6f, 11, 2.4f, 0, 3, -11, 2.6f, -22, 1.6f, -14, -4, -6, -10};
        hat.wash(cone, STRAW, 1, 0.3f, 0.14f, 0.3f, 3);
        hat.inside(true);
        hat.wash(new float[]{0, -13, -6, -10, -23, 2, -7, 4, -1, -4}, STRAW_D, 0.62f, 0.1f, 0.3f, 0.6f, 4);
        for (int i = -4; i <= 4; i++) {
            hat.line(0, -12.6f, i * 5.2f, 3, 0.55f, STRAW_D, 0.6f, 20 + i);
        }
        hat.stroke(Ink.quad(-10, -5, 0, -2, 10, -5), 0.6f, 0.9f, 0.6f, STRAW_D, 0.8f, 0, 30);
        hat.stroke(Ink.quad(-17, -0.6f, 0, 3, 17, -1), 0.6f, 0.9f, 0.6f, STRAW_D, 0.8f, 0, 31);
        hat.stroke(Ink.quad(3, -11, 9, -6, 16, -2.6f), 0.4f, 1.6f, 0.4f, 0xF1DDA8, 0.8f, 0.3f, 32);
        hat.inside(false);
        hat.stroke(Ink.quad(-22, 1.6f, 0, 5.4f, 22, 0.6f), 1.2f, 2.4f, 0.8f, INK, 0.95f, 0.15f, 33);
        hat.stroke(Ink.quad(-22, 1.6f, -9, -6.5f, 0, -13), 0.5f, 1.3f, 0.9f, INK, 0.9f, 0.2f, 34);
        hat.stroke(Ink.quad(0, -13, 9, -7, 22, 0.6f), 0.9f, 1.2f, 0.5f, INK, 0.9f, 0.2f, 35);
        hat.blob(0, -13.2f, 2, 1.7f, INK, 1, 0.3f, 36);
        a.hat = hat.sprite();

        Ink u = new Ink(-7, -8, 17, 8, 3f);
        u.wash(new float[]{-3, -4.6f, 6, -4.8f, 14, -4, 14, 4, 5, 5, -3, 4.4f}, INDIGO, 0.99f, 0.25f, 0.14f, 0.35f, 3);
        u.stroke(Ink.quad(0, 1, 6, 3.4f, 13, 2), 0.4f, 1.6f, 0.4f, INDIGO_D, 0.8f, 0.3f, 4);
        u.stroke(new float[]{-2, 4.6f, 6, 5, 14, 4.2f}, 0.6f, 1, 0.8f, INK, 0.8f, 0.2f, 5);
        a.upperArm = u.sprite();

        Ink f = new Ink(-7, -9, 19, 9, 3f);
        f.wash(new float[]{-2, -3.8f, 5, -4.2f, 10, -5.6f, 10.8f, 5.8f, 4, 4.8f, -2, 3.8f}, INDIGO, 0.99f, 0.25f,
                0.14f, 0.35f, 6);
        f.stroke(new float[]{10, -5.4f, 10.8f, 5.6f}, 1.8f, 1.8f, 1.8f, INDIGO_D, 1, 0, 7);
        f.blob(13.6f, 0.4f, 3.4f, 3, VERM, 1, 0.3f, 8);
        f.blob(12.6f, -2.6f, 1.6f, 1.4f, VERM, 1, 0.2f, 9);
        f.stroke(new float[]{-2, 4, 4, 5, 10.8f, 6}, 0.6f, 1, 0.8f, INK, 0.8f, 0.2f, 10);
        a.foreArm = f.sprite();

        Ink th = new Ink(-7, -7, 22, 7, 3f);
        th.stroke(new float[]{0, 0, 15, 0}, 8.6f, 7.8f, 6.6f, PANTS, 1, 0, 3);
        th.stroke(new float[]{1, 1.8f, 13, 1.6f}, 0.5f, 1.4f, 0.5f, 0x4C5266, 0.8f, 0.4f, 4);
        a.thigh = th.sprite();

        Ink sh = new Ink(-6, -12, 24, 8, 3f);
        sh.stroke(new float[]{0, 0, 13, 0}, 6.8f, 6, 5.4f, PANTS, 1, 0, 5);
        sh.wash(new float[]{10.5f, -3.2f, 14.5f, -7.6f, 17.6f, -6.4f, 17.8f, 3.6f, 10.5f, 3.6f}, INK, 1, 0.2f, 0.1f,
                0.25f, 6);
        sh.line(11.6f, -3.2f, 11.4f, 3.4f, 1.3f, OCHRE, 1, 7);
        sh.line(13.6f, -3.6f, 13.4f, 3.4f, 0.9f, OCHRE, 0.8f, 8);
        a.shin = sh.sprite();

        Ink bag = new Ink(-13, -16, 13, 12, 3f);
        float[] l1 = {-7, -8, -1, -13.5f, 2.6f, -7, -3.4f, -2};
        bag.wash(l1, WHITE, 1, 0.1f, 0, 0.2f, 3);
        bag.outline(l1, 0.7f, INK, 0.8f, 4);
        float[] l2 = {0, -11, 7.6f, -9.6f, 6, -3, -1, -4};
        bag.wash(l2, WHITE, 1, 0.1f, 0, 0.2f, 5);
        bag.outline(l2, 0.7f, INK, 0.8f, 6);
        float[] body = {-8.5f, -5, 8.5f, -6, 9.6f, 7, 5, 9.4f, -6, 9.4f, -9.6f, 6};
        bag.wash(body, OCHRE, 1, 0.3f, 0.18f, 0.35f, 7);
        bag.wash(new float[]{-9, -6.4f, 9, -7.4f, 8.6f, 0, 0, 3.4f, -8.6f, 0}, 0x7B5230, 1, 0.3f, 0.14f, 0.3f, 8);
        bag.outline(body, 1, INK, 0.85f, 9);
        bag.blob(0, 1.6f, 1.7f, 1.7f, GOLD, 1, 0.2f, 10);
        bag.wash(new float[]{3, 3.4f, 7.4f, 3.2f, 7.6f, 7.6f, 3.2f, 7.8f}, VERM, 1, 0.2f, 0, 0.2f, 11);
        bag.line(4.2f, 4.6f, 6.4f, 6.6f, 0.7f, WHITE, 1, 12);
        a.satchel = bag.sprite();

        Ink ski = new Ink(-40, -16, 48, 7, 2.8f);
        float[] board = join(new float[]{-36, -1, 30, -1}, Ink.quad(30, -1, 40, -1, 43.5f, -11));
        ski.stroke(board, 3.6f, 3.9f, 2.2f, 0xB78643, 1, 0, 3);
        ski.stroke(new float[]{-34, -2.2f, 30, -2.2f}, 0.6f, 1.1f, 0.6f, 0xEBCB8E, 0.95f, 0.2f, 4);
        ski.stroke(join(new float[]{-36, 0.9f, 30, 0.9f}, Ink.quad(30, 0.9f, 40.5f, 0.6f, 44.6f, -10)), 0.7f, 1.3f,
                0.7f, INK, 0.9f, 0.15f, 5);
        for (float x : new float[]{-24, -7, 17, 27}) ski.line(x, -3, x - 0.6f, 0.6f, 0.9f, 0x74512A, 0.95f, 6);
        ski.line(-3, -3.2f, 7, -3.2f, 3, INK, 0.95f, 7);
        a.ski = ski.sprite();

        Ink env = new Ink(-9, -7, 9, 7, 3f);
        float[] e = {-7, -5, 7, -5, 7, 5, -7, 5};
        env.wash(e, WHITE, 1, 0.1f, 0, 0.1f, 3);
        env.stroke(new float[]{-7, -5, 0, 0.6f, 7, -5}, 0.6f, 0.8f, 0.6f, INK, 0.7f, 0, 4);
        env.outline(e, 0.8f, INK, 0.85f, 5);
        env.wash(new float[]{2.4f, 0.6f, 5.6f, 0.6f, 5.6f, 3.8f, 2.4f, 3.8f}, VERM, 1, 0, 0, 0.1f, 6);
        a.letter = env.sprite();
    }

    static float[] join(float[] a, float[] b) {
        float[] r = new float[a.length + b.length];
        System.arraycopy(a, 0, r, 0, a.length);
        System.arraycopy(b, 0, r, a.length, b.length);
        return r;
    }

    // ---------------------------------------------------------------- 大牦牛

    private static void yak(Assets a) {
        Ink b = new Ink(-68, -98, 62, 14, 2.6f);
        float[] body = {-50, -34, -50, -54, -38, -68, -16, -70, 0, -73, 10, -83, 24, -89, 38, -81, 47, -66, 51, -46,
                47, -28, 40, -18, 34, -10, 30, -18, 25, -8, 20, -16, 13, -7, 8, -15, 1, -7, -5, -15, -11, -6, -18, -14,
                -25, -7, -30, -15, -39, -8, -43, -18, -51, -22};
        b.wash(body, 0x3B312D, 0.97f, 0.3f, 0.28f, 1.1f, 3);
        b.inside(true);
        b.wash(Ink.ellipse(8, -76, 32, 13, -0.12f), 0x7A6555, 0.5f, 0, 0.5f, 4, 4);
        b.wash(Ink.ellipse(-6, -20, 52, 15, 0), INK, 0.5f, 0, 0.3f, 4, 5);
        b.inside(false);
        Rng r = new Rng(91);
        for (int i = 0; i < 80; i++) {
            float x = r.range(-48, 45), y = r.range(-40, -19);
            float y1 = Math.min(y + r.range(10, 23), r.range(-6, 0));
            b.stroke(Ink.quad(x, y, x - r.range(0, 3), (y + y1) / 2, x - r.range(-1, 6), y1), 2.8f, 1.8f, 0.3f,
                    0x221B19, 0.82f, 0.3f, i);
        }
        for (int i = 0; i < 16; i++) {
            float x = r.range(36, 49), y = r.range(-62, -36);
            b.stroke(Ink.quad(x, y, x + 2, y + 9, x - r.range(0, 5), y + r.range(14, 22)), 2.6f, 1.8f, 0.3f, 0x221B19,
                    0.85f, 0.35f, 100 + i);
        }
        for (int i = 0; i < 22; i++) {
            float x = r.range(-42, 36), y = r.range(-80, -64);
            b.inside(true).stroke(Ink.quad(x, y, x - 4, y + 2, x - r.range(6, 13), y + r.range(5, 11)), 0.4f, 1.6f, 0.3f,
                    0x8B7564, 0.6f, 0.4f, 200 + i);
        }
        b.inside(false);
        // 鞍毯
        float[] cloth = {-31, -70, -10, -75, 9, -72, 13, -46, -12, -39, -35, -46};
        b.wash(cloth, VERM, 0.98f, 0.35f, 0.14f, 0.5f, 7);
        b.stroke(new float[]{-35, -47, -12, -40.5f, 13, -47}, 3.2f, 3.2f, 3.2f, GOLD, 1, 0.1f, 8);
        b.stroke(new float[]{-29, -68.5f, -10, -73, 8, -70}, 1.4f, 1.8f, 1.4f, GOLD, 1, 0.2f, 9);
        b.outline(cloth, 1.1f, INK, 0.75f, 10);
        float[] ring = new float[34];
        for (int i = 0; i < 17; i++) {
            double an = i / 16.0 * 5.9 + 0.5;
            ring[i * 2] = -11 + (float) Math.cos(an) * 8;
            ring[i * 2 + 1] = -57 + (float) Math.sin(an) * 8;
        }
        b.stroke(ring, 2.4f, 1.8f, 0.8f, GOLD, 1, 0.2f, 11);
        b.blob(-11, -57, 2.6f, 2.6f, GOLD, 1, 0.4f, 12);
        for (int i = 0; i < 6; i++) {
            float x = -32 + i * 8.6f, y = -44 + (i == 2 || i == 3 ? 4 : i == 1 || i == 4 ? 2.4f : 0);
            b.stroke(new float[]{x, y, x - 0.6f, y + 8}, 1.4f, 2.6f, 0.6f, VERM, 1, 0.3f, 13 + i);
            b.blob(x, y, 1.9f, 1.9f, GOLD, 1, 0.2f, 20 + i);
        }
        a.yakBody = b.sprite();

        Ink h = new Ink(-12, -48, 48, 32, 2.8f);
        h.stroke(Ink.cubic(8, -12, -2, -22, 2, -36, 16, -39), 7.4f, 5, 0.6f, 0xAD9F86, 1, 0.1f, 3);
        h.wash(Ink.ellipse(16, 2, 19.5f, 15, 0.35f), 0x463834, 0.99f, 0.3f, 0.24f, 0.8f, 4);
        h.wash(Ink.ellipse(30, 9, 11.5f, 8.8f, 0.2f), 0xCDB398, 0.98f, 0.3f, 0.16f, 0.5f, 5);
        h.blob(36.8f, 7.6f, 1.7f, 2.4f, INK, 1, 0.3f, 6);
        h.stroke(Ink.quad(25, 15, 32, 17.6f, 38.6f, 13), 0.6f, 1.3f, 0.6f, INK, 0.9f, 0, 7);
        h.blob(21.4f, -2, 3.8f, 3.3f, WHITE, 1, 0.15f, 8);
        h.blob(22.4f, -1.6f, 2.2f, 2.3f, INK, 1, 0.1f, 9);
        h.blob(23.1f, -2.6f, 0.8f, 0.8f, WHITE, 1, 0, 10);
        h.stroke(Ink.quad(16.5f, -5, 21, -8.4f, 26.5f, -5.4f), 0.6f, 2, 0.6f, INK, 0.95f, 0.2f, 11);
        Rng rr = new Rng(17);
        for (int i = 0; i < 12; i++) {
            float x = rr.range(5, 26), y = rr.range(-14, -9);
            h.stroke(Ink.quad(x, y, x + 5, y + 2, x + rr.range(1, 8), y + rr.range(7, 12)), 4, 2.4f, 0.3f, 0x241C1A,
                    0.92f, 0.35f, 30 + i);
        }
        float[] horn = Ink.cubic(14, -11, 6, -27, 18, -44, 35, -40);
        h.stroke(horn, 9, 6, 0.8f, 0x5A4A3A, 1, 0.05f, 12);
        h.stroke(horn, 7.2f, 4.6f, 0.3f, 0xF3EAD4, 1, 0, 12);
        for (int i = 0; i < 4; i++) {
            float x = 12 + i * 2.4f, y = -20 - i * 5;
            h.line(x - 2.6f, y + 1, x + 3, y - 1.4f, 0.7f, 0x8E7C62, 0.8f, 40 + i);
        }
        h.stroke(Ink.quad(7, -6, 0, -12, -7, -9), 8, 5, 0.6f, 0x3A2E2B, 1, 0.25f, 13);
        h.stroke(Ink.quad(2, 11, 6, 18, 14, 20), 2, 2.6f, 2, VERM, 1, 0.1f, 14);
        h.blob(14.4f, 22.6f, 4.2f, 4.4f, GOLD, 1, 0.2f, 15);
        h.line(11, 24, 18, 24, 1, 0x8A5A18, 1, 16);
        a.yakHead = h.sprite();

        Ink l = new Ink(-11, -7, 12, 30, 2.6f);
        l.stroke(new float[]{0, -2, 0.6f, 9, 0, 19}, 13.5f, 10.5f, 8.6f, 0x352B28, 1, 0, 3);
        for (int i = 0; i < 9; i++) {
            float x = -6 + i * 1.5f;
            l.stroke(new float[]{x, -1, x - 1.5f, 8 + (i % 3) * 3}, 2.4f, 1.4f, 0.3f, 0x221B19, 0.85f, 0.35f, 10 + i);
        }
        l.wash(new float[]{-4.6f, 18, 4.6f, 18, 6.6f, 24.4f, -5.2f, 24.4f}, INK, 1, 0.1f, 0.1f, 0.3f, 4);
        l.line(-3, 20, 2.6f, 20, 0.8f, 0x8D8F9A, 0.8f, 5);
        a.yakLeg = l.sprite();

        Ink t = new Ink(-34, -12, 8, 38, 2.4f);
        t.stroke(Ink.quad(2, 0, -14, -3, -18, 12), 5, 8, 11, 0x2E2421, 1, 0.05f, 3);
        for (int i = 0; i < 12; i++) {
            float x = -22 + i * 1.1f;
            t.stroke(Ink.quad(-16, 8, x, 16, x - 2, 24 + (i % 4) * 3), 3.4f, 2.4f, 0.3f, 0x2E2421, 0.9f, 0.45f, 20 + i);
        }
        a.yakTail = t.sprite();
    }

    // ---------------------------------------------------------------- 雪团兔

    private static void hare(Assets a) {
        Ink b = new Ink(-48, -64, 36, 8, 2.8f);
        b.wash(Ink.ellipse(-4, -30, 31, 19.5f, -0.08f), WHITE, 1, 0, 0, 0.6f, 3);
        b.wash(Ink.ellipse(-22, -28, 17, 17, 0), WHITE, 1, 0, 0, 0.6f, 4);
        b.wash(Ink.ellipse(16, -34, 13, 14, 0), WHITE, 1, 0, 0, 0.5f, 5);
        b.inside(true);
        b.wash(Ink.ellipse(-10, -9, 36, 13, 0), SHADE, 0.55f, 0, 0.45f, 5, 6);
        b.wash(Ink.ellipse(-28, -22, 10, 14, 0), SHADE, 0.3f, 0, 0.4f, 4, 7);
        b.stroke(Ink.quad(-37, -20, -24, -52, -6, -27), 0.4f, 1.7f, 0.4f, 0x6E7588, 0.9f, 0.3f, 8);
        b.inside(false);
        b.stroke(Ink.quad(-38, -27, -34, -55, -4, -49), 0.6f, 2.4f, 1.4f, INK, 0.92f, 0.22f, 9);
        b.stroke(Ink.quad(-4, -49, 14, -53, 25, -40), 1.4f, 1.8f, 0.8f, INK, 0.9f, 0.3f, 10);
        b.stroke(Ink.quad(-37, -18, -10, -3, 25, -21), 0.5f, 1.6f, 0.5f, INK, 0.65f, 0.35f, 11);
        for (int i = 0; i < 6; i++) {
            float x = -35 + i * 2.4f, y = -34 + i * 4.6f;
            b.stroke(new float[]{x, y, x - 6, y + 2}, 1.4f, 0.8f, 0.2f, INK, 0.55f, 0.2f, 20 + i);
        }
        a.hareBody = b.sprite();

        Ink h = new Ink(-18, -30, 42, 22, 3f);
        h.wash(Ink.ellipse(10, -7, 17.6f, 15.4f, 0.1f), WHITE, 1, 0, 0, 0.45f, 3);
        h.inside(true);
        h.wash(Ink.ellipse(6, 6, 18, 8, 0), SHADE, 0.45f, 0, 0.3f, 3, 4);
        h.inside(false);
        h.stroke(Ink.cubic(-6, -12, 2, -28, 29, -25, 28.4f, -4), 0.5f, 2, 1, INK, 0.92f, 0.2f, 5);
        h.stroke(Ink.quad(28.4f, -4, 24, 9, 6, 8.4f), 1, 1.3f, 0.4f, INK, 0.8f, 0.3f, 6);
        h.blob(16.4f, -10, 3.4f, 3.6f, 0xB8322A, 1, 0.15f, 7);
        h.blob(16.8f, -10, 1.7f, 2, INK, 1, 0, 8);
        h.blob(17.8f, -11.6f, 1.1f, 1.1f, WHITE, 1, 0, 9);
        h.blob(26.8f, -4.4f, 2.4f, 2, 0xE08585, 1, 0.3f, 10);
        h.stroke(Ink.quad(27, -2.6f, 24.6f, 0.6f, 21.6f, -0.6f), 0.5f, 0.9f, 0.5f, INK, 0.8f, 0, 11);
        h.blob(17, -1.4f, 4.4f, 3, VERM, 0.24f, 0.8f, 12);
        for (int i = -1; i <= 1; i++) {
            h.stroke(Ink.quad(23, -2 + i * 2, 31, -3 + i * 3.4f, 40, -2 + i * 6), 0.8f, 0.6f, 0.2f, 0x4A4F60, 0.8f, 0,
                    13 + i);
        }
        h.stroke(Ink.quad(-6, 3, 4, 14, 19, 7), 5.4f, 6.4f, 4.4f, 0x2F6E8E, 1, 0.08f, 16);
        h.stroke(Ink.quad(-2, 9, -9, 11, -14, 19), 4.6f, 3.6f, 1.4f, 0x2F6E8E, 1, 0.35f, 17);
        h.stroke(Ink.quad(-4, 4.4f, 5, 12.6f, 17, 7), 0.4f, 1.2f, 0.4f, 0x8FC1D4, 0.9f, 0.3f, 18);
        a.hareHead = h.sprite();

        Ink e = new Ink(-11, -46, 11, 6, 3f);
        float[] ear = Ink.ellipse(0, -20, 6.8f, 21.5f, 0);
        e.wash(ear, WHITE, 1, 0, 0, 0.4f, 3);
        e.wash(Ink.ellipse(0.8f, -19, 3, 15.5f, 0), 0xE9A0A0, 0.85f, 0.2f, 0.2f, 0.6f, 4);
        e.outline(ear, 1.4f, INK, 0.85f, 5);
        e.stroke(Ink.quad(-3, -36, 0, -43, 3.4f, -37), 1, 2.6f, 0.6f, INK, 0.85f, 0.2f, 6);
        a.hareEar = e.sprite();

        Ink f = new Ink(-9, -8, 17, 24, 3f);
        f.stroke(new float[]{0, 0, 2, 8, 4, 14}, 10, 7.6f, 6.4f, WHITE, 1, 0, 3);
        f.blob(6, 15.4f, 6.2f, 4, WHITE, 1, 0.3f, 4);
        f.stroke(Ink.cubic(5, 2, 8, 10, 15, 13, 11, 19), 0.5f, 1.3f, 0.5f, INK, 0.85f, 0.1f, 5);
        f.stroke(Ink.quad(11, 19, 5, 21, 0, 17), 0.5f, 1.1f, 0.4f, INK, 0.8f, 0.2f, 6);
        a.hareFore = f.sprite();

        Ink g = new Ink(-18, -10, 26, 26, 3f);
        g.wash(Ink.ellipse(-2, 4, 11, 9, -0.5f), WHITE, 1, 0, 0, 0.5f, 3);
        g.stroke(new float[]{-8, 9, -4, 17, 14, 18}, 8, 7, 6, WHITE, 1, 0, 4);
        g.stroke(Ink.quad(-12, 0, -12, 14, -4, 21), 0.5f, 1.6f, 1, INK, 0.85f, 0.2f, 5);
        g.stroke(Ink.quad(-4, 21, 10, 23.4f, 18, 18), 1, 1.5f, 0.5f, INK, 0.85f, 0.2f, 6);
        g.stroke(Ink.quad(-8, -3, 8, -4, 8, 8), 0.4f, 1.1f, 0.4f, INK, 0.55f, 0.3f, 7);
        a.hareHind = g.sprite();

        Ink t = new Ink(-16, -16, 16, 16, 3f);
        t.blob(0, 0, 11, 10, WHITE, 1, 1.6f, 3);
        float[] arc = new float[30];
        for (int i = 0; i < 15; i++) {
            double an = 1.3 + i / 14.0 * 4;
            arc[i * 2] = (float) Math.cos(an) * 11;
            arc[i * 2 + 1] = (float) Math.sin(an) * 10;
        }
        t.stroke(arc, 0.4f, 1.8f, 0.4f, INK, 0.75f, 0.35f, 4);
        a.hareTail = t.sprite();
    }

    // ---------------------------------------------------------------- 老铁锅

    private static void wok(Assets a) {
        Ink b = new Ink(-60, -44, 60, -12, 2.6f);
        b.wash(Ink.ellipse(0, -28, 51, 10, 0), 0x17181E, 1, 0.2f, 0.15f, 0.3f, 3);
        b.stroke(Ink.quad(-44, -31, 0, -42, 44, -31), 0.5f, 2.6f, 0.5f, 0x5E6374, 0.85f, 0.4f, 4);
        a.wokBack = b.sprite();

        Ink f = new Ink(-66, -40, 66, 10, 2.6f);
        int n = 18;
        float[] p = new float[(n + 1) * 4];
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n;
            p[i * 2] = -52 + 104 * t;
            p[i * 2 + 1] = -28 + 30 * (float) Math.pow(Math.sin(Math.PI * t), 0.8);
            p[(n + 1) * 2 + i * 2] = 52 - 104 * t;
            p[(n + 1) * 2 + i * 2 + 1] = -28 + 9.4f * (float) Math.sin(Math.PI * t);
        }
        f.wash(p, 0x2B2E39, 1, 0.45f, 0.3f, 0.35f, 5);
        f.stroke(Ink.quad(-42, -13, -22, 2, 8, -3), 0.6f, 4.4f, 0.6f, 0x99A0B6, 0.75f, 0.55f, 6);
        f.stroke(Ink.quad(24, -7, 34, -10, 42, -18), 0.4f, 2, 0.4f, 0x7B8298, 0.6f, 0.4f, 7);
        Rng r = new Rng(9);
        for (int i = 0; i < 9; i++) {
            f.inside(true).blob(r.range(-38, 38), r.range(-12, -2), r.range(1, 3.4f), r.range(0.8f, 2), OCHRE, 0.45f, 1, i);
        }
        f.inside(false);
        f.stroke(Ink.cubic(-53, -28, -36, 6, 36, 6, 53, -28), 1.4f, 3, 1.4f, INK, 0.95f, 0.2f, 8);
        f.stroke(Ink.quad(-53, -28.4f, 0, -9, 53, -28.4f), 3.4f, 4.4f, 3.4f, 0x8E95AB, 1, 0.1f, 9);
        f.stroke(Ink.quad(-52, -26, 0, -6.4f, 52, -26), 0.8f, 1.4f, 0.8f, INK, 0.9f, 0.2f, 10);
        for (int k = -1; k <= 1; k += 2) {
            f.stroke(Ink.cubic(k * 50, -30, k * 64, -40, k * 68, -22, k * 49, -22), 5, 5.4f, 4, 0x22242E, 1, 0.1f, 11 + k);
        }
        a.wokFront = f.sprite();

        Ink t = new Ink(-9, -5, 9, 30, 3f);
        for (int i = -3; i <= 3; i++) {
            t.stroke(Ink.quad(0, 4, i * 1.2f, 14, i * 2.4f, 24 - Math.abs(i)), 1.8f, 1.5f, 0.3f, VERM, 0.95f, 0.2f, 30 + i);
        }
        t.blob(0, 2, 3.6f, 3.6f, VERM, 1, 0.3f, 40);
        t.line(-2.6f, 5, 2.6f, 5, 1.6f, GOLD, 1, 41);
        a.tassel = t.sprite();
    }

    // ---------------------------------------------------------------- 沙燕风筝

    private static Sprite kite() {
        Ink k = new Ink(-98, -46, 98, 56, 2.6f);
        float[] shape = join(Ink.cubic(0, -16, 24, -34, 62, -40, 86, -23), join(
                Ink.cubic(86, -23, 60, -18, 44, -2, 30, 6), join(
                        Ink.cubic(30, 6, 36, 20, 40, 34, 38, 46), join(
                                Ink.cubic(38, 46, 24, 34, 10, 22, 0, 20), join(
                                        Ink.cubic(0, 20, -10, 22, -24, 34, -38, 46), join(
                                                Ink.cubic(-38, 46, -40, 34, -36, 20, -30, 6), join(
                                                        Ink.cubic(-30, 6, -44, -2, -60, -18, -86, -23),
                                                        Ink.cubic(-86, -23, -62, -40, -24, -34, 0, -16))))))));
        k.wash(shape, 0xF5ECD6, 1, 0.3f, 0.12f, 0.3f, 3);
        k.inside(true);
        for (int s = -1; s <= 1; s += 2) {
            k.wash(new float[]{0, -18, s * 26, -40, s * 90, -30, s * 62, -15, s * 38, -8, s * 14, -5}, 0x222129, 0.97f,
                    0.2f, 0.2f, 1, 4 + s);
            k.wash(new float[]{s * 58, -44, s * 92, -30, s * 70, -14, s * 60, -20}, VERM, 1, 0.3f, 0.1f, 0.6f, 6 + s);
            k.wash(new float[]{s * 14, 12, s * 30, 14, s * 44, 52, s * 30, 42}, 0x222129, 0.97f, 0.2f, 0.2f, 0.8f, 8 + s);
            k.stroke(new float[]{s * 20, 14, s * 33, 40}, 3, 2.4f, 0.6f, VERM, 1, 0.1f, 10 + s);
            k.stroke(Ink.quad(s * 12, -10, s * 40, -22, s * 70, -27), 0.6f, 1.6f, 0.6f, GOLD, 1, 0.2f, 12 + s);
            k.stroke(Ink.quad(s * 16, -3, s * 34, -12, s * 54, -16), 0.5f, 1.2f, 0.5f, GOLD, 0.9f, 0.3f, 14 + s);
            k.blob(s * 44, -17, 9.4f, 9.4f, VERM, 1, 0.6f, 16 + s);
            for (int i = 0; i < 6; i++) {
                double an = i * 1.047;
                k.blob(s * 44 + (float) Math.cos(an) * 5, -17 + (float) Math.sin(an) * 5, 2.2f, 2.2f, 0xF5ECD6, 0.95f, 0.3f, i);
            }
            k.blob(s * 44, -17, 2.8f, 2.8f, GOLD, 1, 0.2f, 18);
        }
        k.inside(false);
        k.blob(0, 7, 10, 10, VERM, 1, 0.8f, 20);
        for (int i = 0; i < 7; i++) {
            double an = i * 0.898;
            k.blob((float) Math.cos(an) * 6, 7 + (float) Math.sin(an) * 6, 2.5f, 2.5f, 0xF08A7A, 0.95f, 0.3f, i);
        }
        k.blob(0, 7, 3, 3, GOLD, 1, 0.2f, 21);
        k.outline(shape, 1.8f, INK, 0.95f, 22);
        k.blob(0, -18, 14.6f, 14.2f, 0x222129, 1, 0.5f, 23);
        for (int s = -1; s <= 1; s += 2) {
            k.blob(s * 6, -20.4f, 4.8f, 5, WHITE, 1, 0.15f, 24);
            k.blob(s * 5.2f, -20, 2.4f, 2.6f, INK, 1, 0, 25);
            k.blob(s * 4.4f, -21, 0.8f, 0.8f, WHITE, 1, 0, 26);
            k.stroke(Ink.quad(s * 1.4f, -26, s * 7, -30, s * 13, -25), 2.2f, 1.6f, 0.3f, WHITE, 0.95f, 0.1f, 27);
        }
        k.wash(new float[]{-3.6f, -14, 3.6f, -14, 0, -7}, GOLD, 1, 0.2f, 0, 0.2f, 28);
        return k.sprite();
    }

    // ---------------------------------------------------------------- 松、石、桩、雪人

    private static Sprite pine(int kind) {
        float[] heights = {150, 188, 126, 214};
        float hh = heights[kind];
        Ink k = new Ink(-100, -hh - 20, 100, 12, 2.1f);
        Rng r = new Rng(300 + kind);
        float lean = r.range(-9, 9);
        k.stroke(Ink.cubic(0, 8, lean * 0.2f, -hh * 0.3f, -lean * 0.5f, -hh * 0.62f, lean, -hh * 0.92f), 12, 6.4f, 1.6f,
                0x3B2C24, 1, 0.3f, 3);
        k.stroke(Ink.quad(-3.4f, 4, -2 + lean * 0.1f, -hh * 0.25f, -lean * 0.2f, -hh * 0.55f), 1, 2.4f, 0.4f, INK, 0.8f,
                0.5f, 4);
        for (int i = 0; i < 9; i++) k.blob(r.range(-4, 4), -r.range(4, hh * 0.5f), 1.3f, 2.4f, INK, 0.7f, 0.6f, i);
        int n = kind == 3 ? 6 : 5;
        for (int i = 0; i < n; i++) {
            float frac = i / (float) (n - 1);
            float y = -hh * (0.27f + 0.67f * frac) + r.range(-4, 4);
            float cx = lean * frac;
            float spread = hh * 0.34f * (1 - frac * 0.74f) + 7;
            float wl = spread * r.range(0.82f, 1.1f), wr = spread * r.range(0.82f, 1.1f);
            for (int side = -1; side <= 1; side += 2) {
                float w = side < 0 ? wl : wr;
                float ex = cx + side * w, ey = y + r.range(3, 11);
                k.stroke(Ink.quad(cx, y - 4, cx + side * w * 0.55f, y + 7, ex, ey), 4.6f, 2.4f, 0.8f, 0x35271F, 1, 0.2f, i * 3 + side);
                for (int f = 0; f < 3; f++) {
                    float u = 0.3f + f * 0.34f;
                    float fx = cx + side * w * u + r.range(-4, 4), fy = y + (ey - y) * u + 2;
                    k.wash(Ink.ellipse(fx, fy + 2, spread * 0.24f + 4, 6.4f, side * 0.12f), 0x263C34, 0.45f, 0, 0.6f, 3, i + f);
                    int needles = 12;
                    for (int m = 0; m < needles; m++) {
                        double an = Math.PI * (0.04 + 0.92 * m / (needles - 1.0)) + r.range(-0.12f, 0.12f);
                        float len = r.range(9, 17) * (1 - frac * 0.3f);
                        float dx = (float) Math.cos(an) * len * 1.25f, dy = (float) Math.sin(an) * len * 0.72f;
                        k.stroke(new float[]{fx, fy - 1, fx + dx, fy + dy}, 1.7f, 1.2f, 0.2f,
                                m % 3 == 0 ? 0x16251F : 0x274036, 0.92f, 0, m);
                    }
                }
            }
            // 枝上积雪
            int m = 9;
            float[] cap = new float[(m + 1) * 4];
            float x0 = cx - wl * 0.98f, x1 = cx + wr * 0.98f;
            for (int j = 0; j <= m; j++) {
                float u = j / (float) m;
                float x = x0 + (x1 - x0) * u;
                float arch = (float) Math.sin(Math.PI * u);
                float sag = (1 - arch) * 7.5f;
                cap[j * 2] = x;
                cap[j * 2 + 1] = y + sag - 3.4f - arch * (8.5f - frac * 2) - r.range(0, 3);
                int back = (m + 1) * 2 + (m - j) * 2;
                cap[back] = x;
                cap[back + 1] = y + sag + 0.4f - arch * 1.6f + (j % 2 == 0 ? r.range(1.4f, 4.6f) : 0);
            }
            k.wash(cap, 0xFCFAF5, 0.98f, 0, 0, 1.1f, 40 + i);
            k.stroke(Ink.quad(x0 + 3, y + 6, cx, y + 1.4f, x1 - 3, y + 6), 0.4f, 1.5f, 0.4f, SHADE, 0.7f, 0.35f, 50 + i);
        }
        k.blob(lean, -hh * 0.965f, 5, 7, 0xFCFAF5, 1, 1.2f, 60);
        return k.sprite();
    }

    private static Sprite rock(int kind) {
        float rr = 30;
        Ink k = new Ink(-46, -50, 48, 14, 2.6f);
        Rng r = new Rng(600 + kind);
        int n = 7;
        float[] top = new float[(n + 1) * 2];
        for (int i = 0; i <= n; i++) {
            double an = Math.PI + Math.PI * i / n;
            float rad = rr * r.range(0.86f, 1.18f);
            top[i * 2] = (float) Math.cos(an) * rad * 1.12f;
            top[i * 2 + 1] = (float) Math.sin(an) * rad * 1.08f + (i == 0 || i == n ? 4 : 0);
        }
        float[] poly = join(top, new float[]{rr * 1.22f, 8, -rr * 1.2f, 8});
        k.wash(poly, 0x5C6374, 0.97f, 0.5f, 0.4f, 1.2f, 3 + kind);
        k.inside(true);
        k.wash(new float[]{rr * 0.1f, -rr * 1.1f, rr * 1.4f, -rr * 0.3f, rr * 1.3f, 12, rr * 0.3f, 12}, 0x262A36, 0.6f, 0,
                0.4f, 2, 4);
        for (int i = 0; i < 18; i++) {
            float x = r.range(-rr, rr), y = r.range(-rr * 0.75f, 2);
            k.stroke(new float[]{x, y, x + r.range(3, 9), y + r.range(5, 12)}, 3, 1.6f, 0.2f, 0x1D2029, 0.72f, 0.4f, i);
        }
        k.inside(false);
        k.stroke(top, 1.6f, 3.4f, 1.2f, INK, 0.95f, 0.3f, 5);
        float[] cap = new float[14];
        for (int i = 0; i < 4; i++) {
            int j = 2 + i;
            cap[i * 2] = top[j * 2] * 0.97f;
            cap[i * 2 + 1] = top[j * 2 + 1] + 0.5f;
        }
        cap[8] = rr * 0.42f;
        cap[9] = -rr * 0.58f;
        cap[10] = rr * 0.02f;
        cap[11] = -rr * 0.78f;
        cap[12] = -rr * 0.36f;
        cap[13] = -rr * 0.5f;
        k.wash(cap, 0xFCFAF5, 0.98f, 0.04f, 0, 1.3f, 6);
        k.stroke(new float[]{cap[8], cap[9] + 1.6f, cap[10], cap[11] + 2, cap[12], cap[13] + 1.6f}, 0.5f, 1.7f, 0.5f,
                SHADE, 0.75f, 0.3f, 7);
        for (int i = 0; i < 12; i++) {
            float x = (r.chance(0.5f) ? -1 : 1) * r.range(rr * 0.6f, rr * 1.15f), y = r.range(-6, 8);
            float d = r.range(1, 2.8f);
            k.blob(x, y, d, d * 0.8f, INK, 0.85f, 0.8f, 30 + i);
        }
        return k.sprite();
    }

    private static Sprite stump() {
        Ink k = new Ink(-36, -48, 42, 14, 2.6f);
        float[] trunk = {-19, -24, 20, -24, 22, -4, 29, 8, 13, 6, -8, 8, -28, 8, -21, -5};
        k.wash(trunk, 0x6E4C34, 0.99f, 0.45f, 0.3f, 0.9f, 3);
        Rng r = new Rng(44);
        for (int i = 0; i < 11; i++) {
            float x = -18 + i * 3.6f;
            k.stroke(new float[]{x, -20 + r.range(-2, 4), x + r.range(-2, 2), r.range(-2, 6)}, 2.4f, 1.4f, 0.3f,
                    i % 3 == 0 ? INK : 0x43291A, 0.85f, 0.4f, i);
        }
        k.stroke(Ink.quad(15, -15, 26, -19, 36, -31), 8, 5.4f, 2.6f, 0x5E3F2B, 1, 0.2f, 20);
        k.wash(Ink.ellipse(0, -24, 20, 7, 0), 0xD8B284, 1, 0.2f, 0.2f, 0.4f, 4);
        k.outline(Ink.ellipse(0, -24, 12, 4, 0), 0.7f, 0x8A5C38, 0.85f, 21);
        k.outline(Ink.ellipse(1, -24, 5, 1.8f, 0), 0.7f, 0x8A5C38, 0.85f, 22);
        k.outline(Ink.ellipse(0, -24, 20, 7, 0), 1.4f, INK, 0.85f, 23);
        k.wash(new float[]{-22, -24, -17, -34, -6, -38, 6, -35, 10, -28, 0, -26, -9, -23, -15, -19}, 0xFCFAF5, 0.99f, 0,
                0, 1.3f, 5);
        k.stroke(Ink.quad(-20, -22, -8, -22, 8, -27), 0.4f, 1.4f, 0.4f, SHADE, 0.75f, 0.3f, 24);
        k.stroke(new float[]{-19, -24, -21, -5, -28, 8}, 0.8f, 2.4f, 1, INK, 0.9f, 0.25f, 25);
        k.stroke(new float[]{20, -24, 22, -4, 29, 8}, 0.8f, 2, 1, INK, 0.9f, 0.3f, 26);
        return k.sprite();
    }

    private static Sprite snowman(int kind) {
        Ink k = new Ink(-44, -96, 44, 8, 2.4f);
        int scarf = kind == 0 ? VERM : kind == 1 ? 0x2F7A5C : 0x6B4F9E;
        ball(k, 0, -22, 26, 24.5f, 3);
        ball(k, 0, -58, 18, 17, 4);
        k.stroke(Ink.quad(-16, -42, -28, -46, -40, -60), 3.4f, 2.4f, 0.8f, 0x4B3326, 1, 0.3f, 5);
        k.stroke(new float[]{-30, -50, -40, -48}, 2, 1.4f, 0.4f, 0x4B3326, 1, 0.2f, 6);
        k.stroke(Ink.quad(16, -42, 28, -45, 40, -57), 3.4f, 2.4f, 0.8f, 0x4B3326, 1, 0.3f, 7);
        k.blob(-6, -62, 2.4f, 2.6f, INK, 1, 0.4f, 8);
        k.blob(6, -62, 2.4f, 2.6f, INK, 1, 0.4f, 9);
        k.stroke(new float[]{-1, -58, 9, -56.4f, 20, -55}, 6, 4, 0.6f, 0xDD762C, 1, 0.1f, 10);
        k.stroke(Ink.quad(-7, -52, 0, -49.6f, 7, -52), 0.5f, 1.3f, 0.5f, INK, 0.8f, 0.2f, 11);
        k.stroke(Ink.quad(-15, -46, 0, -38, 15, -45), 6, 7.4f, 5.4f, scarf, 1, 0.1f, 12);
        k.stroke(Ink.quad(-9, -41, -16, -34, -18, -24), 6, 5, 1.8f, scarf, 1, 0.35f, 13);
        k.blob(1, -28, 2.6f, 2.6f, INK, 1, 0.5f, 14);
        k.blob(1, -18, 2.6f, 2.6f, INK, 1, 0.5f, 15);
        float[] hat = {0, -88, 9, -82, 22, -71, 0, -69, -22, -71, -9, -82};
        k.wash(hat, STRAW, 1, 0.3f, 0.2f, 0.4f, 16);
        for (int i = -3; i <= 3; i++) k.inside(true).line(0, -87, i * 6.4f, -69, 0.6f, STRAW_D, 0.65f, 17 + i);
        k.inside(false);
        k.stroke(Ink.quad(-22, -71, 0, -65.6f, 22, -71), 1, 2.2f, 0.8f, INK, 0.95f, 0.15f, 24);
        k.stroke(new float[]{-22, -71, -8, -82.5f, 0, -88, 8, -82.5f, 22, -71}, 0.6f, 1.4f, 0.6f, INK, 0.85f, 0.2f, 25);
        return k.sprite();
    }

    private static void ball(Ink k, float cx, float cy, float rx, float ry, int seed) {
        k.wash(Ink.ellipse(cx, cy, rx, ry, 0), 0xFCFAF5, 1, 0, 0, 0.5f, seed);
        k.inside(true);
        k.wash(Ink.ellipse(cx + rx * 0.45f, cy + ry * 0.35f, rx * 0.8f, ry * 0.75f, 0), SHADE, 0.5f, 0, 0.35f, 4, seed + 1);
        k.inside(false);
        float[] arc = new float[50];
        for (int i = 0; i < 25; i++) {
            double an = -2.2 + i / 24.0 * 5.6;
            arc[i * 2] = cx + (float) Math.cos(an) * rx;
            arc[i * 2 + 1] = cy + (float) Math.sin(an) * ry;
        }
        k.stroke(arc, 0.6f, 2.3f, 0.5f, INK, 0.85f, 0.35f, seed + 2);
    }

    // ---------------------------------------------------------------- 小屋

    /** 宽 300、檐高 82、脊高 130，原点在左墙脚 */
    private static Sprite cabin() {
        Ink k = new Ink(-32, -168, 332, 46, 2f);
        float[] wall = {16, 42, 16, -62, 150, -105, 284, -62, 284, 42};
        k.wash(wall, 0x8E6042, 0.99f, 0.3f, 0.3f, 0.8f, 3);
        k.inside(true);
        k.wash(new float[]{10, -62, 150, -110, 290, -62, 290, -42, 150, -86, 10, -42}, INK, 0.42f, 0, 0.2f, 2, 4);
        for (int i = 0; i < 6; i++) {
            float y = -52 + i * 15;
            k.stroke(new float[]{14, y + 1, 150, y - 1, 286, y + 1}, 1, 1.6f, 1, 0x4A2D1D, 0.8f, 0.3f, 10 + i);
        }
        k.inside(false);
        for (float x : new float[]{19, 150, 281}) {
            k.stroke(new float[]{x, x == 150 ? -98 : -62, x + 1, 40}, 7.4f, 8, 8.4f, WOOD, 1, 0.12f, (int) x);
        }
        Rng r = new Rng(12);
        for (int i = 0; i < 20; i++) {
            float x = 18 + i * 13.8f, y = 14 + r.range(-3, 5) + (i % 2) * 9;
            k.blob(x, y, r.range(7, 11), r.range(4.5f, 7), 0x757A88, 0.95f, 1.2f, 30 + i);
            k.stroke(Ink.quad(x - 8, y, x, y - 7, x + 8, y - 1), 0.5f, 1.5f, 0.5f, INK, 0.7f, 0.3f, 60 + i);
        }
        // 烟囱
        k.wash(new float[]{220, -144, 244, -144, 244, -90, 220, -90}, 0x565B69, 1, 0.3f, 0.3f, 0.7f, 100);
        k.wash(new float[]{216, -153, 248, -153, 250, -143, 232, -140, 214, -143}, 0xFCFAF5, 1, 0, 0, 1, 101);
        // 瓦顶
        float[] roof = {-24, -52, -8, -70, 150, -120, 308, -70, 324, -52, 298, -58, 150, -102, 2, -58};
        k.wash(roof, 0x2C313E, 1, 0.3f, 0.25f, 0.5f, 110);
        for (int i = 0; i <= 22; i++) {
            float x = -6 + i * 14.2f;
            float y = x < 150 ? -58 - (x - 2) / 148f * 44 : -102 + (x - 150) / 148f * 44;
            k.stroke(new float[]{x, y - 9, x - 1, y + 4}, 3.4f, 4, 2.4f, 0x454B5C, 0.95f, 0.1f, 120 + i);
        }
        // 屋顶积雪与冰挂
        float[] snow = {-18, -66, -4, -81, 40, -94, 92, -109, 150, -132, 208, -109, 262, -93, 304, -81, 318, -66, 298,
                -68, 264, -76, 220, -88, 188, -103, 150, -115, 112, -103, 80, -89, 36, -78, 0, -68};
        k.wash(snow, 0xFCFAF5, 1, 0, 0, 1.2f, 130);
        k.stroke(new float[]{-16, -65, 36, -76, 80, -87, 112, -101, 150, -113, 188, -101, 220, -86, 264, -74, 316, -65},
                0.8f, 2, 0.8f, SHADE, 0.85f, 0.25f, 131);
        k.stroke(new float[]{-18, -67, -4, -81, 40, -94, 92, -109, 150, -132, 208, -109, 262, -93, 304, -81, 320, -65},
                0.7f, 1.8f, 0.7f, INK, 0.55f, 0.45f, 132);
        for (int i = 0; i < 17; i++) {
            float x = r.range(-2, 302);
            float y = x < 150 ? -67 - x / 150f * 46 : -113 + (x - 150) / 150f * 46;
            k.stroke(new float[]{x, y, x + r.range(-0.6f, 0.6f), y + r.range(7, 17)}, 3.4f, 1.8f, 0.2f, 0xE8F0F6, 0.95f, 0, i);
        }
        k.stroke(Ink.quad(-25, -51, -14, -62, 2, -58), 1.4f, 3.4f, 1, INK, 0.95f, 0.1f, 140);
        k.stroke(Ink.quad(325, -51, 314, -62, 298, -58), 1.4f, 3.4f, 1, INK, 0.95f, 0.1f, 141);
        return k.sprite();
    }

    private static Sprite door() {
        Ink k = new Ink(172, -64, 240, 20, 2.4f);
        Rng r = new Rng(13);
        // 门与春联
        k.wash(new float[]{188, 14, 188, -40, 196, -47, 214, -47, 222, -40, 222, 14}, 0x3C2317, 1, 0.2f, 0.15f, 0.4f, 5);
        k.line(205, -44, 205, 12, 1, INK, 0.9f, 6);
        k.blob(201, -20, 1.8f, 1.8f, GOLD, 1, 0.2f, 7);
        k.blob(209, -20, 1.8f, 1.8f, GOLD, 1, 0.2f, 8);
        for (float x : new float[]{177, 225}) {
            k.wash(new float[]{x, -46, x + 9, -46, x + 9, 12, x, 12}, VERM, 1, 0.2f, 0.12f, 0.3f, (int) x);
            for (int i = 0; i < 5; i++) k.blob(x + 4.5f, -38 + i * 11, 2.6f, 3, INK, 0.85f, 1.2f, i + (int) x);
        }
        k.wash(new float[]{186, -59, 224, -59, 224, -49, 186, -49}, VERM, 1, 0.2f, 0.1f, 0.3f, 9);
        for (int i = 0; i < 3; i++) k.blob(194 + i * 11, -54, 3, 2.6f, INK, 0.85f, 1.2f, 70 + i);
        return k.sprite();
    }

    private static Sprite window() {
        Ink k = new Ink(40, -54, 136, 8, 2.4f);
        // 花窗
        k.wash(new float[]{52, -48, 122, -48, 122, -2, 52, -2}, WOOD, 1, 0.2f, 0.1f, 0.4f, 80);
        k.wash(new float[]{58, -42, 116, -42, 116, -8, 58, -8}, 0xF3E2B8, 1, 0.25f, 0.1f, 0.25f, 81);
        for (int i = 1; i < 4; i++) {
            float x = 58 + i * 14.5f;
            k.line(x, -42, x, -8, 1.8f, WOOD, 1, 82 + i);
        }
        k.line(58, -25, 116, -25, 1.8f, WOOD, 1, 90);
        for (int i = 0; i < 4; i++) {
            float x = 58 + i * 14.5f;
            k.line(x, -33, x + 7.2f, -42, 0.9f, WOOD, 0.9f, 91);
            k.line(x + 7.2f, -25, x + 14.5f, -33, 0.9f, WOOD, 0.9f, 92);
            k.line(x, -17, x + 7.2f, -25, 0.9f, WOOD, 0.9f, 93);
            k.line(x + 7.2f, -8, x + 14.5f, -17, 0.9f, WOOD, 0.9f, 94);
        }
        k.stroke(new float[]{46, -1, 87, 1, 128, -1}, 3, 6.4f, 3, 0xFCFAF5, 1, 0, 95);
        return k.sprite();
    }

    private static Sprite lantern() {
        Ink k = new Ink(20, -70, 56, -12, 2.6f);
        // 灯笼
        {
            float x = 38;
            k.line(x, -66, x, -54, 1.2f, INK, 1, (int) x);
            k.blob(x, -42, 11, 12.4f, VERM, 1, 0.4f, 150);
            k.inside(true);
            for (int i = -1; i <= 1; i++) k.stroke(Ink.quad(x + i * 2, -54, x + i * 9, -42, x + i * 2, -30), 0.5f, 1.2f, 0.5f, 0xF3B24C, 0.85f, 0, 151 + i);
            k.inside(false);
            k.line(x - 6, -54, x + 6, -54, 3, GOLD, 1, 154);
            k.line(x - 6, -30, x + 6, -30, 3, GOLD, 1, 155);
            for (int i = -2; i <= 2; i++) k.stroke(new float[]{x + i * 1.4f, -29, x + i * 2.4f, -18}, 1.4f, 1, 0.3f, GOLD, 1, 0, 156 + i);
        }
        return k.sprite();
    }

    // ---------------------------------------------------------------- 铃铛与道具

    private static void items(Assets a) {
        Ink b = new Ink(-16, -20, 16, 18, 3f);
        float[] bell = join(Ink.cubic(-12, 7.6f, -7.6f, 2, -11, -13, 0, -13), Ink.cubic(0, -13, 11, -13, 7.6f, 2, 12, 7.6f));
        float[] loop = new float[26];
        for (int i = 0; i < 13; i++) {
            double an = i / 12.0 * 6.283;
            loop[i * 2] = (float) Math.cos(an) * 2.8f;
            loop[i * 2 + 1] = -15.4f + (float) Math.sin(an) * 2.8f;
        }
        b.stroke(loop, 2, 2, 2, VERM, 1, 0, 2);
        b.wash(bell, 0xDFA22E, 1, 0.4f, 0.2f, 0.25f, 3);
        b.inside(true);
        b.wash(new float[]{3, -14, 14, -8, 14, 10, 2, 10}, 0xA96E14, 0.55f, 0, 0.2f, 2, 4);
        b.stroke(Ink.quad(-4, -8.6f, -7, -4, -6, 2), 0.6f, 3, 0.6f, 0xFFF3C6, 1, 0.1f, 5);
        b.inside(false);
        b.outline(bell, 1.1f, 0x5A360C, 0.9f, 6);
        b.stroke(new float[]{-12.4f, 7.8f, 0, 8.6f, 12.4f, 7.8f}, 3.4f, 3.8f, 3.4f, 0x9C6415, 1, 0, 7);
        b.blob(0, 12, 3.2f, 3.2f, 0x7A4C0E, 1, 0.2f, 8);
        a.bell = b.sprite();

        Ink m = new Ink(-18, -18, 18, 20, 3f);
        float[] u = join(new float[]{-9, -12, -9, 1}, join(Ink.cubic(-9, 1, -9, 14, 9, 14, 9, 1), new float[]{9, 1, 9, -12}));
        m.stroke(u, 10.4f, 10.4f, 10.4f, INK, 0.9f, 0, 3);
        m.stroke(u, 8.2f, 8.2f, 8.2f, VERM, 1, 0.05f, 4);
        m.line(-9, -12, -9, -6, 8.2f, 0xEDEFF4, 1, 5);
        m.line(9, -12, 9, -6, 8.2f, 0xEDEFF4, 1, 6);
        m.stroke(Ink.quad(-11, -3, -11, 6, -5, 10), 0.5f, 1.8f, 0.5f, 0xF0897A, 0.95f, 0.1f, 7);
        a.magnet = m.sprite();

        Ink j = new Ink(-18, -22, 18, 28, 3f);
        float[] ring = new float[52];
        for (int i = 0; i < 26; i++) {
            double an = i / 25.0 * 6.283;
            ring[i * 2] = (float) Math.cos(an) * 10;
            ring[i * 2 + 1] = (float) Math.sin(an) * 10;
        }
        j.stroke(ring, 9, 9, 9, 0x1F4E3E, 1, 0, 3);
        j.stroke(ring, 7, 7, 7, 0x55A886, 1, 0, 4);
        j.inside(true).stroke(Ink.quad(-10, 1, -8, -10, 2, -10.4f), 0.5f, 2.6f, 0.5f, 0xD5F3E2, 0.95f, 0.2f, 5);
        j.inside(false);
        j.stroke(Ink.quad(-4, -18, 0, -10, 4, -18), 1.8f, 2, 1.8f, VERM, 1, 0, 6);
        j.blob(0, -11.6f, 2.6f, 2.6f, VERM, 1, 0.2f, 7);
        j.blob(0, 11.6f, 2.8f, 2.8f, VERM, 1, 0.2f, 8);
        for (int i = -2; i <= 2; i++) j.stroke(new float[]{0, 13, i * 2.4f, 24}, 1.6f, 1.2f, 0.3f, VERM, 1, 0.1f, 9 + i);
        a.jade = j.sprite();

        Ink w = new Ink(-22, -14, 22, 20, 3f);
        float[] bowl = join(Ink.cubic(-17, -2, -15, 14, -8, 14, 0, 14), Ink.cubic(0, 14, 8, 14, 15, 14, 17, -2));
        w.wash(bowl, 0xF5F4EC, 1, 0.2f, 0.06f, 0.2f, 3);
        w.inside(true);
        w.wash(new float[]{6, -4, 20, -4, 20, 16, 4, 16}, SHADE, 0.35f, 0, 0.2f, 2, 4);
        w.stroke(Ink.quad(-16, 2, 0, 5, 16, 2), 1.4f, 1.6f, 1.4f, 0x2B4E8E, 1, 0, 5);
        for (int i = -2; i <= 2; i++) {
            w.blob(i * 6.4f, 8.4f, 1.9f, 1.9f, 0x2B4E8E, 1, 0.5f, 6 + i);
            w.stroke(Ink.quad(i * 6.4f - 3, 9, i * 6.4f, 12.4f, i * 6.4f + 3, 9), 0.4f, 1, 0.4f, 0x2B4E8E, 0.9f, 0, 9);
        }
        w.inside(false);
        w.outline(bowl, 1, 0x25324E, 0.85f, 10);
        w.wash(Ink.ellipse(0, -2, 17, 4.4f, 0), 0xF5F4EC, 1, 0, 0, 0.1f, 11);
        w.wash(Ink.ellipse(0, -1.6f, 14.6f, 3.2f, 0), 0xC0742A, 1, 0.3f, 0.3f, 0.3f, 12);
        w.outline(Ink.ellipse(0, -2, 17, 4.4f, 0), 1, 0x2B4E8E, 0.95f, 13);
        w.blob(-4, -1.6f, 3.6f, 1.6f, 0xF1D58A, 1, 0.4f, 14);
        w.stroke(new float[]{-8, 14.6f, 0, 15.4f, 8, 14.6f}, 2.4f, 2.6f, 2.4f, 0xE9E7DC, 1, 0, 15);
        a.bowl = w.sprite();
    }
}
