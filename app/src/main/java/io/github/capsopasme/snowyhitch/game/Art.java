package io.github.capsopasme.snowyhitch.game;

/** 角色、坐骑和物件的画法。全部矢量现画，坐标原点一般在脚底，面朝右。 */
final class Art {
    static final int SKI = 0, TUCK = 1, SIT = 2, HANG = 3, FALL = 4;

    static final int INK = 0xFF26314F;
    private static final int SKIN = 0xFFF6CBA4, COAT = 0xFF2F6E9E, COAT_D = 0xFF24557C,
            PANTS = 0xFF2B3553, BAG = 0xFFB97A3F, BAG_D = 0xFF8E5A2C, HAT = 0xFF17998C, SKIS = 0xFFFFBE3D,
            SKIS_D = 0xFFC98A1B;

    private final Shape s = new Shape(160);

    // ---------------------------------------------------------------- 邮差

    /** 脖子相对脚底的位置（围巾挂点） */
    static float neckX(int pose) {
        return pose == TUCK ? 8 : pose == SIT ? -2 : 1;
    }

    static float neckY(int pose) {
        return pose == TUCK ? -38 : pose == SIT ? -40 : -50;
    }

    void hero(Gfx g, int pose, float crouch, float t) {
        boolean skis = pose == SKI || pose == TUCK || pose == FALL;
        float c = pose == TUCK ? 1 : Math.max(0, Math.min(1, crouch));
        if (skis) {
            ski(g, -3, -5, SKIS_D);
        }
        float hipX, hipY, shX, shY, headX, headY, kneeX, kneeY, footX = 2, footY = -5;
        switch (pose) {
            case TUCK:
                hipX = -9;
                hipY = -22;
                kneeX = 12;
                kneeY = -22;
                shX = 7;
                shY = -37;
                headX = 17;
                headY = -45;
                break;
            case SIT:
                hipX = -10;
                hipY = -12;
                kneeX = 10;
                kneeY = -18;
                footX = 17;
                footY = -3;
                shX = -3;
                shY = -38;
                headX = 1;
                headY = -52;
                break;
            case HANG:
                hipX = -2;
                hipY = -24;
                kneeX = 8;
                kneeY = -13;
                footX = 3;
                footY = -1;
                shX = 1;
                shY = -49;
                headX = 3;
                headY = -62;
                break;
            default:
                hipX = -5 - 3 * c;
                hipY = -29 + 7 * c;
                kneeX = 6 + 5 * c;
                kneeY = -18 + 2 * c;
                shX = 1 + 4 * c;
                shY = -50 + 9 * c;
                headX = 5 + 7 * c;
                headY = -63 + 10 * c;
                break;
        }
        // 后腿
        g.line(hipX, hipY, kneeX - 5, kneeY + 1, 9, 0xFF1F2740);
        g.line(kneeX - 5, kneeY + 1, footX - 8, footY, 8, 0xFF1F2740);
        // 邮包（背在身后）
        float bx = (hipX + shX) / 2 - 12, by = (hipY + shY) / 2;
        g.roundRect(bx - 9, by - 9, bx + 9, by + 11, 6, BAG);
        g.roundRect(bx - 9, by - 9, bx + 9, by - 1, 4, BAG_D);
        g.circle(bx, by - 1, 2.2f, 0xFFFFE2A8);
        // 身体
        g.line(hipX, hipY, shX, shY, 19, COAT);
        g.line(hipX + 1, hipY - 1, shX - 3, shY + 2, 8, COAT_D);
        g.line(shX - 5, shY + 1, hipX + 8, hipY - 4, 3.2f, BAG_D); // 背带
        // 前腿
        g.line(hipX + 2, hipY, kneeX, kneeY, 10, PANTS);
        g.line(kneeX, kneeY, footX, footY, 9, PANTS);
        g.roundRect(footX - 6, footY - 5, footX + 9, footY + 2, 3, INK);
        // 胳膊
        float ex, ey, hx, hy;
        if (pose == TUCK) {
            ex = shX + 12;
            ey = shY + 10;
            hx = shX + 8;
            hy = shY + 17;
        } else if (pose == HANG) {
            ex = shX + 9;
            ey = shY - 10;
            hx = shX + 3;
            hy = shY - 30;
        } else if (pose == FALL) {
            ex = shX + 10;
            ey = shY - 8;
            hx = shX + 22;
            hy = shY - 14;
        } else {
            float sway = (float) Math.sin(t * 5) * 1.5f;
            ex = shX + 9;
            ey = shY + 11 + sway;
            hx = shX + 21;
            hy = shY + 9 + sway;
        }
        g.line(shX, shY + 2, ex, ey, 8, COAT_D);
        g.line(ex, ey, hx, hy, 7, COAT);
        g.circle(hx, hy, 4.6f, 0xFFF06449);
        head(g, headX, headY);
        if (skis) ski(g, 0, 0, SKIS);
    }

