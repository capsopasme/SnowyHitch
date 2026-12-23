package io.github.capsopasme.snowyhitch.game;

/**
 * 敌人和跑酷用的摆件：这个世界画在方格纸上，来捣乱的都是成了精的文具。
 * 全部现画（平涂 + 粗墨线），所以能眨眼、压扁、张合，不是一张死图。原点在各自的脚底或中心，面朝左。
 */
final class Foes {
    static final int INK = 0xFF2D2D26;
    private static final float LW = 3.2f;

    private Foes() {}

    private static final Shape S = new Shape(256), S2 = new Shape(256);
    /** 环境色（昼夜） */
    private static int tint = 0xFFFFFFFF;
    private static float white; // 受击闪白

    private static int c(int color) {
        int m = Col.mul(color, tint);
        return white > 0 ? Col.mix(m, 0xFFFFFFFF | (color & 0xFF000000), white) : m;
    }

    static void light(int t) {
        tint = t;
        white = 0;
    }

    private static void ink(Gfx g, Shape s, int color, float w) {
        g.fill(s, c(color));
        g.stroke(s, w, Col.mul(INK, tint | 0xFF000000));
    }

    private static void ball(Gfx g, float x, float y, float r, int color, float w) {
        g.circle(x, y, r + w * 0.5f, Col.mul(INK, tint | 0xFF000000));
        g.circle(x, y, r - w * 0.5f, c(color));
    }

    static Shape box(Shape s, float l, float t, float r, float b, float rad) {
        s.reset();
        s.move(l + rad, t).line(r - rad, t).quad(r, t, r, t + rad).line(r, b - rad).quad(r, b, r - rad, b)
                .line(l + rad, b).quad(l, b, l, b - rad).line(l, t + rad).quad(l, t, l + rad, t).close();
        return s;
    }

    /** 眼睛：白底黑瞳；ko 时画叉 */
    private static void eye(Gfx g, float x, float y, float r, float lx, float ly, boolean ko) {
        int line = Col.mul(INK, tint | 0xFF000000);
        if (ko) {
            g.line(x - r * 0.7f, y - r * 0.7f, x + r * 0.7f, y + r * 0.7f, 3, line);
            g.line(x + r * 0.7f, y - r * 0.7f, x - r * 0.7f, y + r * 0.7f, 3, line);
            return;
        }
        ball(g, x, y, r, 0xFFFFFFFF, 2.4f);
        g.circle(x + lx * r * 0.36f, y + ly * r * 0.36f, r * 0.46f, line);
        g.circle(x + lx * r * 0.36f - r * 0.12f, y + ly * r * 0.36f - r * 0.16f, r * 0.15f, 0xFFFFFFFF);
    }

    private static void brow(Gfx g, float x0, float y0, float x1, float y1) {
        g.line(x0, y0, x1, y1, 4, Col.mul(INK, tint | 0xFF000000));
    }

    // ---------------------------------------------------------------- 橡皮墩

    static void eraser(Gfx g, float t, float air, float seed, boolean ko) {
        float sq = ko ? 0 : air > 1 ? -0.10f : 0.10f * (float) Math.abs(Math.sin(t * 6 + seed * 9));
        g.save();
        g.scale(1 + sq, 1 - sq);
        // 小短腿
        for (int i = -1; i <= 1; i += 2) {
            g.line(i * 10, -6, i * 12 - (air > 1 ? 4 : 0), 0, 8, Col.mul(INK, tint | 0xFF000000));
            g.line(i * 12 - 4, -1, i * 12 + 2, -1, 6, Col.mul(INK, tint | 0xFF000000));
        }
        g.rotate(-4);
        // 橡皮头：用秃了一角
        S.reset();
        S.move(-23, -28).line(-23, -46).quad(-22, -54, -12, -55).line(12, -53).quad(24, -51, 24, -40).line(24, -28).close();
        ink(g, S, 0xFFFF9DB0, LW);
        g.line(-16, -49, 8, -48, 3, c(0xFFFFD0D9));
        // 纸套
        box(S, -25, -34, 25, -5, 5);
        ink(g, S, 0xFF4FA6E8, LW);
        g.line(-23, -13, 23, -13, 5, c(0xFFFFFFFF));
        // 屑
        g.circle(-19, -57, 2.4f, c(0xFFFF9DB0));
        g.circle(17, -58, 1.8f, c(0xFFFF9DB0));
        eye(g, -13, -29, 7.4f, -1, 0.2f, ko);
        eye(g, 6, -29, 7.4f, -1, 0.2f, ko);
        if (!ko) {
            brow(g, -21, -41, -7, -36);
            brow(g, 0, -36, 14, -41);
            g.line(-8, -18, 2, -19, 3, Col.mul(INK, tint | 0xFF000000));
        }
        g.restore();
    }