    private void ski(Gfx g, float dx, float dy, int color) {
        g.line(dx - 34, dy - 1.5f, dx + 30, dy - 1.5f, 5, color);
        g.line(dx + 30, dy - 1.5f, dx + 38, dy - 5, 4.6f, color);
        g.line(dx + 38, dy - 5, dx + 40, dy - 10, 4f, color);
    }

    private void head(Gfx g, float x, float y) {
        g.circle(x, y, 11.5f, SKIN);
        // 帽子
        s.reset();
        s.move(x - 13, y - 2);
        s.cubic(x - 13, y - 18, x + 11, y - 19, x + 12.5f, y - 4);
        s.quad(x, y - 8, x - 13, y - 2);
        s.close();
        g.fill(s, HAT);
        g.line(x - 11, y - 2, x + 12, y - 4.5f, 3.6f, 0xFFF4F7FF);
        g.circle(x - 6, y - 16, 4.8f, 0xFFF4F7FF);
        g.line(x - 8, y - 1, x - 9, y + 8, 5, HAT); // 护耳
        // 眼睛与脸颊
        g.circle(x + 5.5f, y + 0.5f, 1.9f, INK);
        g.circle(x + 7.5f, y + 5, 2.6f, 0x66F0605A);
    }

    // ---------------------------------------------------------------- 坐骑

    /** 坐在坐骑上时，邮差脚底相对坐骑原点的位置 */
    static float seatX(int mount) {
        return mount == Player.YAK ? -12 : mount == Player.HARE ? -6 : 0;
    }

    static float seatY(int mount) {
        return mount == Player.YAK ? -58 : mount == Player.HARE ? -40 : mount == Player.WOK ? -10 : 0;
    }

    void yak(Gfx g, float phase, boolean running) {
        float a = running ? (float) Math.sin(phase) * 8 : (float) Math.sin(phase * 0.3f) * 1.5f;
        // 远侧腿
        g.line(-28, -24, -32 - a, -4, 12, 0xFF3D2A24);
        g.line(24, -24, 28 + a, -4, 12, 0xFF3D2A24);
        // 尾巴
        s.reset();
        s.move(-48, -48);
        s.cubic(-70, -52, -74, -30 + a * 0.5f, -66, -20 + a * 0.5f);
        g.stroke(s, 9, 0xFF4A332B);
        // 身体：长毛拖下来
        s.reset();
        s.move(-52, -36);
        s.cubic(-58, -66, -30, -72, -6, -68);
        s.cubic(6, -86, 36, -82, 44, -58);
        s.cubic(52, -48, 50, -32, 44, -22);
        float x = 44;
        for (int i = 0; i < 8; i++) {
            float nx = x - 12;
            s.line(x - 6, -11 + (i % 2) * 3 + a * 0.15f);
            s.line(nx, -22);
            x = nx;
        }
        s.close();
        g.fill(s, 0xFF6B4636);
        // 毛色层次
        s.reset();
        s.move(-44, -32).quad(-20, -20, 0, -31).quad(20, -18, 40, -32);
        g.stroke(s, 4, 0xFF573629);
        // 近侧腿
        g.line(-36, -20, -34 + a, -4, 13, 0xFF54382D);
        g.line(32, -20, 34 - a, -4, 13, 0xFF54382D);
        g.line(-34 + a, -4, -30 + a, -3, 9, INK);
        g.line(34 - a, -4, 38 - a, -3, 9, INK);
        // 鞍毯
        s.reset();
        s.move(-32, -68).quad(-12, -73, 8, -67).line(12, -42).quad(-12, -36, -34, -44).close();
        g.fill(s, 0xFFD6453D);
        g.line(-34, -45, -12, -39, 3.5f, 0xFFFFD36B);
        g.line(-12, -39, 12, -43, 3.5f, 0xFFFFD36B);
        for (int i = 0; i < 4; i++) g.circle(-30 + i * 13, -36 + (i == 1 || i == 2 ? 3 : 0), 3, 0xFFFFD36B);
        // 头
        float hb = a * 0.25f;
        g.oval(32, -62 + hb, 72, -28 + hb, 0xFF5A3A2E);
        g.oval(52, -46 + hb, 78, -25 + hb, 0xFFE8C9A8);
        g.circle(70, -36 + hb, 2.4f, 0xFF6B4636);
        g.circle(56, -50 + hb, 3.2f, INK);
        g.circle(57, -51 + hb, 1.1f, 0xFFFFFFFF);
        // 刘海
        s.reset();
        s.move(38, -62 + hb).quad(52, -70 + hb, 64, -58 + hb).line(58, -54 + hb).line(55, -58 + hb)
                .line(50, -52 + hb).line(47, -58 + hb).line(41, -53 + hb).close();
        g.fill(s, 0xFF3F2A22);
        // 角
        s.reset();
        s.move(46, -63 + hb).cubic(36, -76 + hb, 40, -90 + hb, 54, -90 + hb).cubic(48, -84 + hb, 46, -74 + hb, 56, -65 + hb)
                .close();
        g.fill(s, 0xFFF3E6CC);
        // 铃铛项圈
        g.circle(42, -27 + hb, 5.5f, 0xFFFFC83D);
    }

    void hare(Gfx g, float phase, boolean grounded, boolean wild) {
        float hop = grounded ? Math.abs((float) Math.sin(phase * 0.55f)) : 0;
        float lift = wild ? -hop * 14 : -hop * 3;
        g.save();
        g.translate(0, lift);
        float stretch = grounded ? hop : 1;
        // 后腿
        s.reset();
        s.move(-30, -26).cubic(-48, -20, -40, -2 + stretch * 3, -44 - stretch * 14, -2);
        g.stroke(s, 13, 0xFFD3DCEE);
        g.line(22, -20, 30 + stretch * 12, -4, 9, 0xFFD3DCEE);
        // 尾巴
        g.circle(-40, -34, 11, 0xFFFFFFFF);
        // 身体
        s.reset();
        s.move(-38, -26).cubic(-40, -52, -10, -54, 6, -44).cubic(22, -46, 36, -36, 32, -24).cubic(26, -8, -34, -6, -38, -26)
                .close();
        g.fill(s, 0xFFF3F6FF);
        g.stroke(s, 2.6f, 0xFF7D8BB5);
        g.oval(-36, -34, -6, -8, 0xFFE3E9F8);
        // 脚
        g.line(-26, -10, -8 - stretch * 8, -4, 10, 0xFFFFFFFF);
        g.line(20, -18, 24 + stretch * 8, -3, 8, 0xFFFFFFFF);
        // 头
        g.circle(33, -48, 20, 0xFF7D8BB5);
        g.circle(33, -48, 17.6f, 0xFFF7F9FF);
        // 耳朵向后飘
        float flap = (float) Math.sin(phase * 1.1f) * 4 - (grounded ? 0 : 8);
        ear(g, 30, -62, -2 + flap, -90 - flap, 0xFFE3E9F8, 0xFFFFC0CC);
        ear(g, 37, -62, 12 + flap, -100 - flap, 0xFFF7F9FF, 0xFFFFAFC0);
        g.circle(40, -52, 3.6f, INK);
        g.circle(41.2f, -53.4f, 1.3f, 0xFFFFFFFF);
        g.circle(50, -44, 3, 0xFFFF8FA3);
        g.circle(41, -41, 4, 0x55FF7F8F);
        // 项巾
        g.line(20, -38, 34, -30, 6, 0xFF3AA3D9);
        g.restore();
    }