    // ---------------------------------------------------------------- 纸飞机

    static void plane(Gfx g, float t, float seed, boolean ko) {
        if (ko) { // 揉成一团
            S.reset();
            for (int i = 0; i < 11; i++) {
                float a = i * 0.571f, r = 14 + 6 * Noise.hash(i, 2, 7);
                float x = (float) Math.cos(a) * r, y = (float) Math.sin(a) * r;
                if (i == 0) S.move(x, y);
                else S.line(x, y);
            }
            S.close();
            ink(g, S, 0xFFFFFFFF, 2.8f);
            g.line(-8, -4, 2, 3, 2, c(0xFF9DB4C8));
            g.line(2, 3, 9, -5, 2, c(0xFF9DB4C8));
            g.line(2, 3, 0, 11, 2, c(0xFF9DB4C8));
            return;
        }
        float flap = (float) Math.sin(t * 11 + seed * 5) * 3;
        g.save();
        g.rotate((float) Math.sin(t * 3.4f + seed * 6) * 5);
        // 尾迹：几道虚线
        for (int i = 0; i < 3; i++) {
            float x = 46 + i * 17;
            g.line(x, 2 + i * 0.6f, x + 9, 2 + i, 2.6f, Col.a(c(0xFF6B7A8C), 0.55f - i * 0.15f));
        }
        S.reset(); // 远侧机翼
        S.move(-38, 4).line(34, -16 - flap).line(22, 2).close();
        ink(g, S, 0xFFD5E6F3, 2.8f);
        S.reset(); // 机身
        S.move(-38, 4).line(26, 2).line(14, 16).line(2, 7).close();
        ink(g, S, 0xFFB9D0E4, 2.8f);
        S.reset(); // 近侧机翼
        S.move(-38, 4).line(38, -8 + flap).line(30, 9).close();
        ink(g, S, 0xFFFFFFFF, 2.8f);
        g.line(-24, 3, 24, -1 + flap * 0.6f, 1.8f, c(0xFF9FC4DE));
        eye(g, -6, -2, 6, -1, 0.3f, false);
        brow(g, -14, -10, 0, -6);
        g.restore();
    }

    // ---------------------------------------------------------------- 图钉球

    static void pin(Gfx g, float t, boolean ko) {
        g.save();
        g.translate(0, -22);
        g.save();
        g.rotate(-t * 330);
        int line = Col.mul(INK, tint | 0xFF000000);
        for (int i = 0; i < 9; i++) {
            float a = i * 0.698f;
            float cx = (float) Math.cos(a), cy = (float) Math.sin(a);
            S.reset();
            S.move(cx * 15 - cy * 5, cy * 15 + cx * 5).line(cx * 29, cy * 29).line(cx * 15 + cy * 5, cy * 15 - cx * 5).close();
            g.stroke(S, 5, line);
            g.fill(S, c(0xFFD8E0E8));
        }
        g.restore();
        ball(g, 0, 0, 19, 0xFFE8473C, LW);
        g.circle(-6, -8, 5, Col.a(c(0xFFFFFFFF), 0.55f));
        eye(g, -10, -1, 5.6f, -1, 0.2f, ko);
        eye(g, 4, -1, 5.6f, -1, 0.2f, ko);
        if (!ko) {
            brow(g, -17, -9, -6, -6);
            brow(g, 0, -6, 11, -9);
            S.reset();
            S.move(-9, 8).quad(-3, 4, 4, 9);
            g.stroke(S, 2.6f, line);
        }
        g.restore();
    }

    // ---------------------------------------------------------------- 铅笔飞矛

    static void pencil(Gfx g, float t, boolean ko) {
        int line = Col.mul(INK, tint | 0xFF000000);
        g.save();
        if (!ko) {
            for (int i = 0; i < 4; i++) {
                float y = -8 + i * 5, x = 58 + (i * 37 % 23);
                g.line(x, y, x + 46 + 20 * (float) Math.abs(Math.sin(t * 30 + i)), y, 2.6f, Col.a(line, 0.34f));
            }
            g.translate(0, (float) Math.sin(t * 46) * 0.9f);
        }
        S.reset(); // 木尖
        S.move(-54, 0).line(-34, -9).line(-34, 9).close();
        ink(g, S, 0xFFF6D9A8, LW);
        S.reset(); // 笔芯
        S.move(-55, 0).line(-46, -4).line(-46, 4).close();
        ink(g, S, 0xFF3A3A40, 2);
        box(S, -35, -9, 34, 9, 2);
        ink(g, S, 0xFFFFC93D, LW);
        g.rect(-33, 1.5f, 33, 7, c(0xFFF0A52A));
        g.line(-31, -4.5f, 28, -4.5f, 2.4f, c(0xFFFFE79A));
        box(S, 32, -9.5f, 42, 9.5f, 2);
        ink(g, S, 0xFFC9D2DA, 2.8f);
        box(S, 41, -8.5f, 54, 8.5f, 5);
        ink(g, S, 0xFFFF8E9E, 2.8f);
        eye(g, -20, -3, 6.4f, -1, 0, ko);
        eye(g, -5, -3, 6.4f, -1, 0, ko);
        if (!ko) {
            brow(g, -27, -12, -15, -8);
            brow(g, -10, -8, 2, -12);
        }
        g.restore();
    }

    // ---------------------------------------------------------------- 剪刀蟹

    static void crab(Gfx g, float t, boolean open, float snap, boolean ko) {
        int line = Col.mul(INK, tint | 0xFF000000);
        g.save();
        float bob = ko ? 0 : (float) Math.sin(t * 9) * 1.6f;
        // 小脚
        for (int i = -1; i <= 1; i++) {
            float k = (float) Math.sin(t * 14 + i * 2) * 3;
            g.line(i * 13, -10, i * 17 + k, 0, 5.5f, line);
        }
        g.translate(0, bob);
        // 两片刀，绕螺丝张合
        float spread = open ? 27 : 7 - snap * 4;
        for (int i = -1; i <= 1; i += 2) {
            g.save();
            g.translate(0, -34);
            g.rotate(i * spread);
            S.reset();
            S.move(-7 * i, 4).line(-6 * i, -28).quad(-4 * i, -42, 3 * i, -48).line(6 * i, -20).line(6 * i, 4).close();
            ink(g, S, i < 0 ? 0xFFB9C6D2 : 0xFFDDE6EE, LW);
            g.line(1 * i, -36, 2 * i, -8, 2.2f, c(0xFFFFFFFF));
            g.restore();
        }
        // 手柄两个圈就是眼睛
        for (int i = -1; i <= 1; i += 2) {
            ball(g, i * 15, -20, 15, 0xFFE8473C, LW);
            ball(g, i * 15, -20, 9.4f, 0xFFFFFFFF, 2.6f);
            if (ko) eye(g, i * 15, -20, 7, 0, 0, true);
            else {
                g.circle(i * 15 - 3, -19, 4.2f, line);
                g.circle(i * 15 - 4.4f, -20.6f, 1.4f, 0xFFFFFFFF);
            }
            g.circle(i * 15 - 6, -31, 2.4f, Col.a(0xFFFFFFFF, 0.75f));
        }
        ball(g, 0, -34, 6, 0xFFFFC93D, 2.6f);
        g.line(-2.5f, -36, 2.5f, -32, 2, line);
        if (!ko) {
            brow(g, -27, -38, -9, -33);
            brow(g, 9, -33, 27, -38);
        }
        g.restore();
    }