    private void ear(Gfx g, float bx, float by, float tx, float ty, int outer, int inner) {
        s.reset();
        s.move(bx - 7, by + 4).cubic(bx - 22, by - 16, tx - 8, ty - 2, tx, ty)
                .cubic(tx + 12, ty + 2, bx + 2, by - 18, bx + 6, by).close();
        g.fill(s, outer);
        g.stroke(s, 2.4f, 0xFF7D8BB5);
        g.line(bx - 3, by - 8, (bx + tx) / 2 - 5, (by + ty) / 2, 4, inner);
    }

    /** spin 为铁锅平转角，用横向压缩表现 */
    void wok(Gfx g, double spin, boolean front) {
        float c = (float) Math.cos(spin);
        float sn = (float) Math.sin(spin);
        if (!front) {
            g.oval(-50, -36, 50, -18, 0xFF1F2434); // 内膛
            return;
        }
        s.reset();
        s.move(-50, -27).cubic(-46, 6, 46, 6, 50, -27).cubic(30, -14, -30, -14, -50, -27).close();
        g.fill(s, 0xFF3A4156);
        s.reset();
        s.move(-36, -10).quad(-8, 0, 20, -4);
        g.stroke(s, 3.4f, 0xFF77809B);
        s.reset();
        s.move(-50, -27).cubic(-30, -14, 30, -14, 50, -27);
        g.stroke(s, 4.5f, 0xFF8B94AD);
        // 两只锅耳，随平转移动
        float hx = 52 * c;
        g.line(hx, -28 + sn * 4, hx * 1.2f, -32 + sn * 4, 7, 0xFF2A3042);
        g.line(-hx, -28 - sn * 4, -hx * 1.2f, -32 - sn * 4, 7, 0xFF2A3042);
        g.circle(46 * sn, -10 - Math.abs(c) * 1.5f, 3.5f, 0xFFD6453D);
    }

    /** 沙燕风筝，原点在风筝中心 */
    void kite(Gfx g, float t) {
        float f = (float) Math.sin(t * 9) * 3;
        // 尾穗
        for (int k = -1; k <= 1; k += 2) {
            s.reset();
            s.move(k * 12 - 14, 20).cubic(k * 30 - 30, 40 + f, k * 26 - 56, 46 - f, k * 34 - 76, 58 + f * 2);
            g.stroke(s, 5, k < 0 ? 0xFFD6453D : 0xFF17998C);
        }
        s.reset();
        s.move(0, -16);
        s.cubic(24, -34, 62, -40, 84, -22 + f);
        s.cubic(60, -18, 44, -2, 30, 6);
        s.cubic(36, 20, 40, 34, 36, 44);
        s.cubic(24, 34, 10, 22, 0, 20);
        s.cubic(-10, 22, -24, 34, -36, 44);
        s.cubic(-40, 34, -36, 20, -30, 6);
        s.cubic(-44, -2, -60, -18, -84, -22 - f);
        s.cubic(-62, -40, -24, -34, 0, -16);
        s.close();
        g.fill(s, 0xFFFFF1D8);
        g.stroke(s, 4, 0xFF26314F);
        g.circle(0, -18, 15, 0xFF26314F);
        g.circle(-6, -21, 4.5f, 0xFFFFFFFF);
        g.circle(6, -21, 4.5f, 0xFFFFFFFF);
        g.circle(-5, -21, 2.2f, 0xFF26314F);
        g.circle(5, -21, 2.2f, 0xFF26314F);
        g.circle(0, -13, 3, 0xFFFFC83D);
        g.circle(-46, -21, 10, 0xFFD6453D);
        g.circle(46, -21, 10, 0xFFD6453D);
        g.circle(-46, -21, 4, 0xFFFFC83D);
        g.circle(46, -21, 4, 0xFFFFC83D);
        g.circle(0, 6, 9, 0xFFD6453D);
        g.circle(0, 6, 4, 0xFF17998C);
    }

    // ---------------------------------------------------------------- 物件

    void rock(Gfx g, float r, float seed, int base, int snow) {
        float a = Rng.hash((long) (seed * 100000)), b = Rng.hash((long) (seed * 100000) + 1);
        s.reset();
        s.move(-r * 1.15f, 6).line(-r * (0.9f + a * 0.15f), -r * 0.55f).line(-r * 0.4f, -r * (1.05f + b * 0.15f))
                .line(r * 0.25f, -r * (1.12f + a * 0.12f)).line(r * 0.9f, -r * (0.6f + b * 0.2f)).line(r * 1.2f, 6).close();
        g.fill(s, base);
        s.reset();
        s.move(r * 0.25f, -r * (1.12f + a * 0.12f)).line(r * 0.9f, -r * (0.6f + b * 0.2f)).line(r * 1.2f, 6)
                .line(r * 0.2f, 6).line(r * 0.05f, -r * 0.5f).close();
        g.fill(s, Col.mix(base, 0xFF1C2440, 0.35f));
        s.reset();
        s.move(-r * (0.9f + a * 0.15f), -r * 0.55f).line(-r * 0.4f, -r * (1.05f + b * 0.15f))
                .line(r * 0.25f, -r * (1.12f + a * 0.12f)).line(r * 0.9f, -r * (0.6f + b * 0.2f)).line(r * 0.5f, -r * 0.62f)
                .line(r * 0.2f, -r * 0.8f).line(-r * 0.2f, -r * 0.55f).line(-r * 0.5f, -r * 0.75f).close();
        g.fill(s, snow);
    }

    void stump(Gfx g, float r, int snow) {
        g.roundRect(-r * 0.85f, -r * 0.95f, r * 0.85f, 8, 5, 0xFF7A5236);
        g.line(-r * 0.4f, -r * 0.6f, -r * 0.4f, -2, 3, 0xFF5E3D28);
        g.line(r * 0.25f, -r * 0.7f, r * 0.25f, -6, 3, 0xFF5E3D28);
        g.line(r * 0.7f, -r * 0.55f, r * 1.35f, -r * 0.95f, 6, 0xFF7A5236);
        g.oval(-r * 0.85f, -r * 1.15f, r * 0.85f, -r * 0.7f, 0xFFD9A874);
        g.oval(-r * 0.45f, -r * 1.05f, r * 0.45f, -r * 0.8f, 0xFFB98556);
        s.reset();
        s.move(-r * 0.85f, -r * 0.95f).cubic(-r * 0.8f, -r * 1.45f, r * 0.2f, -r * 1.4f, r * 0.35f, -r)
                .quad(-r * 0.2f, -r * 1.1f, -r * 0.85f, -r * 0.95f).close();
        g.fill(s, snow);
    }