    // ---------------------------------------------------------------- 雪球

    static void snowball(Gfx g, float t, boolean mine, int soul) {
        if (mine) {
            for (int i = 3; i >= 1; i--) g.circle(-i * 15, 0, 10 - i * 2, Col.a(soul, 0.5f - i * 0.12f));
            ball(g, 0, 0, 12, Col.mix(soul, 0xFFFFFFFF, 0.45f), 3);
        } else {
            ball(g, 0, 0, 12, 0xFFFFFFFF, 3);
            g.circle(3, 3, 5.5f, c(0xFFCFE6F7));
        }
        S.reset();
        for (int i = 0; i <= 10; i++) {
            float a = t * 14 + i * 0.5f, r = 1 + i * 0.6f;
            float x = (float) Math.cos(a) * r, y = (float) Math.sin(a) * r;
            if (i == 0) S.move(x, y);
            else S.line(x, y);
        }
        g.stroke(S, 2, c(0xFF86BFE2));
    }

    // ---------------------------------------------------------------- 挂着的画纸：从底下铲过去，或者撕开

    static void sheet(Gfx g, float t, float seed) {
        int line = Col.mul(INK, tint | 0xFF000000);
        for (int i = -1; i <= 1; i += 2) {
            float x = i * 40;
            g.line(x, 4, x, -236, 12, line);
            g.line(x, 4, x, -236, 6.4f, c(0xFFFFC93D));
            g.line(x - 1.5f, 0, x - 1.5f, -230, 1.8f, c(0xFFFFE79A));
            S.reset();
            S.move(x - 7, -236).line(x, -256).line(x + 7, -236).close();
            ink(g, S, 0xFFF6D9A8, 2.6f);
            g.circle(x, -252, 2.6f, line);
        }
        S.reset();
        S.move(-40, -226).quad(0, -216, 40, -226);
        g.stroke(S, 3.4f, line);
        float sway = (float) Math.sin(t * 2.3f + seed * 9) * 5;
        S.reset();
        S.move(-34, -221).line(34, -221).cubic(36, -170, 30 + sway, -120, 33 + sway, -66)
                .quad(18 + sway, -54, 2 + sway, -63).quad(-14 + sway, -72, -33 + sway, -60).cubic(-36 + sway, -110, -32, -170, -34, -221).close();
        ink(g, S, 0xFFFFFFFF, LW);
        // 作业纸横线
        for (int i = 0; i < 6; i++) {
            float y = -200 + i * 23, k = i / 6f * sway;
            g.line(-27 + k, y, 27 + k, y, 1.6f, c(0xFFB8DCEB));
        }
        // 红笔画的大叉
        float k = sway * 0.45f;
        g.line(-17 + k, -163, 17 + k, -119, 6.5f, c(0xFFE8473C));
        g.line(17 + k, -163, -17 + k, -119, 6.5f, c(0xFFE8473C));
        for (int i = -1; i <= 1; i += 2) {
            box(S, i * 24 - 5, -230, i * 24 + 5, -212, 2);
            ink(g, S, 0xFF7CC94E, 2.4f);
        }
    }

    // ---------------------------------------------------------------- 浮板

    private static final int[][] PLATS = {
            {0xFFA9E25C, 0xFF5DB02E, 0xFF2F6B17}, {0xFFD3A06C, 0xFF8D5C2E, 0xFF5A3817}, {0xFF8FD8F7, 0xFF3C9DDB, 0xFF1D6AA6},
    };