    void snowman(Gfx g, float seed, int snow) {
        int shade = Col.mix(snow, 0xFF6F86BD, 0.22f);
        g.circle(0, -22, 26, shade);
        g.circle(-3, -25, 23, snow);
        g.circle(0, -58, 18, shade);
        g.circle(-2, -60, 16, snow);
        g.line(-17, -42, -36, -58, 3, 0xFF6B4636);
        g.line(-30, -53, -38, -50, 2.4f, 0xFF6B4636);
        g.line(17, -42, 36, -56, 3, 0xFF6B4636);
        g.circle(-7, -63, 2.4f, INK);
        g.circle(4, -63, 2.4f, INK);
        s.reset();
        s.move(-2, -59).line(17, -56).line(-2, -53).close();
        g.fill(s, 0xFFFF8A3D);
        g.circle(-1, -30, 2.6f, INK);
        g.circle(-1, -20, 2.6f, INK);
        int scarf = seed < 0.33f ? 0xFFD6453D : seed < 0.66f ? 0xFF3AA36B : 0xFF8A62D1;
        g.line(-13, -45, 12, -44, 7, scarf);
        g.line(-10, -44, -18, -28, 5.5f, scarf);
        g.roundRect(-12, -82, 9, -71, 3, INK);
        g.roundRect(-17, -73, 14, -68, 2, INK);
    }

    /** 原点在左墙脚，w 为宽，eave/peak 为屋檐与屋脊高度，sag 为整栋随坡下沉量 */
    void cabin(Gfx g, float w, float eave, float peak, float sag, float seed, int snow, float night, float t) {
        int wall = seed < 0.34f ? 0xFF9C5B3F : seed < 0.67f ? 0xFF7E5A86 : 0xFF3F7C79;
        int wallD = Col.mix(wall, 0xFF151A2E, 0.3f);
        float mid = w / 2;
        // 烟囱与炊烟
        float cx = w * 0.74f;
        float cy = sag * 0.74f - (eave + (peak - eave) * 0.52f);
        g.rect(cx - 10, cy - 30, cx + 10, cy + 10, 0xFF4A4F66);
        g.rect(cx - 13, cy - 36, cx + 13, cy - 29, snow);
        for (int i = 0; i < 4; i++) {
            float u = (t * 0.35f + i * 0.25f + seed) % 1f;
            g.circle(cx - u * 46, cy - 40 - u * 70, 6 + u * 14, Col.a(0xFFFFFFFF, 0.4f * (1 - u)));
        }
        // 墙体
        s.reset();
        s.move(14, 30).line(14, -eave + 8).line(mid, sag * 0.5f - peak + 10).line(w - 14, sag - eave + 8)
                .line(w - 14, sag + 30).close();
        g.fill(s, wall);
        for (int i = 1; i <= 3; i++) {
            float k = i * eave / 4.3f;
            g.line(15, -k, w - 15, sag - k, 2.5f, wallD);
        }
        // 门
        float dx = w * 0.64f, dy = sag * 0.64f;
        g.roundRect(dx, dy - 50, dx + 34, dy + 14, 15, wallD);
        g.circle(dx + 27, dy - 20, 2.6f, 0xFFFFD36B);
        // 窗
        float wx = w * 0.2f, wy = sag * 0.2f - 50;
        int glass = Col.mix(0xFFBFE4F5, 0xFFFFD36B, night);
        if (night > 0.15f) g.glow(wx + 24, wy + 17, 70, Col.a(0xFFFFC257, night * 0.55f));
        g.roundRect(wx - 4, wy - 4, wx + 52, wy + 38, 5, 0xFFF0E2C8);
        g.rect(wx, wy, wx + 48, wy + 34, glass);
        g.line(wx + 24, wy, wx + 24, wy + 34, 3, 0xFFF0E2C8);
        g.line(wx, wy + 17, wx + 48, wy + 17, 3, 0xFFF0E2C8);
        g.line(wx - 5, wy + 40, wx + 53, wy + 40, 6, snow);
        // 屋顶
        s.reset();
        s.move(-8, -eave + 3).line(mid, sag * 0.5f - peak).line(w + 8, sag - eave + 3).line(w + 4, sag - eave + 20)
                .line(mid, sag * 0.5f - peak + 20).line(-4, -eave + 20).close();
        g.fill(s, wallD);
        // 屋顶积雪，下沿带冰挂
        s.reset();
        s.move(-12, -eave + 4).quad(-10, -eave - 6, 0, -eave - 4).line(mid, sag * 0.5f - peak - 5)
                .line(w, sag - eave - 4).quad(w + 12, sag - eave - 4, w + 12, sag - eave + 8);
        int n = 7;
        for (int i = n; i >= 0; i--) {
            float u = i / (float) n;
            float rx = u * w;
            float ry = rx < mid ? -eave + (sag * 0.5f - peak + eave) * (rx / mid)
                    : sag * 0.5f - peak + (sag - eave - (sag * 0.5f - peak)) * ((rx - mid) / mid);
            float drip = 9 + 9 * Rng.hash((long) (seed * 1000) + i);
            s.quad(rx + w / n * 0.5f, ry + drip + 3, rx, ry + 8);
        }
        s.close();
        g.fill(s, snow);
    }

    void bell(Gfx g, float t) {
        float sw = (float) Math.sin(t * 4) * 9;
        g.glow(0, 0, 24, 0x66FFE27A);
        g.save();
        g.rotate(sw);
        s.reset();
        s.move(-11, 7).cubic(-7, 2, -10, -12, 0, -12).cubic(10, -12, 7, 2, 11, 7).close();
        g.fill(s, 0xFFFFC83D);
        g.line(-11, 7.5f, 11, 7.5f, 4, 0xFFE09A1D);
        g.circle(0, 11.5f, 3.2f, 0xFFE09A1D);
        g.circle(0, -13.5f, 3, 0xFFE09A1D);
        g.line(-4, -7, -5.5f, 1, 2.6f, 0xFFFFF3C4);
        g.restore();
    }

    void power(Gfx g, int kind, float t) {
        float bob = (float) Math.sin(t * 3) * 6;
        g.save();
        g.translate(0, bob);
        int col = kind == Entity.MAGNET ? 0xFFFF8E8E : kind == Entity.SHIELD ? 0xFF9BE8FF : 0xFFFFB347;
        g.glow(0, 0, 54, Col.a(col, 0.55f));
        g.circle(0, 0, 27, 0xCCFFFFFF);
        g.circle(0, 0, 23, Col.a(col, 0.85f));
        g.circle(-9, -10, 5, 0x88FFFFFF);
        if (kind == Entity.MAGNET) {
            s.reset();
            s.move(-10, -10).line(-10, 2).cubic(-10, 16, 10, 16, 10, 2).line(10, -10);
            g.stroke(s, 8, 0xFFC92F3A);
            g.line(-10, -10, -10, -7, 8, 0xFFFFFFFF);
            g.line(10, -10, 10, -7, 8, 0xFFFFFFFF);
        } else if (kind == Entity.SHIELD) {
            s.reset();
            s.move(0, -14).quad(8, -9, 13, -10).cubic(13, 4, 8, 10, 0, 15).cubic(-8, 10, -13, 4, -13, -10)
                    .quad(-8, -9, 0, -14).close();
            g.fill(s, 0xFF1F6F9E);
            g.circle(0, 0, 4.5f, 0xFFFFFFFF);
        } else {
            s.reset();
            s.move(-14, -1).cubic(-12, 18, 12, 18, 14, -1).close();
            g.fill(s, 0xFF9C3B2E);
            g.oval(-14, -5, 14, 4, 0xFFFFD36B);
            for (int i = -1; i <= 1; i++) {
                s.reset();
                s.move(i * 7, -8).quad(i * 7 + 4, -12, i * 7, -17);
                g.stroke(s, 2.4f, 0xFFFFFFFF);
            }
        }
        g.restore();
    }
}