    static void plat(Gfx g, float w, int kind, float t, float shakeT, float seed) {
        int[] p = PLATS[kind];
        float j = shakeT > 0 ? (float) Math.sin(t * 70) * 2.2f : 0;
        g.save();
        g.translate(j, 0);
        float h = 24;
        box(S, 0, -2, w, h, 9);
        g.fill(S, c(p[1]));
        box(S2, 3, -1, w - 3, h * 0.46f, 7);
        g.fill(S2, c(p[0]));
        g.stroke(S, LW, c(p[2]));
        g.line(12, 4.5f, w - 12, 4.5f, 2.4f, Col.a(c(0xFFFFFFFF), 0.5f));
        if (kind == Entity.CRUMBLE) {
            for (int i = 1; i <= 2; i++) {
                float x = w * i / 3;
                S2.reset();
                S2.move(x - 8, 0).line(x, 8).line(x - 5, 13).line(x + 5, h);
                g.stroke(S2, 2.6f, c(p[2]));
            }
        } else if (kind == Entity.LIFT) {
            float x = w / 2;
            for (int i = -1; i <= 1; i += 2) {
                S2.reset();
                S2.move(x - 7, 11 + i * 2).line(x, 11 + i * 9).line(x + 7, 11 + i * 2);
                g.stroke(S2, 2.8f, c(0xFFFFFFFF));
            }
        }
        // 顶上一层雪
        S.reset();
        S.move(4, -2).quad(6, -9, 16, -8).line(w - 16, -8).quad(w - 6, -9, w - 4, -2);
        float x = w - 4;
        int n = Math.max(3, Math.round(w / 30));
        float step = (w - 8) / n;
        for (int i = 0; i < n; i++) {
            float d = 5 + 7 * Noise.hash(i, (int) (seed * 99), 3);
            S.quad(x - step / 2, d, x - step, -2);
            x -= step;
        }
        S.close();
        ink(g, S, 0xFFFFFFFF, 2.8f);
        g.restore();
    }

    // ---------------------------------------------------------------- 打碎

    private static final int[] CRUMB = {0xFF8892A6, 0xFFB07A46, 0xFFE7AE6C, 0, 0, 0xFFFFFFFF, 0, 0, 0xFFFF9DB0, 0xFFFFFFFF,
            0xFFE8473C, 0xFFFFC93D, 0xFFC9D2DA, 0xFFFFFFFF, 0xFFFFFFFF};

    /** how：0 斩、1 撞、2 踩 */
    static void shatter(Fx fx, Entity e, float speed, int how) {
        double cx = e.x, cy = e.y - (e.low() + e.high()) * 0.5;
        int col = CRUMB[e.type];
        float push = speed * 0.55f;
        if (e.type == Entity.CABIN) {
            fx.burst(Fx.DEBRIS, cx + 60, cy, 40, 520, 420, 0.9f, 9, col, push);
            fx.burst(Fx.PUFF, cx + 60, cy, 10, 220, 60, 0.6f, 14, 0xFFFFFFFF, push * 0.6f);
            return;
        }
        if (e.type == Entity.SHEET) {
            for (int i = 0; i < 14; i++) {
                fx.burst(Fx.DEBRIS, cx, e.y - 70 - i * 11, 1, 260, 120, 1.0f, 9, i % 4 == 0 ? 0xFFE8473C : 0xFFFFFFFF, push * 0.8f);
            }
            return;
        }
        fx.burst(Fx.DEBRIS, cx, cy, how == 2 ? 8 : 12, 340, 300, 0.8f, 6, col, push);
        fx.burst(Fx.PUFF, cx, cy, 4, 150, 40, 0.42f, 10, 0xFFFFFFFF, push * 0.5f);
        if (!e.foe() || e.type == Entity.BALL) return;
        if (how == 2) fx.corpse(e, cx, e.y, push * 0.4f, -120, 90);
        else fx.corpse(e, cx, cy, speed * 0.7f + 330, -560, 620);
    }
}
